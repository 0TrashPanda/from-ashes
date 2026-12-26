package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import dev.trashpanda.fromashes.youngtrees.Part;
import dev.trashpanda.fromashes.youngtrees.PoleBlock;
import dev.trashpanda.fromashes.trunks.Trunks;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import dev.trashpanda.fromashes.youngtrees.YoungTrunkBlock;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.AABB;

import java.util.List;

public class YoungTreeTests {
	private static final int REACH = 9;
	private static final int TALLEST = 36;

	/** Far above the other tests, where there is room for a tall tree. */
	private static BlockPos meadow(final GameTestHelper helper, final YoungTree kind) {
		ServerLevel level = helper.getLevel();
		BlockPos root = helper.absolutePos(BlockPos.ZERO).atY(150);
		for (BlockPos pos : BlockPos.betweenClosed(root.offset(-REACH, -1, -REACH), root.offset(REACH, TALLEST, REACH))) {
			BlockState wanted = (pos.getY() >= root.getY() ? Blocks.AIR : kind == YoungTree.DATE ? Blocks.SAND : Blocks.GRASS_BLOCK).defaultBlockState();
			if (level.getBlockState(pos) != wanted) {
				level.setBlock(pos, wanted, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
			}
		}

		return root;
	}

	private static void sprout(final GameTestHelper helper, final BlockPos root, final YoungTree kind) {
		ServerLevel level = helper.getLevel();
		level.setBlock(root, kind.sapling().defaultBlockState(), Block.UPDATE_CLIENTS);
		for (int step = 0; step < 40 && level.getBlockState(root).getBlock() instanceof SaplingBlock sapling; step++) {
			sapling.advanceTree(level, root, level.getBlockState(root), level.getRandom());
		}

		BlockState foot = level.getBlockState(root);
		helper.assertTrue(foot.is(YoungTrees.TRUNK) && foot.getValue(YoungTrunkBlock.PART) == Part.FOOT, kind + " became " + foot);
	}

	private static int count(final ServerLevel level, final BlockPos root, final Block block) {
		int count = 0;
		for (BlockPos pos : BlockPos.betweenClosed(root.offset(-REACH, 0, -REACH), root.offset(REACH, TALLEST, REACH))) {
			count += level.getBlockState(pos).is(block) ? 1 : 0;
		}

		return count;
	}

	private static int lying(final ServerLevel level, final BlockPos root, final Item item) {
		return level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(6.0), entity -> entity.getItem().is(item)).stream().mapToInt(entity -> entity.getItem().getCount()).sum();
	}

