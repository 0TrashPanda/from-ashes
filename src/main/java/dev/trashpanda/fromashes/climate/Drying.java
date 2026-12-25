package dev.trashpanda.fromashes.climate;

import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** How fast something dries where it is: hides, clay, plants. Measured in ticks of mild, dry weather. */
public final class Drying {
	private static final TagKey<Block> STRONG_HEAT = Ashes.blockTag("strong_heat");
	private static final int FIRE_REACH = 3;
	private static final float BY_THE_FIRE = 2.5F;
	/** A night asleep counts, a month away does not need to. */
	private static final int LONGEST_STEP = 24_000;

	/** Knows the weather of the last hours. */
	private static DryShare dryShare = (level, pos, ticks) -> level.isRainingAt(pos) ? 0.0F : 1.0F;

	/** Which part of the last ticks nothing fell on a place under the open sky, from 0 to 1. */
	@FunctionalInterface
	public interface DryShare {
		float of(ServerLevel level, BlockPos pos, long ticks);
	}

	private Drying() {
	}

	/** The weather tells what fell while nobody was looking. */
	public static void afterRain(final DryShare share) {
		dryShare = share;
	}

	/**
	 * How much drier it became.
	 *
	 * @param since    world time of the last look
	 * @param interval ticks between two looks, the least that counts
	 */
	public static float since(final ServerLevel level, final BlockPos pos, final long since, final int interval) {
		long passed = Math.clamp(level.getOverworldClockTime() - since, interval, LONGEST_STEP);
		float celsius = Climate.temperature(level, pos);
		boolean lookBack = passed > 2L * interval && level.canSeeSky(pos) && celsius > SnowAndIce.SNOWS_BELOW;
		float dry = lookBack ? dryShare.of(level, pos, passed) : level.isRainingAt(pos) ? 0.0F : 1.0F;
		return passed * dry * speed(celsius, false, isByTheFire(level, pos));
	}

	/** Progress per tick. Rain stops it, frost nearly does. */
	static float speed(final float celsius, final boolean rainedOn, final boolean fire) {
		if (rainedOn) {
			return 0.0F;
		}

		return Math.clamp(0.5F + celsius / 30.0F, 0.25F, 1.5F) * (fire ? BY_THE_FIRE : 1.0F);
	}

	public static boolean isByTheFire(final ServerLevel level, final BlockPos pos) {
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-FIRE_REACH, -2, -FIRE_REACH), pos.offset(FIRE_REACH, 1, FIRE_REACH))) {
			BlockState state = level.getBlockState(near);
			if (state.is(STRONG_HEAT) && state.getValueOrElse(BlockStateProperties.LIT, true)) {
				return true;
			}
		}

		return false;
	}
}
