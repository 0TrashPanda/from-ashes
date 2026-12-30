package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.cooking.CookingPotBlock;
import dev.trashpanda.fromashes.cooking.CookingPotBlockEntity;
import dev.trashpanda.fromashes.cooking.TallowCakeBlock;
import dev.trashpanda.fromashes.food.Spoiling;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.lamp.LampBlock;
import dev.trashpanda.fromashes.lamp.LampBlockEntity;
import dev.trashpanda.fromashes.lamp.Lamps;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.List;
import java.util.function.Consumer;

public class TallowTests {
	private static final BlockPos POT = new BlockPos(2, 2, 2);
	/** Enough for one round of the pot. */
	private static final int ROUND = 25;

	@GameTest(maxTicks = 200)
	public void aFullPotGivesACake(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		fill(helper, player, 4, 8);
		content(helper, CookingPotBlock.Content.FAT);
		change(helper, tag -> tag.putInt("progress", 1_000));
		helper.startSequence()
			.thenIdle(ROUND)
			.thenExecute(() -> {
				content(helper, CookingPotBlock.Content.SOFT_FAT);
				change(helper, tag -> {
					tag.putInt("progress", 2_390);
					// Two minutes on the fire, which the test skips.
					tag.putFloat("heat", 100.0F);
				});
			})
			.thenIdle(ROUND)
			.thenExecute(() -> {
				content(helper, CookingPotBlock.Content.GOLDEN_FAT);
				float health = player.getHealth();
				use(helper, player, ItemStack.EMPTY);
				helper.assertTrue(player.getHealth() < health, "boiling fat does not hurt");
				helper.assertTrue(player.getInventory().isEmpty(), "a bare hand got something");
				content(helper, CookingPotBlock.Content.GOLDEN_FAT);
				use(helper, player, new ItemStack(Cooking.WOODEN_SPOON));
				has(helper, player, Cooking.FAT_SCRAPS, 4);
			})
			.thenIdle(ROUND)
			.thenExecute(() -> {
				content(helper, CookingPotBlock.Content.CLEAR_FAT);
				goCold(helper);
			})
			.thenIdle(ROUND)
			.thenExecute(() -> {
				content(helper, CookingPotBlock.Content.TALLOW);
				use(helper, player, ItemStack.EMPTY);
				has(helper, player, Cooking.TALLOW_CAKE_ITEM, 1);
				has(helper, player, Cooking.FAT_SCRAPS, 4);
				content(helper, CookingPotBlock.Content.NOTHING);
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void aSmallFillingGivesPiecesAndTheScrapsComeAlong(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		fill(helper, player, 2, 3);
		change(helper, tag -> tag.putInt("progress", 2_390));
		helper.startSequence()
			.thenIdle(ROUND)
			.thenExecute(() -> goCold(helper))
			.thenIdle(ROUND)
			.thenExecute(() -> {
				use(helper, player, ItemStack.EMPTY);
				has(helper, player, Cooking.TALLOW, 3);
				has(helper, player, Cooking.FAT_SCRAPS, 2);
				has(helper, player, Cooking.TALLOW_CAKE_ITEM, 0);
			})
			.thenSucceed();
	}

	/** Whoever has no spoon waits, and nobody is stuck. */
	@GameTest(maxTicks = 100)
	public void aWarmPotLetsTheHandIn(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		fill(helper, player, 1, 2);
		change(helper, tag -> tag.putInt("progress", 2_390));
		helper.runAfterDelay(ROUND, () -> {
			change(helper, tag -> tag.putFloat("heat", 45.0F));
			float health = player.getHealth();
			use(helper, player, ItemStack.EMPTY);
			has(helper, player, Cooking.FAT_SCRAPS, 1);
			helper.assertTrue(player.getHealth() == health, "a warm pot hurts");
			helper.succeed();
		});
	}

	/** The fat that turned into scraps is gone, or one pot would give scraps for ever. */
	@GameTest(maxTicks = 100)
	public void aBrokenPotGivesNothingTwice(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		fill(helper, player, 4, 8);
		change(helper, tag -> tag.putInt("progress", 2_390));
		helper.runAfterDelay(ROUND, () -> {
			change(helper, tag -> tag.putFloat("heat", 100.0F));
			use(helper, player, new ItemStack(Cooking.WOODEN_SPOON));
			helper.destroyBlock(POT);
			helper.assertItemEntityCountIs(Butchering.FAT, POT, 3.0, 4);
			helper.assertItemEntityCountIs(Cooking.TALLOW_CAKE_ITEM, POT, 3.0, 0);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void fatWithFoodIsStillStew(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		fill(helper, player, 1, 1);
		use(helper, player, new ItemStack(Items.CARROT));
		content(helper, CookingPotBlock.Content.RAW);
		change(helper, tag -> tag.putInt("progress", 1_190));
		helper.runAfterDelay(ROUND, () -> {
			content(helper, CookingPotBlock.Content.STEW);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void hotDyesNeedASpoon(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		use(helper, player, Drinking.bowlOf(WaterQuality.STILL));
		use(helper, player, new ItemStack(Harvesting.BARK));
		player.getInventory().clearContent();
		change(helper, tag -> tag.putInt("progress", 1_190));
		helper.runAfterDelay(ROUND, () -> {
			change(helper, tag -> tag.putFloat("heat", 100.0F));
			Item brown = Items.DYE.pick(DyeColor.BROWN);
			float health = player.getHealth();
			use(helper, player, ItemStack.EMPTY);
			helper.assertTrue(player.getHealth() < health, "a hot dye bath does not hurt");
			has(helper, player, brown, 0);
			use(helper, player, new ItemStack(Cooking.WOODEN_SPOON));
			has(helper, player, brown, 2);
			helper.succeed();
		});
	}

	@GameTest
	public void theCakeIsCutUpPieceByPiece(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		helper.setBlock(POT.below(), Blocks.STONE);
		helper.setBlock(POT, Cooking.TALLOW_CAKE);
		helper.assertTrue(drops(helper).size() == 1 && drops(helper).getFirst().is(Cooking.TALLOW_CAKE_ITEM), "a whole cake drops " + drops(helper));
		use(helper, player, ItemStack.EMPTY);
		helper.assertBlockProperty(POT, TallowCakeBlock.PIECES, 8);
		for (int left = 7; left > 0; left--) {
			use(helper, player, new ItemStack(ToolItems.KNIFE));
			helper.assertBlockProperty(POT, TallowCakeBlock.PIECES, left);
			List<ItemStack> drops = drops(helper);
			helper.assertTrue(drops.size() == 1 && drops.getFirst().is(Cooking.TALLOW) && drops.getFirst().getCount() == left, left + " pieces drop " + drops);
		}

		use(helper, player, new ItemStack(ToolItems.KNIFE));
		helper.assertBlockNotPresent(Cooking.TALLOW_CAKE, POT);
		has(helper, player, Cooking.TALLOW, 8);
		helper.succeed();
	}

	@GameTest
	public void onlyTallowKeeps(final GameTestHelper helper) {
		helper.assertTrue(Spoiling.life(new ItemStack(Butchering.FAT)) == 4 * 24_000, "raw fat lasts " + Spoiling.life(new ItemStack(Butchering.FAT)));
		helper.assertTrue(Spoiling.life(new ItemStack(Cooking.TALLOW)) == 0 && Spoiling.life(new ItemStack(Cooking.TALLOW_CAKE_ITEM)) == 0, "tallow goes off");
		helper.succeed();
	}

	@GameTest
	public void aSpoonIsCarvedFromWood(final GameTestHelper helper) {
		CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.OAK_PLANKS), new ItemStack(ToolItems.KNIFE)));
		ItemStack made = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
		helper.assertTrue(made.is(Cooking.WOODEN_SPOON), "made " + made);
		helper.succeed();
	}

	@GameTest
	public void rawFatBurnsShorterAndSmokes(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		helper.setBlock(POT.below(), Blocks.STONE);
		helper.setBlock(POT, Lamps.LAMP);
		use(helper, player, new ItemStack(Cooking.TALLOW));
		helper.assertBlockProperty(POT, LampBlock.SMOKY, false);
		helper.assertTrue(left(helper) == LampBlockEntity.LUMP, "tallow burns " + left(helper));
		use(helper, player, new ItemStack(Butchering.FAT));
		helper.assertBlockProperty(POT, LampBlock.SMOKY, true);
		helper.assertTrue(left(helper) > LampBlockEntity.LUMP && left(helper) < 2 * LampBlockEntity.LUMP, "raw fat makes it " + left(helper));
		helper.succeed();
	}

	private static int left(final GameTestHelper helper) {
		return helper.getBlockEntity(POT, LampBlockEntity.class).collectComponents().getOrDefault(Lamps.LEFT, 0);
	}

	private static List<ItemStack> drops(final GameTestHelper helper) {
		return Block.getDrops(helper.getBlockState(POT), helper.getLevel(), helper.absolutePos(POT), null, null, ItemStack.EMPTY);
	}

	private static ServerPlayer start(final GameTestHelper helper) {
		helper.setBlock(POT.below(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		helper.setBlock(POT, Cooking.POT);
		return TestPlayers.survival(helper, new BlockPos(1, 1, 1));
	}

	private static void fill(final GameTestHelper helper, final ServerPlayer player, final int bowls, final int fat) {
		for (int i = 0; i < bowls; i++) {
			use(helper, player, Drinking.bowlOf(WaterQuality.STILL));
		}

		for (int i = 0; i < fat; i++) {
			use(helper, player, new ItemStack(Butchering.FAT));
			helper.assertTrue(player.getMainHandItem().isEmpty(), "piece " + i + " is not in the pot");
		}

		player.getInventory().clearContent();
	}

	private static void goCold(final GameTestHelper helper) {
		helper.setBlock(POT.below(), Blocks.STONE);
		change(helper, tag -> tag.putLong("clock", helper.getLevel().getOverworldClockTime() - 6_000));
	}

	private static void use(final GameTestHelper helper, final ServerPlayer player, final ItemStack held) {
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		helper.useBlock(POT, player);
	}

	private static void has(final GameTestHelper helper, final ServerPlayer player, final Item item, final int count) {
		int found = player.getInventory().countItem(item);
		helper.assertTrue(found == count, found + " of " + item + " and not " + count);
	}

	private static void content(final GameTestHelper helper, final CookingPotBlock.Content content) {
		helper.assertBlockProperty(POT, CookingPotBlock.CONTENT, content);
	}

	private static void change(final GameTestHelper helper, final Consumer<CompoundTag> change) {
		CookingPotBlockEntity pot = helper.getBlockEntity(POT, CookingPotBlockEntity.class);
		var registries = helper.getLevel().registryAccess();
		CompoundTag tag = pot.saveCustomOnly(registries);
		change.accept(tag);
		pot.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
	}
}
