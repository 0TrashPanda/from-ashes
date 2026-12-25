package dev.trashpanda.fromashes.growing;

public final class GrowthMath {
	private static final float SLEEPS = 5.0F;
	private static final float FULL_SPEED = 13.0F;

	private GrowthMath() {
	}

	/** 0 asleep, 1 as fast as it gets. */
	public static float speed(final float celsius) {
		return Math.clamp((celsius - SLEEPS) / (FULL_SPEED - SLEEPS), 0.0F, 1.0F);
	}

	/** For a crop from the north. It starts in the cold, and stops in the heat. */
	static float speedOfHardy(final float celsius) {
		return Math.clamp(Math.min((celsius - 1.0F) / 8.0F, (30.0F - celsius) / 6.0F), 0.0F, 1.0F);
	}

	/** For a crop from the south. */
	static float speedOfHeatLoving(final float celsius) {
		return Math.clamp((celsius - 12.0F) / 8.0F, 0.0F, 1.0F);
	}

	/** How often the game would have looked at a block in that time, had someone been there. */
	public static int missedTicks(final long passed, final int randomTickSpeed, final int most) {
		return (int) Math.clamp(passed * randomTickSpeed / 4096L, 0L, most);
	}
}