	private static void clean(final ServerLevel level, final BlockPos root) {
		level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(12.0)).forEach(ItemEntity::discard);
	}

	@GameTest(maxTicks = 400)
	public void everyKindIsYoungBeforeItIsTall(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (YoungTree kind : YoungTree.values()) {
			BlockPos root = meadow(helper, kind);
			sprout(helper, root, kind);
			int leaves = 0;
			for (BlockPos pos : BlockPos.betweenClosed(root.offset(-3, 0, -3), root.offset(3, 8, 3))) {
				BlockState state = level.getBlockState(pos);
				if (state.getBlock() instanceof LeavesBlock) {
					leaves++;
					helper.assertTrue(state.is(kind.leaves()) || kind.sapling() == Blocks.POPLAR_SAPLING, kind + " has other leaves");
					int distance = state.getValue(LeavesBlock.DISTANCE);
					helper.assertTrue(distance < 4, kind + " has a leaf " + distance + " from its trunk");
				}
			}

			int height = count(level, root, YoungTrees.TRUNK);
			helper.assertTrue(height >= 1 && height <= 4 && leaves >= 1 && leaves < 20, kind + " has " + height + " blocks of trunk and " + leaves + " leaves");

			// These two only grow as four in a square, as in vanilla.
			boolean four = kind == YoungTree.DARK_OAK || kind == YoungTree.PALE_OAK;
			if (four) {
				BlockState before = level.getBlockState(root);
				helper.assertFalse(YoungTrees.growUp(level, root, level.getRandom()), kind + " grew alone");
				helper.assertTrue(level.getBlockState(root) == before && count(level, root, YoungTrees.TRUNK) == height, kind + " is not what it was");
				for (BlockPos other : List.of(root.east(), root.south(), root.east().south())) {
					sprout(helper, other, kind);
				}
			}

			for (int tries = 0; tries < 30 && level.getBlockState(root).is(YoungTrees.TRUNK); tries++) {
				YoungTrees.growUp(level, root, level.getRandom());
			}

			helper.assertTrue(count(level, root, YoungTrees.TRUNK) == 0, kind + " is still young");
			helper.assertTrue(count(level, root, Trunks.TRUNK) + count(level, root, Trunks.BOUGH) >= 2, kind + " has no trunk");
		}

		meadow(helper, YoungTree.OAK);
		clean(level, helper.absolutePos(BlockPos.ZERO).atY(150));
		helper.succeed();
	}

	/** The seeds of a willow fall on dry land too, but only those by the water become trees. */
	@GameTest
	public void youngWillowsStandByTheWater(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Feature youngTree = level.registryAccess().lookupOrThrow(Registries.FEATURE).getValueOrThrow(Ashes.key(Registries.FEATURE, "young_tree"));
		for (YoungTree kind : new YoungTree[]{YoungTree.WILLOW, YoungTree.ALDER, YoungTree.BEECH}) {
			for (boolean wet : new boolean[]{false, true}) {
				BlockPos root = meadow(helper, kind);
				for (BlockPos pos : BlockPos.betweenClosed(root.offset(-REACH, 10, -REACH), root.offset(REACH, 10, REACH))) {
					level.setBlock(pos, kind.leaves().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				}

				if (wet) {
					level.setBlock(root.offset(4, -1, 0), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				}

				for (int tries = 0; tries < 60 && level.getBlockState(root).isAir(); tries++) {
					youngTree.place(level, level.getChunkSource().getGenerator(), level.getRandom(), root);
				}

				boolean grew = level.getBlockState(root).is(YoungTrees.TRUNK);
				helper.assertTrue(grew == (wet || kind == YoungTree.BEECH), kind + (wet ? " by the water: " : " on dry land: ") + grew);
			}
		}

		meadow(helper, YoungTree.OAK);
		helper.succeed();
	}

	@GameTest
	public void aCutTreeComesDownAsAWhole(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 1));
		for (YoungTree kind : new YoungTree[]{YoungTree.OAK, YoungTree.BIRCH, YoungTree.SPRUCE}) {
			BlockPos root = meadow(helper, kind);
			clean(level, root);
			// The leaves of a tall tree beside it stay where they are.
			BlockPos old = root.offset(4, 2, 0);
			level.setBlockAndUpdate(old, kind.log().defaultBlockState());
			level.setBlockAndUpdate(old.west(), kind.leaves().defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
			sprout(helper, root, kind);
			int height = count(level, root, YoungTrees.TRUNK);
			player.gameMode.destroyBlock(root);
			helper.assertTrue(count(level, root, YoungTrees.TRUNK) == 0, kind + " still stands");
			helper.assertTrue(count(level, root, kind.leaves()) == 1, kind + " left " + count(level, root, kind.leaves()) + " leaves");
			helper.assertTrue(lying(level, root, YoungTrees.POLE) == height - 1, kind + " of " + height + " gave " + lying(level, root, YoungTrees.POLE) + " poles");
			helper.assertTrue(lying(level, root, Items.STICK) >= 1, kind + " gave no sticks");
			helper.assertTrue(lying(level, root, kind.log().asItem()) == 0, kind + " gave a log");
		}

		meadow(helper, YoungTree.OAK);
		clean(level, helper.absolutePos(BlockPos.ZERO).atY(150));
		helper.succeed();
	}

	@GameTest
	public void aCutHazelSproutsAgain(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 1));
		BlockPos root = meadow(helper, YoungTree.HAZEL);
		clean(level, root);
		sprout(helper, root, YoungTree.HAZEL);
		player.gameMode.destroyBlock(root);
		helper.assertTrue(lying(level, root, YoungTrees.HAZEL_RODS) >= 3, "no rods");
		BlockState stump = level.getBlockState(root);
		helper.assertTrue(stump.is(YoungTrees.TRUNK) && stump.getValue(YoungTrunkBlock.PART) == Part.STUMP, "no stump but " + stump);
		RandomSource random = level.getRandom();
		for (int i = 0; i < 5000 && level.getBlockState(root).getValue(YoungTrunkBlock.PART) == Part.STUMP; i++) {
			// Not through the block state, so that it is warm whatever the season of the other tests.
			YoungTrees.TRUNK.performBonemeal(level, random, root, level.getBlockState(root), null);
		}

		helper.assertTrue(level.getBlockState(root).getValue(YoungTrunkBlock.PART) == Part.FOOT, "it stays a stump");
		player.gameMode.destroyBlock(root);
		player.gameMode.destroyBlock(root);
		helper.assertTrue(level.getBlockState(root).isAir(), "the stump cannot be taken out");
		clean(level, root);
		helper.succeed();
	}

	@GameTest
	public void handsAreSlowAndAnAxeIsQuick(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 1));
		BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
		var materials = level.registryAccess().lookupOrThrow(Materials.REGISTRY);
		BlockState young = YoungTrees.TRUNK.defaultBlockState();
		float hand = young.getDestroyProgress(player, level, at);
		player.setItemInHand(InteractionHand.MAIN_HAND, ToolItems.SHARD.of(materials.getOrThrow(Materials.key("flint")), 1));
		float shard = young.getDestroyProgress(player, level, at);
		player.setItemInHand(InteractionHand.MAIN_HAND, ToolItems.AXE.assemble(new ToolParts(materials.getOrThrow(Materials.key("basalt")),
			materials.getOrThrow(Materials.key("wood")), materials.getOrThrow(Materials.key("plant_fibre")))));
		float axe = young.getDestroyProgress(player, level, at);
		helper.assertTrue(1.0F / hand > 50.0F && 1.0F / hand < 120.0F, "by hand it takes " + 1.0F / hand + " ticks");
		helper.assertTrue(shard > 1.5F * hand && axe > 2.5F * shard, "hand " + hand + ", shard " + shard + ", axe " + axe);
		helper.succeed();
	}

	@GameTest
	public void twoPolesGiveTwoPoles(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
		for (boolean two : new boolean[]{false, true}) {
			List<ItemStack> drops = Block.getDrops(YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, two), level, at, null, null, ItemStack.EMPTY);
			helper.assertTrue(drops.size() == 1 && drops.getFirst().getCount() == (two ? 2 : 1), "poles " + drops);
		}

		helper.assertTrue(YoungTrees.TRUNK.defaultBlockState().is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY), "young crowns decay");
		helper.succeed();
	}
}
