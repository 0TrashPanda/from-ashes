package dev.trashpanda.fromashes.kiln;

/**
 * The fire in a kiln, without the game. Wood gets hot enough for clay. Copper only melts over charcoal, with air blown into it.
 *
 * @param heat     in degrees Celsius
 * @param wood     ticks of wood left
 * @param charcoal ticks of charcoal left, which burns first
 * @param air      0 to 1, how much is being blown in
 */
public record KilnFire(float heat, int wood, int charcoal, float air) {
	static final int STEP = 20;
	static final int MOST_FUEL = 16_000;
	/** What one log or one piece of charcoal lasts. */
	static final int PIECE = 2_400;
	static final float COLD = 20.0F;
	public static final int CLAY_HARDENS = 650;
	/** A good wood fire, but it has to get as hot as it can. */
	public static final int LIME_BURNS = 820;
	public static final int COPPER_MELTS = 1_085;
	private static final float WOOD_HEAT = 850.0F;
	private static final float CHARCOAL_HEAT = 1_000.0F;
	private static final float AIR_ON_WOOD = 100.0F;
	private static final float AIR_ON_CHARCOAL = 250.0F;
	private static final float WARMS = 0.02F;
	private static final float COOLS = 0.008F;
	/** Fifteen seconds until the last breath is used up. */
	private static final float AIR_FADES = 1.0F / 15.0F;
	private static final float PUFF = 0.15F;

	static final KilnFire OUT = new KilnFire(COLD, 0, 0, 0.0F);

	public int fuel() {
		return this.wood + this.charcoal;
	}

	boolean hasRoom() {
		return this.fuel() + PIECE / 2 <= MOST_FUEL;
	}

	KilnFire fed(final boolean withCharcoal) {
		return withCharcoal ? new KilnFire(this.heat, this.wood, this.charcoal + PIECE, this.air) : new KilnFire(this.heat, this.wood + PIECE, this.charcoal, this.air);
	}

	KilnFire blown() {
		return new KilnFire(this.heat, this.wood, this.charcoal, Math.min(1.0F, this.air + PUFF));
	}

	/** One second later. */
	KilnFire after(final boolean lit) {
		boolean burns = lit && this.fuel() > 0;
		boolean coals = this.charcoal > 0;
		float target = !burns ? COLD : coals ? CHARCOAL_HEAT + AIR_ON_CHARCOAL * this.air : WOOD_HEAT + AIR_ON_WOOD * this.air;
		float next = this.heat + (target - this.heat) * (target > this.heat ? WARMS : COOLS);
		int burnt = burns ? Math.round(STEP * (1.0F + this.air)) : 0;
		return new KilnFire(next, coals ? this.wood : Math.max(0, this.wood - burnt), Math.max(0, this.charcoal - burnt), Math.max(0.0F, this.air - AIR_FADES));
	}
}
