package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.geology.Geology;
import dev.trashpanda.fromashes.geology.Landforms;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;

/** Whether world generation really uses the landforms, and the same rock as everything else. */
public class LandformTests {
	private static final long SEED = 42L;

	private static RandomState world(final GameTestHelper helper, final ResourceKey<NoiseGeneratorSettings> kind) {
		RegistryAccess registries = helper.getLevel().registryAccess();
		return RandomState.createForTesting(registries.lookupOrThrow(Registries.NOISE), SEED, registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(kind).value());
	}

	/** The setting counts at the moment a world is opened. */
	private static RandomState unshapedWorld(final GameTestHelper helper) {
		AshesConfig.get().rockShapesLand = false;
		try {
			RandomState world = world(helper, NoiseGeneratorSettings.OVERWORLD);
			world.getSampler(function(helper, Ashes.id("overworld/offset")));
			world.getSampler(function(helper, Identifier.withDefaultNamespace("overworld/preliminary_surface_level")));
			return world;
		} finally {
			AshesConfig.get().rockShapesLand = true;
		}
	}

	private static DensityFunction function(final GameTestHelper helper, final Identifier id) {
		Holder<DensityFunction> function = helper.getLevel().registryAccess().lookupOrThrow(Registries.DENSITY_FUNCTION).getOrThrow(ResourceKey.create(Registries.DENSITY_FUNCTION, id));
		return function.value();
	}

	private static float height(final RandomState world, final DensityFunction offset, final int x, final int z) {
		return 128.0F + 128.0F * world.sampleBlockValueUncached(offset, x, 0, z);
	}

	/** The land has to follow the rock that is really there, so both need the same seed. */
	@GameTest
	public void theLandFollowsTheRockBelowIt(final GameTestHelper helper) {
		for (String kind : new String[]{"overworld", "overworld_large_biomes"}) {
			RandomState world = world(helper, kind.equals("overworld") ? NoiseGeneratorSettings.OVERWORLD : NoiseGeneratorSettings.LARGE_BIOMES);
			DensityFunction vanilla = function(helper, Identifier.withDefaultNamespace(kind + "/offset"));
			DensityFunction ours = function(helper, Ashes.id(kind + "/offset"));
			Landforms landforms = new Landforms(new Geology(world.getOrCreateRandomFactory(Ashes.id("geology")).at(0, 0, 0).nextLong()));
			int shaped = 0;
			for (int x = -4000; x < 4000; x += 200) {
				for (int z = -4000; z < 4000; z += 200) {
					float before = height(world, vanilla, x, z);
					float after = height(world, ours, x, z);
					helper.assertTrue(Math.abs(after - landforms.shape(x, z, before)) < 0.01F, kind + " has other land at " + x + " " + z);
					shaped += Math.abs(after - before) > 2.0F ? 1 : 0;
				}
			}

			Ashes.LOGGER.info("{}: {} of 1600 places moved more than two blocks", kind, shaped);
			helper.assertTrue(shaped > 40, "hardly any land is shaped in " + kind);
		}

		helper.succeed();
	}

	/** Depth decides where the ground ends, and the surface level where soil may lie. */
	@GameTest
	public void soilAndGroundMoveTogether(final GameTestHelper helper) {
		RandomState world = world(helper, NoiseGeneratorSettings.OVERWORLD);
		RandomState without = unshapedWorld(helper);
		DensityFunction depth = function(helper, Identifier.withDefaultNamespace("overworld/depth"));
		DensityFunction surface = function(helper, Identifier.withDefaultNamespace("overworld/preliminary_surface_level"));
		DensityFunction ours = function(helper, Ashes.id("overworld/offset"));
		for (int x = -2000; x < 2000; x += 160) {
			for (int z = -2000; z < 2000; z += 160) {
				float height = height(world, ours, x, z);
				helper.assertTrue(Math.abs(world.sampleBlockValueUncached(depth, x, 100, z) - (height - 100.0F) / 128.0F) < 0.001F, "the ground did not move at " + x + " " + z);
				// The surface level comes in steps of 8.
				float land = height - height(without, ours, x, z);
				float soil = world.sampleBlockValueUncached(surface, x, 0, z) - without.sampleBlockValueUncached(surface, x, 0, z);
				helper.assertTrue(Math.abs(soil - land) <= 8.01F, "soil moved " + soil + ", land " + land);
			}
		}

		helper.succeed();
	}

	@GameTest
	public void itCanBeTurnedOff(final GameTestHelper helper) {
		RandomState world = unshapedWorld(helper);
		DensityFunction vanilla = function(helper, Identifier.withDefaultNamespace("overworld/offset"));
		DensityFunction ours = function(helper, Ashes.id("overworld/offset"));
		for (int x = -4000; x < 4000; x += 170) {
			helper.assertTrue(height(world, vanilla, x, x / 3) == height(world, ours, x, x / 3), "the land still moved at " + x);
		}

		helper.succeed();
	}
}
