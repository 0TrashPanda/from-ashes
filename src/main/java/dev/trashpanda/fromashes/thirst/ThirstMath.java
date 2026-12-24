package dev.trashpanda.fromashes.thirst;

/** How fast a body dries out, without the game. */
final class ThirstMath {
	static final int FULL = 20;
	/** Below this you feel it: slower steps, slower work. */
	static final int WEAK = 6;
	/** At rest and comfortable, a full body lasts a bit longer than a Minecraft day. */
	private static final float SECONDS_PER_POINT = 72.0F;
	private static final float RUNNING = 1.8F;
	private static final float OVERHEATED = 2.0F;
	private static final float ASLEEP = 0.4F;

	private ThirstMath() {
	}

	/** @param warmth of the body, from -1 to 1. Only heat makes you sweat. */
	static float loss(final float seconds, final float warmth, final boolean running, final boolean slept) {
		return seconds / SECONDS_PER_POINT * (running ? RUNNING : 1.0F) * (1.0F + OVERHEATED * Math.max(0.0F, warmth)) * (slept ? ASLEEP : 1.0F);
	}
}
