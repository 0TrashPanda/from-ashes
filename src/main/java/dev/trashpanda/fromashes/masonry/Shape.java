package dev.trashpanda.fromashes.masonry;

import java.util.Locale;

/** Parts of a building block. */
public enum Shape {
	SLAB,
	STAIRS,
	WALL;

	public String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
