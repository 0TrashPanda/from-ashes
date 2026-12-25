package dev.trashpanda.fromashes.weather;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonTime;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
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
			List<Double> longest = new ArrayList<>();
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

	private static Watched year(final float moisture, final int z) {
		double[] sums = new double[6];
		for (int season = 0; season < 4; season++) {
			Watched w = Watched.of(moisture, z, season);
			sums[0] += w.rain / 4;
			sums[1] += w.thunder / 4;
			sums[2] += w.cover / 4;
			sums[3] += w.spell / 4;
			sums[4] = Math.max(sums[4], w.longest);
			sums[5] += w.mist / 4;
		}

		return new Watched(sums[0], sums[1], sums[2], sums[3], sums[4], sums[5]);
	}

	@Test
	void everyClimateHasItsOwnWeather() {
		Watched desert = year(DESERT, HOT);
		Watched savanna = year(SAVANNA, 6_000);
		Watched green = year(GREEN, 0);
		Watched forest = year(0.7F, 0);
		Watched jungle = year(JUNGLE, HOT);
		Watched cold = year(GREEN, COLD);
		for (Watched climate : List.of(desert, savanna, green, forest, jungle, cold)) {
			System.out.println(climate);
		}

		assertTrue(desert.rain < 0.01, "a wet desert: " + desert);
		assertTrue(savanna.rain > desert.rain && savanna.rain < green.rain, "savanna: " + savanna);
		assertTrue(green.rain > 0.04 && green.rain < 0.15, "green land: " + green);
		assertTrue(forest.rain > green.rain && forest.rain < 0.25, "forest: " + forest);
		// A short shower nearly every day.
		assertTrue(jungle.rain * 20 / jungle.spell > 0.6 && jungle.spell < 6, "jungle: " + jungle);
		assertTrue(jungle.thunder > cold.thunder, "storms belong to the heat");
		assertTrue(cold.rain > 0.02, "cold land: " + cold);
	}

	@Test
	void summerHasShowersAndAutumnLongRain() {
		Watched summer = Watched.of(GREEN, 0, 1);
		Watched autumn = Watched.of(GREEN, 0, 2);
		Watched winter = Watched.of(GREEN, 0, 3);
		assertTrue(summer.spell < autumn.spell, summer + " against " + autumn);
		assertTrue(summer.rain < autumn.rain, summer + " against " + autumn);
		assertTrue(summer.thunder > winter.thunder, summer + " against " + winter);
	}

	/** Many threads ask in their own order and get what one thread got. */
	@Test
	void theSameSeedMakesTheSameSkyOnAnyThread() {
		RainLand land = flat(GREEN);
		WeatherPattern server = new WeatherPattern(42, HOT_TO_COLD);
		WeatherPattern player = new WeatherPattern(42, HOT_TO_COLD);
		float[] one = new float[20_000];
		float[] other = new float[20_000];
		for (int i = 0; i < one.length; i++) {
			one[i] = sample(server, land, i);
		}

		IntStream.range(0, other.length).map(i -> other.length - 1 - i).parallel().forEach(i -> other[i] = sample(player, land, i));
		assertArrayEquals(one, other);
		float[] elsewhere = new float[one.length];
		WeatherPattern stranger = new WeatherPattern(43, HOT_TO_COLD);
		for (int i = 0; i < elsewhere.length; i++) {
			elsewhere[i] = sample(stranger, land, i);
		}

		assertTrue(!Arrays.equals(one, elsewhere), "every world has the same weather");
	}

	private static float sample(final WeatherPattern pattern, final RainLand land, final int i) {
		Sky sky = at(pattern, land, i * 37 % 9_001 - 4_500, i * 91 % 8_009 - 4_000, 100_000 + i % 50 * 4_000L);
		return sky.rain + sky.cover * 3 + sky.wind() * 7 + sky.mist * 11 + sky.thunder * 13;
	}

	/** Walking or waiting, the sky never changes with a jump. */
	@Test
	void everythingIsSoft() {
		WeatherPattern pattern = new WeatherPattern(7, HOT_TO_COLD);
		RainLand land = flat(0.7F);
		int wet = 0;
		for (int line = 0; line < 60; line++) {
			long time = 300_000 + line * 9_000L;
			Sky last = null;
			for (int x = -6_000; x < 6_000; x += 4) {
				Sky sky = at(pattern, land, x, line * 130, time);
				if (last != null) {
					assertTrue(Math.abs(sky.rain - last.rain) < 0.12F && Math.abs(sky.cover - last.cover) < 0.12F, "a hard edge at " + x + ", from " + last.rain + " to " + sky.rain);
				}

				wet += sky.rain > Sky.RAINS ? 1 : 0;
				last = sky;
			}

			last = null;
			for (int tick = 0; tick < 12_000; tick += 20) {
				Sky sky = at(pattern, land, 0, line * 130, time + tick);
				if (last != null) {
					assertTrue(Math.abs(sky.rain - last.rain) < 0.12F && Math.abs(sky.cover - last.cover) < 0.12F, "a jump in time from " + last.rain + " to " + sky.rain);
				}

				last = sky;
			}
		}

		assertTrue(wet > 0, "nothing was tested");
	}

	/** Rain is carried along: what falls here is found again downwind some minutes later, and not at the old place. */
	@Test
	void rainMovesWithTheWind() {
		int moved = 0;
		int seen = 0;
		RainLand land = flat(0.7F);
		for (int seed = 0; seed < 40; seed++) {
			WeatherPattern pattern = new WeatherPattern(seed, HOT_TO_COLD);
			for (long time = 0; time < 40L * DAY; time += 5_000) {
				Sky sky = at(pattern, land, 0, 0, time);
				if (sky.rain < 0.5F) {
					continue;
				}

				seen++;
				double length = Math.max(0.01, sky.wind());
				int later = 2_400;
				double way = 0.14 * later;
				float down = at(pattern, land, sky.windX / length * way, sky.windZ / length * way, time + later).rain;
				float up = at(pattern, land, -sky.windX / length * way, -sky.windZ / length * way, time + later).rain;
				moved += down > up ? 1 : down < up ? -1 : 0;
			}
		}

		assertTrue(seen > 100 && moved > seen * 0.3, moved + " of " + seen);
	}

	/** The wind blows from the west here, so rain falls on the western slope and the east stays drier. */
	@Test
	void mountainsCatchTheRain() {
		RainLand ridge = (x, z) -> RainLand.pack(70 + (int) (180 * Math.exp(-x * x / 6.0)), GREEN);
		double[] wet = new double[2];
		for (int seed = 0; seed < 30; seed++) {
			WeatherPattern pattern = new WeatherPattern(seed, HOT_TO_COLD);
			for (long time = 0; time < (long) YEAR; time += 3_000) {
				wet[0] += at(pattern, ridge, -500, 0, time).rain;
				wet[1] += at(pattern, ridge, 900, 0, time).rain;
			}
		}

		assertTrue(wet[0] > 1.5 * wet[1], "before the mountain " + wet[0] + ", behind it " + wet[1]);
	}

	/** Mist belongs to valleys at dawn. */
	@Test
	void mistLiesInValleysInTheMorning() {
		RainLand valley = (x, z) -> RainLand.pack(80 + Math.min(60, x * x * 12), 0.6F);
		int[] misty = new int[3];
		for (int seed = 0; seed < 20; seed++) {
			WeatherPattern pattern = new WeatherPattern(seed, HOT_TO_COLD);
			for (int day = 0; day < 48; day++) {
				misty[0] += at(pattern, valley, 128, 0, day * (long) DAY).mist > 0.35F ? 1 : 0;
				misty[1] += at(pattern, valley, 128, 0, day * (long) DAY + 8_000).mist > 0.35F ? 1 : 0;
				misty[2] += at(pattern, valley, 1_700, 0, day * (long) DAY).mist > 0.35F ? 1 : 0;
			}
		}

		assertTrue(misty[0] > 50 && misty[0] < 600, "mornings with mist: " + misty[0] + " of 960");
		assertEquals(0, misty[1], "mist at noon");
		assertTrue(misty[2] * 3 < misty[0], "mist on the hill: " + misty[2]);
	}

	/** Not a benchmark, only an alarm for when it becomes many times slower. */
	@Test
	void aLookIsCheap() {
		Sky sky = new Sky();
		WeatherPattern pattern = new WeatherPattern(5, HOT_TO_COLD);
		RainLand land = flat(GREEN);
		Random random = new Random(1);
		YearDay moment = moment(100_000);
		long start = 0;
		for (int i = 0; i < 400_000; i++) {
			start = i == 200_000 ? System.nanoTime() : start;
			pattern.at(random.nextInt(300), random.nextInt(300), 100_000 + i / 1000, moment, land, sky);
		}

		double nanos = (System.nanoTime() - start) / 200_000.0;
		System.out.printf("%.0f ns a look%n", nanos);
		assertTrue(nanos < 20_000, nanos + " ns");
	}
}
