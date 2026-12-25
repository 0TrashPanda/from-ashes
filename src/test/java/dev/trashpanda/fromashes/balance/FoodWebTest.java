package dev.trashpanda.fromashes.balance;

import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FoodWebTest {
	private static final List<String> KINDS = List.of("deer", "hare", "wolf");
	private static final BiPredicate<String, String> EATS = (hunter, other) -> hunter.equals("wolf") && !other.equals("wolf");

	private static Map<String, Double> after(final Map<String, Double> stock, final double around, final double days) {
		return FoodWeb.after(stock, KINDS, EATS, kind -> around, days);
	}

	@Test
	void undisturbedLandStaysAsItIs() {
		after(Map.of(), 1.0, 90.0).forEach((kind, stock) -> assertEquals(1.0, stock, 1.0E-9, kind));
	}

	@Test
	void anEmptyPlaceFillsUpInAFewSeasons() {
		Map<String, Double> empty = Map.of("deer", FoodWeb.FEWEST);
		double season = after(empty, 1.0, 12.0).get("deer");
		assertTrue(season > 0.3 && season < 0.7, "after a season: " + season);
		assertTrue(after(empty, 1.0, 36.0).get("deer") > 0.95, "it does not come back");
	}

	@Test
	void itTakesLongerWhenTheLandAroundIsEmptyToo() {
		Map<String, Double> empty = Map.of("deer", FoodWeb.FEWEST);
		double alone = after(empty, FoodWeb.FEWEST, 24.0).get("deer");
		assertTrue(alone > FoodWeb.FEWEST && alone < 0.4 * after(empty, 1.0, 24.0).get("deer"), "alone: " + alone);
	}

	@Test
	void withoutWolvesThereIsMorePrey() {
		Map<String, Double> now = after(Map.of("wolf", FoodWeb.FEWEST), 0.3, 12.0);
		assertTrue(now.get("deer") > 1.1 && now.get("hare") > 1.1, now.toString());
	}

	@Test
	void wolvesLeaveWhereThereIsNoPrey() {
		assertTrue(after(Map.of("deer", 0.1, "hare", 0.1), 0.1, 12.0).get("wolf") < 0.4);
	}

	@Test
	void everyKindLivesWithinAFewAreas() {
		for (int x = -40; x < 40; x += 4) {
			for (int z = -40; z < 40; z += 4) {
				int herds = 0;
				for (int area = 0; area < 16; area++) {
					herds += Nature.herds(ChunkPos.pack(x + area % 4, z + area / 4), "fowl".hashCode(), 0.25);
				}

				assertTrue(herds >= 1 && herds <= 7, herds + " herds at " + x + ", " + z);
			}
		}
	}

	@Test
	void nothingEverDiesOutAndAllSettlesDown() {
		for (double start : new double[] {0.0, 0.05, 0.5, 1.6}) {
			Map<String, Double> now = Map.of("deer", start, "hare", 1.6 - start, "wolf", start);
			for (int year = 0; year < 10; year++) {
				now = after(now, 1.0, 48.0);
				now.forEach((kind, stock) -> assertTrue(stock >= FoodWeb.FEWEST && stock <= FoodWeb.MOST, kind + " " + stock));
			}

			now.forEach((kind, stock) -> assertEquals(1.0, stock, 0.1, kind));
		}
	}
}
