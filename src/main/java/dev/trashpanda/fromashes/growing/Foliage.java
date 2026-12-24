package dev.trashpanda.fromashes.growing;

import dev.trashpanda.fromashes.climate.ClimateMath;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How the leaves are doing. Not every tree turns on the same day. This is only what is seen: the leaf blocks stay where they are, bare or not.
 *
 * @param turned 0 green, 1 in full autumn colour
 * @param bare   the leaves have fallen
 */
public record Foliage(float turned, boolean bare) {
	/** Leaves that fall in autumn. */
	public static final TagKey<Block> SHEDS = Ashes.blockTag("sheds_leaves");
	private static final Foliage GREEN = new Foliage(0.0F, false);
	private static final int SEA_LEVEL = 63;

	/** Where the whole year is warmer than this, trees never go bare. */
	private static final float MILD = 16.0F;
	/** And here they do not even turn. */
	private static final float WARM = 19.0F;

	// In seasons since the start of spring.
	private static final float TURNS = 2.1F;
	private static final float TURNING = 0.3F;
	private static final float FALLS = 2.65F;
	private static final float SPROUTS = 3.8F;
	/** Between the first and the last tree. */
	private static final float SPREAD = 0.3F;

	/** @param when 0 to 1, whether this tree is early or late */
	public static Foliage at(final SeasonTime time, final float yearAverage, final float when) {
		if (yearAverage >= WARM) {
			return GREEN;
		}

		float late = when * SPREAD;
		float moment = yearTime(time);
		// Trees that sprout last do so in the new year.
		float sinceSprouting = moment + (moment < 1.0F ? 4.0F : 0.0F) - SPROUTS - late;
		if (moment >= FALLS + late && sinceSprouting < 0.0F) {
			return new Foliage(1.0F, yearAverage < MILD);
		}

		if (moment < 1.0F && sinceSprouting < 0.0F) {
			return new Foliage(yearAverage < MILD ? 1.0F : 0.0F, yearAverage < MILD);
		}

		return moment >= FALLS + late ? GREEN : new Foliage(Math.clamp((moment - TURNS - late) / TURNING, 0.0F, 1.0F), false);
	}

	public static Foliage at(final SeasonTime time, final BlockPos pos) {
		return AshesConfig.get().seasonalLeaves ? at(time, yearAverage(pos.getZ()), when(pos)) : GREEN;
	}

	static boolean isFalling(final Level level, final BlockPos pos) {
		SeasonTime time = Seasons.now(level);
		float moment = yearTime(time);
		return AshesConfig.get().seasonalLeaves && yearAverage(pos.getZ()) < MILD && moment > TURNS + TURNING && moment < FALLS + SPREAD;
	}

	/** Leaf blocks that are only twigs at the moment. */
	static boolean isBare(final Level level, final BlockPos pos, final BlockState state) {
		return state.is(SHEDS) && at(Seasons.now(level), pos).bare();
	}

	/** 0 in summer, 1 in the dead of winter. For grass, which fades instead of falling. */
	public static float withered(final SeasonTime time, final int z) {
		if (!AshesConfig.get().seasonalLeaves) {
			return 0.0F;
		}

		float moment = yearTime(time);
		float fades = Math.clamp((moment - 2.3F) / 0.8F, 0.0F, 1.0F);
		float recovers = moment < 1.0F ? 1.0F - Math.clamp(moment / 0.35F, 0.0F, 1.0F) : 1.0F;
		float here = Math.clamp((WARM - yearAverage(z)) / (WARM - 10.0F), 0.0F, 1.0F);
		return (moment < 1.0F ? 0.6F * recovers : fades * (moment > 3.6F ? 1.0F - (moment - 3.6F) : 1.0F)) * here;
	}

	/** 0 to 1 by place. Neighbours are alike, and single leaves go a little before or after the rest. */
	public static float when(final BlockPos pos) {
		return Math.clamp(0.8F * patch(pos.getX(), pos.getZ()) + 0.2F * hash(pos.getX() * 31 + pos.getY() * 17, pos.getZ() * 13 + pos.getY()), 0.0F, 1.0F);
	}

	/** Smooth noise about as wide as a tree. */
	public static float patch(final int x, final int z) {
		float size = 9.0F;
		int cellX = Mth.floor(x / size);
		int cellZ = Mth.floor(z / size);
		float alongX = Mth.smoothstep(x / size - cellX) ;
		float alongZ = Mth.smoothstep(z / size - cellZ);
		return Mth.lerp(alongZ, Mth.lerp(alongX, hash(cellX, cellZ), hash(cellX + 1, cellZ)), Mth.lerp(alongX, hash(cellX, cellZ + 1), hash(cellX + 1, cellZ + 1)));
	}

	private static float hash(final int x, final int z) {
		return (Mth.murmurHash3Mixer(x * 73_428_767 ^ z * 91_227_153) >>> 8) / (float) (1 << 24);
	}

	private static float yearAverage(final int z) {
		return ClimateMath.yearAverage(ClimateMath.latitude(z, AshesConfig.get().blocksFromHotToCold), SEA_LEVEL);
	}

	private static float yearTime(final SeasonTime time) {
		return time.season().ordinal() + time.progress();
	}
}
