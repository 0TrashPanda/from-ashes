package dev.trashpanda.fromashes.weather;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonTime;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CloudHeightTest {
	private static final int DAY = SeasonTime.TICKS_PER_DAY;
	private static final int YEAR = 48 * DAY;
	/** Everything in between, the sea and high mountains included, but with no jump of its own. */
	private static final RainLand LAND = (x, z) -> RainLand.pack(63 + (int) (90.0 * (1.0 + Math.sin(x * 0.7) * Math.cos(z * 0.5))), 0.5F + 0.45F * (float) Math.sin(x * 0.3 + z * 0.2));

	private static RainLand flat(final int height, final float moisture) {
		int cell = RainLand.pack(height, moisture);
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

	/** The mean over many places and days, at one time of the day. */
	private static double usual(final RainLand land, final int season, final int hour) {
		double sum = 0.0;
		WeatherPattern pattern = new WeatherPattern(5, 20_000);
		for (int i = 0; i < 400; i++) {
			sum += at(pattern, land, i * 3_700.0, 0.0, (season * 12L + i % 12) * DAY + (long) (i / 12) * YEAR + hour).fairBase;
		}

		return sum / 400;
	}

	@Test
	void highestOnDryAfternoonsAndLowestOverWetColdLand() {
		double usual = usual(flat(70, 0.45F), 1, 5_000);
		assertTrue(usual(flat(70, 0.05F), 1, 5_000) > usual + 10, "dry land has to have high clouds");
		assertTrue(usual(flat(70, 0.95F), 1, 5_000) < usual - 10, "wet land has to have low clouds");
		assertTrue(usual(flat(70, 0.45F), 3, 5_000) < usual - 10, "winter has to have low clouds");
		assertTrue(usual(flat(70, 0.45F), 1, 9_000) > usual(flat(70, 0.45F), 1, 0) + 10, "clouds have to rise until the afternoon");
		assertTrue(usual(flat(250, 0.45F), 1, 5_000) > usual + 50, "clouds have to rise over high land");
	}

	@Test
	void farAboveTheLandButBelowTheSummits() {
		for (int height = 63; height <= 180; height += 10) {
			assertTrue(usual(flat(height, 0.95F), 3, 0) > height + 90, "clouds on the ground at " + height);
		}

		Sky sky = at(new WeatherPattern(5, 20_000), flat(425, 0.5F), 0.0, 0.0, 9_000);
		assertTrue(sky.fairBase < 425, "even the highest land is below the clouds");
	}

	/** Neither a step over the land nor a jump in time, for the underside, the top and what still falls at a height. */
	@Test
	void smoothOverTheLandAndInTime() {
		Random random = new Random(3);
		for (int i = 0; i < 20_000; i++) {
			WeatherPattern pattern = new WeatherPattern(i / 1_000, 20_000);
			double x = random.nextDouble(-20_000, 20_000);
			double z = random.nextDouble(-20_000, 20_000);
			long time = random.nextLong(3L * YEAR);
			Sky here = at(pattern, LAND, x, z, time);
			Sky beside = at(pattern, LAND, x + 1.0, z, time);
			Sky later = at(pattern, LAND, x, z, time + 1);
			assertEquals(here.fairBase, beside.fairBase, 0.8F, "a step in the height of white clouds");
			assertEquals(here.cloudBase(), beside.cloudBase(), 1.0F, "a step in the underside");
			// The wall of a storm is 250 blocks high and steep, but still a slope.
			assertEquals(here.cloudTop(), beside.cloudTop(), 6.0F, "a step in the top");
			assertEquals(here.fairBase, later.fairBase, 0.3F, "a jump in the height of white clouds");
			assertEquals(here.cloudBase(), later.cloudBase(), 0.5F, "a jump in the underside");
			assertEquals(here.cloudTop(), later.cloudTop(), 3.0F, "a jump in the top");
			double y = here.cloudBase() + random.nextDouble(0.0, 80.0);
			assertEquals(here.falls(y), beside.falls(y), 0.12F, "a border in the rain");
			assertEquals(here.rain * here.falls(y), here.rain * here.falls(y + 1.0), 0.1F, "a border in the rain from below to above");
		}
	}

	@Test
	void allOfTheRainBelowAndNoneAbove() {
		Random random = new Random(4);
		for (int i = 0; i < 50_000; i++) {
			Sky sky = at(new WeatherPattern(i / 5_000, 20_000), LAND, random.nextDouble(-20_000, 20_000), random.nextDouble(-20_000, 20_000), random.nextLong(3L * YEAR));
			assertTrue(sky.cloudBase() >= CloudHeight.LOWEST, "lower than the lowest: " + sky.cloudBase());
			assertTrue(sky.cloudTop() > sky.cloudBase(), "no cloud between its ends");
			assertEquals(1.0F, sky.falls(sky.cloudBase()), "rain has to fall out of the cloud");
			assertEquals(1.0F, sky.falls(-60.0), "rain has to reach the ground");
			assertEquals(0.0F, sky.falls(sky.cloudBase() + CloudHeight.LOWEST_TOP * (sky.cloudTop() - sky.cloudBase())), "no rain above the lowest top");
			assertEquals(0.0F, sky.falls(500.0), "no rain above the world");
		}
	}

	@Test
	void rainCloudsAreThick() {
		assertTrue(CloudHeight.thickness(0.4F, 0.0F, 0.0F) < 15.0F, "white clouds are heavy");
		assertTrue(CloudHeight.thickness(1.0F, 0.5F, 0.0F) > 90.0F, "a rain cloud is thin");
		assertTrue(CloudHeight.thickness(1.0F, 0.9F, 1.0F) > CloudHeight.thickness(1.0F, 0.9F, 0.0F) + 80.0F, "a thunderstorm does not tower");
	}
}
