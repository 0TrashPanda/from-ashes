package dev.trashpanda.fromashes.geology;

/** Small, fast smooth noise between -1 and 1 that depends only on its seed. */
final class LatticeNoise {
	private final long seed;
	private final float frequencyXZ;
	private final float frequencyY;

	/** @param sizeXZ rough size in blocks of one feature */
	LatticeNoise(final long worldSeed, final int salt, final float sizeXZ, final float sizeY) {
		this.seed = mix(worldSeed + salt * 0x9E3779B97F4A7C15L);
		this.frequencyXZ = 1.0F / sizeXZ;
		this.frequencyY = 1.0F / sizeY;
	}

	LatticeNoise(final long worldSeed, final int salt, final float size) {
		this(worldSeed, salt, size, size);
	}

	float sample(final int x, final int z) {
		float fx = x * this.frequencyXZ;
		float fz = z * this.frequencyXZ;
		int ix = floor(fx);
		int iz = floor(fz);
		return this.plane(ix, 0, iz, smooth(fx - ix), smooth(fz - iz));
	}

	float sample(final int x, final int y, final int z) {
		float fx = x * this.frequencyXZ;
		float fy = y * this.frequencyY;
		float fz = z * this.frequencyXZ;
		int ix = floor(fx);
		int iy = floor(fy);
		int iz = floor(fz);
		float tx = smooth(fx - ix);
		float tz = smooth(fz - iz);
		return lerp(smooth(fy - iy), this.plane(ix, iy, iz, tx, tz), this.plane(ix, iy + 1, iz, tx, tz));
	}

	/** The same noise at one place, for looking at many heights in a row. */
	Line line(final int x, final int z) {
		return new Line(x, z);
	}

	/** Remembers the last two layers of the grid, because the next height mostly lies between the same ones. Not for more than one thread. */
	final class Line {
		private final int ix;
		private final int iz;
		private final float tx;
		private final float tz;
		private int below = Integer.MIN_VALUE;
		private float low;
		private float high;

		private Line(final int x, final int z) {
			float fx = x * LatticeNoise.this.frequencyXZ;
			float fz = z * LatticeNoise.this.frequencyXZ;
			this.ix = floor(fx);
			this.iz = floor(fz);
			this.tx = smooth(fx - this.ix);
			this.tz = smooth(fz - this.iz);
		}

		float sample(final int y) {
			float fy = y * LatticeNoise.this.frequencyY;
			int iy = floor(fy);
			if (iy != this.below) {
				this.high = iy == this.below - 1 ? this.low : this.layer(iy + 1);
				this.low = this.layer(iy);
				this.below = iy;
			}

			return lerp(smooth(fy - iy), this.low, this.high);
		}

		private float layer(final int iy) {
			return LatticeNoise.this.plane(this.ix, iy, this.iz, this.tx, this.tz);
		}
	}

	private float plane(final int x, final int y, final int z, final float tx, final float tz) {
		return lerp(tz,
			lerp(tx, this.corner(x, y, z), this.corner(x + 1, y, z)),
			lerp(tx, this.corner(x, y, z + 1), this.corner(x + 1, y, z + 1))
		);
	}

	private float corner(final int x, final int y, final int z) {
		long hash = mix(this.seed ^ x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L);
		return (hash >> 40) * (1.0F / (1 << 23));
	}

	private static long mix(final long value) {
		long h = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
		return h ^ h >>> 31;
	}

	private static int floor(final float value) {
		int i = (int) value;
		return value < i ? i - 1 : i;
	}

	private static float smooth(final float t) {
		return t * t * (3.0F - 2.0F * t);
	}

	private static float lerp(final float t, final float a, final float b) {
		return a + t * (b - a);
	}
}
