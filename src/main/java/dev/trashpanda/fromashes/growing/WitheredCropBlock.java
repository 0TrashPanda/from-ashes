package dev.trashpanda.fromashes.growing;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What the frost leaves of a crop. */
public final class WitheredCropBlock extends VegetationBlock {
	private static final VoxelShape SHAPE = Block.column(16.0, 0.0, 6.0);

	public WitheredCropBlock(final Properties properties) {
		super(properties);
	}

	@Override
	protected boolean mayPlaceOn(final BlockState state, final BlockGetter level, final BlockPos pos) {
		return state.is(Blocks.FARMLAND) || super.mayPlaceOn(state, level, pos);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}
}
