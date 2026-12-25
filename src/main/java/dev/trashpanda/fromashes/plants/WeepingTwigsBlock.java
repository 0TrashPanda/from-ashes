package dev.trashpanda.fromashes.plants;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Supplier;

/** The long thin twigs of a willow. They hang from its crown and from each other, and what is cut off grows again. */
public final class WeepingTwigsBlock extends Block {
	private static final VoxelShape SHAPE = Block.column(11.0, 0.0, 16.0);
	private static final VoxelShape TIP = Block.column(9.0, 5.0, 16.0);
	private static final int SHORTEST = 4;
	private static final int LONGEST = 8;
	/** In random ticks, so about half a day for each block. */
	private static final int GROWS_ONE_IN = 9;

	private final Supplier<LeavesBlock> leaves;

	WeepingTwigsBlock(final Properties properties, final Supplier<LeavesBlock> leaves) {
		super(properties);
		this.leaves = leaves;
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		BlockState above = level.getBlockState(pos.above());
		return above.is(this) || above.is(this.leaves.get());
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction side, final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return side == Direction.UP && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbour, random);
	}

	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		// Not down to the ground, and not all to the same length.
		int longest = SHORTEST + Math.floorMod(Mth.murmurHash3Mixer(pos.getX() * 31 + pos.getZ()), LONGEST - SHORTEST + 1);
		if (random.nextInt(GROWS_ONE_IN) == 0 && level.isEmptyBlock(pos.below()) && level.isEmptyBlock(pos.below(2)) && this.isShorter(level, pos, longest)) {
			level.setBlockAndUpdate(pos.below(), this.defaultBlockState());
		}
	}

	private boolean isShorter(final LevelReader level, final BlockPos tip, final int longest) {
		for (int up = 1; up < longest; up++) {
			if (!level.getBlockState(tip.above(up)).is(this)) {
				return true;
			}
		}

		return false;
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return level.getBlockState(pos.below()).is(this) ? SHAPE : TIP;
	}
}
