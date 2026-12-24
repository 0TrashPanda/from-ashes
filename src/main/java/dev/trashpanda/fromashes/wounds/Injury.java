package dev.trashpanda.fromashes.wounds;

import org.jspecify.annotations.Nullable;

/** What a blow leaves behind. It depends on how big the blow was for that body, so big animals can take more. */
enum Injury {
	SCRATCH,
	CUT,
	DEEP_WOUND,
	FRACTURE;

	enum Kind {
		SHARP,
		BLUNT
	}

	private static final float SCRATCHES = 0.08F;
	private static final float CUTS = 0.2F;
	private static final float GOES_DEEP = 0.35F;
	private static final float BREAKS = 0.3F;

	/** @param share of the full health that the blow took */
	static @Nullable Injury of(final Kind kind, final float share) {
		if (kind == Kind.BLUNT) {
			return share >= BREAKS ? FRACTURE : null;
		}

		return share >= GOES_DEEP ? DEEP_WOUND : share >= CUTS ? CUT : share >= SCRATCHES ? SCRATCH : null;
	}
}
