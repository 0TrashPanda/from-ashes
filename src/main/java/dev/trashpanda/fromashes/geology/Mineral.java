package dev.trashpanda.fromashes.geology;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/** What can sit in a rock. {@link RockVariety} tells how much of it there is in each. */
public enum Mineral {
	FLINT(Rock.LIMESTONE),
	HEMATITE(Rock.SANDSTONE),
	NATIVE_COPPER(Rock.BASALT),
	MALACHITE(Rock.BASALT),
	/** Fool's gold: iron and sulphur. No use as iron ore, but it throws sparks. */
	PYRITE(Rock.GRANITE),
	QUARTZ(null),
	CALCITE(null),
	MICA(null),
	/** Black iron ore. */
	MAGNETITE(null);

	/** The minerals that fill large bodies of their host rock. The others only come along. */
	public static final List<Mineral> WITH_BODIES = Arrays.stream(values()).filter(mineral -> mineral.host != null).toList();

	private final @Nullable Rock host;

	Mineral(final @Nullable Rock host) {
		this.host = host;
	}

	/** The rock its bodies lie in, if it has any. */
	public @Nullable Rock host() {
		return this.host;
	}
}
