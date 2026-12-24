package dev.trashpanda.fromashes.geology;

/** Minerals that occur inside a host rock, in any concentration. */
public enum Mineral {
	FLINT(Rock.LIMESTONE),
	HEMATITE(Rock.SANDSTONE),
	NATIVE_COPPER(Rock.BASALT),
	MALACHITE(Rock.BASALT),
	/** Fool's gold: iron and sulphur. No use as iron ore, but it throws sparks. */
	PYRITE(Rock.GRANITE);

	private final Rock host;

	Mineral(final Rock host) {
		this.host = host;
	}

	public Rock host() {
		return this.host;
	}
}
