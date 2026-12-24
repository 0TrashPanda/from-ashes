package dev.trashpanda.fromashes.refining;

import java.util.Locale;

/** Ways to part a crushed mineral from the rock it sat in. Later ages can add their own. */
public enum Method {
	/** Picked out by eye. Good for what is easy to tell from the rock. */
	HAND,
	/** Swirled in water. Good for what is heavier than the rock. */
	PAN,
	/** Like the pan, but the water does the work and little is lost. */
	SLUICE;

	public String translationKey() {
		return "tooltip.from-ashes.sorting." + this.name().toLowerCase(Locale.ROOT);
	}
}
