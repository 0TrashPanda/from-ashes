package dev.trashpanda.fromashes.flax;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;

/** Only lies down in water. */
public final class FlaxItem extends BlockItem {
	public FlaxItem(final Properties properties) {
		super(Flax.SOAKING, properties);
	}

	@Override
	public InteractionResult place(final BlockPlaceContext context) {
		if (context.canPlace() && this.getBlock().getStateForPlacement(context) == null) {
			if (context.getPlayer() != null && !context.getLevel().isClientSide()) {
				context.getPlayer().sendOverlayMessage(Component.translatable("message.from-ashes.flax.needs_water"));
			}

			return InteractionResult.FAIL;
		}

		return super.place(context);
	}
}
