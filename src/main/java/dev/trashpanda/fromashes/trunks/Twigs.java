package dev.trashpanda.fromashes.trunks;

import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.growing.Foliage;
import dev.trashpanda.fromashes.growing.Stage;
import dev.trashpanda.fromashes.growing.YearlyPlant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The bough inside a block of leaves. It comes from the wood or from the leaves one step nearer to it, so all of them together make a tree.
 * What is drawn and what can be touched are worked out from this, and it follows the blocks around it.
 */
public final class Twigs {
	private static final Direction[] SIDES = Direction.values();
	/** A bough has its end in one of so many places in its block. */
	private static final int KNOTS = 64;
	private static final double STRAYS = 0.19;
	/** Half as thick as a bough is, after so many steps from the trunk. */
	private static final float[] THICK = {0.085F, 0.05F, 0.034F, 0.024F, 0.017F, 0.013F, 0.01F, 0.01F};

	/** Ragged, so not up to the corners of the block. */
	private static final VoxelShape LEAFY = Shapes.or(Block.box(1.0, 3.0, 3.0, 15.0, 13.0, 13.0), Block.box(3.0, 1.0, 3.0, 13.0, 15.0, 13.0), Block.box(3.0, 3.0, 1.0, 13.0, 13.0, 15.0)).optimize();
	private static final VoxelShape STAND_ON = Block.box(2.0, 2.0, 2.0, 14.0, 14.0, 14.0);
	/** For each side and each knot: what is touched of a bare bough, and what holds somebody. */
	private static final VoxelShape[][] BARE = shapes(3.0);
	private static final VoxelShape[][] BOUGHS = shapes(0.0);

	private Twigs() {
	}

	public static int hash(final BlockPos pos) {
		return Mth.murmurHash3Mixer(pos.getX() * 73_428_767 ^ pos.getZ() * 91_227_153 ^ pos.getY() * 43_112_609);
	}

	/** The side that a bough comes from. */
	public static Direction from(final BlockGetter level, final BlockPos pos, final BlockState leaves) {
		int hash = hash(pos);
		int distance = leaves.getValue(LeavesBlock.DISTANCE);
		Direction from = Direction.DOWN;
		BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
		for (int i = 0; i < SIDES.length; i++) {
			Direction side = SIDES[(i + (hash >>> 24 & 3)) % SIDES.length];
			BlockState neighbour = level.getBlockState(next.setWithOffset(pos, side));
			if (neighbour.is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY)) {
				return side;
			}

			if (neighbour.getBlock() instanceof LeavesBlock && neighbour.getValue(LeavesBlock.DISTANCE) < distance) {
				from = side;
			}
		}

		return from;
	}

	private static int knot(final BlockPos pos) {
		return hash(pos) >>> 6 & KNOTS - 1;
	}

	/** Where the bough of this block ends and the next ones begin, along one axis. */
	private static double knot(final int knot, final Direction.Axis axis) {
		return 0.5 + STRAYS * ((knot >> 2 * axis.ordinal() & 3) - 1.5) / 1.5;
	}

	public static float knot(final BlockPos pos, final Direction.Axis axis) {
		return (float) knot(knot(pos), axis);
	}

	/** Half as thick as a bough is at its end, in blocks. 0 steps is where it leaves the trunk. */
	public static float thick(final int steps) {
		return THICK[Math.min(steps, THICK.length - 1)];
	}

	/** From the middle of a side to the knot, with room for the twigs around it. */
	private static VoxelShape[][] shapes(final double twigs) {
		VoxelShape[][] shapes = new VoxelShape[SIDES.length][KNOTS];
		for (Direction side : SIDES) {
			for (int knot = 0; knot < KNOTS; knot++) {
				double x = knot(knot, Direction.Axis.X);
				double y = knot(knot, Direction.Axis.Y);
				double z = knot(knot, Direction.Axis.Z);
				VoxelShape shape = around(x, y, z, 1.0 + twigs);
				for (int step = 1; step <= 2; step++) {
					double out = step / 2.0;
					shape = Shapes.or(shape, around(Mth.lerp(out, x, 0.5 + 0.47 * side.getStepX()), Mth.lerp(out, y, 0.5 + 0.47 * side.getStepY()), Mth.lerp(out, z, 0.5 + 0.47 * side.getStepZ()), 1.0 + twigs / 2.0));
				}

				shapes[side.ordinal()][knot] = shape.optimize();
			}
		}

		return shapes;
	}

	private static VoxelShape around(final double x, final double y, final double z, final double pixels) {
		double half = pixels / 16.0;
		return Shapes.box(Math.max(0.0, x - half), Math.max(0.0, y - half), Math.max(0.0, z - half), Math.min(1.0, x + half), Math.min(1.0, y + half), Math.min(1.0, z + half));
	}

	private static boolean isBare(final Level level, final BlockPos pos, final BlockState leaves) {
		return leaves.is(Foliage.SHEDS) && Foliage.at(Seasons.now(level), pos).bare() && leaves.getValueOrElse(YearlyPlant.STAGE, Stage.RESTING) != Stage.RIPE;
	}

	/** What is hit when somebody aims at leaves. */
	public static VoxelShape outline(final BlockState leaves, final BlockGetter blocks, final BlockPos pos) {
		if (!(blocks instanceof Level level)) {
			return Shapes.block();
		}

		if (isBare(level, pos, leaves)) {
			return BARE[from(level, pos, leaves).ordinal()][knot(pos)];
		}

		return AshesConfig.get().bushyLeaves ? LEAFY : Shapes.block();
	}

	/** Leaves hold somebody who climbs on them. Of a bare bough only the part next to the trunk does. */
	public static VoxelShape holds(final BlockState leaves, final BlockGetter blocks, final BlockPos pos, final CollisionContext context) {
		// Vines and the like ask what they can hang on, for no one in particular.
		if (!(blocks instanceof Level level) || context == CollisionContext.empty()) {
			return Shapes.block();
		}

		if (!isBare(level, pos, leaves)) {
			return STAND_ON;
		}

		return leaves.getValue(LeavesBlock.DISTANCE) == 1 ? BOUGHS[from(level, pos, leaves).ordinal()][knot(pos)] : Shapes.empty();
	}
}
