package dev.trashpanda.fromashes.land;

/** Smooth simplex noise, which shows no squares, between about -1 and 1. Depends only on its seed. */
final class SlopeNoise {
	private static final double SKEW = 0.5 * (Math.sqrt(3.0) - 1.0);
	private static final double UNSKEW = (3.0 - Math.sqrt(3.0)) / 6.0;
	private static final int DIRECTIONS = 32;
	private static final double[] COS = new double[DIRECTIONS];
	private static final double[] SIN = new double[DIRECTIONS];

	static {
		for (int i = 0; i < DIRECTIONS; i++) {
			COS[i] = Math.cos(Math.PI * 2.0 * i / DIRECTIONS);
			SIN[i] = Math.sin(Math.PI * 2.0 * i / DIRECTIONS);
		}
	}

	private final long seed;

	SlopeNoise(final long worldSeed, final int salt) {
		this.seed = mix(worldSeed + salt * 0x9E3779B97F4A7C15L);
	}

	/** Positions are in units of one feature. */
	double value(final double x, final double z) {
		double skew = (x + z) * SKEW;
		int i = floor(x + skew);
		int j = floor(z + skew);
		double unskew = (i + j) * UNSKEW;
		double x0 = x - (i - unskew);
		double z0 = z - (j - unskew);
		int right = x0 > z0 ? 1 : 0;
		double value = this.corner(i, j, x0, z0)
			+ this.corner(i + right, j + 1 - right, x0 - right + UNSKEW, z0 - (1 - right) + UNSKEW)
			+ this.corner(i + 1, j + 1, x0 - 1.0 + 2.0 * UNSKEW, z0 - 1.0 + 2.0 * UNSKEW);
		return 70.0 * value;
	}

	private double corner(final int i, final int j, final double x, final double z) {
		double t = 0.5 - x * x - z * z;
		if (t <= 0.0) {
			return 0.0;
		}

		int direction = (int) (mix(this.seed ^ i * 0x9E3779B97F4A7C15L ^ j * 0x165667B19E3779F9L) >>> 59);
		double gx = COS[direction];
		double gz = SIN[direction];
		double dot = gx * x + gz * z;
		double t2 = t * t;
		double t4 = t2 * t2;
		return t4 * dot;
	}

	private static long mix(final long value) {
		long h = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
		return h ^ h >>> 31;
	}

	private static int floor(final double value) {
		int i = (int) value;
		return value < i ? i - 1 : i;
	}
}
