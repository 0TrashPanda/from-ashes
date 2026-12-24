package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.StainedSoilBlock;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Grass over stained soil. Where it grows in a new world is checked in {@link SoilScreenshots}. */
public class SoilTests {
	private static final BlockPos SOIL = new BlockPos(2, 1, 2);
	private static final List<Block> STAINED = List.of(GeologyBlocks.IRON_STAINED_SOIL, GeologyBlocks.COPPER_STAINED_SOIL);

	@GameTest
	public void grassySoilDropsTheSameSoil(final GameTestHelper helper) {
		for (Block soil : STAINED) {
			helper.assertTrue(!soil.defaultBlockState().getValue(StainedSoilBlock.GRASSY), "soil in old worlds and out of your hand should be bare");
			for (BlockState state : soil.getStateDefinition().getPossibleStates()) {
				List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(SOIL), null, null, new ItemStack(ToolItems.DIGGING_STICK));
				helper.assertTrue(drops.size() == 1 && drops.getFirst().is(soil.asItem()) && drops.getFirst().getCount() == 1, state + " drops " + drops);
			}
		}

		helper.succeed();
	}

	@GameTest
	public void plantsAndSnowStayOnGrassySoil(final GameTestHelper helper) {
		for (Block soil : STAINED) {
			for (boolean grassy : new boolean[]{true, false}) {
				helper.setBlock(SOIL, soil.defaultBlockState().setValue(StainedSoilBlock.GRASSY, grassy));
				for (Block plant : List.of(Blocks.SHORT_GRASS, Blocks.POPPY, Blocks.OAK_SAPLING)) {
					helper.assertTrue(plant.defaultBlockState().canSurvive(helper.getLevel(), helper.absolutePos(SOIL.above())), "no " + plant + " on " + soil);
				}

				helper.setBlock(SOIL.above(), Blocks.SNOW);
				helper.assertBlockProperty(SOIL, SnowyBlock.SNOWY, true);
				helper.assertBlockProperty(SOIL, StainedSoilBlock.GRASSY, grassy);
				helper.setBlock(SOIL.above(), Blocks.AIR);
				helper.assertBlockProperty(SOIL, SnowyBlock.SNOWY, false);
			}
		}

		helper.succeed();
	}

	@GameTest
	public void grassOnSoilDiesInTheDark(final GameTestHelper helper) {
		for (Block soil : STAINED) {
			BlockState grassy = soil.defaultBlockState().setValue(StainedSoilBlock.GRASSY, true);
			helper.assertTrue(grassy.isRandomlyTicking() && !soil.defaultBlockState().isRandomlyTicking(), "ticks for nothing");
			for (Block above : List.of(Blocks.AIR, Blocks.POPPY, Blocks.SNOW, Blocks.GLASS)) {
				helper.assertTrue(this.after(helper, grassy, above).getValue(StainedSoilBlock.GRASSY), "no grass under " + above);
			}

			for (Block above : List.of(Blocks.STONE, Blocks.WATER)) {
				BlockState left = this.after(helper, grassy, above);
				helper.assertTrue(left.is(soil) && !left.getValue(StainedSoilBlock.GRASSY), "grass under " + above);
			}
		}

		helper.succeed();
	}

	private BlockState after(final GameTestHelper helper, final BlockState soil, final Block above) {
		helper.setBlock(SOIL, soil);
		helper.setBlock(SOIL.above(), above);
		helper.randomTick(SOIL);
		return helper.getBlockState(SOIL);
	}
}
