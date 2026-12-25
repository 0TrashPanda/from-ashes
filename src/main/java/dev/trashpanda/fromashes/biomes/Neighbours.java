package dev.trashpanda.fromashes.biomes;

import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Sees to it that biomes only lie next to each other where they could in nature. Vanilla has desert in all of the hottest land, however
 * much it rains, so it ends at the edge of a jungle. Here rain decides: desert, savanna, light jungle, thick jungle. What borders on what
 * follows from the table below, because next to a place it is only a little warmer or wetter.
 */
final class Neighbours {
	/** From dry to wet, with the borders vanilla uses, but a little more dry land. */
	private static final Climate.Parameter[] RAIN = spans(-1.0F, -0.35F, 0.0F, 0.1F, 0.3F, 1.0F);
	/** Warm land next to the cool woods, warm land, and the hottest. */
	private static final Climate.Parameter[] HEAT = spans(0.2F, 0.32F, 0.48F, 1.0F);
	private static final ResourceKey<Biome>[][] LOWLAND = table(
		Biomes.SAVANNA, Biomes.SAVANNA, Biomes.FOREST, Biomes.SPARSE_JUNGLE, Biomes.SPARSE_JUNGLE,
		Biomes.SAVANNA, Biomes.SAVANNA, Biomes.FOREST, Biomes.SPARSE_JUNGLE, Biomes.JUNGLE,
		Biomes.DESERT, Biomes.DESERT, Biomes.SAVANNA, Biomes.SPARSE_JUNGLE, Biomes.JUNGLE);
	private static final Set<ResourceKey<Biome>> BADLANDS = Set.of(Biomes.BADLANDS, Biomes.WOODED_BADLANDS, Biomes.ERODED_BADLANDS);
	private static final Set<ResourceKey<Biome>> THICK = Set.of(Biomes.JUNGLE, Biomes.BAMBOO_JUNGLE);
	/** Vanilla's coast ends here. */
	private static final Climate.Parameter SHORE = Climate.Parameter.span(-0.19F, -0.11F);
	/** Further inland the sea does not reach the roots of mangroves. */
	private static final Climate.Parameter TIDES = Climate.Parameter.span(-1.2F, -0.07F);
	private static final Climate.Parameter INLAND = Climate.Parameter.span(-0.07F, 1.0F);
	/** Cherries grow in cool hills, not next to a savanna. */
	private static final Climate.Parameter COOL = Climate.Parameter.span(-1.0F, 0.08F);
	private static final Climate.Parameter MILD = Climate.Parameter.span(0.08F, 1.0F);

	private static final Climate.Parameter BEFORE_BARE = Climate.Parameter.span(-1.0F, 0.4F);
	private static final Climate.Parameter BARE = Climate.Parameter.span(0.4F, 1.0F);
	private static final Climate.Parameter NOT_DRIEST = Climate.Parameter.span(-0.35F, 1.0F);

	private Neighbours() {
	}

