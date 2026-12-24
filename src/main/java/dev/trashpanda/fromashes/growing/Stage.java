package dev.trashpanda.fromashes.growing;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** What a plant that lives by the year looks like now. */
public enum Stage implements StringRepresentable {
	/** Asleep, or a tree that is only leaves. */
	RESTING(false),
	/** Tender, and good to pick for that. */
	YOUNG(true),
	BLOOM(false),
	/** Growing towards something, but not there yet. */
	GREEN(false),
	RIPE(true),
	/** Somebody was here. It takes until its next season. */
	PICKED(false);

	private final boolean pickable;

	Stage(final boolean pickable) {
		this.pickable = pickable;
	}

	public boolean isPickable() {
		return this.pickable;
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
