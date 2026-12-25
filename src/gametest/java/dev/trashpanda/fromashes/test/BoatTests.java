package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.boats.BoatWood;
import dev.trashpanda.fromashes.boats.Boats;
import dev.trashpanda.fromashes.boats.UnfinishedBoatBlock;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.flax.Flax;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class BoatTests {
	/** This half remembers how far the boat is. */
	private static final BlockPos STERN = new BlockPos(2, 1, 3);
	private static final BlockPos BOW = STERN.east();

	private static void log(final GameTestHelper helper, final BlockPos pos, final Block log) {
		helper.setBlock(pos.below(), Blocks.STONE);
		helper.setBlock(pos, log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
	}

	private static ServerPlayer carpenter(final GameTestHelper helper) {
		var materials = helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, ToolItems.AXE.assemble(new ToolParts(materials.getOrThrow(Materials.key("basalt")),
			materials.getOrThrow(Materials.key("wood")), materials.getOrThrow(Materials.key("plant_fibre")))));
		return player;
	}

	private static void click(final GameTestHelper helper, final ServerPlayer player, final BlockPos pos) {
		BlockPos at = helper.absolutePos(pos);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(at).add(0.0, 0.5, 0.0), Direction.UP, at, false));
	}

	/** Holding the button for some time. */
	private static void hold(final GameTestHelper helper, final ServerPlayer player, final BlockPos pos, final int from, final int ticks) {
		for (int tick = 0; tick < ticks; tick++) {
			helper.runAfterDelay(from + tick, () -> click(helper, player, pos));
		}
	}

	private static void light(final GameTestHelper helper, final ServerPlayer player, final BlockPos pos) {
		ItemStack axe = player.getMainHandItem();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Fires.LIT_TORCH));
		click(helper, player, pos);
		player.setItemInHand(InteractionHand.MAIN_HAND, axe);
	}

	private static void burnt(final GameTestHelper helper, final int ticks) {
		BlockEntity boat = helper.getLevel().getBlockEntity(helper.absolutePos(STERN));
		var registries = helper.getLevel().registryAccess();
		CompoundTag tag = boat.saveCustomOnly(registries);
		tag.putInt("burnt", ticks);
		tag.putLong("clock", helper.getLevel().getOverworldClockTime());
		boat.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
	}

	private static void stage(final GameTestHelper helper, final UnfinishedBoatBlock.Stage stage, final boolean lit) {
		for (BlockPos half : List.of(STERN, BOW)) {
			helper.assertBlockProperty(half, UnfinishedBoatBlock.STAGE, stage);
			helper.assertBlockProperty(half, UnfinishedBoatBlock.LIT, lit);
		}
	}

	private static ItemStack craft(final GameTestHelper helper, final int width, final int height, final ItemStack... parts) {
		CraftingInput input = CraftingInput.of(width, height, List.of(parts));
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	@GameTest(maxTicks = 300)
	public void axeAndFireMakeABoatOfTwoLogs(final GameTestHelper helper) {
		log(helper, STERN, Blocks.SPRUCE_LOG);
		log(helper, BOW, Blocks.SPRUCE_LOG);
		ServerPlayer player = carpenter(helper);
		// Either half will do.
		hold(helper, player, BOW, 1, 60);
		helper.runAfterDelay(30, () -> stage(helper, UnfinishedBoatBlock.Stage.CUT, false));
		helper.runAfterDelay(65, () -> {
			stage(helper, UnfinishedBoatBlock.Stage.HOLLOW, false);
			helper.assertTrue(player.getMainHandItem().getDamageValue() == 5, "wear " + player.getMainHandItem().getDamageValue());
			light(helper, player, BOW);
			stage(helper, UnfinishedBoatBlock.Stage.HOLLOW, true);
			burnt(helper, 5_900);
		});
		helper.runAfterDelay(100, () -> stage(helper, UnfinishedBoatBlock.Stage.HOLLOW, true));
		helper.runAfterDelay(200, () -> stage(helper, UnfinishedBoatBlock.Stage.CHARRED, false));
		hold(helper, player, STERN, 201, 60);
		helper.runAfterDelay(265, () -> {
			helper.assertBlockPresent(Blocks.AIR, STERN);
			helper.assertBlockPresent(Blocks.AIR, BOW);
			helper.assertItemEntityCountIs(Items.SPRUCE_BOAT, STERN, 4.0, 1);
			helper.assertItemEntityCountIs(Items.STICK, STERN, 4.0, 0);
			helper.succeed();
		});
	}

	@GameTest
	public void onlyTwoLikeLogsOnTheGround(final GameTestHelper helper) {
		ServerPlayer player = carpenter(helper);
		log(helper, STERN, Blocks.OAK_LOG);
		click(helper, player, STERN);
		helper.assertBlockNotPresent(Boats.UNFINISHED, STERN);
		// The axe strips a log that is not going to be a boat.
		log(helper, STERN, Blocks.OAK_LOG);
		log(helper, BOW, Blocks.BIRCH_LOG);
		click(helper, player, STERN);
		helper.assertBlockNotPresent(Boats.UNFINISHED, STERN);
		// The top of a log wall.
		log(helper, STERN, Blocks.OAK_LOG);
		log(helper, BOW, Blocks.OAK_LOG);
		helper.setBlock(BOW.below(), Blocks.OAK_LOG);
		click(helper, player, STERN);
		helper.assertBlockNotPresent(Boats.UNFINISHED, STERN);
		// Side by side instead of end to end.
		log(helper, BOW, Blocks.STRIPPED_OAK_LOG);
		helper.setBlock(STERN, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
		click(helper, player, STERN);
		helper.assertBlockNotPresent(Boats.UNFINISHED, STERN);
		log(helper, STERN, Blocks.OAK_LOG);
		click(helper, player, STERN);
		helper.assertBlockPresent(Boats.UNFINISHED, STERN);
		helper.assertBlockPresent(Boats.UNFINISHED, BOW);
		helper.succeed();
	}

	@GameTest
	public void halfABoatIsFirewood(final GameTestHelper helper) {
		log(helper, STERN, Blocks.OAK_LOG);
		log(helper, BOW, Blocks.OAK_LOG);
		ServerPlayer player = carpenter(helper);
		click(helper, player, STERN);
		player.gameMode.destroyBlock(helper.absolutePos(BOW));
		helper.assertBlockPresent(Blocks.AIR, STERN);
		helper.assertBlockPresent(Blocks.AIR, BOW);
		helper.assertItemEntityCountIs(Items.STICK, STERN, 4.0, 8);
		helper.assertItemEntityCountIs(Items.OAK_BOAT, STERN, 4.0, 0);
		helper.succeed();
	}

	@GameTest(environment = "from-ashes-test:rainy_noon", skyAccess = true, maxTicks = 6_000)
	public void rainPutsItOutButNothingIsLost(final GameTestHelper helper) {
		helper.setBiome(Biomes.PLAINS);
		for (Direction side : List.of(Direction.EAST, Direction.WEST)) {
			BlockPos half = side == Direction.EAST ? STERN : BOW;
			helper.setBlock(half.below(), Blocks.STONE);
			helper.getLevel().setBlock(helper.absolutePos(half), Boats.UNFINISHED.defaultBlockState().setValue(UnfinishedBoatBlock.FACING, side)
				.setValue(UnfinishedBoatBlock.STAGE, UnfinishedBoatBlock.Stage.HOLLOW).setValue(UnfinishedBoatBlock.LIT, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}

		burnt(helper, 1_000);
		ServerPlayer player = carpenter(helper);
		helper.succeedWhen(() -> {
			stage(helper, UnfinishedBoatBlock.Stage.HOLLOW, false);
			CompoundTag tag = helper.getLevel().getBlockEntity(helper.absolutePos(STERN)).saveCustomOnly(helper.getLevel().registryAccess());
			helper.assertTrue(tag.getIntOr("burnt", 0) >= 1_000, "it has to start over");
			light(helper, player, STERN);
			stage(helper, UnfinishedBoatBlock.Stage.HOLLOW, false);
			// The sky clears slowly, and the next tests want light.
			helper.getLevel().setRainLevel(0.0F);
		});
	}

	@GameTest
	public void planksMakeNoBoat(final GameTestHelper helper) {
		for (BoatWood wood : BoatWood.values()) {
			String name = wood.getSerializedName();
			ItemStack planks = new ItemStack(item(name + "_planks"));
			helper.assertTrue(craft(helper, 3, 2, planks, ItemStack.EMPTY, planks, planks, planks, planks).isEmpty(), "a boat of " + name + " planks");
			helper.assertTrue(wood.boat() == item(name + "_boat"), "the wrong boat for " + name);
			helper.assertTrue(craft(helper, 2, 1, new ItemStack(wood.boat()), new ItemStack(Items.CHEST)).is(item(name + "_chest_boat")), "no chest in a boat of " + name);
		}

		ItemStack planks = new ItemStack(Items.BAMBOO_PLANKS);
		ItemStack bamboo = new ItemStack(Items.BAMBOO_BLOCK);
		ItemStack rope = new ItemStack(Flax.ROPE_ITEM);
		helper.assertTrue(craft(helper, 3, 2, planks, ItemStack.EMPTY, planks, planks, planks, planks).isEmpty(), "a raft of planks");
		helper.assertTrue(craft(helper, 3, 2, rope, ItemStack.EMPTY, rope, bamboo, bamboo, bamboo).is(Items.BAMBOO_RAFT), "no raft");
		helper.assertTrue(craft(helper, 2, 1, new ItemStack(Items.BAMBOO_RAFT), new ItemStack(Items.CHEST)).is(Items.BAMBOO_CHEST_RAFT), "no chest on a raft");
		helper.succeed();
	}

	private static Item item(final String name) {
		Identifier ours = Ashes.id(name);
		return BuiltInRegistries.ITEM.getValue(BuiltInRegistries.ITEM.containsKey(ours) ? ours : Identifier.withDefaultNamespace(name));
	}
}
