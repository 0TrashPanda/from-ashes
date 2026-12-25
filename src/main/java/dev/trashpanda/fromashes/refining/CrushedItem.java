package dev.trashpanda.fromashes.refining;

import dev.trashpanda.fromashes.core.Rough;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** Mineral and rock, broken apart but still mixed. It tells how much each way of sorting saves. */
public final class CrushedItem extends Item {
	private final Refinable mineral;

	public CrushedItem(final Properties properties, final Refinable mineral) {
		super(properties);
		this.mineral = mineral;
	}

	public Refinable mineral() {
		return this.mineral;
	}

	@Override
	public void appendHoverText(final ItemStack stack, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		for (Method method : Method.values()) {
			lines.accept(Component.translatable(method.translationKey(), Rough.share(this.mineral.yield(method) / 100.0F)).withStyle(ChatFormatting.GRAY));
		}
	}
}
