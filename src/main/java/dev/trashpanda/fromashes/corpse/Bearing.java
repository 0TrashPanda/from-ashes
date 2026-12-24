package dev.trashpanda.fromashes.corpse;

/** Distance and direction in words, about as exact as a person would say it. */
record Bearing(int blocks, String direction) {
	private static final String[] DIRECTIONS = {"south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east"};
	static final int CLOSE = 16;

	static Bearing of(final double dx, final double dz) {
		double distance = Math.sqrt(dx * dx + dz * dz);
		int step = distance < 100.0 ? 10 : distance < 1_000.0 ? 50 : 100;
		// 0 is south, like the player's own rotation.
		int eighth = Math.floorMod(Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45.0), 8);
		return new Bearing((int) Math.round(distance / step) * step, DIRECTIONS[eighth]);
	}
}
