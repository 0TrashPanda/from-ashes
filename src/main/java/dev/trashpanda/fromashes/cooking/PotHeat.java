package dev.trashpanda.fromashes.cooking;

/** How warm the inside of a pot is, in degrees Celsius, without the game. */
final class PotHeat {
	/** Water from the river, and a pot that nobody heated. */
	static final float COLD = 15.0F;
	private static final float BOILING = 100.0F;
	/** Too hot for a bare hand. */
	static final float SCALDS = 50.0F;
	/** Melted fat is solid below this. */
	static final float SETS = 38.0F;
	/** Degrees per tick over a fire: boiling in ten seconds. */
	private static final float WARMS = 0.5F;
	/** The part of the difference with the air that is lost per tick: from boiling to touchable in about a minute in mild weather. */
	private static final double COOLS = 0.00075;
	/** Fat has to set in every climate, so a pot never feels hotter air than this. */
	private static final float WARMEST_AIR = 30.0F;
	/** Embers under it hold the warmth. */
	private static final float OVER_EMBERS = 0.35F;

	private PotHeat() {
	}

	static float overFire(final float heat, final int ticks) {
		return Math.min(BOILING, heat + WARMS * ticks);
	}

	static float offTheFire(final float heat, final float air, final long ticks, final boolean embers) {
		float around = Math.min(WARMEST_AIR, air);
		return around + (heat - around) * (float) Math.exp(-COOLS * ticks * (embers ? OVER_EMBERS : 1.0F));
	}

	/** After cold water is poured in. */
	static float mixed(final float heat, final int amount, final int poured) {
		return (heat * amount + COLD * poured) / (amount + poured);
	}
}
