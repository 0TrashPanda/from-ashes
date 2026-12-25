package dev.trashpanda.fromashes.client.weather;

import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/** Where vanilla's clouds are. Their shapes come from noise that the wind carries, and how many there are from the weather below. */
final class CloudCells {
	private static final int CELL = 12;
	private static final SimplexNoise SHAPES = new SimplexNoise(new LegacyRandomSource(51));
	private static final SimplexNoise FRINGES = new SimplexNoise(new LegacyRandomSource(52));

	private CloudCells() {
	}

	/**
	 * @param range  how far clouds are drawn, in chunks
	 * @param driftX how far the wind has carried the clouds
	 */
	static CloudRenderer.TextureData around(final SkyMap map, final double x, final double z, final double driftX, final double driftZ, final int range, final double time,
		final float rainAround) {
		int half = Mth.ceil(range * 16 / (double) CELL) + 6;
		int size = half * 2;
		int west = Mth.floor((x - driftX) / CELL) - half;
		int north = Mth.floor((z - driftZ) / CELL) - half;
		boolean[] filled = new boolean[size * size];
		SkyMap.Spot spot = new SkyMap.Spot();
		for (int j = 0; j < size; j++) {
			for (int i = 0; i < size; i++) {
				int cellX = west + i;
				int cellZ = north + j;
				spot.cover = spot.rain = 0.0F;
				map.add((cellX + 0.5) * CELL + driftX, (cellZ + 0.5) * CELL + driftZ, 1.0F, spot);
				if (spot.cover <= 0.02F) {
					continue;
				}

				double shape = 0.62 * SHAPES.get(cellX / 11.0, cellZ / 8.0, time / 4_000.0) + 0.38 * FRINGES.get(cellX / 3.7, cellZ / 3.2, time / 1_800.0);
				// Most noise lies around the middle. This spreads it, so that a cover of a third fills a third.
				double rank = 0.5 + 0.5 * Math.tanh(shape * 2.1);
				// The rain cloud is drawn as one soft sheet, see WeatherSheets.
				filled[Math.floorMod(cellZ, size) * size + Math.floorMod(cellX, size)] = rank < (spot.cover * 1.08F - 0.04F) * (1.0F - 1.1F * FarSky.sheet(spot.rain, spot.cover, rainAround));
			}
		}

		long[] cells = new long[size * size];
		for (int j = 0; j < size; j++) {
			for (int i = 0; i < size; i++) {
				if (filled[j * size + i]) {
					cells[j * size + i] = 0xFFFFFFFFL << 4 | (empty(filled, size, i, j - 1) ? 8 : 0) | (empty(filled, size, i + 1, j) ? 4 : 0)
						| (empty(filled, size, i, j + 1) ? 2 : 0) | (empty(filled, size, i - 1, j) ? 1 : 0);
				}
			}
		}

		return new CloudRenderer.TextureData(cells, size, size);
	}

	private static boolean empty(final boolean[] filled, final int size, final int i, final int j) {
		return !filled[Math.floorMod(j, size) * size + Math.floorMod(i, size)];
	}
}
