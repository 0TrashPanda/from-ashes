package dev.trashpanda.fromashes.climate;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/** Snow and ice come and go with the temperature instead of belonging to a biome. */
public final class SnowAndIce {
	private static final AttachmentType<Long> LAST_SEEN = AttachmentRegistry.createPersistent(Ashes.id("last_seen"), Codec.LONG);
	/** Often enough to notice a missed day, seldom enough not to save every chunk all the time. */
	private static final int REMEMBER_EVERY = SeasonTime.TICKS_PER_DAY / 2;
	private static final int MISSED = SeasonTime.TICKS_PER_DAY * 3 / 2;

	/** A block of snow gets a random tick this many times as often as its column is looked at. */
	private static final int TICKS_PER_VISIT = 3;

	static final float SNOWS_BELOW = 2.0F;
	public static final float FREEZES_BELOW = -1.0F;
	private static final float MELTS_ABOVE = 2.0F;
	/** Degrees between ground that keeps its snow well or badly and average ground. */
	private static final float UNEVEN = 1.5F;
	/** The surface of frozen peaks is partly made of the same ice that winter makes on water. */
	private static final TagKey<Biome> BUILT_OF_ICE = TagKey.create(Registries.BIOME, Ashes.id("built_of_ice"));
	/** How far down a mended column is looked at. The ice of a peak is only a few blocks thick. */
	private static final int MENDS_DOWN = 16;
	/** Everything melts at the first chance from here on. */
	private static final float MELTS_FAST = 12.0F;

	/** Says which blocks snow falls through, although they are solid. */
	private static Open open = (level, pos, state) -> false;

	/** Says how much colder it has to be before some water freezes. */
	private static Later later = (level, pos) -> 0.0F;

	/** While a chunk is brought up to date, the whole day counts and not the hour. Only used on the server thread. */
	private static boolean settling;

	/** The block is given, because ground that is still being made cannot be asked for through the level. */
	@FunctionalInterface
	public interface Open {
		boolean isOpen(Level level, BlockPos pos, BlockState state);
	}

	/** Degrees that running water needs below the point where still water freezes. */
	@FunctionalInterface
	public interface Later {
		float degrees(LevelReader level, BlockPos pos);
	}

	private SnowAndIce() {
	}

	static void register() {
		SeasonEvents.RETURN.register((level, chunk, since) -> settle(level, chunk));
	}

	/** The trees tell which crowns are bare. */
	public static void fallsThrough(final Open blocks) {
		open = blocks;
	}

	/** The rivers tell which water is hard to freeze. */
	public static void freezesLater(final Later water) {
		later = water;
	}

	/** Whether snow stays on top of a block. */
	public static boolean staysOn(final LevelReader reader, final BlockPos pos) {
		Level level = seasonal(reader);
		return level == null || !open.isOpen(level, pos, reader.getBlockState(pos));
	}

