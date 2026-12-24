package dev.trashpanda.fromashes.test;

import com.mojang.datafixers.util.Pair;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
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

	/** Where sulfur caves were, and on the islands that had mushrooms. */
	@GameTest
	public void whatTakesTheirPlaceFitsTheClimate(final GameTestHelper helper) {
		ResourceKey<Biome> cave = overworld().findValue(Climate.target(0.0F, 0.0F, 0.2F, 0.6F, UNDERGROUND, -0.95F));
		helper.assertTrue(cave.equals(Biomes.FOREST) || cave.equals(Biomes.SWAMP) || cave.equals(Biomes.PLAINS), "a cave in " + cave.identifier());
		helper.assertTrue(overworld().findValue(Climate.target(-0.8F, 0.0F, ISLAND, 0.0F, 0.0F, 0.0F)).equals(Biomes.SNOWY_PLAINS), "a warm island in the north");
		helper.assertTrue(overworld().findValue(Climate.target(0.8F, 0.0F, ISLAND, 0.0F, 0.0F, 0.0F)).equals(Biomes.DESERT), "a cold island in the south");
		helper.succeed();
	}

	@GameTest
	public void theDappledForestIsNotAlwaysOrange(final GameTestHelper helper) {
		Biome forest = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.DAPPLED_FOREST).value();
		helper.assertTrue(forest.getSpecialEffects().grassColorOverride().isEmpty() && forest.getSpecialEffects().foliageColorOverride().isEmpty(), "it has its own colours");
		helper.succeed();
	}
}
