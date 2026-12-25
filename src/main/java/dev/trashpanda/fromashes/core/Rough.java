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

	/** The longest night, in midwinter, from sunset until it is light enough to get up. */
	public static final int NIGHT = 15_300;

	/** How long something will last, for a sentence like "it will last ...". What is promised holds, also in winter. */
	public static Component lasting(final int ticks) {
		return word("lasting", ticks < 2_400 ? "moment" : ticks < 5_000 ? "while" : ticks < NIGHT ? "evening" : ticks < 22_000 ? "night"
			: ticks < 44_000 ? "day" : "days");
	}

	private static Component word(final String kind, final String word) {
		return Component.translatable("message.from-ashes.rough." + kind + "." + word);
	}
}
