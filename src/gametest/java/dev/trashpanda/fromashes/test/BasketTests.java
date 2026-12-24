package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.baskets.BasketBlockEntity;
import dev.trashpanda.fromashes.baskets.Baskets;
import dev.trashpanda.fromashes.baskets.FishTrapBlockEntity;
import dev.trashpanda.fromashes.baskets.WillowBlock;
import dev.trashpanda.fromashes.food.Spoiling;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class BasketTests {
	private static final BlockPos PLACE = new BlockPos(2, 1, 2);

	@GameTest(environment = "from-ashes-test:midsummer")
	public void willowGrowsBackAfterCutting(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(PLACE, Baskets.WILLOW.defaultBlockState().setValue(WillowBlock.AGE, 3));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		helper.useBlock(PLACE, player);
		helper.assertBlockProperty(PLACE, WillowBlock.AGE, 3);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
		helper.useBlock(PLACE, player);
		helper.assertBlockProperty(PLACE, WillowBlock.AGE, 0);
		helper.assertItemEntityCountIs(Baskets.WILLOW_SHOOTS, PLACE, 2.0, 3);

		var level = helper.getLevel();
		BlockPos pos = helper.absolutePos(PLACE);
		for (int i = 0; i < 200; i++) {
			level.getBlockState(pos).randomTick(level, pos, level.getRandom());
		}

		helper.assertBlockProperty(PLACE, WillowBlock.AGE, 0);
		helper.setBlock(PLACE.below().east(2), Blocks.WATER);
		for (int i = 0; i < 400 && level.getBlockState(pos).isRandomlyTicking(); i++) {
			level.getBlockState(pos).randomTick(level, pos, level.getRandom());
		}

		helper.assertBlockProperty(PLACE, WillowBlock.AGE, 3);
		helper.succeed();
	}

	@GameTest
	public void theBasketInHandTakesWhatGrows(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Baskets.GATHERING_BASKET));
		pickUp(helper, player, new ItemStack(Items.SWEET_BERRIES, 40));
		pickUp(helper, player, new ItemStack(Harvesting.PLANT_FIBRE, 40));
		pickUp(helper, player, new ItemStack(Items.COBBLESTONE, 3));

		BundleContents contents = player.getOffhandItem().getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY);
		int held = contents.itemCopies().mapToInt(ItemStack::getCount).sum();
		helper.assertTrue(held == 64, "the basket holds " + held);
		helper.assertTrue(contents.itemCopies().filter(stack -> stack.is(Items.SWEET_BERRIES)).allMatch(stack -> stack.has(Spoiling.FRESHNESS)), "berries without a date");
		helper.assertTrue(player.getInventory().countItem(Harvesting.PLANT_FIBRE) == 16, "the rest should go to the inventory");
		helper.assertTrue(player.getInventory().countItem(Items.COBBLESTONE) == 3, "stones do not belong in the basket");
		helper.succeed();
	}

	@GameTest
	public void aFishTrapHoldsThreeFish(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 1, 0, 4, 2, 4).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
		helper.setBlock(PLACE, Baskets.FISH_TRAP);
		FishTrapBlockEntity trap = helper.getBlockEntity(PLACE, FishTrapBlockEntity.class);
		for (int i = 0; i < 5; i++) {
			trap.catchFish(helper.getLevel());
		}

		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 3, 1));
		helper.useBlock(PLACE, player);
		int fish = player.getInventory().countItem(Items.COD) + player.getInventory().countItem(Items.SALMON) + player.getInventory().countItem(Items.TROPICAL_FISH);
		helper.assertTrue(fish == 3, "got " + fish + " fish");
		helper.assertTrue(trap.fish(0).isEmpty(), "fish left behind");
		helper.succeed();
	}

	@GameTest
	public void aBasketSpillsWhenBroken(final GameTestHelper helper) {
		helper.setBlock(PLACE, Baskets.BASKET);
		helper.getBlockEntity(PLACE, BasketBlockEntity.class).setItem(17, new ItemStack(Items.APPLE, 7));
		helper.getLevel().destroyBlock(helper.absolutePos(PLACE), true);
		helper.assertItemEntityCountIs(Items.APPLE, PLACE, 2.0, 7);
		helper.assertItemEntityCountIs(Baskets.BASKET_ITEM, PLACE, 2.0, 1);
		helper.succeed();
	}

	private static void pickUp(final GameTestHelper helper, final ServerPlayer player, final ItemStack stack) {
		Vec3 pos = player.position();
		ItemEntity item = new ItemEntity(helper.getLevel(), pos.x, pos.y, pos.z, stack);
		item.setNoPickUpDelay();
		item.playerTouch(player);
	}
}
