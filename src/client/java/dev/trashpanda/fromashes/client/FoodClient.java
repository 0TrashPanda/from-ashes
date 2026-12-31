package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.client.mixin.AbstractContainerScreenAccessor;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.food.Diet;
import dev.trashpanda.fromashes.food.Freshness;
import dev.trashpanda.fromashes.food.Spoiling;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Shows how fresh food is in its tooltip, and what you ate lately in the inventory. */
final class FoodClient {
	private static final int ICON = 9;
	private static final int SPACING = 11;
	/** The empty corner right of the recipe book button. */
	private static final int LEFT = 126;
	private static final int TOP = 66;

	private FoodClient() {
	}

	static void register() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> freshness(stack, lines));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof InventoryScreen) {
				ScreenEvents.afterForeground(screen).register(FoodClient::diet);
			}
		});
	}

	private static void freshness(final ItemStack stack, final List<Component> lines) {
		int life = Spoiling.life(stack);
		if (life == 0 || !AshesConfig.get().foodSpoils) {
			return;
		}

		Freshness freshness = stack.get(Spoiling.FRESHNESS);
		Freshness.Stage stage = freshness == null ? Freshness.Stage.FRESH : freshness.stage(life);
		ChatFormatting color = switch (stage) {
			case FRESH -> ChatFormatting.GREEN;
			case OLD -> ChatFormatting.YELLOW;
			case ALMOST_ROTTEN, ROTTEN -> ChatFormatting.RED;
		};
		int line = Math.min(1, lines.size());
		lines.add(line, Component.translatable((stack.has(DataComponents.FOOD) || stage == Freshness.Stage.FRESH ? "tooltip.from-ashes.food." : "tooltip.from-ashes.wilting.") + stage.name().toLowerCase(Locale.ROOT)).withStyle(color));
		if (stage != Freshness.Stage.ROTTEN) {
			String keeps = Freshness.keeps(life - (freshness == null ? 0 : freshness.spent()), AshesConfig.get().daysPerSeason);
			lines.add(line + 1, Component.translatable((keeps.equals("today") && !stack.has(DataComponents.FOOD) ? "tooltip.from-ashes.wilting.keeps." : "tooltip.from-ashes.food.keeps.") + keeps).withStyle(ChatFormatting.GRAY));
		}
	}

	private static void diet(final Screen screen, final GuiGraphicsExtractor graphics) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null || !Diet.affects(player)) {
			return;
		}

		AbstractContainerScreenAccessor position = (AbstractContainerScreenAccessor) screen;
		int left = position.fromAshes$leftPos() + LEFT;
		int top = position.fromAshes$topPos() + TOP;
		double mouseX = client.mouseHandler.getScaledXPos(client.getWindow());
		double mouseY = client.mouseHandler.getScaledYPos(client.getWindow());
		for (Diet.Group group : Diet.Group.values()) {
			int x = left + group.ordinal() * SPACING;
			float level = Diet.shown(player, group);
			graphics.blitSprite(GuiPipeline.TEXTURED, Ashes.id("diet/" + group.id() + "_empty"), x, top, ICON, ICON);
			int filled = Math.round(level * ICON);
			if (filled > 0) {
				graphics.enableScissor(x, top + ICON - filled, x + ICON, top + ICON);
				graphics.blitSprite(GuiPipeline.TEXTURED, Ashes.id("diet/" + group.id()), x, top, ICON, ICON);
				graphics.disableScissor();
			}

			if (mouseX >= x && mouseX < x + SPACING && mouseY >= top - 1 && mouseY < top + ICON + 1) {
				String state = level == 0.0F ? "none" : level < 0.35F ? "little" : "enough";
				graphics.setTooltipForNextFrame(client.font, List.of(
					Component.translatable("diet.from-ashes." + group.id()),
					Component.translatable("diet.from-ashes." + state).withStyle(ChatFormatting.GRAY),
					Component.translatable("diet.from-ashes.why").withStyle(ChatFormatting.DARK_GRAY)
				), Optional.empty(), (int) mouseX, (int) mouseY);
			}
		}
	}
}
