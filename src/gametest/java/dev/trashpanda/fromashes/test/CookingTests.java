package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.cooking.CookingPotBlock;
import dev.trashpanda.fromashes.cooking.CookingPotBlockEntity;
import dev.trashpanda.fromashes.food.Diet;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.List;

public class CookingTests {
	private static final BlockPos POT = new BlockPos(2, 2, 2);

	@GameTest(maxTicks = 100)
	public void stewFeedsEveryoneWithABowl(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		use(helper, player, new ItemStack(Items.BEEF));
		helper.assertTrue(player.getMainHandItem().getCount() == 1, "no water yet, so no beef");
		for (int bowl = 0; bowl < 2; bowl++) {
			use(helper, player, Drinking.bowlOf(WaterQuality.STILL));
			helper.assertTrue(player.getMainHandItem().is(Items.BOWL), "not poured");
		}

		for (ItemStack food : List.of(new ItemStack(Items.BEEF), new ItemStack(Items.CARROT), new ItemStack(Items.BROWN_MUSHROOM))) {
			use(helper, player, food);
		}

		content(helper, CookingPotBlock.Content.RAW);
		progress(helper, 1_190);
		helper.runAfterDelay(25, () -> {
			content(helper, CookingPotBlock.Content.STEW);
			for (int bowl = 0; bowl < 2; bowl++) {
				use(helper, player, new ItemStack(Items.BOWL));
				ItemStack stew = player.getMainHandItem();
				helper.assertTrue(stew.is(Cooking.STEW), "no stew");
				// Steak 8, carrot 3 and mushroom 2, times 1.2, over two bowls.
				helper.assertTrue(stew.get(DataComponents.FOOD).nutrition() == 8, "fills " + stew.get(DataComponents.FOOD).nutrition());
				helper.assertTrue(Diet.groupsOf(stew).equals(List.of(Diet.Group.MEAT, Diet.Group.VEGETABLES)), "wrong groups");
			}

			content(helper, CookingPotBlock.Content.NOTHING);
			ItemStack left = player.getMainHandItem().finishUsingItem(helper.getLevel(), player);
			helper.assertTrue(left.is(Items.BOWL), "the bowl is gone");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void boilingMakesWaterClean(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		use(helper, player, Drinking.bowlOf(WaterQuality.STILL));
		progress(helper, 590);
		helper.runAfterDelay(25, () -> {
			use(helper, player, new ItemStack(Drinking.JUG));
			helper.assertTrue(player.getMainHandItem().get(Drinking.WATER) == WaterQuality.CLEAN, "not clean");
			content(helper, CookingPotBlock.Content.NOTHING);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void seaWaterLeavesSalt(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		use(helper, player, Drinking.bowlOf(WaterQuality.SALT));
		progress(helper, 590);
		helper.runAfterDelay(25, () -> {
			content(helper, CookingPotBlock.Content.SALT);
			use(helper, player, ItemStack.EMPTY);
			helper.assertTrue(player.getInventory().countItem(Cooking.SALT) == 1, "no salt");
			content(helper, CookingPotBlock.Content.NOTHING);
			helper.succeed();
		});
	}

	private static ServerPlayer start(final GameTestHelper helper) {
		helper.setBlock(POT.below(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		helper.setBlock(POT, Cooking.POT);
		return TestPlayers.survival(helper, new BlockPos(1, 1, 1));
	}

	private static void use(final GameTestHelper helper, final ServerPlayer player, final ItemStack held) {
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		helper.useBlock(POT, player);
	}

	private static void content(final GameTestHelper helper, final CookingPotBlock.Content content) {
		helper.assertBlockProperty(POT, CookingPotBlock.CONTENT, content);
	}

	private static void progress(final GameTestHelper helper, final int progress) {
		CookingPotBlockEntity pot = helper.getBlockEntity(POT, CookingPotBlockEntity.class);
		var registries = helper.getLevel().registryAccess();
		CompoundTag tag = pot.saveCustomOnly(registries);
		tag.putInt("progress", progress);
		pot.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
	}
}
