package dev.trashpanda.fromashes.fire;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** Feeds a field like bone meal, because the potash of the wood is still in it. */
public final class AshItem extends BoneMealItem {
	public AshItem(final Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.from-ashes.wood_ash").withStyle(ChatFormatting.GRAY));
	}
}
