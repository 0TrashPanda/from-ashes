package dev.trashpanda.fromashes.pottery;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

/** A dry pot on its way to the fire. */
final class UnfiredItem extends BlockItem {
	private final Shape shape;

	UnfiredItem(final Shape shape, final Properties properties) {
		super(Pottery.UNFIRED, properties);
		this.shape = shape;
	}

	@Override
	protected BlockState getPlacementState(final BlockPlaceContext context) {
		BlockState state = Pottery.UNFIRED.defaultBlockState().setValue(UnfiredBlock.SHAPE, this.shape).setValue(UnfiredBlock.STAGE, UnfiredBlock.Stage.DRY);
		return this.canPlace(context, state) ? state : null;
	}
}
