package dev.trashpanda.fromashes.test;

import com.mojang.datafixers.util.Pair;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.placement.MiscOverworldPlacements;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class BiomeTests {
	private static final float ISLAND = -1.1F;
	private static final float UNDERGROUND = 0.5F;

	private static Climate.ParameterList<ResourceKey<Biome>> overworld() {
		return MultiNoiseBiomeSourceParameterList.knownPresets().get(MultiNoiseBiomeSourceParameterList.Preset.OVERWORLD);
	}

	@GameTest
	public void impossibleBiomesAreLeftOut(final GameTestHelper helper) {
		Set<ResourceKey<Biome>> biomes = overworld().values().stream().map(Pair::getSecond).collect(Collectors.toSet());
		for (ResourceKey<Biome> gone : List.of(Biomes.SULFUR_CAVES, Biomes.LUSH_CAVES, Biomes.DEEP_DARK, Biomes.PALE_GARDEN, Biomes.ICE_SPIKES, Biomes.MUSHROOM_FIELDS)) {
			helper.assertTrue(!biomes.contains(gone), gone.identifier() + " is still there");
		}

		helper.assertTrue(biomes.contains(Biomes.DRIPSTONE_CAVES) && biomes.contains(Biomes.DAPPLED_FOREST), "too much is gone");
		helper.succeed();
	}

	@GameTest
	public void noLavaLiesInTheOpen(final GameTestHelper helper) {
		helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).listElements().forEach(biome ->
			helper.assertTrue(biome.value().getGenerationSettings().features().stream().flatMap(step -> step.stream())
				.noneMatch(feature -> feature.is(MiscOverworldPlacements.LAKE_LAVA_SURFACE)), "pools of lava in " + biome.key().identifier()));
		helper.succeed();
	}

	/** Where sulfur caves were, and on the islands that had mushrooms. */
	@GameTest
	public void whatTakesTheirPlaceFitsTheClimate(final GameTestHelper helper) {
		ResourceKey<Biome> cave = overworld().findValue(Climate.target(0.0F, 0.0F, 0.2F, 0.6F, UNDERGROUND, -0.95F));
		helper.assertTrue(cave.equals(Biomes.FOREST) || cave.equals(Biomes.SWAMP) || cave.equals(Biomes.PLAINS), "a cave in " + cave.identifier());
		helper.assertTrue(overworld().findValue(Climate.target(-0.8F, 0.0F, ISLAND, 0.0F, 0.0F, 0.0F)).equals(Biomes.SNOWY_PLAINS), "a warm island in the north");
		helper.assertTrue(overworld().findValue(Climate.target(0.8F, -0.5F, ISLAND, 0.0F, 0.0F, 0.0F)).equals(Biomes.DESERT), "a cold island in the south");
		helper.succeed();
	}

	/** One step warmer or wetter never leads from a desert into a jungle or a cool wood. */
	@GameTest
	public void neighboursMakeSense(final GameTestHelper helper) {
		Set<ResourceKey<Biome>> bare = Set.of(Biomes.DESERT, Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS);
		Set<ResourceKey<Biome>> thick = Set.of(Biomes.JUNGLE, Biomes.BAMBOO_JUNGLE);
		Set<ResourceKey<Biome>> green = Set.of(Biomes.JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.SPARSE_JUNGLE);
		Set<ResourceKey<Biome>> cool = Set.of(Biomes.BIRCH_FOREST, Biomes.DARK_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.FLOWER_FOREST, Biomes.FOREST, Biomes.TAIGA);
		Climate.ParameterList<ResourceKey<Biome>> all = overworld();
		for (float inland : new float[]{0.0F, 0.2F, 0.6F}) {
			for (float erosion : new float[]{-0.3F, -0.1F, 0.2F, 0.7F}) {
				for (float weirdness : new float[]{-0.45F, 0.2F, 0.45F}) {
					for (int heat = 0; heat < 45; heat++) {
						for (int rain = -40; rain < 40; rain++) {
							ResourceKey<Biome> here = all.findValue(Climate.target(heat * 0.02F, rain * 0.02F, inland, erosion, 0.0F, weirdness));
							for (int side = 0; side < 2; side++) {
								ResourceKey<Biome> next = all.findValue(Climate.target((heat + side) * 0.02F, (rain + 1 - side) * 0.02F, inland, erosion, 0.0F, weirdness));
								boolean wrong = bare.contains(here) && (green.contains(next) || cool.contains(next)) || bare.contains(next) && (green.contains(here) || cool.contains(here))
									|| thick.contains(here) && cool.contains(next) || thick.contains(next) && cool.contains(here);
								helper.assertTrue(!wrong, here.identifier() + " beside " + next.identifier() + " at " + heat * 0.02F + " " + rain * 0.02F);
							}
						}
					}
				}
			}
		}

		helper.succeed();
	}

	@GameTest
	public void theDappledForestIsNotAlwaysOrange(final GameTestHelper helper) {
		Biome forest = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.DAPPLED_FOREST).value();
		helper.assertTrue(forest.getSpecialEffects().grassColorOverride().isEmpty() && forest.getSpecialEffects().foliageColorOverride().isEmpty(), "it has its own colours");
		helper.succeed();
	}
}
