package dev.trashpanda.fromashes.youngtrees;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** How far a piece of a felled young tree is on its way to be a pole. */
public enum Trim implements StringRepresentable {
	BRANCHES,
	BARE,
	/** Half cut through. */
	BARE_CUT,
	PEELED,
	PEELED_CUT;

	public boolean isPeeled() {
		return this == PEELED || this == PEELED_CUT;
	}

	public boolean isCut() {
		return this == BARE_CUT || this == PEELED_CUT;
	}

	Trim peel() {
		return this.isCut() ? PEELED_CUT : PEELED;
	}

	Trim cut() {
		return this.isPeeled() ? PEELED_CUT : BARE_CUT;
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
