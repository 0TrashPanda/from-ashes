package dev.trashpanda.fromashes.refining;

import dev.trashpanda.fromashes.geology.Mineral;

/**
 * What a mineral does when you crush and sort it. Copper flattens instead of breaking and malachite is bright green, so both are
 * best picked by hand. Malachite is soft too: its dust washes away. Hematite looks like any red sand, but is twice as heavy.
 */
public enum Refinable {
	NATIVE_COPPER(Mineral.NATIVE_COPPER, 3, 90, 65, 80),
	MALACHITE(Mineral.MALACHITE, 1, 80, 45, 40),
	HEMATITE(Mineral.HEMATITE, 2, 25, 60, 90),
	PYRITE(Mineral.PYRITE, 2, 55, 65, 80);

	/** Plain rock, which only gives grit. */
	static final int ROCK_BLOWS = 2;

	private final Mineral mineral;
	private final int blows;
	private final int hand;
	private final int pan;
	private final int sluice;

	Refinable(final Mineral mineral, final int blows, final int hand, final int pan, final int sluice) {
		this.mineral = mineral;
		this.blows = blows;
		this.hand = hand;
		this.pan = pan;
		this.sluice = sluice;
	}

	public Mineral mineral() {
		return this.mineral;
	}

	/** Blows with a hammer until a chunk falls apart. */
	public int blows() {
		return this.blows;
	}

	/** How many of a hundred crushed pieces give the clean mineral. */
	public int yield(final Method method) {
		return switch (method) {
			case HAND -> this.hand;
			case PAN -> this.pan;
			case SLUICE -> this.sluice;
		};
	}
}
