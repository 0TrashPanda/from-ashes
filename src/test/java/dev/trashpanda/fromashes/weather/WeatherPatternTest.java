package dev.trashpanda.fromashes.weather;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonTime;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeatherPatternTest {
	private static final int DAY = SeasonTime.TICKS_PER_DAY;
	private static final int YEAR = 48 * DAY;
	private static final int HOT_TO_COLD = 20_000;
	private static final int HOT = 10_000;
	private static final int COLD = -10_000;

	private static final float DESERT = 0.0F;
	private static final float SAVANNA = 0.2F;
	private static final float GREEN = 0.45F;
	private static final float JUNGLE = 0.95F;

	private static RainLand flat(final float moisture) {
		int cell = RainLand.pack(70, moisture);
		return (x, z) -> cell;
	}

	private static YearDay moment(final long clock) {
		return YearDay.of(SeasonTime.at(clock, 12, Season.SPRING), clock);
	}

	private static Sky at(final WeatherPattern pattern, final RainLand land, final double x, final double z, final long time) {
		Sky sky = new Sky();
		pattern.at(x, z, time, moment(time), land, sky);
		return sky;
	}

	/** What happens at places far apart, looked at every half minute through one season of several years. */
	private record Watched(double rain, double thunder, double cover, double spell, double longest, double mist) {
		static Watched of(final float moisture, final int z, final int season) {
			double[] sums = new double[7];
			List<Double> longest = new java.util.ArrayList<>();
			for (int place = 0; place < 40; place++) {
				WeatherPattern pattern = new WeatherPattern(place / 4, HOT_TO_COLD);
				RainLand land = flat(moisture);
				int step = 600;
				int spell = 0;
				int most = 0;
				for (long time = season * 12L * DAY; time < (season + 1) * 12L * DAY; time += step) {
					Sky sky = at(pattern, land, (place % 4) * 9_000.0, z, time + (place / 8) * (long) YEAR);
					sums[0]++;
					sums[2] += sky.cover;
					sums[6] += sky.mist > 0.35F ? 1 : 0;
					sums[3] += sky.thunder > Sky.THUNDERS ? 1 : 0;
					if (sky.rain > Sky.RAINS) {
						sums[1]++;
						sums[5] += spell == 0 ? 1 : 0;
						spell += step;
						most = Math.max(most, spell);
					} else {
						spell = 0;
					}
				}

				longest.add((double) most);
			}

			return new Watched(sums[1] / sums[0], sums[3] / sums[0], sums[2] / sums[0], sums[1] * 600 / 1200.0 / Math.max(1.0, sums[5]),
				longest.stream().mapToDouble(d -> d / 1200.0).max().orElse(0.0), sums[6] / sums[0]);
		}
	}

	@Test
	void climates() {
		for (Object[] climate : new Object[][]{{"desert", DESERT, HOT}, {"savanna", SAVANNA, 6_000}, {"green", GREEN, 0}, {"forest", 0.7F, 0}, {"jungle", JUNGLE, HOT}, {"cold", GREEN, COLD}}) {
			for (int season = 0; season < 4; season++) {
				Watched w = Watched.of((Float) climate[1], (Integer) climate[2], season);
				System.out.printf("%s %s rain %.1f%% thunder %.1f%% cover %.2f mist %.1f%% spell %.1f min longest %.0f min, spells a day %.1f%n", climate[0], Season.values()[season], w.rain * 100, w.thunder * 100, w.cover, w.mist * 100,
					w.spell, w.longest, w.rain * 20.0 / w.spell);
			}
		}

		long start = System.nanoTime();
		Sky sky = new Sky();
		for (int round = 0; round < 3; round++) {
			start = System.nanoTime();
			WeatherPattern pattern = new WeatherPattern(5, HOT_TO_COLD);
			RainLand land = flat(GREEN);
			Random random = new Random(1);
			YearDay moment = moment(100_000);
			for (int i = 0; i < 1_000_000; i++) {
				pattern.at(random.nextInt(300), random.nextInt(300), 100_000 + i / 1000, moment, land, sky);
			}
			System.out.printf("%.0f ns a look%n", (System.nanoTime() - start) / 1e6);
			start = System.nanoTime();
			for (int i = 0; i < 2_000; i++) {
				pattern.at(i * 2000, 0, 100_000, moment, land, sky);
			}
			System.out.printf("%.0f us a new tile%n", (System.nanoTime() - start) / 2e6);
		}
	}
}
