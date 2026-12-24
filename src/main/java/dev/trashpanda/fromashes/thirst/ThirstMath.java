package dev.trashpanda.fromashes.thirst;

/** How fast a body dries out, without the game. */
final class ThirstMath {
	static final int FULL = 20;
	/** Below this you feel it: slower steps, slower work. */
	static final int WEAK = 6;
	/** At rest and comfortable, a full body lasts a bit longer than a Minecraft day. */
	private static final float SECONDS_PER_POINT = 72.0F;
	private static final float WORKING = 0.8F;
	private static final float OVERHEATED = 2.0F;
	private static final float ASLEEP = 0.4F;

	private ThirstMath() {
	}

	/**
	 * @param warmth of the body, from -1 to 1. Only heat makes you sweat
	 * @param effort 0 at rest, 1 for running and hard work
	 */
	static float loss(final float seconds, final float warmth, final float effort, final boolean slept) {
		return seconds / SECONDS_PER_POINT * (1.0F + WORKING * effort) * (1.0F + OVERHEATED * Math.max(0.0F, warmth)) * (slept ? ASLEEP : 1.0F);
	}
}
