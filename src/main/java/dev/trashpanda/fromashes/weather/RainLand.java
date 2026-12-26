package dev.trashpanda.fromashes.weather;

/** The land as the weather sees it: how high it is and how wet its climate is, in soft shapes hundreds of blocks wide. */
public interface RainLand {
	int CELL = 256;
	int SEA = 63;
	/** For a place about which nothing is known yet: a green lowland. */
	int UNKNOWN = pack(SEA + 5, 0.45F);

	/** One cell, packed as {@link #pack} does it. May be asked from any thread. */
	int cell(int x, int z);

	static int pack(final int height, final float moisture) {
		return Math.clamp(height, 0, 0xFFFF) << 8 | Math.round(Math.clamp(moisture, 0.0F, 1.0F) * 255.0F);
	}

	/** The land without corners or edges: every point is a mix of the nine cells around it. */
	default void at(final double x, final double z, final Spot out) {
		double gridX = x / CELL;
		double gridZ = z / CELL;
		int cellX = (int) Math.floor(gridX);
		int cellZ = (int) Math.floor(gridZ);
		float inX = (float) (gridX - cellX);
		float inZ = (float) (gridZ - cellZ);
		float height = 0.0F;
		float moisture = 0.0F;
		for (int dz = -1; dz <= 1; dz++) {
			float weightZ = weight(dz, inZ);
			for (int dx = -1; dx <= 1; dx++) {
				float weight = weightZ * weight(dx, inX);
				int cell = this.cell(cellX + dx, cellZ + dz);
				height += weight * (cell >>> 8);
				moisture += weight * (cell & 0xFF);
			}
		}

		out.height = height;
		out.moisture = moisture / 255.0F;
	}

	/** A quadratic spline, which bends softly from one cell into the next. */
	private static float weight(final int cell, final float in) {
		return switch (cell) {
			case -1 -> 0.5F * (1.0F - in) * (1.0F - in);
			case 0 -> 0.5F + in * (1.0F - in);
			default -> 0.5F * in * in;
		};
	}

	final class Spot {
		public float height;
		public float moisture;
	}
}
