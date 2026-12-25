package dev.trashpanda.fromashes.core;

import net.minecraft.network.chat.Component;

/** Amounts the way a person would judge them by eye. Nobody in the stone age knows a percentage. */
public final class Rough {
	private Rough() {
	}

	/** How far along some work is. */
	public static Component progress(final float part) {
		return word("progress", part < 0.15F ? "begun" : part < 0.4F ? "little" : part < 0.6F ? "half" : part < 0.85F ? "most" : "almost");
	}

	/** How full something is. */
	public static Component full(final float part) {
		return word("full", part <= 0.0F ? "empty" : part < 0.35F ? "little" : part < 0.65F ? "half" : part < 0.95F ? "most" : "full");
	}

	/** How much of something is saved. */
	public static Component share(final float part) {
		return word("share", part < 0.4F ? "little" : part < 0.6F ? "half" : part < 0.85F ? "most" : "almost_all");
	}

	private static Component word(final String kind, final String word) {
		return Component.translatable("message.from-ashes.rough." + kind + "." + word);
	}
}
