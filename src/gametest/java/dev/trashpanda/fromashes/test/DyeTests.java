package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.cooking.CookingPotBlock;
import dev.trashpanda.fromashes.cooking.CookingPotBlockEntity;
import dev.trashpanda.fromashes.cooking.DyeBath;
import dev.trashpanda.fromashes.flax.Flax;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import dev.trashpanda.fromashes.tools.ToolCraftingRecipe;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DyeTests {
	private static final BlockPos POT = new BlockPos(2, 2, 2);
	/** What the stone age finds, digs, hunts and refines without a furnace. Everything else has to follow from this. */
	private static final Set<Item> FOUND = Set.of(
		GeologyBlocks.chunk(Rock.LIMESTONE), GeologyBlocks.soil(Rock.LIMESTONE).asItem(), GeologyBlocks.IRON_STAINED_SOIL.asItem(), GeologyBlocks.COPPER_STAINED_SOIL.asItem(),
		Refining.RED_OCHRE, Refining.MALACHITE, Items.COPPER_NUGGET, Items.CLAY_BALL, Items.CHARCOAL, Cooking.SALT,
		Items.BONE, Items.INK_SAC, Butchering.FAT, Items.OAK_LOG, Harvesting.BARK, Harvesting.PLANT_FIBRE, Harvesting.CONIFER_NEEDLES, Items.LEAF_LITTER, Items.CACTUS,
		Items.GLOW_LICHEN, Items.SWEET_BERRIES, Items.BEETROOT, Items.POPPY, Items.DANDELION, Items.CORNFLOWER, Items.OXEYE_DAISY, Items.ALLIUM,
		Items.PEONY, Items.ROSE_BUSH, Items.LILY_OF_THE_VALLEY, Items.WILDFLOWERS, Items.ORANGE_TULIP, Items.STRING,
		ToolItems.HAMMER, ToolItems.KNIFE, ToolItems.AXE
	);

	@GameTest
	public void everyColourIsReachedInTheStoneAge(final GameTestHelper helper) {
		List<CraftingRecipe> recipes = recipes(helper);
		Set<Item> found = new HashSet<>(FOUND);
		FOUND.stream().map(item -> DyeBath.color(new ItemStack(item))).filter(color -> color != null).forEach(color -> found.add(Items.DYE.pick(color)));
		Set<Item> have = craftable(helper, found);
		for (Item later : List.of(Items.FURNACE, Items.GLASS, Items.IRON_INGOT, Items.LAPIS_LAZULI, Items.BLAZE_POWDER)) {
			helper.assertTrue(!have.contains(later), later + " should not be needed");
		}

		for (DyeColor color : DyeColor.values()) {
			Item dye = Items.DYE.pick(color);
			long ways = recipes.stream().filter(recipe -> isPossible(recipe, have) && recipe.assemble(CraftingInput.EMPTY).is(dye)).count()
				+ FOUND.stream().filter(item -> DyeBath.color(new ItemStack(item)) == color).count();
			// Light blue is only mixed, since the blue orchid is just a flower.
			helper.assertTrue(ways >= (color == DyeColor.LIGHT_BLUE ? 1 : 2), ways + " ways to " + color);
		}

		helper.succeed();
	}

	private static List<CraftingRecipe> recipes(final GameTestHelper helper) {
		return helper.getLevel().recipeAccess().getRecipes().stream().map(recipe -> recipe.value())
			.filter(recipe -> recipe instanceof ShapedRecipe || recipe instanceof ShapelessRecipe || recipe instanceof ToolCraftingRecipe)
			.map(CraftingRecipe.class::cast).toList();
	}

	/** Everything the crafting grid can make out of these, step by step, and the things themselves. */
	static Set<Item> craftable(final GameTestHelper helper, final Set<Item> found) {
		List<CraftingRecipe> recipes = recipes(helper);
		Set<Item> have = new HashSet<>(found);
		int before;
		do {
			before = have.size();
			recipes.stream().filter(recipe -> isPossible(recipe, have)).forEach(recipe -> have.add(recipe.assemble(CraftingInput.EMPTY).getItem()));
		} while (have.size() > before);

		return have;
	}

	private static boolean isPossible(final CraftingRecipe recipe, final Set<Item> have) {
		var ingredients = recipe.placementInfo().ingredients();
		return !ingredients.isEmpty() && ingredients.stream().allMatch(ingredient -> have.stream().anyMatch(item -> ingredient.test(new ItemStack(item))));
	}

	@GameTest
	public void groundColoursGiveDyes(final GameTestHelper helper) {
		ItemStack charcoal = new ItemStack(Items.CHARCOAL);
		ItemStack bark = new ItemStack(Harvesting.BARK);
		ItemStack rust = new ItemStack(GeologyBlocks.IRON_STAINED_SOIL);
		gives(helper, DyeColor.GREEN, 1, new ItemStack(Refining.MALACHITE));
		gives(helper, DyeColor.RED, 1, new ItemStack(Refining.RED_OCHRE));
		gives(helper, DyeColor.BLACK, 1, charcoal);
		gives(helper, DyeColor.BLACK, 2, bark, bark, new ItemStack(Refining.RED_OCHRE));
		gives(helper, DyeColor.WHITE, 2, new ItemStack(GeologyBlocks.chunk(Rock.LIMESTONE)), new ItemStack(ToolItems.HAMMER));
		gives(helper, DyeColor.LIGHT_GRAY, 1, new ItemStack(Items.CLAY_BALL));
		gives(helper, DyeColor.GRAY, 2, charcoal, new ItemStack(Items.CLAY_BALL));
		gives(helper, DyeColor.ORANGE, 2, rust);
		gives(helper, DyeColor.BROWN, 2, rust, charcoal);
		gives(helper, DyeColor.BLUE, 2, new ItemStack(GeologyBlocks.COPPER_STAINED_SOIL));
		gives(helper, DyeColor.CYAN, 2, new ItemStack(Items.COPPER_NUGGET), new ItemStack(Cooking.SALT));
		gives(helper, DyeColor.PINK, 1, new ItemStack(Items.SWEET_BERRIES), new ItemStack(Items.SWEET_BERRIES));
		helper.succeed();
	}

	@GameTest
	public void dyesColourWhatTheStoneAgeMakes(final GameTestHelper helper) {
		for (DyeColor color : DyeColor.values()) {
			ItemStack dye = new ItemStack(Items.DYE.pick(color));
			String name = color.getSerializedName();
			String other = color == DyeColor.WHITE ? "black_" : "white_";
			for (String kind : List.of("_wool", "_carpet", "_bed")) {
				helper.assertTrue(craft(helper, new ItemStack(item(other + kind.substring(1))), dye).is(item(name + kind)), "no " + name + kind);
			}

			ItemStack wool = new ItemStack(item(name + "_wool"));
			helper.assertTrue(craft(helper, wool, wool, wool, wool, wool, wool, ItemStack.EMPTY, new ItemStack(Items.STICK)).is(item(name + "_banner")), "no " + name + " banner");
			for (Item clothes : List.of(Items.LEATHER_CHESTPLATE, Hides.FUR_HAT, Hides.FUR_COAT, Hides.FUR_TROUSERS, Hides.FUR_BOOTS)) {
				ItemStack worn = new ItemStack(clothes);
				worn.setDamageValue(3);
				ItemStack dyed = craft(helper, worn, dye);
				helper.assertTrue(dyed.is(clothes) && dyed.has(DataComponents.DYED_COLOR) && dyed.getDamageValue() == 3, name + " does not colour " + clothes);
			}
		}

		ItemStack linen = new ItemStack(Flax.LINEN);
		helper.assertTrue(craft(helper, linen, linen, linen, linen, linen, linen, ItemStack.EMPTY, new ItemStack(Items.STICK)).is(item("white_banner")), "no linen banner");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void aPotDrawsTheColourOutOfPlants(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		use(helper, player, Drinking.bowlOf(WaterQuality.STILL));
		use(helper, player, new ItemStack(Harvesting.BARK));
		helper.assertTrue(player.getMainHandItem().isEmpty(), "the bark is not in the pot");
		helper.assertBlockProperty(POT, CookingPotBlock.CONTENT, CookingPotBlock.Content.DYE);
		helper.assertBlockProperty(POT, CookingPotBlock.COLOR, DyeColor.BROWN);
		use(helper, player, new ItemStack(Items.BEEF));
		helper.assertTrue(player.getMainHandItem().is(Items.BEEF), "beef in a dye bath");
		use(helper, player, new ItemStack(Items.GLOW_LICHEN));
		use(helper, player, new ItemStack(Items.POPPY));
		helper.assertTrue(player.getMainHandItem().is(Items.POPPY), "three pieces in one bowl of water");
		player.getInventory().clearContent();
		progress(helper, 1_190);
		helper.runAfterDelay(25, () -> {
			use(helper, player, ItemStack.EMPTY);
			helper.assertTrue(player.getInventory().countItem(Items.DYE.pick(DyeColor.BROWN)) == 2 && player.getInventory().countItem(Items.DYE.pick(DyeColor.PURPLE)) == 2, "other dyes");
			helper.assertBlockProperty(POT, CookingPotBlock.CONTENT, CookingPotBlock.Content.NOTHING);
			helper.succeed();
		});
	}

	@GameTest
	public void noDyeInTheStew(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		use(helper, player, Drinking.bowlOf(WaterQuality.STILL));
		use(helper, player, new ItemStack(Items.BEEF));
		use(helper, player, new ItemStack(Items.POPPY));
		helper.assertTrue(player.getMainHandItem().is(Items.POPPY), "a poppy in the stew");
		helper.assertBlockProperty(POT, CookingPotBlock.CONTENT, CookingPotBlock.Content.RAW);
		helper.succeed();
	}

	@GameTest
	public void aKnifeScrapesOffLichen(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
		helper.setBlock(POT.below(), Blocks.CLAY);
		helper.setBlock(POT, Blocks.GLOW_LICHEN.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOWN, true));
		player.gameMode.destroyBlock(helper.absolutePos(POT));
		helper.assertItemEntityPresent(Items.GLOW_LICHEN, POT, 3.0);
		helper.succeed();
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

	private static void progress(final GameTestHelper helper, final int progress) {
		CookingPotBlockEntity pot = helper.getBlockEntity(POT, CookingPotBlockEntity.class);
		var registries = helper.getLevel().registryAccess();
		CompoundTag tag = pot.saveCustomOnly(registries);
		tag.putInt("progress", progress);
		pot.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
	}

	private static Item item(final String name) {
		return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(name));
	}

	private static void gives(final GameTestHelper helper, final DyeColor color, final int count, final ItemStack... parts) {
		ItemStack result = craft(helper, parts);
		helper.assertTrue(result.is(Items.DYE.pick(color)) && result.getCount() == count, "no " + color + " but " + result);
	}

	private static ItemStack craft(final GameTestHelper helper, final ItemStack... parts) {
		List<ItemStack> grid = new ArrayList<>(List.of(parts));
		while (grid.size() < 9) {
			grid.add(ItemStack.EMPTY);
		}

		CraftingInput input = CraftingInput.of(3, 3, grid);
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
	}
}
