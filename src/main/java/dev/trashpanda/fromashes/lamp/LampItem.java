package dev.trashpanda.fromashes.lamp;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

public final class LampItem extends BlockItem {
	LampItem(final Block block, final Properties properties) {
		super(block, properties);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		lines.accept(LampBlockEntity.describe(stack.getOrDefault(Lamps.LEFT, 0), false).copy().withStyle(ChatFormatting.GRAY));
		if (stack.getOrDefault(Lamps.SHADE, false)) {
			lines.accept(LampBlockEntity.message("shaded").copy().withStyle(ChatFormatting.GRAY));
		}

		lines.accept(Component.translatable("tooltip.from-ashes.lamp").withStyle(ChatFormatting.GRAY));
	}
}
