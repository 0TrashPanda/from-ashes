package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

/** How big the advancements window is: it fills the screen, where vanilla always takes 252 by 140. */
public final class GuideWindow {
	public static final int VANILLA_WIDTH = 252;
	public static final int VANILLA_HEIGHT = 140;
	/** What the frame takes from the window, on both sides together. */
	private static final int FRAME_WIDTH = 18;
	private static final int FRAME_HEIGHT = 27;
	/** Room for tabs beside the window, and for the title or the button with a row of tabs above and below. */
	private static final int SIDE = 36;
	private static final int ABOVE = 62;

	private GuideWindow() {
	}

	public static int width() {
		return Math.max(VANILLA_WIDTH, window().getGuiScaledWidth() - 2 * SIDE);
	}

	public static int height() {
		return Math.max(VANILLA_HEIGHT, window().getGuiScaledHeight() - 2 * ABOVE);
	}

	public static int insideWidth() {
		return width() - FRAME_WIDTH;
	}

	public static int insideHeight() {
		return height() - FRAME_HEIGHT;
	}

	private static Window window() {
		return Minecraft.getInstance().getWindow();
	}
}