	static void place(final Climate.ParameterPoint at, final ResourceKey<Biome> biome, final Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> places) {
		if (biome.equals(Biomes.MANGROVE_SWAMP)) {
			add(places, at.temperature(), at.humidity(), shared(at.continentalness(), TIDES), at, biome);
			split(at, shared(at.continentalness(), INLAND), places, Map.of(), Biomes.DESERT);
		} else if (biome.equals(Biomes.CHERRY_GROVE)) {
			add(places, shared(at.temperature(), COOL), at.humidity(), at.continentalness(), at, biome);
			add(places, shared(at.temperature(), MILD), at.humidity(), at.continentalness(), at, Biomes.MEADOW);
		} else if (biome.equals(Biomes.DESERT) && at.continentalness().equals(SHORE)) {
			split(at, at.continentalness(), places, Map.of(Biomes.SAVANNA, Biomes.BEACH, Biomes.SPARSE_JUNGLE, Biomes.BEACH, Biomes.JUNGLE, Biomes.BEACH), biome);
		} else if (biome.equals(Biomes.DESERT) || biome.equals(Biomes.SAVANNA)) {
			split(at, at.continentalness(), places, Map.of(), biome);
		} else if (BADLANDS.contains(biome)) {
			split(at, at.continentalness(), places, Map.of(Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU), biome);
		} else if (biome.equals(Biomes.SAVANNA_PLATEAU)) {
			// The driest heights are bare before it gets hot enough for a desert.
			add(places, shared(at.temperature(), BEFORE_BARE), at.humidity(), at.continentalness(), at, biome);
			add(places, shared(at.temperature(), BARE), shared(at.humidity(), RAIN[0]), at.continentalness(), at, Biomes.BADLANDS);
			add(places, shared(at.temperature(), BARE), shared(at.humidity(), NOT_DRIEST), at.continentalness(), at, biome);
		} else if (THICK.contains(biome)) {
			split(at, at.continentalness(), places, Map.of(), biome);
		} else if (biome.equals(Biomes.FOREST) && at.temperature().min() >= HEAT[0].min()) {
			// Vanilla has cool woods on wet high ground right above the jungle.
			split(at, at.continentalness(), places, Map.of(), biome);
		} else if (biome.equals(Biomes.PLAINS) && at.temperature().min() >= HEAT[0].min()) {
			split(at, at.continentalness(), places, Map.of(Biomes.FOREST, biome), biome);
		} else {
			places.accept(Pair.of(at, biome));
		}
	}

	/** Lays the table over one place of vanilla's. {@code own} is what vanilla has there, and stays where the table has the same kind. */
	private static void split(final Climate.ParameterPoint at, final Climate.@Nullable Parameter inland, final Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> places,
		final Map<ResourceKey<Biome>, ResourceKey<Biome>> instead, final ResourceKey<Biome> own) {
		for (int heat = 0; heat < HEAT.length; heat++) {
			for (int rain = 0; rain < RAIN.length; rain++) {
				ResourceKey<Biome> biome = LOWLAND[heat][rain];
				boolean same = biome.equals(Biomes.JUNGLE) && THICK.contains(own) || biome.equals(Biomes.DESERT) && BADLANDS.contains(own);
				add(places, shared(at.temperature(), HEAT[heat]), shared(at.humidity(), RAIN[rain]), inland, at, same ? own : instead.getOrDefault(biome, biome));
			}
		}
	}

	private static void add(final Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> places, final Climate.@Nullable Parameter heat, final Climate.@Nullable Parameter rain,
		final Climate.@Nullable Parameter inland, final Climate.ParameterPoint at, final ResourceKey<Biome> biome) {
		if (heat != null && rain != null && inland != null) {
			places.accept(Pair.of(new Climate.ParameterPoint(heat, rain, inland, at.erosion(), at.depth(), at.weirdness(), at.offset()), biome));
		}
	}

	/** Null where two spans have nothing in common. */
	private static Climate.@Nullable Parameter shared(final Climate.Parameter one, final Climate.Parameter other) {
		long min = Math.max(one.min(), other.min());
		long max = Math.min(one.max(), other.max());
		return min < max ? new Climate.Parameter(min, max) : null;
	}

	private static Climate.Parameter[] spans(final float... borders) {
		Climate.Parameter[] spans = new Climate.Parameter[borders.length - 1];
		for (int i = 0; i < spans.length; i++) {
			spans[i] = Climate.Parameter.span(borders[i], borders[i + 1]);
		}

		return spans;
	}

	@SafeVarargs
	@SuppressWarnings("unchecked")
	private static ResourceKey<Biome>[][] table(final ResourceKey<Biome>... biomes) {
		ResourceKey<Biome>[][] table = new ResourceKey[HEAT.length][RAIN.length];
		for (int i = 0; i < biomes.length; i++) {
			table[i / RAIN.length][i % RAIN.length] = biomes[i];
		}

		return table;
	}
}
