package dev.trashpanda.fromashes.core;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/** A block that only stands in some places, and says so when it is put anywhere else. */
public final class PickyBlockItem extends BlockItem {
	private final String message;

	/** @param message what it needs, without the prefix */
	public PickyBlockItem(final Block block, final Properties properties, final String message) {
		super(block, properties);
		this.message = message;
	}

	@Override
	public InteractionResult place(final BlockPlaceContext context) {
		if (context.canPlace() && this.getBlock().getStateForPlacement(context) == null) {
			Hints.say(context.getPlayer(), this.message);
			return InteractionResult.FAIL;
		}

		return super.place(context);
	}
}
