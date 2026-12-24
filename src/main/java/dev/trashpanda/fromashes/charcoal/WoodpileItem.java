package dev.trashpanda.fromashes.charcoal;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

final class WoodpileItem extends BlockItem {
	WoodpileItem(final Block block, final Properties properties) {
		super(block, properties);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		for (int line = 1; line <= 3; line++) {
			lines.accept(Component.translatable("tooltip.from-ashes.woodpile." + line).withStyle(ChatFormatting.GRAY));
		}
	}
}
