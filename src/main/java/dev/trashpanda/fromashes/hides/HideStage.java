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
	/** No hair either. */
	BARE,
	DRYING_FUR,
	DRYING_BARE,
	PELT,
	LEATHER;

	@Nullable HideStage scraped() {
		return this == RAW ? FLESHED : this == FLESHED ? BARE : null;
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
