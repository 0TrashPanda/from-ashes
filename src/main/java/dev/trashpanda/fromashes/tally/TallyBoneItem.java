package dev.trashpanda.fromashes.tally;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** Tells how many notches it has, and nothing about what they stand for. */
public final class TallyBoneItem extends Item {
	public TallyBoneItem(final Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		int notches = TallyBones.notches(stack);
		lines.accept(notches == 1 ? Component.translatable("tooltip.from-ashes.tally_bone.notch") : Component.translatable("tooltip.from-ashes.tally_bone.notches", notches));
		lines.accept(Component.translatable("tooltip.from-ashes.tally_bone.1").withStyle(ChatFormatting.GRAY));
		lines.accept(Component.translatable("tooltip.from-ashes.tally_bone.2").withStyle(ChatFormatting.GRAY));
	}
}
