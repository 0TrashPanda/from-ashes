package dev.trashpanda.fromashes.client.weather;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a player sees from below: large soft patches, and no checkerboard. */
class CloudBodyTest {
	private static final int BOX = 12;

	/** A small round shower under a half closed sky, with an edge as steep as they get. */
	private static SkyMap shower(final double radius) {
		return new SkyMap((x, z, sky) -> {
			float inside = FarSky.smooth((float) ((radius + 90.0 - Math.hypot(x, z)) / 180.0));
			sky.cover = 0.4F + 0.6F * inside;
			sky.rain = 0.8F * inside;
		}, (x, z) -> 70.0F, 0.0, 0.0);
	}

	private static CloudBody.Box box(final SkyMap map, final double x, final double z, final double time) {
		SkyMap.Spot spot = new SkyMap.Spot();
		SkyMap.Spot beside = new SkyMap.Spot();
		SkyMap.Spot shade = new SkyMap.Spot();
		map.at(x, z, spot);
		CloudBody.bent(map, x, z, 0.0, 0.0, beside);
		CloudBody.bentGently(map, x, z, 0.0, 0.0, shade);
		CloudBody.Box box = new CloudBody.Box();
		CloudBody.shape(spot, beside, shade, x, z, BOX, time, box);
		return box;
	}

	@Test
	void darkAndLightFlowIntoEachOther() {
		for (double radius : new double[]{150.0, 300.0, 600.0}) {
			SkyMap map = shower(radius);
			for (int time = 0; time < 40_000; time += 10_000) {
				double sum = 0.0;
				int pairs = 0;
				int large = 0;
				float darkest = 1.0F;
				float brightest = 0.0F;
				for (int x = -780; x < 780; x += BOX) {
					for (int z = -780; z < 780; z += BOX) {
						CloudBody.Box here = box(map, x, z, time);
						if (!here.isThere()) {
							continue;
						}

						darkest = Math.min(darkest, here.under);
						brightest = Math.max(brightest, here.under);
						for (CloudBody.Box next : new CloudBody.Box[]{box(map, x + BOX, z, time), box(map, x, z + BOX, time)}) {
							if (next.isThere()) {
								float step = Math.abs(next.under - here.under);
								assertTrue(step < 0.12F, "a step of " + step + " at " + x + " " + z + " in a shower of " + radius);
								sum += step;
								large += step > 0.07F ? 1 : 0;
								pairs++;
							}
						}
					}
				}

				assertTrue(sum / pairs < 0.012, "steps of " + sum / pairs + " between boxes in a shower of " + radius);
				assertTrue(large < pairs * 0.01, large + " large steps between " + pairs + " boxes in a shower of " + radius);
				assertTrue(brightest - darkest > 0.2F, "all the same grey in a shower of " + radius);
			}
		}
	}

	/** A round shower must not have a round dark spot. */
	@Test
	void theDarkPartIsNotRound() {
		SkyMap map = shower(300.0);
		for (int time = 0; time < 40_000; time += 10_000) {
			double nearest = 1_000.0;
			double farthest = 0.0;
			for (int side = 0; side < 24; side++) {
				double angle = side * Math.PI / 12;
				int out = 0;
				while (out < 900 && box(map, out * Math.cos(angle), out * Math.sin(angle), time).under < 0.5F) {
					out += BOX;
				}

				nearest = Math.min(nearest, out);
				farthest = Math.max(farthest, out);
			}

			assertTrue(farthest - nearest > 100.0, "the dark part ends between " + nearest + " and " + farthest + " to all sides");
		}
	}
}
