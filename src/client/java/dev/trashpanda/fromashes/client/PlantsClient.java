package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.plants.Planting;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;

/** Tells which fruit and nuts grow into a tree. */
final class PlantsClient {
	private PlantsClient() {
	}

	static void register() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			if (Planting.sapling(stack) != null) {
				lines.add(Math.min(1, lines.size()), Component.translatable("tooltip.from-ashes.planting" + (stack.has(DataComponents.FOOD) ? ".sneak" : "")).withStyle(ChatFormatting.GRAY));
			}
		});
	}
}
