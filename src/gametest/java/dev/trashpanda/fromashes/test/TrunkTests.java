package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.growing.Foliage;
import dev.trashpanda.fromashes.regrowth.Regrowth;
import dev.trashpanda.fromashes.trunks.BoughBlock;
import dev.trashpanda.fromashes.trunks.Growth;
import dev.trashpanda.fromashes.trunks.LivingWood;
import dev.trashpanda.fromashes.trunks.Quarter;
import dev.trashpanda.fromashes.trunks.TrunkBlock;
import dev.trashpanda.fromashes.trunks.Trunks;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashSet;
import java.util.Set;

public class TrunkTests {
	private static final BlockPos PLACE = new BlockPos(3, 2, 3);

	private static BlockState trunk(final YoungTree kind, final int width) {
		return Trunks.TRUNK.defaultBlockState().setValue(LivingWood.KIND, kind).setValue(TrunkBlock.WIDTH, width);
	}

	/** A trunk is slim, but what somebody builds from its logs is a wall. */
	@GameTest
	public void aTrunkGivesLogsThatAreFullBlocks(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(PLACE);
		for (YoungTree kind : YoungTree.values()) {
			BlockState wood = trunk(kind, 3);
			var drops = Block.getDrops(wood, level, pos, null, null, ItemStack.EMPTY);
			helper.assertTrue(drops.size() == 1 && drops.getFirst().is(kind.log().asItem()), kind + " gives " + drops);
			helper.setBlock(PLACE, Blocks.OAK_LOG);
			AABB log = level.getBlockState(pos).getCollisionShape(level, pos).bounds();
			helper.assertTrue(log.getXsize() == 1.0 && log.getYsize() == 1.0, "a log is not a block");
		}

		AABB slim = trunk(YoungTree.OAK, 3).getCollisionShape(level, pos, CollisionContext.withPosition(null, 0.0)).bounds();
		helper.assertTrue(Math.abs(slim.getXsize() - 6.0 / 16.0) < 0.001, "a slim trunk is " + slim);
		helper.succeed();
	}

