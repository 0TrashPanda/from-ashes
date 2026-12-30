package dev.trashpanda.fromashes.animals;

/** How close somebody gets before an animal notices. */
final class Senses {
	private static final float SNEAKING = 0.35F;
	private static final float STANDING_STILL = 0.5F;
	private static final float SPRINTING = 1.5F;
	private static final float FROM_BEHIND = 0.6F;
	/** Holding out its food, slowly. */
	private static final float LURING = 0.12F;
	/** Once it runs, it keeps an eye on you. */
	private static final float ALERT = 1.4F;
	/** The share of its sight that the thickest mist takes. The rest is ears and nose. */
	private static final float MIST_HIDES = 0.6F;

	private Senses() {
	}

	/** @param mist from 0 to 1 */
	static float inMist(final float sight, final float mist) {
		return sight * (1.0F - MIST_HIDES * mist);
	}

	/** @param facing 1 when the animal looks straight at you, -1 when you are right behind it */
	static float range(final float sight, final boolean sneaking, final boolean still, final boolean sprinting, final double facing, final boolean luring, final boolean alert) {
		if (alert) {
			return sight * ALERT;
		}

		if (luring && !sprinting) {
			return sight * LURING;
		}

		float range = sight * (sprinting ? SPRINTING : sneaking ? SNEAKING : still ? STANDING_STILL : 1.0F);
		return facing < -0.3 ? range * FROM_BEHIND : range;
	}
}
