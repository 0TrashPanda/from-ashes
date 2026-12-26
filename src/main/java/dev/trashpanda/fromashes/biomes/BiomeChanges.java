package dev.trashpanda.fromashes.biomes;

import com.mojang.datafixers.util.Pair;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.minecraft.data.worldgen.placement.MiscOverworldPlacements;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Leaves out vanilla biomes that could not exist, and puts something in their place that could. {@link Neighbours} has the borders. */
public final class BiomeChanges implements AshesModule {
	/** What grows there instead. A cave biome needs nothing: without it, the biome above reaches down and it is an ordinary cave. */
	private static final Map<ResourceKey<Biome>, ResourceKey<Biome>> INSTEAD = Map.of(
		Biomes.PALE_GARDEN, Biomes.DARK_FOREST,
		Biomes.ICE_SPIKES, Biomes.SNOWY_PLAINS
	);

	/** Vanilla has mushroom islands in every climate. Other land there has to fit the latitude, from cold to hot. */
	private static final List<Pair<Climate.Parameter, ResourceKey<Biome>>> ISLANDS = List.of(
		Pair.of(Climate.Parameter.span(-1.0F, -0.45F), Biomes.SNOWY_PLAINS),
		Pair.of(Climate.Parameter.span(-0.45F, -0.15F), Biomes.TAIGA),
		Pair.of(Climate.Parameter.span(-0.15F, 0.2F), Biomes.FOREST),
		Pair.of(Climate.Parameter.span(0.2F, 0.55F), Biomes.SAVANNA),
		Pair.of(Climate.Parameter.span(0.55F, 1.0F), Biomes.DESERT)
	);

	@Override
	public void initialize() {
		// Its grass and bushes are orange all year. Now they are green until autumn, like the poplars that grow there.
		BiomeModifications.create(Ashes.id("dappled_forest_follows_the_year")).add(ModificationPhase.REPLACEMENTS,
			BiomeSelectors.includeByKey(Biomes.DAPPLED_FOREST), context -> {
				context.getEffects().clearGrassColorOverride();
				context.getEffects().clearFoliageColorOverride();
			});
		// Lava lies deep in the ground. A pool of it in a meadow, without a volcano, could not be.
		BiomeModifications.create(Ashes.id("no_lava_in_the_open")).add(ModificationPhase.REMOVALS, BiomeSelectors.all(), context ->
			context.getGenerationSettings().removeFeature(MiscOverworldPlacements.LAKE_LAVA_SURFACE));
	}

	/** Passes on the places where vanilla puts its biomes, with ours where one is left out. */
	public static Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> change(final Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> places) {
		return place -> {
			ResourceKey<Biome> biome = place.getSecond();
			if (!isLeftOut(biome)) {
				Neighbours.place(place.getFirst(), biome, places);
			} else if (biome.equals(Biomes.MUSHROOM_FIELDS)) {
				ISLANDS.forEach(island -> Neighbours.place(at(place.getFirst(), island.getFirst()), island.getSecond(), places));
			} else if (INSTEAD.containsKey(biome)) {
				Neighbours.place(place.getFirst(), INSTEAD.get(biome), places);
			}
		};
	}

	private static boolean isLeftOut(final ResourceKey<Biome> biome) {
		return AshesConfig.get().biomesLeftOut.stream().anyMatch(left -> biome.identifier().equals(Identifier.tryParse(left)));
	}

	private static Climate.ParameterPoint at(final Climate.ParameterPoint place, final Climate.Parameter temperature) {
		return new Climate.ParameterPoint(temperature, place.humidity(), place.continentalness(), place.erosion(), place.depth(), place.weirdness(), place.offset());
	}
}
