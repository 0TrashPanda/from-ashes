package dev.trashpanda.fromashes.woods;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/** The trunk of a palm, which never gets thick. */
final class SlimLogBlock extends RotatedPillarBlock {
	/** Lying down it rests on the ground. The models are slim_log and slim_log_lying. */
	private static final Map<Direction.Axis, VoxelShape> SHAPES = Map.of(
		Direction.Axis.Y, Block.box(3.0, 0.0, 3.0, 13.0, 16.0, 13.0),
		Direction.Axis.Z, Block.box(3.0, 0.0, 0.0, 13.0, 10.0, 16.0),
		Direction.Axis.X, Block.box(0.0, 0.0, 3.0, 16.0, 10.0, 13.0)
	);

	SlimLogBlock(final Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPES.get(state.getValue(AXIS));
	}
}
