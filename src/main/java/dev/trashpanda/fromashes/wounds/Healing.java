package dev.trashpanda.fromashes.wounds;

/** How fast a body mends. Everything you do for yourself counts, and what is missing slows it down or stops it. */
final class Healing {
	/** Half hearts per minute when nothing is wrong and nothing helps. */
	static final float BASE = 1.0F;
	static final float MENDING = 3.0F;
	private static final float RESTING = 2.5F;
	private static final float SLEEPING = 3.0F;
	private static final float[] VARIETY = {0.75F, 0.75F, 1.0F, 1.25F, 1.5F};

	private Healing() {
	}

	/**
	 * @param food   0 to 20
	 * @param water  0 to 20
	 * @param warmth -1 to 1
	 * @param kinds  different foods lately, 0 to 4
	 * @return half hearts per minute
	 */
	static float perMinute(final float food, final float water, final float warmth, final int kinds, final boolean resting, final boolean asleep, final boolean mending) {
		float fed = food >= 14.0F ? 1.0F : food > 6.0F ? 0.6F : 0.0F;
		float watered = water >= 6.0F ? 1.0F : 0.0F;
		float strain = Math.abs(warmth);
		float comfort = strain < 0.25F ? 1.0F : strain < 0.5F ? 0.5F : 0.0F;
		float rate = BASE * VARIETY[Math.clamp(kinds, 0, VARIETY.length - 1)] * (asleep ? SLEEPING : resting ? RESTING : 1.0F);
		return (rate + (mending ? MENDING : 0.0F)) * fed * watered * comfort;
	}
}
