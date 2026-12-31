package dev.trashpanda.fromashes.growing;

import dev.trashpanda.fromashes.climate.Climate;
import dev.trashpanda.fromashes.climate.ClimateMath;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Flowers wither in the cold and bloom again when it gets warm. The block stays the same flower: the date and the place alone say how it is
 * doing, so nothing is saved, nothing has to catch up, and a player's game and the far land come to the same answer.
 */
public final class Flowers {
	/** Everything else that blooms stands the cold, or has its own year. */
	public static final TagKey<Block> WITHERS = Ashes.blockTag("withers_in_winter");
	public static final TagKey<Block> BLOOMS_IN_WINTER = Ashes.blockTag("blooms_in_winter");
	/** The date moves in steps of this many ticks, for the looks and for what a flower gives. */
	public static final int STEP = SeasonTime.TICKS_PER_DAY / 2;

	// Averages of a day in degrees, between which one flower after the other goes, and comes back in spring.
	private static final float FIRST = 8.0F;
	private static final float LAST = 1.5F;
	/** This many degrees before the end the colours fade. It is about a day. */
	private static final float FADES = 1.3F;
	/** And this many before the first one goes. It is some days. */
	private static final float SOON = 3.0F;
	// Seasons since the start of spring, between which it gets colder.
	private static final float HIGH_SUMMER = 1.5F;
	private static final float MIDWINTER = 3.5F;
	/** Below this no bee leaves its hive. On a mild noon at the end of winter they fly. */
	private static final float BEES_FLY = 3.0F;

	/** How a flower is doing. */
	public enum Bloom {
		FULL,
		/** Still a flower, but not for long. */
		FADING,
		WITHERED
	}

	private Flowers() {
	}

	/**
	 * @param cooling whether every day is colder than the last
	 * @param tender  0 to 1, how early this one goes
	 */
	static Bloom at(final float celsius, final boolean cooling, final float tender) {
		float end = LAST + tender * (FIRST - LAST);
		return celsius < end ? Bloom.WITHERED : cooling && celsius < end + FADES ? Bloom.FADING : Bloom.FULL;
	}

	/** For a flower in the open air of the overworld, also where it is far away. */
	public static Bloom at(final SeasonTime time, final BlockState flower, final BlockPos pos) {
		if (!AshesConfig.get().seasonalGrowth) {
			return Bloom.FULL;
		}

		// Both halves of a tall flower go together.
		boolean upper = flower.getValueOrElse(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER) == DoubleBlockHalf.UPPER;
		float moment = time.inYear();
		return at(SnowAndIce.allDay(time, pos.getZ(), upper ? pos.getY() - 1 : pos.getY()), moment > HIGH_SUMMER && moment < MIDWINTER, tender(pos));
	}

	/** Whether a flower somewhere above this place can look different at two moments that follow each other. */
	public static boolean mayChange(final SeasonTime before, final SeasonTime after, final BlockPos bottom, final int height) {
		float warmest = Math.max(SnowAndIce.allDay(before, bottom.getZ(), bottom.getY()), SnowAndIce.allDay(after, bottom.getZ(), bottom.getY()));
		int top = bottom.getY() + height;
		float coldest = Math.min(SnowAndIce.allDay(before, bottom.getZ(), top), SnowAndIce.allDay(after, bottom.getZ(), top));
		return AshesConfig.get().seasonalGrowth && warmest >= LAST && coldest <= FIRST + FADES;
	}

	/** Full for everything that does not wither. */
	public static Bloom at(final Level level, final BlockState state, final BlockPos pos) {
		if (level.dimension() != Level.OVERWORLD || !state.is(WITHERS)) {
			return Bloom.FULL;
		}

		long clock = level.getOverworldClockTime();
		return at(Seasons.at(level, clock - clock % STEP), state, pos);
	}

	public static boolean isWithered(final Level level, final BlockState state, final BlockPos pos) {
		return at(level, state, pos) == Bloom.WITHERED;
	}

	/** Whether the first flowers here will wither within a few days. */
	public static boolean isSoonOver(final Level level, final BlockPos pos) {
		SeasonTime time = Seasons.now(level);
		float moment = time.inYear();
		return moment > HIGH_SUMMER && moment < MIDWINTER && SnowAndIce.allDay(time, pos.getZ(), pos.getY()) < FIRST + SOON;
	}

	/** Whether a plant with its own year is in flower. Everything else always is, as far as its state tells. */
	public static boolean isOpen(final BlockState state) {
		if (!(state.getBlock() instanceof YearlyPlant plant)) {
			return true;
		}

		Stage stage = state.getValue(YearlyPlant.STAGE);
		// What bears fruit blooms before that. Of the others the flower itself is picked.
		boolean fruit = plant.rhythm().phases().stream().anyMatch(phase -> phase.stage() == Stage.BLOOM);
		return stage == (fruit ? Stage.BLOOM : Stage.RIPE);
	}

	public static boolean isTooColdForBees(final Level level, final BlockPos pos) {
		return AshesConfig.get().seasonalGrowth && level.dimension() == Level.OVERWORLD && Climate.outside(level, pos, level.getOverworldClockTime()) < BEES_FLY;
	}

	/** Neighbours are alike, but not the same. */
	private static float tender(final BlockPos pos) {
		return 0.6F * Foliage.patch(pos.getX(), pos.getZ()) + 0.4F * ClimateMath.random(pos.getX(), pos.getZ());
	}
}
