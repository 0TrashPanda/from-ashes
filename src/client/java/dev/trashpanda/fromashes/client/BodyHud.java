package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.warmth.Feeling;
import dev.trashpanda.fromashes.warmth.Warmth;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;

/** A small thermometer above the hotbar, in the narrow gap between the bars, so its extras sit on top of it. It stays away as long as you are comfortable and dry. */
final class BodyHud {
	private static final int WIDTH = 9;
	private static final int HEIGHT = 14;
	/** Above the experience level, which sits in the same gap between the hearts and the food. */
	private static final int ABOVE_BOTTOM = 51;

	private BodyHud() {
	}

	static void register() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.FOOD_BAR, Ashes.id("body"), BodyHud::draw);
	}

	private static void draw(final GuiGraphicsExtractor graphics) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || player.isCreative() || player.isSpectator()) {
			return;
		}

		Feeling feeling = Warmth.feeling(player);
		if (feeling.level() == Feeling.Level.COMFORTABLE && !feeling.wet()) {
			return;
		}

		int x = (graphics.guiWidth() - WIDTH) / 2;
		int y = graphics.guiHeight() - ABOVE_BOTTOM;
		if (feeling.level() == Feeling.Level.FREEZING || feeling.level() == Feeling.Level.OVERHEATED) {
			// Urgent: tremble like vanilla's hearts do.
			x += player.tickCount / 2 % 2;
		}

		graphics.blitSprite(GuiPipeline.TEXTURED, sprite(feeling.level().id()), x, y, WIDTH, HEIGHT);
		if (feeling.trend() != Feeling.Trend.STEADY) {
			graphics.blitSprite(GuiPipeline.TEXTURED, sprite(feeling.trend() == Feeling.Trend.WARMING ? "warming" : "cooling"), x + (feeling.wet() ? 5 : 2), y - 7, 5, 6);
		}

		if (feeling.wet()) {
			graphics.blitSprite(GuiPipeline.TEXTURED, sprite("wet"), x + (feeling.trend() == Feeling.Trend.STEADY ? 2 : -1), y - 8, 5, 7);
		}
	}

	private static Identifier sprite(final String name) {
		return Ashes.id("hud/body_" + name);
	}
}
