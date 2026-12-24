package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.plants.Plants;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class PlantTests {
	private static final BlockPos PLACE = new BlockPos(3, 1, 3);

	/** From a plant in the wild to a field: dug up by hand, and planted again. */
	private static void startsAField(final GameTestHelper helper, final Block wild, final Item planted, final Block crop) {
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(PLACE, wild);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.gameMode.destroyBlock(helper.absolutePos(PLACE));
		helper.assertBlockPresent(Blocks.AIR, PLACE);
		helper.assertItemEntityPresent(planted, PLACE, 2.0);

		helper.setBlock(PLACE.below(), Blocks.FARMLAND);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(planted));
		BlockPos soil = helper.absolutePos(PLACE.below());
		helper.useBlock(PLACE.below(), player, new BlockHitResult(Vec3.atCenterOf(soil), Direction.UP, soil, false));
		helper.assertBlockPresent(crop, PLACE);
		helper.succeed();
	}

	@GameTest
	public void wildCarrotsStartAField(final GameTestHelper helper) {
		startsAField(helper, Plants.WILD_CARROTS, Items.CARROT, Blocks.CARROTS);
	}

	@GameTest
	public void wildPotatoesStartAField(final GameTestHelper helper) {
		startsAField(helper, Plants.WILD_POTATOES, Items.POTATO, Blocks.POTATOES);
	}

	@GameTest
	public void wildBeetrootStartsAField(final GameTestHelper helper) {
		startsAField(helper, Plants.WILD_BEETROOT, Items.BEETROOT_SEEDS, Blocks.BEETROOTS);
	}

	@GameTest
	public void wildCropsGrowWhereTheClimateSuitsThem(final GameTestHelper helper) {
		helper.assertTrue(grows(helper, "wild_carrots", Biomes.PLAINS) && !grows(helper, "wild_carrots", Biomes.DESERT), "carrots");
		helper.assertTrue(grows(helper, "wild_potatoes", Biomes.MEADOW) && !grows(helper, "wild_potatoes", Biomes.JUNGLE), "potatoes");
		helper.assertTrue(grows(helper, "wild_beetroot", Biomes.SAVANNA) && !grows(helper, "wild_beetroot", Biomes.SNOWY_PLAINS), "beetroot");
		helper.succeed();
	}

	private static boolean grows(final GameTestHelper helper, final String feature, final ResourceKey<Biome> biome) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome).value().getGenerationSettings().features().stream()
			.flatMap(step -> step.stream()).anyMatch(placed -> placed.unwrapKey().orElseThrow().identifier().getPath().equals(feature));
	}
}
