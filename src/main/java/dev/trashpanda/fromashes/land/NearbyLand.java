package dev.trashpanda.fromashes.land;

/** Remembers the places a thread looked at last, because world generation asks for several numbers about each of them. Safe for any number of threads. */
final class NearbyLand {
	private static final int PLACES = 1 << 11;
	private static NearbyLand latest;

	private final long seed;
	private final double size;
	private final boolean rivers;
	private final Land land;
	private final ThreadLocal<Memory> memory = ThreadLocal.withInitial(Memory::new);

	private NearbyLand(final long seed, final double size, final boolean rivers) {
		this.seed = seed;
		this.size = size;
		this.rivers = rivers;
		this.land = new Land(seed, size, 1.0, rivers);
	}

	/** All functions of a world share one, so that they share what they remember. */
	static synchronized NearbyLand of(final long seed, final double size, final boolean rivers) {
		if (latest == null || latest.seed != seed || latest.size != size || latest.rivers != rivers) {
			latest = new NearbyLand(seed, size, rivers);
		}

		return latest;
	}

	Land land() {
		return this.land;
	}

	Land.Place at(final int x, final int z) {
		Memory memory = this.memory.get();
		int slot = (x >> 2) * 31 + (z >> 2) * 1009 + (x & 3) * 7 + (z & 3) * 13 & PLACES - 1;
		long key = (long) x << 32 | z & 0xFFFFFFFFL;
		Land.Place place = memory.places[slot];
		if (place == null || memory.keys[slot] != key) {
			place = this.land.at(x, z);
			memory.places[slot] = place;
			memory.keys[slot] = key;
		}

		return place;
	}

	private static final class Memory {
		private final long[] keys = new long[PLACES];
		private final Land.Place[] places = new Land.Place[PLACES];
	}
}
