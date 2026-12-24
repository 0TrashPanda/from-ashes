package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.flax.Flax;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import dev.trashpanda.fromashes.vanilla.RemovedRecipe;
import dev.trashpanda.fromashes.vanilla.VanillaChanges;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Vanilla recipes that wait for a later age, and those that ask for something else here. */
public class RecipeTests {
	private static final BlockPos POS = new BlockPos(3, 2, 3);

	@GameTest
	public void recipesOfLaterAgesAreGone(final GameTestHelper helper) {
		List<String> gone = new ArrayList<>(List.of("repair_item", "grindstone", "spyglass", "lightning_rod", "copper_block", "cut_copper", "cut_copper_slab",
			"cut_copper_stairs", "chiseled_copper", "copper_bulb", "copper_door", "copper_trapdoor", "copper_bars", "copper_grate", "copper_chain", "copper_chest"));
		helper.getLevel().recipeAccess().getRecipes().stream().map(recipe -> recipe.id().identifier().getPath())
			.filter(name -> name.startsWith("suspicious_stew_from_") || name.endsWith("_concrete_powder")).forEach(gone::add);
		helper.assertTrue(gone.size() == 16 + 17 + 16, "expected other recipes: " + gone);
		for (String name : gone) {
			var recipe = helper.getLevel().recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, Identifier.withDefaultNamespace(name)));
			helper.assertTrue(recipe.isPresent() && recipe.get().value() instanceof RemovedRecipe, name + " can still be crafted");
		}

		Stream.of("spyglass", "grindstone", "copper_block", "waxed_oxidized_lightning_rod", "weathered_copper_chest", "waxed_exposed_copper", "red_concrete_powder", "red_concrete")
			.forEach(name -> helper.assertTrue(new ItemStack(item(name)).is(VanillaChanges.REMOVED), name + " is not hidden"));
		Stream.of("copper_pickaxe", "copper_shovel", "copper_hoe", "copper_helmet", "copper_chestplate", "copper_leggings", "copper_boots").forEach(name -> {
			var recipe = helper.getLevel().recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, Identifier.withDefaultNamespace(name)));
			helper.assertTrue(recipe.isPresent() && !(recipe.get().value() instanceof RemovedRecipe), name + " should stay");
		});
		helper.assertTrue(craft(helper, List.of(new ItemStack(Items.COPPER_BLOCK.weathering().unaffected()))).is(Items.COPPER_INGOT), "an old copper block cannot be taken apart");
		helper.succeed();
	}

	/** Vanilla would give back a blank knife, without its blade. */
	@GameTest
	public void twoWornKnivesDoNotMakeOne(final GameTestHelper helper) {
		var materials = helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY);
		ItemStack knife = ToolItems.KNIFE.assemble(new ToolParts(materials.getOrThrow(Materials.key("flint")), materials.getOrThrow(Materials.key("wood")),
			materials.getOrThrow(Materials.key("plant_fibre"))));
		knife.setDamageValue(10);
		helper.assertTrue(craft(helper, List.of(knife, knife.copy())).isEmpty(), "two knives were combined");
		helper.succeed();
	}

	@GameTest
	public void clothesAreMended(final GameTestHelper helper) {
		record Mend(Item clothes, Item stuff, float share) {
		}

		ItemStack needle = new ItemStack(ToolItems.BONE_NEEDLE);
		ItemStack thread = new ItemStack(Harvesting.CORD);
		for (Mend mend : List.of(new Mend(Hides.FUR_HAT, Hides.PELT, 1.0F), new Mend(Hides.FUR_COAT, Hides.PELT, 0.5F), new Mend(Hides.FUR_TROUSERS, Hides.PELT, 0.75F),
			new Mend(Hides.FUR_BOOTS, Hides.PELT, 1.0F), new Mend(Items.LEATHER_HELMET, Items.LEATHER, 1.0F), new Mend(Items.LEATHER_CHESTPLATE, Items.LEATHER, 0.5F),
			new Mend(Items.LEATHER_LEGGINGS, Items.LEATHER, 0.75F), new Mend(Items.LEATHER_BOOTS, Items.LEATHER, 1.0F))) {
			ItemStack worn = new ItemStack(mend.clothes);
			ItemStack stuff = new ItemStack(mend.stuff);
			helper.assertTrue(craft(helper, List.of(needle, thread, stuff, worn)).isEmpty(), "there is nothing to mend on a new " + worn);
			int life = worn.getMaxDamage();
			worn.setDamageValue(life - 1);
			worn.set(DataComponents.DYED_COLOR, new DyedItemColor(0x336699));
			worn.set(DataComponents.CUSTOM_NAME, Component.literal("Old friend"));
			List<ItemStack> parts = List.of(needle, thread, stuff, worn);
			ItemStack mended = craft(helper, parts);
			helper.assertTrue(mended.is(mend.clothes) && mended.getDamageValue() == Math.max(0, life - 1 - (int)Math.ceil(life * mend.share)), "mended to " + mended + mended.getDamageValue());
			ItemStack compare = worn.copy();
			compare.setDamageValue(mended.getDamageValue());
			helper.assertTrue(ItemStack.matches(mended, compare), "something else changed about " + mended);
			List<ItemStack> left = find(helper, grid(parts)).getRemainingItems(grid(parts)).stream().filter(stack -> !stack.isEmpty()).toList();
			helper.assertTrue(left.size() == 1 && left.getFirst().is(ToolItems.BONE_NEEDLE) && left.getFirst().getDamageValue() == 1, "left are " + left);

			Item other = mend.stuff == Items.LEATHER ? Hides.PELT : Items.LEATHER;
			helper.assertTrue(craft(helper, List.of(needle, thread, new ItemStack(other), worn)).isEmpty(), "mended with " + other);
			worn.setDamageValue(1);
			helper.assertTrue(craft(helper, List.of(needle, thread, stuff, worn)).getDamageValue() == 0, "better than new");
		}

		helper.succeed();
	}

	@GameTest
	public void stoneIsCutWithAHammer(final GameTestHelper helper) {
		ItemStack hammer = new ItemStack(ToolItems.HAMMER);
		record Cut(String from, int count, String to, int gives) {
		}

		for (Cut cut : List.of(new Cut("stone", 4, "stone_bricks", 4), new Cut("calcite", 4, "polished_calcite", 4), new Cut("sandstone", 4, "cut_sandstone", 4),
			new Cut("calcite", 2, "calcite_pillar", 2), new Cut("stone_brick_slab", 2, "chiseled_stone_bricks", 1), new Cut("stone", 3, "stone_slab", 6),
			new Cut("polished_granite", 6, "polished_granite_stairs", 4))) {
			List<ItemStack> grid = new ArrayList<>(Collections.nCopies(cut.count, new ItemStack(item(cut.from))));
			helper.assertTrue(craft(helper, grid).isEmpty(), cut.to + " needs no hammer");
			grid.add(hammer);
			ItemStack result = craft(helper, grid);
			helper.assertTrue(result.is(item(cut.to)) && result.getCount() == cut.gives, "no " + cut.to + " but " + result);
			ItemStack left = find(helper, grid(grid)).getRemainingItems(grid(grid)).stream().filter(stack -> !stack.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
			helper.assertTrue(left.is(ToolItems.HAMMER) && left.getDamageValue() == 1, "the hammer is not worn but " + left);
		}

		// Stacking stones takes no tool.
		helper.assertTrue(craft(helper, Collections.nCopies(6, new ItemStack(Items.COBBLESTONE))).is(item("cobblestone_wall")), "no wall");
		helper.succeed();
	}

	/** Four chunks for a block, while the ground gives three, and a block that is made this way never turns back into chunks. */
	@GameTest
	public void chunksAreHammeredIntoStone(final GameTestHelper helper) {
		ItemStack hammer = new ItemStack(ToolItems.HAMMER);
		for (var made : Map.of(Rock.LIMESTONE, Blocks.STONE, Rock.GRANITE, Blocks.GRANITE, Rock.SANDSTONE, Blocks.SANDSTONE, Rock.BASALT, Blocks.BASALT).entrySet()) {
			ItemStack chunk = new ItemStack(GeologyBlocks.chunk(made.getKey()));
			ItemStack block = craft(helper, List.of(chunk, chunk, chunk, chunk, hammer));
			helper.assertTrue(block.is(made.getValue().asItem()) && block.getCount() == 1, "no " + made.getValue() + " but " + block);
			helper.assertTrue(craft(helper, List.of(chunk, chunk, chunk, hammer)).isEmpty(), "three chunks are enough");

			ItemStack mineral = new ItemStack(GeologyBlocks.chunk(Mineral.HEMATITE));
			helper.assertTrue(craft(helper, List.of(chunk, chunk, chunk, mineral, hammer)).isEmpty(), "a mineral is lost in the stone");
			helper.setBlock(POS, made.getValue());
			List<ItemStack> drops = Block.getDrops(helper.getBlockState(POS), helper.getLevel(), helper.absolutePos(POS), null, null, new ItemStack(Items.IRON_PICKAXE));
			helper.assertTrue(drops.size() == 1 && drops.getFirst().getCount() == 1, made.getValue() + " drops " + drops);
			Set<Item> again = DyeTests.craftable(helper, new HashSet<>(List.of(drops.getFirst().getItem(), block.getItem(), ToolItems.HAMMER)));
			helper.assertTrue(again.stream().noneMatch(item -> BuiltInRegistries.ITEM.getKey(item).getPath().endsWith("_chunk")), "chunks out of " + block);
			helper.assertTrue(again.stream().allMatch(item -> Refining.strike(new ItemStack(item)) == null), "a crushing stone takes " + block);
		}

		helper.succeed();
	}

	@GameTest
	public void stoneBricksAndAnArmourStandFromScratch(final GameTestHelper helper) {
		Set<Item> found = Set.of(GeologyBlocks.chunk(Rock.LIMESTONE), GeologyBlocks.chunk(Rock.GRANITE), GeologyBlocks.chunk(Rock.SANDSTONE), GeologyBlocks.chunk(Rock.BASALT),
			Items.STICK, ToolItems.HAMMER);
		Set<Item> made = DyeTests.craftable(helper, found);
		Stream.of("stone", "stone_bricks", "stone_slab", "stone_stairs", "chiseled_stone_bricks", "polished_granite", "cut_sandstone", "polished_basalt", "armor_stand")
			.forEach(name -> helper.assertTrue(made.contains(item(name)), name + " cannot be made"));
		helper.succeed();
	}

	@GameTest
	public void signsHangFromRopeAndArmourOnAStand(final GameTestHelper helper) {
		ItemStack rope = new ItemStack(Flax.ROPE);
		for (var entry : BuiltInRegistries.ITEM.entrySet()) {
			String name = entry.getKey().identifier().getPath();
			if (!name.endsWith("_hanging_sign")) {
				continue;
			}

			String wood = name.replace("_hanging_sign", "");
			ItemStack log = new ItemStack(item("stripped_" + wood + (wood.equals("bamboo") ? "_block" : wood.equals("crimson") || wood.equals("warped") ? "_stem" : "_log")));
			ItemStack sign = craft(helper, List.of(rope, ItemStack.EMPTY, rope, log, log, log, log, log, log));
			helper.assertTrue(sign.is(entry.getValue()) && sign.getCount() == 6, "no " + name);
		}

		ItemStack stick = new ItemStack(Items.STICK);
		ItemStack slab = new ItemStack(item("stone_slab"));
		helper.assertTrue(craft(helper, List.of(stick, stick, stick, ItemStack.EMPTY, stick, ItemStack.EMPTY, stick, slab, stick)).is(Items.ARMOR_STAND), "no armour stand");
		helper.succeed();
	}

	@GameTest
	public void anAxeStripsLogs(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, POS.west());
		ItemStack axe = new ItemStack(ToolItems.AXE);
		player.setItemInHand(InteractionHand.MAIN_HAND, axe);
		helper.setBlock(POS, Blocks.OAK_LOG);
		helper.useBlock(POS, player);
		helper.assertBlockPresent(Blocks.STRIPPED_OAK_LOG, POS);
		helper.assertTrue(axe.getDamageValue() == 1, "the axe does not wear");
		helper.assertItemEntityPresent(Harvesting.BARK, POS, 3.0);
		helper.succeed();
	}

	private static Item item(final String name) {
		return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(name));
	}

	private static CraftingInput grid(final List<ItemStack> parts) {
		List<ItemStack> grid = new ArrayList<>(parts);
		while (grid.size() < 9) {
			grid.add(ItemStack.EMPTY);
		}

		return CraftingInput.of(3, 3, grid);
	}

	private static net.minecraft.world.item.crafting.CraftingRecipe find(final GameTestHelper helper, final CraftingInput input) {
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value()).orElse(null);
	}

	private static ItemStack craft(final GameTestHelper helper, final List<ItemStack> parts) {
		CraftingInput input = grid(parts);
		var recipe = find(helper, input);
		return recipe == null ? ItemStack.EMPTY : recipe.assemble(input);
	}
}
