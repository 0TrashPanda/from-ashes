package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.cooking.CookingPotBlock;
import dev.trashpanda.fromashes.cooking.DyeBath;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.CommonColors;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** The colour of a dye bath, and which plants are worth simmering. */
final class DyeClient {
	private DyeClient() {
	}

	static void register() {
		BlockColorRegistry.register(List.of(state -> ARGB.opaque(CommonColors.TEXTURE_TINT_COLORS.pick(state.getValue(CookingPotBlock.COLOR)))), Cooking.POT);
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			DyeColor color = DyeBath.color(stack);
			if (color != null) {
				lines.add(Math.min(1, lines.size()), Component.translatable("tooltip.from-ashes.dye_stuff", new ItemStack(Items.DYE.pick(color)).getHoverName())
					.withStyle(ChatFormatting.GRAY));
			}
		});
	}
}
