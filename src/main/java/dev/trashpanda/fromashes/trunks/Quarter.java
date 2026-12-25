package dev.trashpanda.fromashes.trunks;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** A great trunk is two blocks wide. Its four stand around the corner that they share. */
public enum Quarter implements StringRepresentable {
	WHOLE, NORTH_WEST, NORTH_EAST, SOUTH_WEST, SOUTH_EAST;

	/** Where the shared corner is, 0 or 1. */
	public int cornerX() {
		return this == NORTH_WEST || this == SOUTH_WEST ? 1 : 0;
	}

	public int cornerZ() {
		return this == NORTH_WEST || this == NORTH_EAST ? 1 : 0;
	}

	/** @param x 0 for the western pair, and z 0 for the northern */
	static Quarter at(final int x, final int z) {
		return values()[1 + z * 2 + x];
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
