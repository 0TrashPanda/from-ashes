package dev.trashpanda.fromashes.client.weather;

import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * Where vanilla's clouds are. Their shapes come from noise that the wind carries, and how many there are from the weather below. Towards bad
 * weather they close up, hang lower, grow towers and take the colour of the grey sheet that WeatherSheets draws, until nobody can tell where
 * the one ends and the other begins.
 */
public final class CloudCells {
	private static final int CELL = 12;
	/** From white to as dark as the sheet is where it has closed. */
	private static final int TONES = 5;
	private static final float DARKEST = 0.76F;
	/** Cloud on top of cloud, each as high as vanilla's. */
	private static final int STOREYS = 3;
	public static final int LAYERS = TONES + STOREYS;
	private static final SimplexNoise SHAPES = new SimplexNoise(new LegacyRandomSource(51));
	private static final SimplexNoise FRINGES = new SimplexNoise(new LegacyRandomSource(52));

	private CloudCells() {
	}

	/** How bright the clouds of a layer are, compared to what vanilla would draw. */
	public static float shade(final int layer) {
		return layer < TONES ? 1.0F - (1.0F - DARKEST) * layer / (TONES - 1) : 0.94F + 0.03F * (layer - TONES);
	}

	/** How many blocks higher or lower than vanilla's. */
	public static float lift(final int layer) {
		return layer < TONES ? -0.8F * layer : 3.6F * (layer - TONES + 1);
	}

	/**
	 * One picture of clouds for each layer, or null for one without any.
	 *
	 * @param range     how far clouds are drawn, in chunks
	 * @param driftX    how far the wind has carried the clouds
	 * @param fromAbove whether the player looks down on them. Then nothing else hides the land under the rain
	 */
	static CloudRenderer.@Nullable TextureData[] around(final SkyMap map, final double x, final double z, final double driftX, final double driftZ, final int range, final double time,
		final float rainAround, final boolean fromAbove) {
		int half = Mth.ceil(range * 16 / (double) CELL) + 6;
		int size = half * 2;
		int west = Mth.floor((x - driftX) / CELL) - half;
		int north = Mth.floor((z - driftZ) / CELL) - half;
		byte[] tones = new byte[size * size];
		byte[] heights = new byte[size * size];
		Arrays.fill(tones, (byte) -1);
		SkyMap.Spot spot = new SkyMap.Spot();
		for (int j = 0; j < size; j++) {
			for (int i = 0; i < size; i++) {
				int cellX = west + i;
				int cellZ = north + j;
				map.at((cellX + 0.5) * CELL + driftX, (cellZ + 0.5) * CELL + driftZ, spot);
				// They melt into the sheet where it closes. Seen from above nothing else hides the land under the rain.
				float left = fromAbove ? 1.0F : 1.0F - FarSky.smooth((FarSky.sheet(spot.rain, spot.cover, rainAround) - 0.55F) / 0.43F);
				if (spot.cover <= 0.02F || left <= 0.0F) {
					continue;
				}

				double fringe = FRINGES.get(cellX / 3.7, cellZ / 3.2, time / 1_800.0);
				double shape = 0.62 * SHAPES.get(cellX / 11.0, cellZ / 8.0, time / 4_000.0) + 0.38 * fringe;
				// Most noise lies around the middle. This spreads it, so that a cover of a third fills a third.
				double rank = 0.5 + 0.5 * Math.tanh(shape * 2.1);
				if (rank >= (spot.cover * 1.08F - 0.04F) * left) {
					continue;
				}

				int at = Math.floorMod(cellZ, size) * size + Math.floorMod(cellX, size);
				float dark = (1.0F - Math.min(1.0F, FarSky.shade(spot) / FarSky.BOTTOM)) / (1.0F - DARKEST);
				tones[at] = (byte) Math.clamp(Math.round(dark * (TONES - 1) + 0.45 * fringe), 0, TONES - 1);
				double builds = FarSky.smooth((spot.cover - 0.45F) / 0.45F) * (0.4 + 0.6 * FarSky.smooth(spot.rain / 0.2F));
				heights[at] = (byte) (rank < 0.14 * builds ? 3 : rank < 0.3 * builds ? 2 : rank < 0.52 * builds ? 1 : 0);
			}
		}

		CloudRenderer.TextureData[] layers = new CloudRenderer.TextureData[LAYERS];
		for (int layer = 0; layer < LAYERS; layer++) {
			boolean storey = layer >= TONES;
			byte[] values = storey ? heights : tones;
			int wanted = storey ? layer - TONES + 1 : layer;
			long[] cells = null;
			for (int j = 0; j < size; j++) {
				for (int i = 0; i < size; i++) {
					if (in(values, size, i, j, wanted, storey)) {
						cells = cells == null ? new long[size * size] : cells;
						cells[j * size + i] = 0xFFFFFFFFL << 4 | (in(values, size, i, j - 1, wanted, storey) ? 0 : 8) | (in(values, size, i + 1, j, wanted, storey) ? 0 : 4)
							| (in(values, size, i, j + 1, wanted, storey) ? 0 : 2) | (in(values, size, i - 1, j, wanted, storey) ? 0 : 1);
					}
				}
			}

			// The first one stands in for vanilla's own, so it has to be there.
			layers[layer] = cells != null ? new CloudRenderer.TextureData(cells, size, size) : layer == 0 ? new CloudRenderer.TextureData(new long[size * size], size, size) : null;
		}

		return layers;
	}

	private static boolean in(final byte[] values, final int size, final int i, final int j, final int wanted, final boolean orMore) {
		byte value = values[(j < 0 ? j + size : j >= size ? j - size : j) * size + (i < 0 ? i + size : i >= size ? i - size : i)];
		return orMore ? value >= wanted : value == wanted;
	}
}
