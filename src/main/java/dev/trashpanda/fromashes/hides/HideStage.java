package dev.trashpanda.fromashes.hides;

import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** What hangs in a frame. Scraping leads down the list, fat ends it and leaves the rest to the air. */
public enum HideStage implements StringRepresentable {
	EMPTY,
	/** With flesh on the inside. */
	RAW,
	/** Clean inside, hair outside. */
	FLESHED,
	/** Wet ash has eaten at the roots of the hair, and it nearly falls out. */
	LOOSENED,
	/** No hair either. */
	BARE,
	DRYING_FUR,
	DRYING_BARE,
	PELT,
	LEATHER;

	/** To scrape one side of a small hide. Holding use gives five a second. */
	static final int STROKES = 28;
	/** The same after ash has loosened the hair. */
	static final int LOOSE_STROKES = 8;

	@Nullable HideStage scraped() {
		return this == RAW ? FLESHED : this == FLESHED || this == LOOSENED ? BARE : null;
	}

	@Nullable HideStage greased() {
		return this == FLESHED ? DRYING_FUR : this == BARE ? DRYING_BARE : null;
	}

	@Nullable HideStage dried() {
		return this == DRYING_FUR ? PELT : this == DRYING_BARE ? LEATHER : null;
	}

	boolean isDone() {
		return this == PELT || this == LEATHER;
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
