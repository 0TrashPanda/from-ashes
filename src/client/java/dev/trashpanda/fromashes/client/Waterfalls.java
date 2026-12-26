package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.rivers.Currents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Mist and spray where much water falls deep, foam on rapids, and a roar that leads the way there. */
final class Waterfalls {
	private static final int AROUND = 64;
	private static final int ROWS = 3;
	/** Less is only a rapid. */
	private static final int HIGH = 3;
	private static final int CROWN = 24;
	private static final double HEARD = 72.0;

	/** Where falling water arrives, and how deep it fell. */
	private record Foot(BlockPos pos, int height) {
	}

	/** Water that runs down steeply. */
	private record Rapid(BlockPos over, Vec3 flow, float wild) {
	}

	private static List<Rapid> rapids = List.of();
	private static List<Rapid> foundRapids = new ArrayList<>();
	private static List<Foot> feet = List.of();
	private static List<Foot> found = new ArrayList<>();
	private static @Nullable ClientLevel seen;
	private static @Nullable BlockPos middle;
	private static int row;
	private static @Nullable Roar roar;

	private Waterfalls() {
	}

	static void register() {
		ParticleProviderRegistry.getInstance().register(Currents.MIST, sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new Mist(level, x, y, z, xd, yd, zd, sprites.get(random)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.level == null || client.isPaused()) {
				return;
			}

			tick(client, client.level, client.gameRenderer.mainCamera().position());
		});
	}

	private static void tick(final Minecraft client, final ClientLevel level, final Vec3 camera) {
		if (level != seen) {
			seen = level;
			feet = List.of();
			found = new ArrayList<>();
			rapids = List.of();
			foundRapids = new ArrayList<>();
			middle = null;
		}

		look(level, camera);
		if (feet.isEmpty() && rapids.isEmpty()) {
			return;
		}

		if (roar == null || roar.isStopped() || roar.level != level) {
			roar = new Roar(level);
			client.getSoundManager().play(roar);
		}

		ParticleStatus wanted = client.options.particles().get();
		if (wanted == ParticleStatus.MINIMAL) {
			return;
		}

		RandomSource random = level.getRandom();
		float few = wanted == ParticleStatus.DECREASED ? 0.4F : 1.0F;
		for (int i = rapids.isEmpty() ? 0 : Mth.floor(few * Math.min(36.0F, 0.3F * rapids.size()) + random.nextFloat()); i > 0; i--) {
			splash(client, level, random, rapids.get(random.nextInt(rapids.size())));
		}

		float count = Math.min(26.0F, 1.6F * feet.size()) * few;
		for (int i = Mth.floor(count + random.nextFloat()); i > 0 && !feet.isEmpty(); i--) {
			Foot foot = feet.get(random.nextInt(feet.size()));
			spray(client, level, random, foot);
			drop(client, level, random, foot);
		}
	}

	/** A few rows of columns in each tick. */
	private static void look(final ClientLevel level, final Vec3 camera) {
		if (middle == null || row > 2 * AROUND) {
			feet = found;
			found = new ArrayList<>();
			rapids = foundRapids;
			foundRapids = new ArrayList<>();
			middle = BlockPos.containing(camera);
			row = 0;
		}

		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = 0; i < ROWS; i++, row++) {
			for (int column = -AROUND; column <= AROUND; column++) {
				int x = middle.getX() + column;
				int z = middle.getZ() + row - AROUND;
				Foot foot = foot(level, pos.set(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z));
				if (foot != null) {
					found.add(foot);
				}
			}
		}
	}

	private static @Nullable Foot foot(final ClientLevel level, final BlockPos.MutableBlockPos pos) {
		BlockState top = level.getBlockState(pos);
		for (int i = 0; i < CROWN && (top.isAir() || top.getBlock() instanceof LeavesBlock); i++) {
			top = level.getBlockState(pos.move(Direction.DOWN));
		}

		if (!top.getFluidState().is(FluidTags.WATER)) {
			return null;
		}

		int speed = Math.max(Currents.speed(level, pos), Currents.speed(level, pos.below()));
		Vec3 flow = speed < Currents.BRISK ? null : top.getFluidState().getFlow(level, pos);
		if (flow != null && flow.lengthSqr() > 0.01) {
			foundRapids.add(new Rapid(pos.above(), flow.normalize(), (speed - Currents.BRISK) / (255.0F - Currents.BRISK)));
		}

		if (top.getFluidState().isSource()) {
			return null;
		}

		int height = 0;
		// The first one flows over the edge.
		for (FluidState water = level.getFluidState(pos.move(Direction.DOWN)); falls(water); water = level.getFluidState(pos.move(Direction.DOWN))) {
			height++;
		}

		return height < HIGH ? null : new Foot(pos.above(), height);
	}

	private static boolean falls(final FluidState water) {
		return water.is(FluidTags.WATER) && water.isFalling();
	}

	private static void spray(final Minecraft client, final ClientLevel level, final RandomSource random, final Foot foot) {
		// Away from the water, to where there is air.
		Direction out = Direction.Plane.HORIZONTAL.getRandomDirection(random);
		BlockPos before = foot.pos.relative(out);
		if (!level.getBlockState(before).isAir()) {
			return;
		}

		double strength = Math.min(1.0, foot.height / 16.0);
		double x = before.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.2;
		double z = before.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.2;
		double fast = 0.02 + 0.07 * strength * random.nextDouble();
		double aside = 0.04 * (random.nextDouble() - 0.5);
		Particle mist = client.particleEngine.createParticle(Currents.MIST, x, before.getY() + 0.1 + 0.6 * random.nextDouble(), z,
			out.getStepX() * fast + out.getStepZ() * aside, 0.015 + 0.09 * strength * random.nextDouble(), out.getStepZ() * fast + out.getStepX() * aside);
		if (mist != null) {
			mist.scale((float) (1.0 + 1.6 * strength));
		}

		for (int i = 0; i < 2; i++) {
			level.addParticle(ParticleTypes.SPLASH, x + (random.nextDouble() - 0.5) * 0.8, before.getY() + 0.1, z + (random.nextDouble() - 0.5) * 0.8, out.getStepX() * 0.15, 0.2, out.getStepZ() * 0.15);
		}
	}

	/** Whether a bank or a rock is so close that a puff would stick in it. */
	private static boolean isBeside(final ClientLevel level, final BlockPos pos) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (isSolid(level, pos.relative(side))) {
				return true;
			}
		}

		return false;
	}

	private static boolean isSolid(final ClientLevel level, final BlockPos pos) {
		return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}

	private static void splash(final Minecraft client, final ClientLevel level, final RandomSource random, final Rapid rapid) {
		if (random.nextFloat() > 0.4F + 0.6F * rapid.wild) {
			return;
		}

		double x = rapid.over.getX() + random.nextDouble();
		double y = rapid.over.getY() - 0.05;
		double z = rapid.over.getZ() + random.nextDouble();
		double fast = 0.12 + 0.16 * rapid.wild;
		Particle foam = isBeside(level, rapid.over) ? null : client.particleEngine.createParticle(Currents.MIST, x, y, z, rapid.flow.x * fast, 0.02 + 0.08 * rapid.wild * random.nextDouble(), rapid.flow.z * fast);
		if (foam != null) {
			foam.scale(0.6F + 0.8F * rapid.wild);
			foam.setLifetime(15 + random.nextInt(20));
		}

		for (int i = 0; i < 2 + 4 * rapid.wild; i++) {
			level.addParticle(ParticleTypes.SPLASH, x + random.nextDouble() - 0.5, y + 0.1, z + random.nextDouble() - 0.5, rapid.flow.x * 0.3, 0.15 + 0.1 * rapid.wild, rapid.flow.z * 0.3);
		}
	}

	/** Loose water in front of the fall, all the way down, and foam that drifts away below. */
	private static void drop(final Minecraft client, final ClientLevel level, final RandomSource random, final Foot foot) {
		Direction out = Direction.Plane.HORIZONTAL.getRandomDirection(random);
		BlockPos before = foot.pos.relative(out);
		if (!level.getBlockState(before).isAir()) {
			return;
		}

		double x = before.getX() + 0.5 - 0.4 * out.getStepX() + (random.nextDouble() - 0.5) * Math.abs(out.getStepZ());
		double z = before.getZ() + 0.5 - 0.4 * out.getStepZ() + (random.nextDouble() - 0.5) * Math.abs(out.getStepX());
		double y = before.getY() + foot.height * random.nextDouble();
		Particle loose = client.particleEngine.createParticle(Currents.MIST, x, y, z, out.getStepX() * 0.03, -0.35 - 0.25 * random.nextDouble(), out.getStepZ() * 0.03);
		if (loose != null) {
			loose.scale(0.45F);
			loose.setLifetime(Math.max(4, (int) ((y - before.getY()) / 0.45)));
		}

		BlockPos away = foot.pos.relative(out, 1 + random.nextInt(7));
		if (level.getBlockState(away).isAir() && level.getFluidState(away.below()).is(FluidTags.WATER) && !isBeside(level, away)) {
			Particle foam = client.particleEngine.createParticle(Currents.MIST, away.getX() + random.nextDouble(), away.getY() + 0.02, away.getZ() + random.nextDouble(),
				out.getStepX() * 0.09, 0.002, out.getStepZ() * 0.09);
			if (foam != null) {
				foam.scale(0.7F);
			}
		}
	}

	/** Rises from the foot of the fall, spreads and is gone. */
	private static final class Mist extends SingleQuadParticle {
		/** Thin, because the game leaves out what is thinner than a tenth, and that would be a hard edge around thick mist. */
		private static final float THICK = 0.4F;

		/** Thinner beside blocks, which would cut it off with a hard line. */
		private float free = 1.0F;

		private Mist(final ClientLevel level, final double x, final double y, final double z, final double xd, final double yd, final double zd, final TextureAtlasSprite sprite) {
			super(level, x, y, z, sprite);
			this.setParticleSpeed(xd, yd, zd);
			this.quadSize = 0.55F + 0.3F * this.random.nextFloat();
			this.lifetime = 45 + this.random.nextInt(50);
			this.friction = 0.97F;
			this.gravity = 0.0F;
			this.hasPhysics = false;
			this.alpha = 0.0F;
			this.roll = Mth.TWO_PI * this.random.nextFloat();
			this.oRoll = this.roll;
		}

		@Override
		public void tick() {
			super.tick();
			boolean beside = false;
			for (Direction side : Direction.Plane.HORIZONTAL) {
				double reach = 0.7 * this.getQuadSize(0.0F);
				if (isSolid(this.level, BlockPos.containing(this.x + side.getStepX() * reach, this.y, this.z + side.getStepZ() * reach))) {
					beside = true;
					this.xd -= 0.012 * side.getStepX();
					this.zd -= 0.012 * side.getStepZ();
				}
			}

			this.free = Math.clamp(this.free + (beside ? -0.12F : 0.06F), 0.0F, 1.0F);
			float age = (float) this.age / this.lifetime;
			this.setAlpha(THICK * this.free * Math.min(1.0F, age * 6.0F) * (1.0F - age));
		}

		@Override
		public float getQuadSize(final float part) {
			return this.quadSize * (0.6F + 1.4F * Math.min(1.0F, (this.age + part) / this.lifetime));
		}

		@Override
		protected Layer getLayer() {
			return Layer.TRANSLUCENT;
		}
	}

	/** One sound for all the water around, on the side where most of it falls. */
	private static final class Roar extends AbstractTickableSoundInstance {
		private final ClientLevel level;
		/** From the ears to the water, 1 long when all of it is on one side. */
		private Vec3 side = Vec3.ZERO;

		private Roar(final ClientLevel level) {
			super(Currents.FALLING_WATER, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
			this.level = level;
			this.looping = true;
			this.delay = 0;
			this.volume = 0.001F;
			this.pitch = 0.8F;
			// As loud as worked out here, but from its place.
			this.attenuation = Attenuation.NONE;
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			Minecraft client = Minecraft.getInstance();
			if (client.level != this.level || feet.isEmpty() && rapids.isEmpty() && this.volume < 0.002F) {
				this.stop();
				return;
			}

			Vec3 ears = client.gameRenderer.mainCamera().position();
			double closest = HEARD;
			int water = 0;
			Vec3 pull = Vec3.ZERO;
			double pulls = 0.0;
			for (Foot foot : feet) {
				double away = Math.sqrt(foot.pos.distToCenterSqr(ears));
				closest = Math.min(closest, away);
				double loud = foot.height / (4.0 + away * away);
				pull = pull.add(Vec3.atCenterOf(foot.pos).subtract(ears).scale(loud / (1.0 + away)));
				pulls += loud;
				water += foot.height;
			}

			for (Rapid rapid : rapids) {
				double away = Math.sqrt(rapid.over.distToCenterSqr(ears));
				closest = Math.min(closest, away + 20.0);
				double loud = 0.2 / (4.0 + away * away);
				pull = pull.add(Vec3.atCenterOf(rapid.over).subtract(ears).scale(loud / (1.0 + away)));
				pulls += loud;
			}

			water += rapids.size() / 8;
			float near = (float) (1.0 - closest / HEARD);
			float much = Math.min(1.0F, 0.45F + water / 90.0F);
			this.volume += (0.9F * much * near * near - this.volume) * 0.08F;
			this.pitch = 1.0F - 0.3F * much;
			if (pulls > 0.0) {
				this.side = this.side.lerp(pull.scale(1.0 / pulls), 0.25);
			}

			// In the middle of it, it is all around.
			this.x = ears.x + 4.0 * this.side.x;
			this.y = ears.y + 4.0 * this.side.y;
			this.z = ears.z + 4.0 * this.side.z;
		}
	}
}
