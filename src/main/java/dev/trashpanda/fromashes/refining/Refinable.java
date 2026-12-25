package dev.trashpanda.fromashes.refining;

import dev.trashpanda.fromashes.geology.Mineral;

import java.util.Arrays;

/**
 * What a mineral does when you crush and sort it. Copper flattens instead of breaking and malachite is bright green, so both are
 * best picked by hand. Malachite is soft too: its dust washes away. Hematite looks like any red sand, but is twice as heavy, and so is magnetite.
 * Flint, quartz and calcite weigh the same as rock, so water hardly parts them from it. Mica has no use
 * yet, so its flakes float off and it stays in the dust.
 */
public enum Refinable {
	NATIVE_COPPER(Mineral.NATIVE_COPPER, 3, 90, 65, 80),
	MALACHITE(Mineral.MALACHITE, 1, 80, 45, 40),
	HEMATITE(Mineral.HEMATITE, 2, 25, 60, 90),
	PYRITE(Mineral.PYRITE, 2, 55, 65, 80),
	FLINT(Mineral.FLINT, 0, 70, 40, 35),
	QUARTZ(Mineral.QUARTZ, 2, 65, 45, 40),
	CALCITE(Mineral.CALCITE, 0, 60, 35, 30),
	MICA(Mineral.MICA, 0, 0, 0, 0),
	MAGNETITE(Mineral.MAGNETITE, 0, 30, 75, 95);

	/** Plain rock, which becomes dust. */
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

	public static Refinable of(final Mineral mineral) {
		return Arrays.stream(values()).filter(refinable -> refinable.mineral == mineral).findFirst().orElseThrow();
	}

	/** Whether it is still mixed with rock once it is crushed. The others are easy to tell, or come in pieces of their own. */
	public boolean isMixed() {
		return switch (this) {
			case NATIVE_COPPER, MALACHITE, HEMATITE, PYRITE -> true;
			case FLINT, QUARTZ, CALCITE, MICA, MAGNETITE -> false;
		};
	}

	public Mineral mineral() {
		return this.mineral;
	}

	/** Whether it can be had at all. What cannot stays in the dust of its rock. */
	public boolean comesOut() {
		return Arrays.stream(Method.values()).anyMatch(method -> this.yield(method) > 0);
	}

	/** Blows with a hammer until a chunk falls apart. 0 for what has no chunks, or is better knapped. */
	public int blows() {
		return this.blows;
	}

	/** How many of a hundred pieces with the mineral in it give the clean mineral. */
	public int yield(final Method method) {
		return switch (method) {
			case HAND -> this.hand;
			case PAN -> this.pan;
			case SLUICE -> this.sluice;
		};
	}
}
