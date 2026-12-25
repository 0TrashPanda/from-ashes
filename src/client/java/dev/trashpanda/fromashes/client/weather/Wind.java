package dev.trashpanda.fromashes.client.weather;

import dev.trashpanda.fromashes.weather.Sky;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Wind that can be heard, and leaves that it tears off. It gets up before a storm arrives. */
final class Wind {
	/** From here on it does something. A breeze is less. */
	private static final float STRONG = 0.42F;
	private static final int LOOKS = 40;
	private static final int AROUND = 14;

	private static @Nullable Howl howl;

	private Wind() {
	}

	private static float strength() {
		return Math.clamp((WeatherClient.here().wind() - STRONG) / (1.0F - STRONG), 0.0F, 1.0F);
	}

	static void tick(final ClientLevel level, final Vec3 camera) {
		float strength = strength();
		if (strength <= 0.0F) {
			return;
		}

		if (howl == null || howl.isStopped() || howl.level != level) {
			howl = new Howl(level);
			Minecraft.getInstance().getSoundManager().play(howl);
		}

		Sky sky = WeatherClient.here();
		RandomSource random = level.getRandom();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int look = 0; look < LOOKS * strength; look++) {
			pos.set(camera.x + random.nextInt(2 * AROUND + 1) - AROUND, camera.y + random.nextInt(AROUND + 6) - 4, camera.z + random.nextInt(2 * AROUND + 1) - AROUND);
			if (random.nextInt(5) != 0 || !(level.getBlockState(pos).getBlock() instanceof LeavesBlock)) {
				continue;
			}

			double x = pos.getX() + 0.5 + Math.signum(sky.windX) * 0.6;
			double z = pos.getZ() + 0.5 + Math.signum(sky.windZ) * 0.6;
			if (!level.getBlockState(BlockPos.containing(x, pos.getY(), z)).isAir()) {
				continue;
			}

			Particle leaf = Minecraft.getInstance().particleEngine
				.createParticle(ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, level.getClientLeafTintColor(pos)), x, pos.getY() + random.nextDouble(), z, 0.0, 0.0, 0.0);
			if (leaf != null) {
				double fast = 0.25 + 0.2 * random.nextDouble();
				leaf.setParticleSpeed(sky.windX * fast, 0.05 * random.nextDouble(), sky.windZ * fast);
			}
		}
	}

	/** The rush of air of an elytra, slower and softer. */
	private static final class Howl extends AbstractTickableSoundInstance {
		private final ClientLevel level;

		private Howl(final ClientLevel level) {
			super(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
			this.level = level;
			this.looping = true;
			this.delay = 0;
			this.volume = 0.001F;
			this.pitch = 0.6F;
			this.relative = true;
			this.attenuation = Attenuation.NONE;
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			Minecraft minecraft = Minecraft.getInstance();
			float strength = strength();
			if (minecraft.level != this.level || strength <= 0.0F && this.volume < 0.002F) {
				this.stop();
				return;
			}

			BlockPos ears = BlockPos.containing(minecraft.gameRenderer.mainCamera().position());
			float open = 0.15F + 0.85F * this.level.getBrightness(LightLayer.SKY, ears) / 15.0F;
			long time = this.level.getGameTime();
			float gust = 0.75F + 0.25F * (float) (Math.sin(time * 0.031) * Math.cos(time * 0.0123));
			this.volume += (0.22F * strength * open * gust - this.volume) * 0.05F;
			this.pitch = 0.5F + 0.25F * strength * gust;
		}
	}
}
