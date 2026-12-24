package dev.trashpanda.fromashes.land;

/**
 * Side ridges and gullies that run down a slope, the way water carves them. Waves lie across the slope, and every finer set of waves
 * follows the slopes the coarser ones made, so gullies branch. After the erosion filter by Rune Skovbo Johansen, written from its description.
 */
final class Gullies {
	private final long seed;

	Gullies(final long worldSeed, final int salt) {
		this.seed = mix(worldSeed + salt * 0x9E3779B97F4A7C15L);
	}

	/** A wave that runs along (acrossX, acrossZ), a unit vector. Fills in its cosine and sine, both between -1 and 1. */
	void wave(final double x, final double z, final double acrossX, final double acrossZ, final double[] out) {
		int cellX = (int) Math.floor(x);
		int cellZ = (int) Math.floor(z);
		double fx = x - cellX;
		double fz = z - cellZ;
		double cos = 0.0;
		double sin = 0.0;
		for (int i = -1; i <= 2; i++) {
			for (int j = -1; j <= 2; j++) {
				long hash = mix(this.seed ^ (cellX + i) * 0x9E3779B97F4A7C15L ^ (cellZ + j) * 0x165667B19E3779F9L);
				double dx = fx - i - 0.25 + 0.5 * ((hash & 0xFFFF) / 65536.0) - 0.0;
				double dz = fz - j - 0.25 + 0.5 * ((hash >>> 16 & 0xFFFF) / 65536.0);
				double away = dx * dx + dz * dz;
				double near = 1.0 - away / 2.25;
				if (near <= 0.0) {
					continue;
				}

				double weight = near * near * near * near;
				double phase = (dx * acrossX + dz * acrossZ) * Math.PI * 2.0;
				cos += weight * cos(phase);
				sin += weight * cos(phase - Math.PI / 2.0);
			}
		}

		double length = Math.sqrt(cos * cos + sin * sin);
		// Where waves cancel out there is no gully, instead of a sharp seam.
		double scale = 1.0 / Math.max(length, 0.25);
		out[0] = cos * scale;
		out[1] = sin * scale;
	}

	/** Close enough, and much faster than Math.cos. */
	private static double cos(final double angle) {
		double turn = angle * (1.0 / (Math.PI * 2.0)) + 0.25;
		double t = turn - Math.floor(turn);
		double s = 16.0 * (t < 0.5 ? t * (0.5 - t) : (t - 0.5) * (t - 1.0));
		return s * (0.775 + 0.225 * Math.abs(s));
	}

	private static long mix(final long value) {
		long h = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
		return h ^ h >>> 31;
	}
}
