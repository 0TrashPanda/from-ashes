package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.boats.BoatWood;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.flax.Flax;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.woods.Wood;
import dev.trashpanda.fromashes.woods.Woods;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/** Whatever vanilla's birch can do, each of our woods can do too. */
public class WoodTests {
	private static final BlockPos PLACE = new BlockPos(3, 1, 3);

	private static Block block(final String name) {
		return BuiltInRegistries.BLOCK.getValue(Ashes.id(name));
	}

	private static List<Block> all(final Wood wood) {
		return BuiltInRegistries.BLOCK.stream().filter(block -> {
			var id = BuiltInRegistries.BLOCK.getKey(block);
			return id.getNamespace().equals(Ashes.MOD_ID) && (id.getPath().startsWith(wood.name() + "_") || id.getPath().startsWith("stripped_" + wood.name() + "_"))
				&& !id.getPath().endsWith("_leaves") && !id.getPath().endsWith("_sapling");
		}).toList();
	}

	/** With the same tags, every recipe, fire, rail and fuel treats it as wood. */
	@GameTest
	public void ourWoodsHaveTheTagsOfBirch(final GameTestHelper helper) {
		for (Wood wood : Woods.all()) {
			helper.assertTrue(all(wood).size() == 18, wood.name() + " has " + all(wood).size() + " blocks");
			for (Block block : all(wood)) {
				String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
				Block birch = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name.replace(wood.name(), "birch")));
				birch.defaultBlockState().tags().filter(tag -> !tag.location().getPath().equals("birch_logs"))
					.forEach(tag -> helper.assertTrue(block.defaultBlockState().is(tag), name + " is not in " + tag.location()));
				new ItemStack(birch).tags().filter(tag -> !tag.location().getPath().equals("birch_logs"))
					.forEach(tag -> helper.assertTrue(new ItemStack(block).is(tag), name + " is not in the item tag " + tag.location()));
			}
		}

		helper.succeed();
	}

	@GameTest
	public void ourWoodsDropThemselves(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (Wood wood : Woods.all()) {
			for (Block block : all(wood)) {
				List<ItemStack> drops = Block.getDrops(block.defaultBlockState(), level, helper.absolutePos(PLACE), null, null, ItemStack.EMPTY);
				helper.assertTrue(drops.size() == 1 && drops.getFirst().is(block.asItem()), block + " drops " + drops);
			}
		}

		helper.succeed();
	}

	@GameTest
	public void ourWoodsAreWorkedLikeAnyOther(final GameTestHelper helper) {
		for (Wood wood : Woods.all()) {
			Item planks = wood.planks().asItem();
			Item stripped = block("stripped_" + wood.name() + "_log").asItem();
			craft(helper, planks, ToolItems.AXE, wood.log().asItem());
			craft(helper, block(wood.name() + "_slab").asItem(), planks, planks, planks);
			craft(helper, block(wood.name() + "_door").asItem(), planks, planks, null, planks, planks, null, planks, planks);
			craft(helper, block(wood.name() + "_trapdoor").asItem(), planks, planks, planks, planks, planks, planks);
			craft(helper, block(wood.name() + "_fence").asItem(), planks, Items.STICK, planks, planks, Items.STICK, planks);
			craft(helper, block(wood.name() + "_fence_gate").asItem(), Items.STICK, planks, Items.STICK, Items.STICK, planks, Items.STICK);
			craft(helper, block(wood.name() + "_sign").asItem(), planks, planks, planks, planks, planks, planks, null, Items.STICK);
			craft(helper, block(wood.name() + "_shelf").asItem(), stripped, stripped, stripped, null, null, null, stripped, stripped, stripped);
			craft(helper, block(wood.name() + "_hanging_sign").asItem(), Flax.ROPE_ITEM, null, Flax.ROPE_ITEM, stripped, stripped, stripped, stripped, stripped, stripped);
			craft(helper, Items.STICK, planks, null, null, planks);
			craft(helper, BuiltInRegistries.ITEM.getValue(Ashes.id("woodpile")), wood.log().asItem(), wood.log().asItem(), wood.log().asItem());
			craft(helper, BuiltInRegistries.ITEM.getValue(Ashes.id(wood.name() + "_chest_boat")), Items.CHEST, BuiltInRegistries.ITEM.getValue(Ashes.id(wood.name() + "_boat")));
		}

		helper.succeed();
	}

	private static void craft(final GameTestHelper helper, final Item result, final Item... items) {
		ServerLevel level = helper.getLevel();
		CraftingInput input = CraftingInput.of(3, 3, IntStream.range(0, 9).mapToObj(slot -> slot < items.length && items[slot] != null ? new ItemStack(items[slot]) : ItemStack.EMPTY).toList());
		ItemStack made = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level)
			.orElseThrow(() -> helper.assertionException("no recipe for " + result)).value().assemble(input);
		helper.assertTrue(made.is(result), "made " + made + " and not " + result);
	}

	@GameTest
	public void anAxeTakesTheBarkOff(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		for (Wood wood : Woods.all()) {
			helper.setBlock(PLACE, wood.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.AXE));
			BlockPos at = helper.absolutePos(PLACE);
			player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(at).add(0.0, 0.5, 0.0), Direction.UP, at, false));
			var now = helper.getBlockState(PLACE);
			helper.assertTrue(now.is(block("stripped_" + wood.name() + "_log")) && now.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X, wood.name() + " became " + now);
		}

		helper.assertItemEntityPresent(Harvesting.BARK);
		helper.succeed();
	}

	@GameTest
	public void everyWoodMakesABoatThatFloats(final GameTestHelper helper) {
		for (Wood wood : Woods.all()) {
			BoatWood boat = Arrays.stream(BoatWood.values()).filter(one -> one.getSerializedName().equals(wood.name())).findFirst()
				.orElseThrow(() -> helper.assertionException("no boat of " + wood.name()));
			helper.assertTrue(new ItemStack(boat.boat()).is(ItemTags.BOATS), "not a boat: " + boat.boat());
			helper.assertTrue(wood.boat().builtInRegistryHolder().is(TagKey.create(Registries.ENTITY_TYPE, Identifier.withDefaultNamespace("boat"))), "boat entity tag");
			var floating = helper.spawn(wood.boat(), PLACE);
			helper.assertTrue(floating.getPickResult().is(boat.boat()), "breaks into " + floating.getPickResult());
			helper.spawn(wood.chestBoat(), PLACE.above(2)).discard();
			floating.discard();
		}

		helper.succeed();
	}

	@GameTest
	public void aSignOfOurWoodCanBeWrittenOn(final GameTestHelper helper) {
		for (Wood wood : Woods.all()) {
			helper.setBlock(PLACE.below(), Blocks.STONE);
			helper.setBlock(PLACE, block(wood.name() + "_sign"));
			helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(PLACE)) != null, wood.name() + " sign has no text");
			helper.setBlock(PLACE, block(wood.name() + "_hanging_sign"));
			helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(PLACE)) != null, wood.name() + " hanging sign has no text");
			helper.setBlock(PLACE, block(wood.name() + "_shelf"));
			helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(PLACE)) != null, wood.name() + " shelf holds nothing");
		}

		helper.succeed();
	}
}
