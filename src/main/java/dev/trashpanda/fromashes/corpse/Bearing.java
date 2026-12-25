package dev.trashpanda.fromashes.corpse;

/** Distance and direction in words. A day of walking is about 5000 blocks, and it is light for half of it. */
record Bearing(String distance, String direction) {
	private static final String[] DIRECTIONS = {"south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east"};
	static final int CLOSE = 16;

	static Bearing of(final double dx, final double dz) {
		double distance = Math.sqrt(dx * dx + dz * dz);
		String words = distance < 40.0 ? "stones_throw" : distance < 200.0 ? "short_walk" : distance < 800.0 ? "good_walk" : distance < 2_000.0 ? "long_walk"
			: distance < 4_500.0 ? "half_day" : "day";
		// 0 is south, like the player's own rotation.
		int eighth = Math.floorMod(Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45.0), 8);
		return new Bearing(words, DIRECTIONS[eighth]);
	}
}
