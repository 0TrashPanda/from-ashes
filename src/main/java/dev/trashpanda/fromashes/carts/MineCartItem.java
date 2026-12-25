package dev.trashpanda.fromashes.carts;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.function.Consumer;

public final class MineCartItem extends Item {
	public MineCartItem(final Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(final UseOnContext context) {
		BlockPos pos = context.getClickedPos();
		BlockState rail = context.getLevel().getBlockState(pos);
		if (!BaseRailBlock.isRail(rail)) {
			if (context.getPlayer() != null && !context.getLevel().isClientSide()) {
				context.getPlayer().sendOverlayMessage(Component.translatable("message.from-ashes.cart.needs_rails"));
			}

			return InteractionResult.FAIL;
		}

		if (context.getLevel() instanceof ServerLevel level) {
			MineCart cart = Carts.CART.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
			if (cart == null) {
				return InteractionResult.FAIL;
			}

			boolean slope = rail.getValue(((BaseRailBlock) rail.getBlock()).getShapeProperty()).isSlope();
			cart.setInitialPos(pos.getX() + 0.5, pos.getY() + (slope ? 0.5625 : 0.0625), pos.getZ() + 0.5);
			cart.setCustomName(context.getItemInHand().getCustomName());
			level.addFreshEntity(cart);
			level.gameEvent(context.getPlayer(), GameEvent.ENTITY_PLACE, pos);
		}

		context.getItemInHand().consume(1, context.getPlayer());
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		for (int line = 1; line <= 3; line++) {
			lines.accept(Component.translatable("tooltip.from-ashes.mine_cart." + line).withStyle(ChatFormatting.GRAY));
		}
	}
}