	/** What a storm threw down lies on the ground, and gives the logs of its kind. */
	@GameTest
	public void aFallenTreeLiesOnTheGround(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos floor = helper.absolutePos(new BlockPos(0, 1, 0));
		for (BlockPos pos : BlockPos.betweenClosed(floor, floor.offset(7, 0, 7))) {
			level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
		}

		BlockPos stump = helper.absolutePos(new BlockPos(3, 2, 3));
		var feature = level.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(ResourceKey.create(Registries.FEATURE, Identifier.withDefaultNamespace("fallen_birch_tree"))).value();
		boolean placed = false;
		for (int seed = 0; seed < 40 && !placed; seed++) {
			placed = feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), stump);
		}

		helper.assertTrue(placed && level.getBlockState(stump).is(Regrowth.STUMP), "no fallen tree but " + level.getBlockState(stump));
		int lying = 0;
		for (BlockPos pos : BlockPos.betweenClosed(stump.offset(-9, 0, -9), stump.offset(9, 0, 9))) {
			BlockState state = level.getBlockState(pos);
			if (state.is(Trunks.LYING)) {
				lying++;
				helper.assertTrue(!Trunks.is(state) && state.getShape(level, pos).max(Direction.Axis.Y) < 1.0, "it lies there as a whole block");
				helper.assertTrue(Block.getDrops(state, level, pos, null, null, ItemStack.EMPTY).getFirst().is(Items.BIRCH_LOG), "it gives no birch");
			}
		}

		helper.assertTrue(lying >= 3, "only " + lying + " blocks of trunk");
		helper.succeed();
	}

	/** Thin wood comes off by hand. The rest wants an axe, as a log does. */
	@GameTest
	public void onlyThinWoodBreaksByHand(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(PLACE);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 1));
		helper.assertTrue(trunk(YoungTree.OAK, 2).getDestroyProgress(player, level, pos) > 0.0F, "a thin trunk does not break by hand");
		helper.assertTrue(trunk(YoungTree.OAK, 5).getDestroyProgress(player, level, pos) == 0.0F, "a thick trunk breaks by hand");
		helper.assertTrue(Trunks.BOUGH.defaultBlockState().setValue(BoughBlock.WIDTH, 4).getDestroyProgress(player, level, pos) == 0.0F, "a thick bough breaks by hand");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_AXE));
		float thick = trunk(YoungTree.OAK, 7).getDestroyProgress(player, level, pos);
		helper.assertTrue(thick > 0.0F && trunk(YoungTree.OAK, 3).getDestroyProgress(player, level, pos) > thick, "an axe is not faster on thin wood");
		helper.assertTrue(Block.getDrops(Trunks.BOUGH.defaultBlockState().setValue(BoughBlock.WIDTH, 1), level, pos, null, null, ItemStack.EMPTY).getFirst().is(YoungTrees.POLE), "a thin bough gives no pole");
		helper.succeed();
	}

	@GameTest
	public void anAxeStripsATrunk(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 1));
		helper.setBlock(PLACE, trunk(YoungTree.BIRCH, 5));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_AXE));
		helper.useBlock(PLACE, player);
		BlockState stripped = helper.getBlockState(PLACE);
		helper.assertTrue(stripped.is(Trunks.STRIPPED) && stripped.getValue(LivingWood.KIND) == YoungTree.BIRCH && stripped.getValue(TrunkBlock.WIDTH) == 5, "stripped it is " + stripped);
		helper.succeed();
	}

	/** An alder has several trunks from one foot. Each is a trunk of its own, and wood that leans over an edge holds on to it. */
	@GameTest
	public void severalTrunksGrowFromOneFoot(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Set<BlockPos> logs = new HashSet<>();
		Set<BlockPos> leaves = new HashSet<>();
		for (int[] trunk : new int[][]{{2, 2, 0}, {4, 2, 0}, {3, 4, 1}}) {
			for (int y = 1; y <= 5; y++) {
				BlockPos pos = helper.absolutePos(new BlockPos(trunk[0] + (y > 3 ? trunk[2] : 0), y, trunk[1]));
				level.setBlock(pos.below(y), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
				level.setBlock(pos, YoungTree.ALDER.log().defaultBlockState(), Block.UPDATE_CLIENTS);
				logs.add(pos);
			}

			BlockPos leaf = helper.absolutePos(new BlockPos(trunk[0] + trunk[2], 6, trunk[1]));
			level.setBlock(leaf, YoungTree.ALDER.leaves().defaultBlockState(), Block.UPDATE_CLIENTS);
			leaves.add(leaf);
		}

		Growth.of(level, logs, leaves, RandomSource.create(26));
		for (BlockPos pos : logs) {
			BlockState state = level.getBlockState(pos);
			helper.assertTrue(Trunks.is(state) && state.getValue(LivingWood.KIND) == YoungTree.ALDER, "a log became " + state);
			helper.assertTrue(!state.is(Trunks.TRUNK) || state.getValue(TrunkBlock.QUARTER) == Quarter.WHOLE, "it is part of a great trunk");
			if (state.is(Trunks.BOUGH)) {
				helper.assertTrue(Trunks.is(level.getBlockState(state.getValue(BoughBlock.FROM).of(pos))), "a bough hangs loose");
			}
		}

		BlockState foot = helper.getBlockState(new BlockPos(2, 1, 2));
		BlockState top = helper.getBlockState(new BlockPos(2, 5, 2));
		helper.assertTrue(Trunks.TRUNK.pixels(foot) > Trunks.TRUNK.pixels(top), "it is not thinner at its top");
		helper.assertTrue(helper.getBlockState(new BlockPos(3, 1, 4)).is(Trunks.TRUNK) && helper.getBlockState(new BlockPos(4, 4, 4)).is(Trunks.BOUGH), "a trunk that leans");
		helper.succeed();
	}

	/** Nobody bumps into what is not there, and nobody stands on air. */
	@GameTest(environment = "from-ashes-test:midwinter")
	public void bareLeavesAreAsSmallAsTheyLook(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(PLACE);
		helper.setBlock(PLACE.west(), trunk(YoungTree.OAK, 3));
		CollisionContext somebody = CollisionContext.withPosition(null, 0.0);
		for (Block leaves : new Block[]{Blocks.OAK_LEAVES, Blocks.SPRUCE_LEAVES}) {
			BlockState state = leaves.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
			boolean sheds = state.is(Foliage.SHEDS);
			helper.setBlock(PLACE, state);
			VoxelShape outline = state.getShape(level, pos);
			helper.assertTrue(!outline.isEmpty() && volume(outline) < (sheds ? 0.35 : 0.9), leaves + " has an outline of " + volume(outline));
			VoxelShape holds = state.getCollisionShape(level, pos, somebody);
			helper.assertTrue(sheds ? volume(holds) < 0.15 : volume(holds) > 0.3, leaves + " holds with " + volume(holds));
			helper.assertTrue(state.setValue(LeavesBlock.DISTANCE, 3).getCollisionShape(level, pos, somebody).isEmpty() == sheds, "a twig of " + leaves);
			helper.assertTrue(state.isFaceSturdy(level, pos, Direction.UP) == Blocks.OAK_LEAVES.defaultBlockState().isFaceSturdy(level, pos, Direction.UP), "faces");
		}

		// It comes from the side where the trunk is.
		VoxelShape bough = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1).getShape(level, pos);
		helper.assertTrue(bough.min(Direction.Axis.X) < 0.05 && bough.max(Direction.Axis.X) < 0.99, "a bough does not reach its trunk: " + bough.bounds());
		helper.succeed();
	}

	private static double volume(final VoxelShape shape) {
		return shape.toAabbs().stream().mapToDouble(box -> box.getXsize() * box.getYsize() * box.getZsize()).sum();
	}
}
