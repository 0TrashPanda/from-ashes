package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.thirst.Thirst;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;

/** The row of drops above the food, and drinking by holding use on water, or up into the rain, with an empty hand. */
final class ThirstClient {
	private static final Identifier BAR = Ashes.id("water");
	private static final Identifier EMPTY = Ashes.id("hud/water_empty");
	private static final Identifier HALF = Ashes.id("hud/water_half");
	private static final Identifier FULL = Ashes.id("hud/water_full");
	private static final RandomSource RANDOM = RandomSource.create();
	private static int wait;

	private ThirstClient() {
	}

	static void register() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.FOOD_BAR, BAR, ThirstClient::draw);
		HudStatusBarHeightRegistry.addRight(BAR, player -> Thirst.affects(player) ? 10 : 0);
		ClientTickEvents.END_CLIENT_TICK.register(ThirstClient::drink);
	}

	private static void draw(final GuiGraphicsExtractor graphics) {
		Player player = Minecraft.getInstance().player;
		if (player == null || !Thirst.affects(player)) {
			return;
		}

		int water = Thirst.shown(player);
		int right = graphics.guiWidth() / 2 + 91;
		int top = graphics.guiHeight() - HudStatusBarHeightRegistry.getHeight(BAR);
		RANDOM.setSeed(player.tickCount * 312_871L);
		for (int i = 0; i < 10; i++) {
			int x = right - i * 8 - 9;
			int y = top;
			// Tremble when it gets urgent, like the food does.
			if (water <= 6 && player.tickCount % (water * 3 + 2) == 0) {
				y += RANDOM.nextInt(3) - 1;
			}

			graphics.blitSprite(GuiPipeline.TEXTURED, EMPTY, x, y, 9, 9);
			if (i * 2 + 1 <= water) {
				graphics.blitSprite(GuiPipeline.TEXTURED, i * 2 + 1 == water ? HALF : FULL, x, y, 9, 9);
			}
		}
	}

	private static void drink(final Minecraft client) {
		if (wait > 0) {
			wait--;
		}

		if (client.player == null || wait > 0 || client.gui.screen() != null || client.player.isHandsBusy() || !client.options.keyUse.isDown() || !Drinking.canSip(client.player)) {
			return;
		}

		wait = Drinking.sipTakes(client.player);
		client.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
		ClientPlayNetworking.send(new Drinking.Sip());
	}
}
