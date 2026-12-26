package dev.trashpanda.fromashes.rivers;

import com.mojang.serialization.Codec;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.land.RiverMap;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.function.Supplier;

/**
 * Where the water of a river goes and how fast. It is kept with the chunk and sent to players, because still blocks of water cannot show
 * it. Adapted from Rivers and Streams (MIT, LegendarySpy), see THIRD_PARTY.md.
 *
 * <p>A chunk with a river has six bytes for each column: the height of the water in two, the direction, the speed, and where it is in the
 * picture of moving water, down the river and across it. Height 0 means that there is no river.
 */
public final class Currents implements AshesModule {
	private static final int BYTES = 6;
	private static final int LIFT = 1000;
	/** The bed is never deeper than this. */
	private static final int DEEP = 8;
	/** From here on there are rapids. They never freeze, and push as hard as vanilla's water. */
	public static final int BRISK = 90;
	private static final double HARDEST = 1.5;
	/** Hangs over the foot of a waterfall. */
	/** In one channel, or the game could not say where it comes from. */
	public static final SoundEvent FALLING_WATER = Registry.register(BuiltInRegistries.SOUND_EVENT, Ashes.id("falling_water"), SoundEvent.createVariableRangeEvent(Ashes.id("falling_water")));
	public static final SimpleParticleType MIST = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Ashes.id("mist"), FabricParticleTypes.simple());
	/** So many degrees colder it has to be for each step of speed. */
	private static final float FREEZES_LATER = 0.07F;

	private static final AttachmentType<byte[]> CURRENT = AttachmentRegistry.create(Ashes.id("current"), builder -> builder
		.persistent(Codec.BYTE_BUFFER.xmap(Currents::bytes, ByteBuffer::wrap))
		.syncWith(ByteBufCodecs.BYTE_ARRAY.cast(), Currents::isLive));

	/** The level of the player, because the client draws from copies that do not know theirs. */
	private static volatile @Nullable Supplier<@Nullable Level> shown;

	@Override
	public void initialize() {
		SnowAndIce.freezesLater(Currents::hardToFreeze);
		WaterQuality.runs((level, pos) -> speed(level, pos) > 0);
	}

	public static void shownIn(final Supplier<@Nullable Level> level) {
		shown = level;
	}

	private static byte[] bytes(final ByteBuffer buffer) {
		byte[] bytes = new byte[buffer.remaining()];
		buffer.duplicate().get(bytes);
		return bytes;
	}

	/** It is written while a chunk is made. A player only wants it once the chunk is there. */
	private static boolean isLive(final AttachmentTarget target, final ServerPlayer player) {
		return target instanceof LevelChunk chunk && player.level().getChunkSource().getChunkNow(chunk.getPos().x(), chunk.getPos().z()) == chunk;
	}

	/** Collects the currents of one chunk. */
	static final class Writer {
		private final byte[] all = new byte[256 * BYTES];
		private boolean any;

		void add(final int x, final int z, final RiverMap.Water water, final int speed) {
			int level = water.level;
			int at = ((z & 15) * 16 + (x & 15)) * BYTES;
			this.all[at] = (byte) (level + LIFT >> 8);
			this.all[at + 1] = (byte) (level + LIFT);
			this.all[at + 2] = (byte) Math.round(Math.atan2(water.flowZ, water.flowX) * 128.0 / Math.PI);
			this.all[at + 3] = (byte) Math.clamp(speed, 1, 255);
			this.all[at + 4] = (byte) Math.floor(water.along * 256.0 / RiverMap.PICTURE);
			this.all[at + 5] = (byte) Math.floor(water.across * 256.0 / RiverMap.PICTURE);
			this.any = true;
		}

		void attach(final ChunkAccess chunk) {
			if (this.any) {
				chunk.setAttached(CURRENT, this.all);
			}
		}
	}

	/** How far the river's surface is above a block, or a negative number if the block is over it. Null outside of rivers. */
	private static @Nullable Integer under(final byte @Nullable [] all, final BlockPos pos) {
		if (all == null) {
			return null;
		}

		int at = ((pos.getZ() & 15) * 16 + (pos.getX() & 15)) * BYTES;
		int height = (all[at] & 255) << 8 | all[at + 1] & 255;
		int under = height - LIFT - pos.getY();
		return height == 0 || under > DEEP ? null : under;
	}

	private static byte @Nullable [] of(final BlockGetter getter, final BlockPos pos) {
		if (getter instanceof WorldGenLevel making && !(getter instanceof Level)) {
			return making.getChunk(pos).getAttached(CURRENT);
		}

		Supplier<@Nullable Level> client = shown;
		Level level = getter instanceof Level itself ? itself : client == null ? null : client.get();
		LevelChunk chunk = level == null ? null : level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
		return chunk == null ? null : chunk.getAttached(CURRENT);
	}

	/** From 1 to 255, or 0 where there is no river. */
	public static int speed(final BlockGetter getter, final BlockPos pos) {
		byte[] all = of(getter, pos);
		Integer under = under(all, pos);
		return under == null || under < 0 ? 0 : all[((pos.getZ() & 15) * 16 + (pos.getX() & 15)) * BYTES + 3] & 255;
	}

	/**
	 * The river in one column, for drawing it.
	 *
	 * @param top the highest block of its water
	 * @param along blocks down the river, from 0 to {@link RiverMap#PICTURE}
	 * @param across the same to its right
	 */
	public record Here(int top, int speed, double flowX, double flowZ, double along, double across) {
	}

	/** Null where there is no river in this column. */
	public static @Nullable Here here(final BlockGetter getter, final BlockPos pos) {
		byte[] all = of(getter, pos);
		int at = ((pos.getZ() & 15) * 16 + (pos.getX() & 15)) * BYTES;
		int height = all == null ? 0 : (all[at] & 255) << 8 | all[at + 1] & 255;
		if (height == 0) {
			return null;
		}

		double turn = all[at + 2] * Math.PI / 128.0;
		return new Here(height - LIFT, all[at + 3] & 255, Math.cos(turn), Math.sin(turn), (all[at + 4] & 255) * RiverMap.PICTURE / 256.0, (all[at + 5] & 255) * RiverMap.PICTURE / 256.0);
	}

	/** Which way a river goes here, as long as it pushes. Null where vanilla decides. */
	public static @Nullable Vec3 at(final BlockGetter getter, final BlockPos pos) {
		Vec3 flow = in(getter, pos);
		if (flow == null) {
			// Water that a player let out of the river runs along with it.
			for (Direction side : Direction.Plane.HORIZONTAL) {
				flow = flow == null ? in(getter, pos.relative(side)) : flow;
			}
		}

		return flow;
	}

	private static @Nullable Vec3 in(final BlockGetter getter, final BlockPos pos) {
		byte[] all = of(getter, pos);
		Integer under = under(all, pos);
		if (under == null || under < 0) {
			return null;
		}

		int at = ((pos.getZ() & 15) * 16 + (pos.getX() & 15)) * BYTES;
		int speed = all[at + 3] & 255;
		double push = speed < BRISK ? 0.9 * speed / BRISK : 1.0 + (HARDEST - 1.0) * (speed - BRISK) / (255.0 - BRISK);
		double turn = all[at + 2] * Math.PI / 128.0;
		return new Vec3(Math.cos(turn) * push, 0.0, Math.sin(turn) * push);
	}

	/** Water between two sources becomes one itself. On the steps of a river that would raise it block by block. */
	public static boolean isOverRiver(final BlockGetter getter, final BlockPos pos) {
		Integer under = under(of(getter, pos), pos);
		return under != null && under < 0;
	}

	/** How many degrees colder than still water this has to get. Ice grows from the slow banks, and rapids stay open. */
	private static float hardToFreeze(final LevelReader level, final BlockPos pos) {
		int speed = speed(level, pos);
		return speed >= BRISK ? Float.POSITIVE_INFINITY : speed * FREEZES_LATER;
	}
}
