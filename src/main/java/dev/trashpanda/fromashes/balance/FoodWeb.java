package dev.trashpanda.fromashes.balance;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.ToDoubleFunction;

/**
 * How the animals of one area get more and fewer over time. 1 is as many as nature has there. Kinds that were hunted come back slowly,
 * from the land around and so faster when there still are some. With few hunters their prey gets more than usual, and hunters follow it.
 * No kind ever gets below {@link #FEWEST}.
 */
final class FoodWeb {
	static final double FEWEST = 0.05;
	static final double MOST = 1.6;

	/** Of 1 per day. Two seasons bring an empty place back, if the land around it is full. */
	private static final double RETURNS = 0.035;
	private static final double RETURNS_ALONE = 0.004;
	private static final double DWINDLES = 0.03;
	private static final double HUNTERS_LEAVE = 0.08;
	/** How many more there are where nothing hunts them. */
	private static final double UNHUNTED = 0.5;
	private static final double STEP = 3.0;
	/** After two years without anybody there, nothing more changes. */
	private static final double LONGEST = 96.0;

	private FoodWeb() {
	}

	/**
	 * @param stock  what is not in it is at 1
	 * @param eats   whether the first hunts the second
	 * @param around the same number for the land around, by kind
	 */
	static <K> Map<K, Double> after(final Map<K, Double> stock, final Collection<K> kinds, final BiPredicate<K, K> eats, final ToDoubleFunction<K> around, final double days) {
		Map<K, Double> now = new HashMap<>();
		kinds.forEach(kind -> now.put(kind, stock.getOrDefault(kind, 1.0)));
		for (double left = Math.min(days, LONGEST); left > 0.0; left -= STEP) {
			Map<K, Double> next = new HashMap<>();
			for (K kind : kinds) {
				next.put(kind, step(kind, now, kinds, eats, around.applyAsDouble(kind), Math.min(left, STEP)));
			}

			now.putAll(next);
		}

		return now;
	}

	private static <K> double step(final K kind, final Map<K, Double> now, final Collection<K> kinds, final BiPredicate<K, K> eats, final double around, final double days) {
		List<K> prey = kinds.stream().filter(other -> !other.equals(kind) && eats.test(kind, other)).toList();
		List<K> hunters = kinds.stream().filter(other -> !other.equals(kind) && eats.test(other, kind)).toList();
		double wanted = 1.0;
		if (!hunters.isEmpty()) {
			wanted += UNHUNTED * (1.0 - mean(hunters, now));
		}

		if (!prey.isEmpty()) {
			wanted *= mean(prey, now);
		}

		double here = now.get(kind);
		double change = wanted > here ? RETURNS_ALONE + RETURNS * Math.min(1.0, around) : prey.isEmpty() ? DWINDLES : HUNTERS_LEAVE;
		return clamp(wanted > here ? Math.min(wanted, here + change * days) : Math.max(wanted, here - change * days));
	}

	private static <K> double mean(final List<K> kinds, final Map<K, Double> now) {
		return kinds.stream().mapToDouble(now::get).average().orElse(1.0);
	}

	static double clamp(final double stock) {
		return Math.clamp(stock, FEWEST, MOST);
	}
}
