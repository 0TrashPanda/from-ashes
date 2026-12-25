package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.boats.BoatWood;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.fire.Campfires;
import dev.trashpanda.fromashes.flax.Flax;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.material.Materials;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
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
import java.util.Map;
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

	private static Item item(final String name) {
		return BuiltInRegistries.ITEM.getValue(Ashes.id(name));
	}

	@GameTest
	public void someTreesHaveABarkOfTheirOwn(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		Map<Block, Item> barks = Map.of(Blocks.BIRCH_LOG, item("birch_bark"), Woods.LIME.log(), item("lime_bast"), Woods.WILLOW.log(), item("willow_bark"), Blocks.OAK_LOG, Harvesting.BARK);
		barks.forEach((log, bark) -> {
			helper.setBlock(PLACE, log);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.AXE));
			BlockPos at = helper.absolutePos(PLACE);
			player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(at).add(0.0, 0.5, 0.0), Direction.UP, at, false));
			var drops = helper.getEntities(EntityTypes.ITEM);
			helper.assertTrue(!drops.isEmpty() && drops.stream().allMatch(drop -> drop.getItem().is(bark)), log + " gives " + drops);
			drops.forEach(Entity::discard);
		});
		craft(helper, Harvesting.CORD, item("lime_bast"));
		craft(helper, item("torch"), Items.STICK, item("birch_bark"));
		craft(helper, item("willow_bark"), item("knife"), item("willow_shoots"));
		helper.succeed();
	}

	/** Nobody has to know this, but whoever tries will notice. */
	@GameTest
	public void someWoodsAreBetterForSomeThings(final GameTestHelper helper) {
		craft(helper, item("ash_stave"), item("hammer"), Woods.ASH.log().asItem());
		craft(helper, item("yew_stave"), item("hammer"), Woods.YEW.log().asItem());
		Item tendon = item("tendon");
		craft(helper, Items.BOW, item("ash_stave"), tendon);
		craft(helper, item("yew_bow"), item("yew_stave"), tendon);

		ItemStack head = ToolItems.CELT_HEAD.of(helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY).getOrThrow(Materials.key("flint")), 1);
		int common = axe(helper, head, Items.STICK).getMaxDamage();
		int ash = axe(helper, head, item("ash_stave")).getMaxDamage();
		helper.assertTrue(ash > common * 1.1, "ash " + ash + ", a stick " + common);

		helper.assertTrue(Campfires.fuelOf(new ItemStack(Blocks.OAK_LOG)) > Campfires.fuelOf(new ItemStack(Woods.PINE.log())), "oak does not burn longer");

		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		double bow = speed(helper, player, Items.BOW);
		double yew = speed(helper, player, item("yew_bow"));
		helper.assertTrue(yew > bow * 1.15, "yew " + yew + ", bow " + bow);
		helper.succeed();
	}

	private static ItemStack axe(final GameTestHelper helper, final ItemStack head, final Item handle) {
		CraftingInput input = CraftingInput.of(3, 1, List.of(head.copy(), new ItemStack(handle), new ItemStack(item("tendon"))));
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow(() -> helper.assertionException("no axe with " + handle)).value().assemble(input);
	}

	private static double speed(final GameTestHelper helper, final ServerPlayer player, final Item bow) {
		ItemStack held = new ItemStack(bow);
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW));
		held.releaseUsing(helper.getLevel(), player, held.getUseDuration(player) - 40);
		var arrows = helper.getEntities(EntityTypes.ARROW);
		helper.assertTrue(arrows.size() == 1, arrows.size() + " arrows from " + bow);
		double speed = arrows.getFirst().getDeltaMovement().length();
		arrows.getFirst().discard();
		return speed;
	}
}
