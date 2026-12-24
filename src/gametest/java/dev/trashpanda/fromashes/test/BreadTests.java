package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.food.Foods;
import dev.trashpanda.fromashes.food.Freshness;
import dev.trashpanda.fromashes.food.Spoiling;
import dev.trashpanda.fromashes.refining.CrushingStoneBlockEntity;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Optional;

public class BreadTests {
	private static final BlockPos AT = new BlockPos(2, 1, 2);

	private static Optional<RecipeHolder<CraftingRecipe>> recipe(final GameTestHelper helper, final CraftingInput input) {
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
	}

	private static CraftingInput dough(final WaterQuality water) {
		ItemStack flour = new ItemStack(Cooking.FLOUR);
		return CraftingInput.of(2, 2, List.of(flour, flour, flour, Drinking.bowlOf(water)));
	}

	@GameTest(maxTicks = 60)
	public void aHammerGrindsGrain(final GameTestHelper helper) {
		helper.setBlock(AT, Refining.CRUSHING_STONE);
		CrushingStoneBlockEntity stone = helper.getBlockEntity(AT, CrushingStoneBlockEntity.class);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 2));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 5));
		helper.useBlock(AT, player);
		helper.assertTrue(player.getMainHandItem().isEmpty(), "the wheat is not on the stone");
		player.setItemInHand(InteractionHand.MAIN_HAND, RefiningTests.hammer(helper));
		for (int tick = 1; tick <= 40; tick++) {
			helper.runAfterDelay(tick, () -> helper.useBlock(AT, player));
		}

		helper.runAfterDelay(55, () -> {
			ItemStack flour = stone.heap(CrushingStoneBlockEntity.CRUSHED);
			helper.assertTrue(flour.is(Cooking.FLOUR) && flour.getCount() == 3, "got " + flour);
			helper.assertTrue(stone.heap(CrushingStoneBlockEntity.WHOLE).getCount() == 2, "too little wheat was ground too");
			helper.assertTrue(player.getMainHandItem().getDamageValue() == 2, "wear " + player.getMainHandItem().getDamageValue());
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			helper.useBlock(AT, player);
			helper.assertTrue(player.getInventory().countItem(Cooking.FLOUR) == 3, "the flour does not come off the stone");
			helper.succeed();
		});
	}

	@GameTest
	public void doughNeedsFreshWaterAndLeavesTheBowl(final GameTestHelper helper) {
		for (WaterQuality water : WaterQuality.values()) {
			CraftingInput input = dough(water);
			boolean good = water != WaterQuality.SALT && water != WaterQuality.SNOW;
			var recipe = recipe(helper, input);
			helper.assertTrue(recipe.isPresent() == good, water + " water");
			if (good) {
				helper.assertTrue(recipe.get().value().assemble(input).is(Cooking.DOUGH), "no dough");
				List<ItemStack> left = recipe.get().value().getRemainingItems(input).stream().filter(stack -> !stack.isEmpty()).toList();
				helper.assertTrue(left.size() == 1 && left.getFirst().is(Items.BOWL), "left " + left);
			}
		}

		helper.succeed();
	}

	@GameTest
	public void nothingIsBakedWithoutAFire(final GameTestHelper helper) {
		ItemStack wheat = new ItemStack(Items.WHEAT);
		ItemStack sugar = new ItemStack(Items.SUGAR);
		ItemStack egg = new ItemStack(Items.EGG);
		ItemStack milk = new ItemStack(Items.MILK_BUCKET);
		helper.assertTrue(recipe(helper, CraftingInput.of(3, 1, List.of(wheat, wheat, wheat))).isEmpty(), "bread");
		helper.assertTrue(recipe(helper, CraftingInput.of(3, 1, List.of(wheat, new ItemStack(Items.COCOA_BEANS), wheat))).isEmpty(), "cookies");
		helper.assertTrue(recipe(helper, CraftingInput.of(3, 1, List.of(new ItemStack(Items.PUMPKIN), sugar, egg))).isEmpty(), "pumpkin pie");
		helper.assertTrue(recipe(helper, CraftingInput.of(3, 3, List.of(milk, milk, milk, sugar, egg, sugar, wheat, wheat, wheat))).isEmpty(), "cake");
		helper.succeed();
	}

	@GameTest(maxTicks = 700)
	public void aBurningCampfireBakesBread(final GameTestHelper helper) {
		BlockPos cold = AT.east(3);
		helper.setBlock(AT, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		helper.setBlock(cold, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(3, 1, 3));
		for (BlockPos fire : List.of(AT, cold)) {
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Cooking.DOUGH));
			helper.useBlock(fire, player);
		}

		helper.runAfterDelay(560, () -> helper.assertTrue(baked(helper) == 0, "baked too soon"));
		helper.succeedWhen(() -> {
			helper.assertTrue(baked(helper) == 1, "no bread");
			helper.assertTrue(helper.getBlockEntity(cold, CampfireBlockEntity.class).getItems().stream().anyMatch(stack -> stack.is(Cooking.DOUGH)), "baked without a fire");
		});
	}

	private static long baked(final GameTestHelper helper) {
		return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(AT)).inflate(3.0)).stream().filter(entity -> entity.getItem().is(Items.BREAD)).count();
	}

	@GameTest(maxTicks = 60)
	public void doughSpoilsAndFlourDoesNot(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		int now = (int) Math.floorDiv(helper.getLevel().getOverworldClockTime(), 6_000L);
		ItemStack dough = new ItemStack(Cooking.DOUGH, 2);
		dough.set(Spoiling.FRESHNESS, new Freshness(47_000, now - 400));
		player.getInventory().setItem(10, dough);
		player.getInventory().setItem(11, new ItemStack(Cooking.FLOUR, 3));
		helper.succeedWhen(() -> {
			helper.assertTrue(player.getInventory().getItem(10).is(Foods.ROTTEN_FOOD), "old dough is still fine");
			helper.assertTrue(!player.getInventory().getItem(11).has(Spoiling.FRESHNESS) && Spoiling.life(new ItemStack(Items.WHEAT)) == 0, "grain goes off");
		});
	}
}
