package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.flax.Flax;
import dev.trashpanda.fromashes.flax.RopeBlock;
import dev.trashpanda.fromashes.flax.SoakingFlaxBlock;
import dev.trashpanda.fromashes.flax.SoakingFlaxBlockEntity;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.preserving.Preserving;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class FlaxTests {
	private static final BlockPos PLACE = new BlockPos(2, 1, 2);

	@GameTest
	public void aDiggingStickOpensTheGroundForSeeds(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.DIGGING_STICK));
		helper.useBlock(PLACE.below(), player);
		helper.assertBlockPresent(Blocks.FARMLAND, PLACE.below());
		helper.assertTrue(player.getMainHandItem().getDamageValue() == 1, "the stick does not wear");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Flax.SEEDS));
		BlockPos soil = helper.absolutePos(PLACE.below());
		helper.useBlock(PLACE.below(), player, new BlockHitResult(Vec3.atCenterOf(soil), Direction.UP, soil, false));
		helper.assertBlockPresent(Flax.CROP, PLACE);
		helper.succeed();
	}

	@GameTest
	public void ripeFlaxGivesStalksAndSeeds(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.FARMLAND);
		helper.setBlock(PLACE, Flax.CROP.defaultBlockState().setValue(CropBlock.AGE, 7));
		helper.getLevel().destroyBlock(helper.absolutePos(PLACE), true);
		helper.assertItemEntityPresent(Flax.STALKS, PLACE, 2.0);
		helper.assertItemEntityPresent(Flax.SEEDS, PLACE, 2.0);
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void flaxSoaksInWater(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.STONE);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Flax.STALKS, 5));
		helper.useBlock(PLACE.below(), player);
		helper.assertBlockNotPresent(Flax.SOAKING, PLACE);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			helper.setBlock(PLACE.relative(side), Blocks.STONE);
		}

		helper.setBlock(PLACE, Blocks.WATER);
		helper.useBlock(PLACE.below(), player);
		for (int more = 0; more < 4; more++) {
			helper.useBlock(PLACE, player);
		}

		helper.assertBlockProperty(PLACE, SoakingFlaxBlock.SHEAVES, 4);
		helper.assertTrue(player.getMainHandItem().getCount() == 1, "left " + player.getMainHandItem().getCount());
		helper.runAfterDelay(2, () -> {
			SoakingFlaxBlockEntity flax = helper.getBlockEntity(PLACE, SoakingFlaxBlockEntity.class);
			var registries = helper.getLevel().registryAccess();
			CompoundTag tag = flax.saveCustomOnly(registries);
			tag.putFloat("progress", 47_999.0F);
			flax.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
		});
		helper.runAfterDelay(50, () -> {
			helper.assertBlockProperty(PLACE, SoakingFlaxBlock.RETTED, true);
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			helper.useBlock(PLACE, player);
			helper.assertTrue(player.getInventory().countItem(Flax.RETTED) == 4, "no retted flax");
			helper.assertBlockPresent(Blocks.WATER, PLACE);

			helper.setBlock(PLACE, Preserving.RACK);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Flax.RETTED));
			helper.useBlock(PLACE, player);
			helper.assertTrue(player.getMainHandItem().isEmpty(), "flax does not hang on the rack");
			helper.succeed();
		});
	}

	@GameTest
	public void combingAndSpinningMakeString(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.getInventory().setItem(5, new ItemStack(Flax.DRIED, 2));
		ItemStack comb = new ItemStack(Flax.COMB);
		player.setItemInHand(InteractionHand.MAIN_HAND, comb);
		for (int i = 0; i < 3; i++) {
			comb.finishUsingItem(helper.getLevel(), player);
		}

		helper.assertTrue(player.getInventory().countItem(Flax.FIBRE) == 2 && player.getInventory().countItem(Harvesting.PLANT_FIBRE) == 2, "wrong amount of fibre");
		helper.assertTrue(comb.getDamageValue() == 2, "the comb wears " + comb.getDamageValue());
		ItemStack spindle = new ItemStack(Flax.SPINDLE);
		player.setItemInHand(InteractionHand.MAIN_HAND, spindle);
		spindle.finishUsingItem(helper.getLevel(), player);
		helper.assertTrue(player.getInventory().countItem(Items.STRING) == 1 && player.getInventory().countItem(Flax.FIBRE) == 1, "wrong amount of string");
		helper.succeed();
	}

	@GameTest
	public void woolSpinsIntoThreadToo(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		ItemStack spindle = new ItemStack(Flax.SPINDLE);
		player.setItemInHand(InteractionHand.MAIN_HAND, spindle);
		helper.assertTrue(!spindle.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction(), "spins nothing");
		player.getInventory().setItem(5, new ItemStack(Items.WOOL.brown(), 2));
		helper.assertTrue(spindle.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction(), "does not take wool");
		spindle.finishUsingItem(helper.getLevel(), player);
		helper.assertTrue(player.getInventory().countItem(Items.STRING) == 2 && player.getInventory().countItem(Items.WOOL.brown()) == 1, "wrong amount of thread");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void aRopeIsLetOutAndPulledUp(final GameTestHelper helper) {
		BlockPos wall = new BlockPos(2, 6, 2);
		BlockPos top = wall.north();
		helper.setBlock(wall, Blocks.STONE);
		helper.setBlock(top.below(5), Blocks.STONE);
		helper.setBlock(top, Flax.ROPE.defaultBlockState().setValue(RopeBlock.FACING, Direction.NORTH));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Flax.ROPE_ITEM, 10));
		for (int i = 0; i < 8; i++) {
			helper.useBlock(top, player);
		}

		helper.assertBlockPresent(Flax.ROPE, top.below(4));
		helper.assertTrue(player.getMainHandItem().getCount() == 6, "used " + (10 - player.getMainHandItem().getCount()));
		player.getInventory().clearContent();
		TestPlayers.sneak(player);
		helper.useBlock(top.below(2), player);
		helper.assertTrue(player.getInventory().countItem(Flax.ROPE_ITEM) == 3, "pulled up " + player.getInventory().countItem(Flax.ROPE_ITEM));
		helper.assertBlockPresent(Flax.ROPE, top.below());
		helper.setBlock(wall, Blocks.AIR);
		helper.runAfterDelay(10, () -> {
			helper.assertBlockNotPresent(Flax.ROPE, top);
			helper.assertBlockNotPresent(Flax.ROPE, top.below());
			helper.succeed();
		});
	}
}