	/** New ground, right after vanilla has laid its snow on top of everything. */
	public static void snowUnderTrees(final WorldGenLevel level, final BlockPos corner) {
		SnowCover.Changes covers = new SnowCover.Changes(level, level.getChunk(corner));
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				BlockPos column = corner.offset(x, 0, z);
				sift(level, column, true);
				cover(level, column, 1, covers);
			}
		}

		covers.finish();
	}

	/** Snow on a bare crown drops to the ground, and new snow falls there directly. */
	private static void sift(final WorldGenLevel level, final BlockPos column, final boolean snowing) {
		BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
		if (staysOn(level, top.below())) {
			return;
		}

		boolean covered = level.getBlockState(top).is(Blocks.SNOW);
		if (covered) {
			level.removeBlock(top, false);
		}

		BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
		if ((covered || snowing) && canLie(level, ground)) {
			level.setBlock(ground, Blocks.SNOW.defaultBlockState(), Block.UPDATE_ALL);
			BlockState below = level.getBlockState(ground.below());
			if (below.hasProperty(SnowyBlock.SNOWY)) {
				level.setBlock(ground.below(), below.setValue(SnowyBlock.SNOWY, true), Block.UPDATE_CLIENTS);
			}
		}
	}

	private static boolean canLie(final WorldGenLevel level, final BlockPos pos) {
		return level.getBlockState(pos).isAir() && canSnow(level, pos);
	}

	private static boolean canSnow(final WorldGenLevel level, final BlockPos pos) {
		return precipitation(level, pos, level.getBiome(pos).value().getPrecipitationAt(pos, level.getSeaLevel())) == Biome.Precipitation.SNOW
			&& SnowCover.canLie(level, pos);
	}

	/** Snow comes to lie around what stands on the ground, one layer at a time like everywhere else. */
	private static void cover(final WorldGenLevel level, final BlockPos column, final int most, final SnowCover.Changes covers) {
		BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
		BlockPos foot = SnowCover.foot(level, top);
		if (foot.equals(top) && !staysOn(level, top.below())) {
			foot = SnowCover.foot(level, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column));
		}

		if (!SnowCover.holds(level.getBlockState(foot))) {
			return;
		}

		int layers = covers.at(foot);
		if (layers < most && canSnow(level, foot)) {
			covers.set(foot, layers + 1);
		}
	}

	/** A place where snow melts has been picked. It goes nearby, where it is due first. */
	private static void thawFrom(final ServerLevel level, final BlockPos pos) {
		// Snow with something over it is on its own.
		BlockPos place = Drifts.surface(level, pos).equals(pos) ? Drifts.melting(level, pos) : pos;
		SnowCover.lay(level, place, SnowCover.layers(level, place) - 1);
	}

	/** The random moment of a block of snow. */
	public static boolean thaw(final ServerLevel level, final BlockPos snow, final RandomSource random) {
		if (!thaws(level, snow, random)) {
			return false;
		}

		thawFrom(level, snow);
		return true;
	}

	private static boolean thaws(final ServerLevel level, final BlockPos pos, final RandomSource random) {
		float celsius = Climate.outside(level, pos, level.getOverworldClockTime());
		// Most of the winter it is far too cold everywhere, and then there is nothing to look at.
		return celsius > MELTS_ABOVE - 3.0F * UNEVEN && melts(level, pos, random, celsius - UNEVEN * Drifts.keeps(level, pos));
	}

	/** Snow around things does not tick like a block of snow, so it goes when its column is looked at. */
	private static void thawAround(final ServerLevel level, final BlockPos column) {
		SnowCover.Changes covers = new SnowCover.Changes(level, level.getChunkAt(column));
		List<BlockPos> melting = new ArrayList<>();
		for (int y : covers.column(column)) {
			BlockPos pos = column.atY(y);
			int layers = covers.at(pos);
			if (!SnowCover.holds(level.getBlockState(pos)) || level.getBrightness(LightLayer.BLOCK, pos) > 11 || !Blocks.SNOW.defaultBlockState().canSurvive(level, pos)) {
				layers = 0;
			}

			for (int i = 0; i < TICKS_PER_VISIT && layers > 0; i++) {
				if (thaws(level, pos, level.getRandom())) {
					melting.add(pos);
				}
			}

			covers.set(pos, layers);
		}

		covers.finish();
		for (BlockPos pos : melting) {
			if (SnowCover.layers(level, pos) > 0) {
				thawFrom(level, pos);
			}
		}
	}

	/** Whether snow comes down on a column now. */
	public static boolean isSnowing(final ServerLevel level, final BlockPos column) {
		return level.precipitationAt(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column)) == Biome.Precipitation.SNOW;
	}

	private static int mostLayers(final ServerLevel level) {
		return Math.min(level.getGameRules().get(GameRules.MAX_SNOW_ACCUMULATION_HEIGHT), SnowLayerBlock.MAX_HEIGHT);
	}

	/**
	 * Called for a random column of every chunk near a player, a few times per second.
	 *
	 * @return the column where snow comes to lie instead, if it snows
	 */
	public static BlockPos visit(final ServerLevel level, final BlockPos column) {
		if (level.dimension() != Level.OVERWORLD) {
			return column;
		}

		LevelChunk chunk = level.getChunkAt(column);
		long now = level.getOverworldClockTime();
		Long last = chunk.getAttached(LAST_SEEN);
		if (last == null || now < last || now - last >= REMEMBER_EVERY) {
			chunk.setAttached(LAST_SEEN, now);
		}

		if (last != null && now - last >= MISSED) {
			SeasonEvents.RETURN.invoker().catchUp(level, chunk, last);
		}

		boolean snowing = isSnowing(level, column);
		if (seasonal(level) != null) {
			mendPeak(level, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column).below());
		}

		thawAround(level, column);
		SeasonEvents.COLUMN.invoker().tick(level, column);
		BlockPos falls = column;
		if (snowing) {
			int most = mostLayers(level);
			BlockPos surface = Drifts.surface(level, column);
			if (seasonal(level) != null && Drifts.hasRoom(level, surface, most)) {
				falls = Drifts.falling(level, surface, most);
			}

			SnowCover.Changes covers = new SnowCover.Changes(level, level.getChunkAt(falls));
			cover(level, falls, most, covers);
			covers.finish();
		}

		if (seasonal(level) != null) {
			sift(level, falls, snowing);
		}

		return falls;
	}

	/** Rain or snow by the temperature of the moment. A dry biome stays dry. */
	public static Biome.Precipitation precipitation(final LevelReader reader, final BlockPos pos, final Biome.Precipitation vanilla) {
		Level level = seasonal(reader);
		if (level == null || vanilla == Biome.Precipitation.NONE) {
			return vanilla;
		}

		// Falling snow does not care about the ground, but a whole field that turns white at once does.
		float above = reader instanceof Level && !settling ? 0.0F : UNEVEN * Drifts.patch(pos.getX(), pos.getZ());
		return temperature(reader, level, pos) < SNOWS_BELOW + above ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
	}

	public static boolean tooWarmForIce(final LevelReader reader, final BlockPos pos, final boolean vanilla) {
		Level level = seasonal(reader);
		return level == null ? vanilla : temperature(reader, level, pos) >= FREEZES_BELOW - later.degrees(reader, pos);
	}

	/** Whether snow or ice goes now. Out of reach of the sky it keeps, as in an ice house. */
	public static boolean melts(final ServerLevel level, final BlockPos pos, final RandomSource random) {
		return melts(level, pos, random, Climate.outside(level, pos, level.getOverworldClockTime()));
	}

	private static boolean melts(final ServerLevel level, final BlockPos pos, final RandomSource random, final float celsius) {
		if (seasonal(level) == null || level.getBrightness(LightLayer.SKY, pos.above()) == 0) {
			return false;
		}

		return random.nextFloat() < (celsius - MELTS_ABOVE) / (MELTS_FAST - MELTS_ABOVE);
	}

	/** Whether the surface of a biome is partly ice. */
	@SuppressWarnings("unchecked")
	public static boolean isBuiltOfIce(final Holder<?> biome) {
		return ((Holder<Biome>) biome).is(BUILT_OF_ICE);
	}

	/** The temperature of a day at any date, without a world to ask. For land that is far away. */
	public static float allDay(final SeasonTime time, final int z, final int y) {
		return ClimateMath.dayAverage(ClimateMath.latitude(z, AshesConfig.get().blocksFromHotToCold), time.warmth(), y);
	}

	/** How white average ground is on such a day, 0 to 1, in the same patches as up close. For land that is far away. */
	public static float whiteness(final float allDay, final int x, final int z) {
		float cold = SNOWS_BELOW - 0.5F - allDay;
		return cold > UNEVEN + 0.5F ? 1.0F : cold < -UNEVEN - 0.5F ? 0.0F : Math.clamp(0.5F + cold + UNEVEN * Drifts.patch(x, z), 0.0F, 1.0F);
	}

	/** Whether ice is ground that belongs to a mountain, and not water that froze. It outlasts every summer. */
	public static boolean isGround(final ServerLevel level, final BlockPos ice) {
		return isBuiltOfIce(level.getBiome(ice)) && !isPond(level, ice);
	}

	/** Whether water would lie still here as part of something deeper, instead of running down the slope. */
	private static boolean isPond(final ServerLevel level, final BlockPos pos) {
		boolean deep = level.getFluidState(pos.below()).isSource() || level.getFluidState(pos.above()).isSource();
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos next = pos.relative(side);
			if (!level.getFluidState(next).isSource() && !level.getBlockState(next).is(BlockTags.BLOCKS_MOTION)) {
				return false;
			}

			deep |= level.getFluidState(next.below()).isSource();
		}

		return deep;
	}

	/** Peaks used to melt in summer. The water that is left of them turns back into ice, and what ran out of it dries up. */
	private static void mendPeak(final ServerLevel level, final BlockPos top) {
		if (!level.getBiome(top).is(BUILT_OF_ICE)) {
			return;
		}

		BlockPos.MutableBlockPos pos = top.mutable();
		boolean underIce = false;
		for (int i = 0; i < MENDS_DOWN; i++) {
			BlockState state = level.getBlockState(pos);
			// Water under ice is a pond in winter. Freezing that would leave a pond of solid ice.
			if (state.is(Blocks.WATER) && state.getFluidState().isSource() && !underIce && !isPond(level, pos)) {
				level.setBlockAndUpdate(pos, Blocks.ICE.defaultBlockState());
			} else if (state.is(BlockTags.BLOCKS_MOTION) && !state.is(BlockTags.ICE) && !state.is(BlockTags.SNOW)) {
				// The rock of the mountain, where springs may come from.
				return;
			}

			underIce = state.is(Blocks.ICE);
			pos.move(Direction.DOWN);
		}
	}

	/** Brings a chunk to how it should look at this time of the year, all at once. */
	public static void settle(final ServerLevel level, final LevelChunk chunk) {
		if (seasonal(level) == null) {
			return;
		}

		settling = true;
		try {
			settleColumns(level, chunk);
		} finally {
			settling = false;
		}
	}

	private static void settleColumns(final ServerLevel level, final LevelChunk chunk) {
		SnowCover.Changes covers = new SnowCover.Changes(level, chunk);
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, chunk.getPos().getBlockAt(x, 0, z));
				BlockPos below = top.below();
				mendPeak(level, below);
				float celsius = Climate.outsideAllDay(level, top, level.getOverworldClockTime());
				if (celsius > MELTS_ABOVE - 3.0F * UNEVEN && celsius > MELTS_ABOVE + UNEVEN * Drifts.keeps(level, Drifts.surface(level, top))) {
					BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, top);
					for (BlockPos snow : new BlockPos[]{top, ground}) {
						if (level.getBlockState(snow).is(Blocks.SNOW)) {
							level.removeBlock(snow, false);
						}
					}

					for (int y : covers.column(top)) {
						BlockPos snow = top.atY(y);
						if (level.getBrightness(LightLayer.SKY, snow) > 0) {
							covers.set(snow, 0);
						}
					}

					if (level.getBlockState(below).is(Blocks.ICE) && !isGround(level, below)) {
						level.setBlockAndUpdate(below, Blocks.WATER.defaultBlockState());
					}
				} else if (celsius < FREEZES_BELOW) {
					Biome biome = level.getBiome(top).value();
					BlockState there = level.getBlockState(top);
					if (biome.shouldFreeze(level, below, false)) {
						level.setBlockAndUpdate(below, Blocks.ICE.defaultBlockState());
					} else if (there.isAir() && biome.shouldSnow(level, top)) {
						level.setBlockAndUpdate(top, Blocks.SNOW.defaultBlockState());
					}

					sift(level, top, true);
					cover(level, top, 1, covers);
				}
			}
		}

		covers.finish();
	}

	/** New ground looks like the time of the year, not like the hour in which it was found. */
	private static float temperature(final LevelReader reader, final Level level, final BlockPos pos) {
		long clock = level.getOverworldClockTime();
		return reader instanceof Level && !(settling && reader instanceof ServerLevel) ? Climate.outside(level, pos, clock) : Climate.outsideAllDay(level, pos, clock);
	}

	private static Level seasonal(final LevelReader reader) {
		Level level = reader instanceof Level itself ? itself : reader instanceof WorldGenLevel generating ? generating.getLevel() : null;
		return level != null && level.dimension() == Level.OVERWORLD && AshesConfig.get().seasonalWeather ? level : null;
	}
}
