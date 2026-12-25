package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.StainedSoilBlock;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import dev.trashpanda.fromashes.geology.Rock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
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

	/** A field is a field, whatever the soil was before. */
	@GameTest
	public void everySoilCanBeTilled(final GameTestHelper helper) {
		List<BlockState> soils = new ArrayList<>();
		for (Rock rock : Rock.values()) {
			soils.add(GeologyBlocks.soil(rock).defaultBlockState());
		}

		STAINED.forEach(soil -> soils.addAll(List.of(soil.defaultBlockState(), soil.defaultBlockState().setValue(StainedSoilBlock.GRASSY, true))));
		for (BlockState soil : soils) {
			for (Item tool : List.of(ToolItems.DIGGING_STICK, Items.IRON_HOE)) {
				helper.setBlock(SOIL.above(), Blocks.AIR);
				helper.setBlock(SOIL, soil);
				Player player = helper.makeMockPlayer(GameType.SURVIVAL);
				ItemStack stack = new ItemStack(tool);
				player.setItemInHand(InteractionHand.MAIN_HAND, stack);
				BlockPos pos = helper.absolutePos(SOIL);
				stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
				helper.assertBlockPresent(Blocks.FARMLAND, SOIL);
				helper.assertTrue(stack.getDamageValue() == 1, tool + " does not wear on " + soil);
			}
		}

		helper.succeed();
	}

	@GameTest
	public void sheepEatTheGrassOnStainedSoil(final GameTestHelper helper) {
		for (Block soil : STAINED) {
			for (boolean grassy : new boolean[]{true, false}) {
				helper.setBlock(SOIL, soil.defaultBlockState().setValue(StainedSoilBlock.GRASSY, grassy));
				Sheep sheep = helper.spawnWithNoFreeWill(EntityTypes.SHEEP, SOIL.above());
				sheep.setBaby(true);
				EatBlockGoal goal = new EatBlockGoal(sheep);
				boolean wants = false;
				for (int i = 0; i < 2_000 && !wants; i++) {
					wants = goal.canUse();
				}

				helper.assertTrue(wants == grassy, "a sheep on " + soil + ", grassy " + grassy + ", wants to eat: " + wants);
				if (wants) {
					goal.start();
					for (int i = 0; i < 40; i++) {
						goal.tick();
					}
				}

				helper.assertBlockPresent(soil, SOIL);
				helper.assertBlockProperty(SOIL, StainedSoilBlock.GRASSY, false);
				sheep.discard();
			}
		}

		helper.succeed();
	}

	@GameTest
	public void animalsLiveOnStainedSoil(final GameTestHelper helper) {
		for (Block soil : STAINED) {
			BlockState state = soil.defaultBlockState().setValue(StainedSoilBlock.GRASSY, true);
			for (TagKey<Block> tag : List.of(BlockTags.ANIMALS_SPAWNABLE_ON, BlockTags.GOATS_SPAWNABLE_ON, BlockTags.RABBITS_SPAWNABLE_ON, BlockTags.WOLVES_SPAWNABLE_ON, BlockTags.FOXES_SPAWNABLE_ON)) {
				helper.assertTrue(state.is(tag), soil + " is not in " + tag);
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
