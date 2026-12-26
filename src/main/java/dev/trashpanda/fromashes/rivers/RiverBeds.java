package dev.trashpanda.fromashes.rivers;

import dev.trashpanda.fromashes.geology.Geology;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.WorldGeology;
import dev.trashpanda.fromashes.land.Land;
import dev.trashpanda.fromashes.land.LandGeneration;
import dev.trashpanda.fromashes.land.RiverMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumSet;

/**
 * Cuts the rivers of the {@link Land} into new ground, right after a chunk got its rock and soil. The land already has the valleys;
 * this makes the bed, the falls and tight banks, block by block. The water that is laid does not move until something disturbs it.
 *
 * <p>Every column is decided from the map of the rivers alone, so chunks fit together no matter which comes first. Holds no state.
 */
public final class RiverBeds {
	/** A column needs to know the columns next to it, and those need to know whether water falls into them. */
	private static final int BORDER = 2;
	private static final int SIDE = 16 + 2 * BORDER;
	/** Rock over the water up to here is taken away. Anything higher is left as a bridge. */
	private static final int HEADROOM = 14;
	/** How thick the ground under and beside the water is at least, where there would be a cave. */
	private static final int TIGHT = 4;
	/**
	 * Caves and ravines stay deep below the ground up to this far from rivers, or the water would run along the top of a wall. After
	 * Rivers and Streams (MIT, LegendarySpy), see THIRD_PARTY.md.
	 */
	private static final int CAVES_AWAY = 48;
	private static final int CAVES_BELOW = 8;
	private static final double GOES_DOWN = 0.35;
	/** So far from the water the ground may lie below it only as far as a slope goes down. */
	private static final double SLOPE = 6.0;
	private static final double BARE = 0.4;
	/** Floods reach so high over the water. */
	private static final int SHORE = 2;
	/** Where it falls. */
	private static final int RAPID = 230;
	private static final int NO_WATER = Integer.MIN_VALUE;

	private RiverBeds() {
	}

