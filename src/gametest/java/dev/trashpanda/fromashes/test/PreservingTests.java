package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.food.Freshness;
import dev.trashpanda.fromashes.food.Spoiling;
import dev.trashpanda.fromashes.preserving.Preserving;
import dev.trashpanda.fromashes.preserving.RackBlockEntity;
import dev.trashpanda.fromashes.thirst.Thirst;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.List;

public class PreservingTests {
	private static final BlockPos RACK = new BlockPos(2, 2, 2);

	@GameTest(maxTicks = 100)
	public void foodDriesInTheAir(final GameTestHelper helper) {
		helper.setBlock(RACK.below(), Blocks.STONE);
		preserve(helper, Preserving.DRIED_MEAT, Preserving.DRIED_FISH);
	}

	@GameTest(maxTicks = 100)
	public void aCampfireSmokesIt(final GameTestHelper helper) {
		helper.setBlock(RACK.below(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		preserve(helper, Preserving.SMOKED_MEAT, Preserving.SMOKED_FISH);
	}

	/** The rack must not count the time before the food hung there. */
	@GameTest(maxTicks = 100)
	public void freshFoodTakesItsTime(final GameTestHelper helper) {
		helper.setBlock(RACK.below(), Blocks.STONE);
		helper.setBlock(RACK, Preserving.RACK);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		use(helper, player, new ItemStack(Items.BEEF));
		helper.runAfterDelay(85, () -> {
			RackBlockEntity rack = helper.getBlockEntity(RACK, RackBlockEntity.class);
			int progress = rack.saveCustomOnly(helper.getLevel().registryAccess()).getIntArray("progress").orElseThrow()[0];
			helper.assertTrue(progress > 0 && progress < 1000, "progress is " + progress);
			TestPlayers.sneak(player);
			use(helper, player, ItemStack.EMPTY);
			helper.assertTrue(player.getInventory().countItem(Items.BEEF) == 1, "sneaking should take it back");
			helper.succeed();
		});
	}

	@GameTest
	public void saltDoesNotMakeOldFoodFresh(final GameTestHelper helper) {
		var level = helper.getLevel();
		ItemStack old = new ItemStack(Items.COD);
		old.set(Spoiling.FRESHNESS, new Freshness(Spoiling.life(old) * 4 / 5, 0));
		var input = CraftingInput.of(2, 1, List.of(old, new ItemStack(Cooking.SALT)));
		ItemStack salted = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value().assemble(input);
		helper.assertTrue(salted.is(Preserving.SALTED_FISH) && Spoiling.stage(salted) == Freshness.Stage.ALMOST_ROTTEN, "got " + salted + ", " + Spoiling.stage(salted));
		helper.succeed();
	}

	@GameTest
	public void saltMakesThirsty(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.doTick();
		Thirst.set(player, 10.0F);
		new ItemStack(Preserving.SALTED_MEAT).finishUsingItem(helper.getLevel(), player);
		helper.assertTrue(Thirst.of(player) == 8.0F, "water is " + Thirst.of(player));
		helper.succeed();
	}

	private static void preserve(final GameTestHelper helper, final Item meat, final Item fish) {
		helper.setBlock(RACK, Preserving.RACK);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		use(helper, player, new ItemStack(Items.BEEF, 3));
		helper.useBlock(RACK, player);
		helper.useBlock(RACK, player);
		helper.assertTrue(player.getMainHandItem().isEmpty(), "beef left over");
		ItemStack cod = new ItemStack(Items.COD, 2);
		use(helper, player, cod);
		helper.useBlock(RACK, player);
		helper.assertTrue(cod.getCount() == 1, "a fifth place on the rack");
		use(helper, player, ItemStack.EMPTY);
		helper.assertTrue(player.getInventory().isEmpty(), "taken before it was dry");

		RackBlockEntity rack = helper.getBlockEntity(RACK, RackBlockEntity.class);
		var registries = helper.getLevel().registryAccess();
		CompoundTag tag = rack.saveCustomOnly(registries);
		tag.putIntArray("progress", new int[]{11_999, 11_999, 11_999, 11_999});
		tag.putIntArray("smoke", meat == Preserving.SMOKED_MEAT ? new int[]{11_999, 11_999, 11_999, 11_999} : new int[4]);
		rack.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
		helper.runAfterDelay(45, () -> {
			use(helper, player, ItemStack.EMPTY);
			helper.assertTrue(player.getInventory().countItem(meat) == 3 && player.getInventory().countItem(fish) == 1, "wrong food");
			helper.succeed();
		});
	}

	private static void use(final GameTestHelper helper, final ServerPlayer player, final ItemStack held) {
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		helper.useBlock(RACK, player);
	}
}
