package dev.trashpanda.fromashes.land;

/**
 * Finds where a new world starts: on low, dry ground a short walk from a river, with land around it and no high mountains right next to
 * it. Vanilla's own search looks every 512 blocks and steps over rivers. Does not touch Minecraft.
 */
final class LandStart {
	private static final int APART = 48;
	private static final int[] REACH = {2_500, 6_000};
	/** Between these distances from the water, and so much land has to drain into it, or it is just a brook. */
	private static final double[] TO_THE_RIVER = {30.0, 120.0};
	private static final double RIVER = 1.0E6;
	private static final int AROUND = 260;

	private LandStart() {
	}

	/** The x and z of the best place that is not too far from the middle of the world. */
	static int[] find(final Land land) {
		int[] best = {0, 0};
		double bestScore = Double.NEGATIVE_INFINITY;
		for (int reach : REACH) {
			for (int x = -reach; x <= reach; x += APART) {
				for (int z = -reach; z <= reach; z += APART) {
					double score = score(land, x, z);
					if (score > bestScore) {
						bestScore = score;
						best = new int[]{x, z};
					}
				}
			}

			if (bestScore > 0.0) {
				break;
			}
		}

		return best;
	}

	/** Above 0 where there is a river, and at most 2. */
	static double score(final Land land, final int x, final int z) {
		Land.Place here = land.at(x, z);
		double above = here.height - Land.SEA;
		if (above < 3.0 || above > 25.0 || here.river > 0.0) {
			return Double.NEGATIVE_INFINITY;
		}

		double river = here.water != null && here.water.edge > TO_THE_RIVER[0] && here.water.edge < TO_THE_RIVER[1] ? 0.5 + 0.5 * Land.ramp(here.water.catchment, 0.0, RIVER) : 0.0;
		int ground = 0;
		double highest = 0.0;
		for (int i = 0; i < 8; i++) {
			double angle = Math.PI * i / 4.0;
			double height = land.at(x + (int) (AROUND * Math.cos(angle)), z + (int) (AROUND * Math.sin(angle))).height - Land.SEA;
			ground += height > 0.0 ? 1 : 0;
			highest = Math.max(highest, height);
		}

		// Further north and south the climate is another one, so that counts more than going east or west.
		double far = Math.hypot(x, 2.0 * z) / 12_000.0;
		return 2.0 * river - 1.0 + 0.5 * ground / 8.0 - Land.ramp(highest, 50.0, 120.0) - far;
	}
}