	public static void cut(final ChunkAccess chunk, final RandomState random) {
		Land land = LandGeneration.of(random);
		int fromX = chunk.getPos().getMinBlockX() - BORDER;
		int fromZ = chunk.getPos().getMinBlockZ() - BORDER;
		RiverMap.Water[] waters = new RiverMap.Water[SIDE * SIDE];
		RiverMap.Water[] around = new RiverMap.Water[SIDE * SIDE];
		boolean any = false;
		for (int z = 0; z < SIDE; z++) {
			for (int x = 0; x < SIDE; x++) {
				RiverMap.Water water = land.water(fromX + x, fromZ + z);
				if (water != null && water.edge < SLOPE) {
					around[z * SIDE + x] = water;
					waters[z * SIDE + x] = water.depth > 0 ? water : null;
					any = true;
				}
			}
		}

		if (!any) {
			return;
		}

		// Nobody has measured the new ground yet.
		Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG));
		int[] tops = tops(waters);
		Currents.Writer currents = new Currents.Writer();
		Geology geology = WorldGeology.of(random);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int z = BORDER; z < SIDE - BORDER; z++) {
			for (int x = BORDER; x < SIDE - BORDER; x++) {
				int at = z * SIDE + x;
				pos.set(fromX + x, 0, fromZ + z);
				if (waters[at] != null) {
					bed(chunk, pos, waters[at], tops[at], lowest(waters, at), geology, currents);
				} else if (around[at] != null) {
					int held = Math.max(Math.max(tops[at - 1], tops[at + 1]), Math.max(tops[at - SIDE], tops[at + SIDE]));
					bank(chunk, pos, around[at], held, geology);
				}
			}
		}

		currents.attach(chunk);
		Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
	}

	/** How high the water reaches in each column, with what falls into it from the side. */
	private static int[] tops(final RiverMap.@Nullable Water[] waters) {
		int[] tops = new int[waters.length];
		for (int z = 0; z < SIDE; z++) {
			for (int x = 0; x < SIDE; x++) {
				int at = z * SIDE + x;
				if (waters[at] == null) {
					tops[at] = NO_WATER;
					continue;
				}

				int top = waters[at].level;
				top = Math.max(top, x > 0 && waters[at - 1] != null ? waters[at - 1].level : NO_WATER);
				top = Math.max(top, x < SIDE - 1 && waters[at + 1] != null ? waters[at + 1].level : NO_WATER);
				top = Math.max(top, z > 0 && waters[at - SIDE] != null ? waters[at - SIDE].level : NO_WATER);
				top = Math.max(top, z < SIDE - 1 && waters[at + SIDE] != null ? waters[at + SIDE].level : NO_WATER);
				tops[at] = top;
			}
		}

		return tops;
	}

	/** The bottom of the water beside a column, where that is lower than its own. */
	private static int lowest(final RiverMap.@Nullable Water[] waters, final int at) {
		int lowest = Integer.MAX_VALUE;
		for (int beside : new int[]{at, at - 1, at + 1, at - SIDE, at + SIDE}) {
			if (waters[beside] != null) {
				lowest = Math.min(lowest, waters[beside].level - waters[beside].depth);
			}
		}

		return lowest;
	}

	private static void bed(final ChunkAccess chunk, final BlockPos.MutableBlockPos pos, final RiverMap.Water water, final int top, final int lowest, final Geology geology, final Currents.Writer currents) {
		int bottom = water.level - water.depth;
		int ground = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ());
		if (water.level <= RiverMap.SEA_TOP && ground < bottom && chunk.getBlockState(pos.setY(water.level)).is(Blocks.WATER)) {
			// Out at sea.
			return;
		}

		currents.add(pos.getX(), pos.getZ(), water, speed(water));
		int over = Math.max(top, Math.min(ground, water.level + HEADROOM));
		for (int y = over; y > bottom; y--) {
			BlockState state;
			if (y <= water.level) {
				state = Blocks.WATER.defaultBlockState();
			} else if (y == top) {
				state = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1);
			} else if (y < top) {
				state = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);
			} else {
				state = Blocks.AIR.defaultBlockState();
			}

			chunk.setBlockState(pos.setY(y), state, 0);
		}

		Geology.Column column = geology.column(pos.getX(), pos.getZ());
		BlockState loose = RiverGround.bed(column, water, pos.getX(), bottom, pos.getZ(), top > water.level);
		// Where a side stream falls into a river, a cave behind the fall would let the river out.
		for (int y = bottom; y > Math.min(bottom - TIGHT, lowest - 1); y--) {
			pos.setY(y);
			if (y > bottom - 2 && loose != null) {
				chunk.setBlockState(pos, loose, 0);
			} else if (y == bottom || !isTight(chunk.getBlockState(pos))) {
				chunk.setBlockState(pos, GeologyBlocks.ground(column, y), 0);
			}
		}
	}

	/** Faster where it is steep, in the middle, and in great rivers. */
	private static int speed(final RiverMap.Water water) {
		double inside = Math.clamp(0.35 - water.edge / 5.0, 0.35, 1.0);
		double calm = inside * (14.0 + 1.6 * water.half + 340.0 * water.steep);
		return (int) Math.max(calm, calm + (RAPID - calm) * water.rush);
	}

	/** Makes sure that the ground beside the water is at least as high as the water, goes down gently from there and has no holes. */
	private static void bank(final ChunkAccess chunk, final BlockPos.MutableBlockPos pos, final RiverMap.Water water, final int held, final Geology geology) {
		int ground = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ());
		int least = Math.max(held, water.level - Mth.ceil((water.edge - 1.0) * 0.5));
		if (ground < least) {
			if (water.level <= RiverMap.SEA_TOP && (held == NO_WATER || chunk.getBlockState(pos.setY(held)).is(Blocks.WATER))) {
				// The shore of the sea.
				return;
			}

			Geology.Column column = geology.column(pos.getX(), pos.getZ());
			BlockState surface = chunk.getBlockState(pos.setY(ground));
			boolean bare = water.steep > BARE;
			boolean grown = surface.is(Blocks.GRASS_BLOCK) || surface.is(BlockTags.DIRT);
			BlockState soil = GeologyBlocks.soil(column.rock(least)).defaultBlockState();
			for (int y = Math.max(ground, chunk.getMinY()); y <= least; y++) {
				BlockState state;
				if (y < least - 2 || bare && !grown) {
					state = GeologyBlocks.ground(column, y);
				} else {
					state = y == least ? grown ? Blocks.GRASS_BLOCK.defaultBlockState() : surface : soil;
				}

				chunk.setBlockState(pos.setY(y), state.is(BlockTags.BLOCKS_MOTION) ? state : soil, 0);
			}
		}

		if (water.steep > BARE) {
			// Fast water carries sand away and leaves the stones.
			for (int y = Math.max(ground, least); chunk.getBlockState(pos.setY(y)).is(Blocks.SAND); y--) {
				chunk.setBlockState(pos, Blocks.GRAVEL.defaultBlockState(), 0);
			}
		}

		int top = Math.max(ground, least);
		if (top <= water.level + SHORE && chunk.getBlockState(pos.setY(top)).is(BlockTags.BLOCKS_MOTION)) {
			BlockState shore = RiverGround.bank(geology.column(pos.getX(), pos.getZ()), water, pos.getX(), top, pos.getZ());
			// Gently down to the water.
			int flat = Math.max(held, water.level + (int) (0.5 * water.edge));
			for (; shore != null && top > flat; top--) {
				chunk.setBlockState(pos.setY(top), Blocks.AIR.defaultBlockState(), 0);
			}

			for (int y = top; shore != null && y > top - 2; y--) {
				chunk.setBlockState(pos.setY(y), shore, 0);
			}
		}

		for (int y = held; y > held - TIGHT - 2 && held != NO_WATER; y--) {
			if (!isTight(chunk.getBlockState(pos.setY(y)))) {
				chunk.setBlockState(pos, GeologyBlocks.ground(geology.column(pos.getX(), pos.getZ()), y), 0);
			}
		}
	}

	private static boolean isTight(final BlockState state) {
		return state.is(BlockTags.BLOCKS_MOTION);
	}

	/** Leaves the ground around rivers out of what caves and ravines cut away. */
	public static @Nullable CarvingMask spare(final @Nullable CarvingMask mask, final ChunkAccess chunk, final RandomState random) {
		if (mask == null) {
			return null;
		}

		Land land = LandGeneration.of(random);
		int[] floors = new int[256];
		Arrays.fill(floors, Integer.MAX_VALUE);
		boolean any = false;
		for (int z = -1; z <= 16; z++) {
			for (int x = -1; x <= 16; x++) {
				RiverMap.Water water = land.water(chunk.getPos().getMinBlockX() + x, chunk.getPos().getMinBlockZ() + z);
				if (water == null || water.edge >= CAVES_AWAY) {
					continue;
				}

				any = true;
				// There is no ground yet. It goes down from the water no faster than this.
				int floor = water.level - CAVES_BELOW - Mth.ceil(water.half * 0.3 + GOES_DOWN * Math.max(0.0, water.edge));
				// Also for the columns beside it, which may belong to a stream that falls in from higher up.
				for (int besideZ = Math.max(0, z - 1); besideZ <= Math.min(15, z + 1); besideZ++) {
					for (int besideX = Math.max(0, x - 1); besideX <= Math.min(15, x + 1); besideX++) {
						floors[besideZ * 16 + besideX] = Math.min(floors[besideZ * 16 + besideX], floor);
					}
				}
			}
		}

		if (any) {
			mask.applyFilter((x, y, z) -> y < floors[(z & 15) * 16 + (x & 15)]);
		}

		return mask.isEmpty() ? null : mask;
	}
}
