package dev.trashpanda.fromashes.carts;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

public final class RailItem extends BlockItem {
	public RailItem(final Block block, final Properties properties) {
		super(block, properties);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		for (int line = 1; line <= 2; line++) {
			lines.accept(Component.translatable("tooltip.from-ashes.rail." + line).withStyle(ChatFormatting.GRAY));
		}
	}
}
