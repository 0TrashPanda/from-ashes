package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.land.LandFunction;
import dev.trashpanda.fromashes.land.LandGeneration;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** New worlds get the big land, worlds from before it keep what they were made with. */
public class LandTests {
	@GameTest
	public void newWorldsGetTheBigLand(final GameTestHelper helper) {
		RegistryAccess registries = helper.getLevel().registryAccess();
		LevelStem overworld = registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value().overworld().orElseThrow();
		helper.assertTrue(overworld.type().is(LandGeneration.DIMENSION), "the old dimension type");
		NoiseGeneratorSettings settings = ((NoiseBasedChunkGenerator) overworld.generator()).generatorSettings().value();
		helper.assertTrue(usesLand(settings.noiseRouter().finalDensity()) && usesLand(settings.noiseRouter().erosion()), "the old land");
		helper.assertTrue(settings.noiseSettings().height() == overworld.type().value().height(), "land and world are not equally high");
		helper.succeed();
	}

	/** A world stores the names of these two. As long as they mean the same, its new chunks fit its old ones. */
	@GameTest
	public void olderWorldsKeepTheirLand(final GameTestHelper helper) {
		RegistryAccess registries = helper.getLevel().registryAccess();
		NoiseGeneratorSettings settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD).value();
		helper.assertTrue(settings.noiseSettings().height() == 384, "another height");
		for (DensityFunction function : new DensityFunction[]{settings.noiseRouter().finalDensity(), settings.noiseRouter().continents(), settings.noiseRouter().erosion(),
			settings.noiseRouter().ridges(), settings.noiseRouter().depth(), settings.noiseRouter().temperature(), settings.noiseRouter().chunkSurfaceLevel()}) {
			helper.assertTrue(!usesLand(function), "the big land in an old world");
		}

		helper.assertTrue(registries.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(BuiltinDimensionTypes.OVERWORLD).value().height() == 384, "another world height");
		helper.succeed();
	}

	private static boolean usesLand(final DensityFunction function) {
		boolean[] found = {false};
		look(function, found);
		return found[0];
	}

	private static DensityFunction look(final DensityFunction function, final boolean[] found) {
		DensityFunction inlined = DfRewriteRule.INLINE_REFERENCE.rewrite(function);
		found[0] |= inlined instanceof LandFunction;
		inlined.rewriteChildren(child -> look(child, found));
		return function;
	}
}
