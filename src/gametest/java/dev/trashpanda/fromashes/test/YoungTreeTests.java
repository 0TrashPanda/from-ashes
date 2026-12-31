package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.baskets.Baskets;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.thoughts.Thoughts;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import dev.trashpanda.fromashes.trunks.Trunks;
import dev.trashpanda.fromashes.youngtrees.FallingTree;
import dev.trashpanda.fromashes.youngtrees.FelledTrunkBlock;
import dev.trashpanda.fromashes.youngtrees.LeaningTree;
import dev.trashpanda.fromashes.youngtrees.LeaningTreeBlockEntity;
import dev.trashpanda.fromashes.youngtrees.Part;
import dev.trashpanda.fromashes.youngtrees.PoleBlock;
import dev.trashpanda.fromashes.youngtrees.Pose;
import dev.trashpanda.fromashes.youngtrees.Strain;
import dev.trashpanda.fromashes.youngtrees.Trim;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import dev.trashpanda.fromashes.youngtrees.YoungTrunkBlock;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import dev.trashpanda.fromashes.plants.Plants;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntUnaryOperator;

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

	/** Work takes a while, so each of these tests has a floor of its own, above or below the meadow. The world ends at 319. */
	private static BlockPos glade(final GameTestHelper helper, final int floor) {
		BlockPos root = helper.absolutePos(BlockPos.ZERO).atY(205 + 10 * floor);
		clear(helper.getLevel(), root);
		return root;
	}

	private static void clear(final ServerLevel level, final BlockPos root) {
		for (BlockPos pos : BlockPos.betweenClosed(root.offset(-6, -1, -6), root.offset(6, 7, 6))) {
			level.setBlock(pos, (pos.getY() < root.getY() ? Blocks.GRASS_BLOCK : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
		}

		// A leaning tree that is taken apart falls again.
		level.getEntitiesOfClass(FallingTree.class, new AABB(root).inflate(8.0)).forEach(FallingTree::discard);
		level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(8.0)).forEach(ItemEntity::discard);
	}

	private static void plant(final GameTestHelper helper, final BlockPos root, final YoungTree kind, final int height) {
		ServerLevel level = helper.getLevel();
		for (int tries = 0; tries < 200; tries++) {
			clear(level, root);
			YoungTrees.place(level, root, kind, level.getRandom(), false);
			if (trunks(level, root) == height) {
				return;
			}
		}

		helper.fail("no " + kind + " is " + height + " high");
	}

	private static int trunks(final ServerLevel level, final BlockPos root) {
		int height = 0;
		while (level.getBlockState(root.above(height)).is(YoungTrees.TRUNK)) {
			height++;
		}

		return height;
	}

	private static ServerPlayer worker(final GameTestHelper helper, final BlockPos root, final Direction looks, final ItemStack tool) {
		ServerPlayer player = TestPlayers.survival(helper, BlockPos.ZERO);
		player.snapTo(Vec3.atBottomCenterOf(root.relative(looks.getOpposite(), 2)), looks.toYRot(), 0.0F);
		player.setNoGravity(true);
		player.setItemInHand(InteractionHand.MAIN_HAND, tool);
		return player;
	}

	private static ItemStack shards(final GameTestHelper helper, final int count) {
		return ToolItems.SHARD.of(helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY).getOrThrow(Materials.key("flint")), count);
	}

	private static ItemStack axe(final GameTestHelper helper) {
		var materials = helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY);
		return ToolItems.AXE.assemble(new ToolParts(materials.getOrThrow(Materials.key("basalt")), materials.getOrThrow(Materials.key("wood")), materials.getOrThrow(Materials.key("plant_fibre"))));
	}

	/** One tick of holding the button, as the game reports it. */
	private static void hit(final ServerPlayer player, final BlockPos pos) {
		AttackBlockCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, pos, Direction.UP);
	}

	private static Strain strain(final ServerLevel level, final BlockPos pos) {
		return level.getBlockState(pos).getValue(YoungTrunkBlock.STRAIN);
	}

	private static boolean isStump(final ServerLevel level, final BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.is(YoungTrees.TRUNK) && state.getValue(YoungTrunkBlock.PART) == Part.STUMP;
	}

	private static List<BlockPos> felled(final ServerLevel level, final BlockPos root) {
		return BlockPos.betweenClosedStream(root.offset(-5, -2, -5), root.offset(5, 2, 5)).filter(pos -> level.getBlockState(pos).is(YoungTrees.FELLED)).map(BlockPos::immutable).toList();
	}

	/** A cut that is about to go through, for tests of what comes after. */
	private static void nearlyThrough(final ServerLevel level, final BlockPos root) {
		level.setBlockAndUpdate(root, level.getBlockState(root).setValue(YoungTrunkBlock.STRAIN, Strain.THIN));
	}

	@GameTest(maxTicks = 200)
	public void aHandOnlyBendsIt(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, 0);
		plant(helper, root, YoungTree.OAK, 4);
		ServerPlayer player = worker(helper, root, Direction.EAST, ItemStack.EMPTY);
		hit(player, root.above());
		helper.assertTrue(strain(level, root.above(3)).leans() == Direction.EAST, "it does not give way");
		helper.assertTrue(strain(level, root).leans() == null, "its foot moves");
		Identifier thought = Ashes.id("thought/young_tree");
		helper.assertTrue(Thoughts.waiting(player).contains(thought) || Thoughts.isSettled(player, thought), "it makes nobody think");
		helper.onEachTick(() -> {
			if (helper.getTick() < 100) {
				hit(player, root.above());
			}
		});
		helper.runAfterDelay(140, () -> {
			helper.assertTrue(trunks(level, root) == 4 && felled(level, root).isEmpty(), "somebody tore down a tree by hand");
			for (int y = 0; y < 4; y++) {
				helper.assertTrue(strain(level, root.above(y)) == Strain.NONE, "it stays bent");
			}

			helper.assertTrue(lying(level, root, YoungTrees.POLE) + lying(level, root, Items.STICK) == 0, "it gave something");
			clear(level, root);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 2400)
	public void aShardMakesPolesOfItInAMinute(final GameTestHelper helper) {
		this.wholeJob(helper, 1, shards(helper, 2), 950, 1500);
	}

	@GameTest(maxTicks = 900)
	public void anAxeMakesPolesOfItInTwentySeconds(final GameTestHelper helper) {
		this.wholeJob(helper, 2, axe(helper), 280, 600);
	}

	/** From a tall tree to four poles, with the bark taken off by hand. The button is never let go. */
	private void wholeJob(final GameTestHelper helper, final int floor, final ItemStack tool, final int atLeast, final int atMost) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, floor);
		plant(helper, root, YoungTree.OAK, 4);
		ServerPlayer player = worker(helper, root, Direction.EAST, tool);
		int count = tool.getCount();
		List<Strain> seen = new ArrayList<>();
		int[] fell = {0};
		int[] peeled = {0};
		helper.onEachTick(() -> {
			if (fell[0] < 0) {
				return;
			}

			if (trunks(level, root) > 1) {
				if (seen.isEmpty() || seen.getLast() != strain(level, root)) {
					seen.add(strain(level, root));
				}

				hit(player, root);
				return;
			}

			List<BlockPos> pieces = felled(level, root);
			if (fell[0] == 0) {
				hit(player, root);
				if (pieces.isEmpty()) {
					return;
				}

				fell[0] = (int) helper.getTick();
				helper.assertTrue(seen.equals(List.of(Strain.NONE, Strain.RINGED, Strain.NOTCHED, Strain.THIN)), "the cut went " + seen);
				helper.assertTrue(pieces.size() == 4, pieces.size() + " pieces lie there");
				for (int i = 0; i < 4; i++) {
					BlockState piece = level.getBlockState(root.east(i + 1));
					helper.assertTrue(piece.is(YoungTrees.FELLED) && piece.getValue(FelledTrunkBlock.FACING) == Direction.EAST && piece.getValue(FelledTrunkBlock.TRIM) == Trim.BRANCHES
						&& piece.getValue(FelledTrunkBlock.PART) == (i == 0 ? Part.FOOT : i == 3 ? Part.TOP : Part.STEM), "piece " + i + " is " + piece);
				}
			}

			helper.assertTrue(isStump(level, root), "there is no stump any more");
			for (BlockPos pos : pieces) {
				if (level.getBlockState(pos).getValue(FelledTrunkBlock.TRIM) == Trim.BRANCHES) {
					hit(player, pos);
					return;
				}
			}

			for (BlockPos pos : pieces) {
				BlockState piece = level.getBlockState(pos);
				if (!piece.getValue(FelledTrunkBlock.TRIM).isPeeled() && piece.getValue(FelledTrunkBlock.PART) != Part.TOP && peeled[0] >= 0) {
					// Peeling is a choice, and not a part of the minute.
					peeled[0]++;
					player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
					hit(player, pos);
					player.setItemInHand(InteractionHand.MAIN_HAND, tool);
					return;
				}
			}

			if (!pieces.isEmpty()) {
				hit(player, pieces.getFirst());
				return;
			}

			int took = (int) helper.getTick() - peeled[0];
			fell[0] = -1;
			helper.assertTrue(took >= atLeast && took <= atMost, "it took " + took + " ticks, and " + peeled[0] + " more for the bark");
			int sticks = lying(level, root, Items.STICK);
			helper.assertTrue(lying(level, root, YoungTrees.POLE) == 4, "poles: " + lying(level, root, YoungTrees.POLE));
			helper.assertTrue(sticks >= 10 && sticks <= 12, "sticks: " + sticks);
			helper.assertTrue(lying(level, root, YoungTree.OAK.bark()) == 3, "bark: " + lying(level, root, YoungTree.OAK.bark()));
			helper.assertTrue(lying(level, root, YoungTree.OAK.leaves().asItem()) >= 2, "no leafy twigs");
			if (count > 1) {
				// One shard is used up, or nearly.
				float used = count - tool.getCount() + CuttingTools.blunted(tool);
				helper.assertTrue(used > 0.8F && used < 1.2F, "it took " + used + " shards");
			} else {
				helper.assertTrue(tool.getDamageValue() > 0 && tool.getDamageValue() <= 6, "the axe wore " + tool.getDamageValue());
			}

			clear(level, root);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 700)
	public void anotherCanGoOnWithIt(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, 3);
		plant(helper, root, YoungTree.BIRCH, 3);
		ServerPlayer first = worker(helper, root, Direction.EAST, shards(helper, 1));
		ServerPlayer second = worker(helper, root, Direction.NORTH, shards(helper, 1));
		helper.onEachTick(() -> {
			if (helper.getTick() < 190 && strain(level, root) != Strain.NOTCHED) {
				hit(first, root);
			} else if (helper.getTick() == 220) {
				// It stays as it was left, and does not grow either.
				helper.assertTrue(strain(level, root) == Strain.NOTCHED && trunks(level, root) == 3, "it is no longer half cut");
				helper.assertFalse(YoungTrees.TRUNK.isValidBonemealTarget(level, root, level.getBlockState(root), null), "a cut tree grows");
			} else if (helper.getTick() > 220 && !isStump(level, root)) {
				hit(second, root);
			} else if (isStump(level, root) && felled(level, root).size() == 3) {
				// The second one only had the second half to do.
				helper.assertTrue(helper.getTick() < 420, "the first cuts did not count");
				helper.assertTrue(level.getBlockState(root.north()).is(YoungTrees.FELLED), "it did not fall away from who cut it last");
				clear(level, root);
				helper.succeed();
			}
		});
	}

	/** A torch and thatch are weak: they break, and can be picked up again. */
	@GameTest(maxTicks = 100)
	public void weakThingsBreakUnderIt(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, 4);
		plant(helper, root, YoungTree.OAK, 4);
		ServerPlayer player = worker(helper, root, Direction.EAST, ItemStack.EMPTY);
		level.setBlockAndUpdate(root.east(2), Blocks.TORCH.defaultBlockState());
		level.setBlockAndUpdate(root.east(3), Plants.THATCH.defaultBlockState());
		level.setBlockAndUpdate(root.east(4), Blocks.SHORT_GRASS.defaultBlockState());
		level.setBlockAndUpdate(root.offset(3, 0, 1), Plants.THATCH.defaultBlockState());
		// Somebody stands in the way, and who cuts it does not.
		Pig pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
		pig.snapTo(Vec3.atBottomCenterOf(root.east()));
		pig.setNoAi(true);
		level.addFreshEntity(pig);
		nearlyThrough(level, root);
		// A push by hand is enough for the last splinters.
		hit(player, root.above());
		helper.assertTrue(isStump(level, root), "a push does not bring it down");
		helper.runAfterDelay(40, () -> {
			for (int out = 1; out <= 4; out++) {
				helper.assertTrue(level.getBlockState(root.east(out)).is(YoungTrees.FELLED), "it was stopped at " + out + " by " + level.getBlockState(root.east(out)));
			}

			helper.assertTrue(lying(level, root, Items.STICK) == 1 && lying(level, root, Plants.THATCH.asItem()) == 1, "what broke is lost");
			helper.assertTrue(level.getBlockState(root.offset(3, 0, 1)).is(Plants.THATCH), "it broke something beside it");
			helper.assertTrue(pig.getHealth() < pig.getMaxHealth() && pig.isAlive(), "a pig in the way has " + pig.getHealth());
			helper.assertTrue(player.getHealth() == player.getMaxHealth(), "it hurt who cut it");
			pig.discard();
			clear(level, root);
			helper.succeed();
		});
	}

	/** Stone, poles and a chest stop it. It leans on them, or slides off to the side. */
	@GameTest(maxTicks = 200)
	public void strongThingsStopIt(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, 9);
		plant(helper, root, YoungTree.OAK, 4);
		ServerPlayer player = worker(helper, root, Direction.EAST, ItemStack.EMPTY);
		for (int y = 0; y < 5; y++) {
			level.setBlockAndUpdate(root.offset(3, y, 0), YoungTrees.POLES.defaultBlockState());
		}

		nearlyThrough(level, root);
		hit(player, root);
		helper.runAfterDelay(40, () -> {
			for (int y = 0; y < 5; y++) {
				helper.assertTrue(level.getBlockState(root.offset(3, y, 0)).is(YoungTrees.POLES), "it broke a wall of poles");
			}

			LeaningTree leans = leaning(helper, root);
			helper.assertTrue(!leans.pose().isCracked() && leans.pose().angle() > 45.0F && leans.pieces().size() == 4, "it does not lean on the wall in one piece: " + leans);
			helper.assertTrue(level.getBlockState(root.east(4)).isAir() && lying(level, root, YoungTrees.POLE) == 0, "a part of it broke off");
			// A chest right before it, and more of them high up.
			plant(helper, root, YoungTree.OAK, 4);
			for (int y = 0; y < 5; y++) {
				level.setBlockAndUpdate(root.offset(1, y, 0), Blocks.CHEST.defaultBlockState());
			}

			nearlyThrough(level, root);
			hit(player, root);
		});
		helper.runAfterDelay(80, () -> {
			helper.assertTrue(level.getBlockState(root.east()).is(Blocks.CHEST), "it broke a chest");
			helper.assertTrue(felled(level, root).size() == 4 && level.getBlockState(root.south(4)).is(YoungTrees.FELLED), "it does not slide aside: " + felled(level, root));
			clear(level, root);
			helper.succeed();
		});
	}

	/** Thatch on poles: a hole in the roof, and the hut stands. */
	@GameTest(maxTicks = 100)
	public void aRoofOfThatchGetsAHole(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, 10);
		plant(helper, root, YoungTree.OAK, 4);
		ServerPlayer player = worker(helper, root, Direction.EAST, ItemStack.EMPTY);
		for (BlockPos pos : BlockPos.betweenClosed(root.offset(3, 0, -1), root.offset(5, 2, 1))) {
			boolean wall = pos.getX() != root.getX() + 4 || pos.getZ() != root.getZ();
			if (pos.getY() == root.getY() + 2 || wall) {
				level.setBlockAndUpdate(pos, (pos.getY() == root.getY() + 2 ? Plants.THATCH : YoungTrees.POLES).defaultBlockState());
			}
		}

		nearlyThrough(level, root);
		hit(player, root);
		helper.runAfterDelay(40, () -> {
			int thatch = 0;
			int poles = 0;
			for (BlockPos pos : BlockPos.betweenClosed(root.offset(3, 0, -1), root.offset(5, 2, 1))) {
				thatch += level.getBlockState(pos).is(Plants.THATCH) ? 1 : 0;
				poles += level.getBlockState(pos).is(YoungTrees.POLES) ? 1 : 0;
			}

			helper.assertTrue(thatch >= 6 && thatch < 9 && poles == 16, "of the hut are left " + thatch + " thatch and " + poles + " poles");
			helper.assertTrue(leaning(helper, root).pieces().size() == 4, "it is not one tree");
			clear(level, root);
			helper.succeed();
		});
	}

	/** The one tree that leans there. Every block of it knows the same. */
	private static LeaningTree leaning(final GameTestHelper helper, final BlockPos root) {
		ServerLevel level = helper.getLevel();
		Set<LeaningTree> trees = new HashSet<>();
		int pieces = 0;
		for (BlockPos pos : BlockPos.betweenClosed(root.offset(-6, -2, -6), root.offset(6, 6, 6))) {
			if (level.getBlockEntity(pos) instanceof LeaningTreeBlockEntity block && block.getRenderData() instanceof LeaningTreeBlockEntity.Shown shown) {
				trees.add(shown.tree());
				helper.assertTrue((pieces & shown.pieces()) == 0, "a piece is there twice");
				pieces |= shown.pieces();
				VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
				helper.assertTrue(!shape.isEmpty(), "nobody can hit " + pos.subtract(root));
			}
		}

		helper.assertTrue(trees.size() == 1, trees.size() + " trees lean there: " + trees);
		LeaningTree tree = trees.iterator().next();
		helper.assertTrue(pieces == (1 << tree.pieces().size()) - 1, "pieces without a block: " + pieces);
		helper.assertTrue(felled(level, root).isEmpty(), "a part of it lies elsewhere");
		return tree;
	}

	private static void wall(final ServerLevel level, final BlockPos root, final int out, final int high) {
		for (int y = 0; y < high; y++) {
			for (int z = -1; z <= 1; z++) {
				level.setBlockAndUpdate(root.offset(out, y, z), Blocks.COBBLESTONE.defaultBlockState());
			}
		}
	}

	/** A short one leans on a wall, and a tall one cracks over a low one. Neither becomes two, and both come down when the wall is gone. */
	@GameTest(maxTicks = 300)
	public void itStaysOneTreeOverAWall(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, -7);
		ServerPlayer player = worker(helper, root, Direction.EAST, ItemStack.EMPTY);
		for (int[] turn : new int[][]{{3, 0}, {4, 130}}) {
			int length = turn[0];
			helper.runAfterDelay(turn[1] + 1, () -> {
				plant(helper, root, YoungTree.OAK, length);
				wall(level, root, 2, length == 3 ? 2 : 1);
				nearlyThrough(level, root);
				hit(player, root);
			});
			helper.runAfterDelay(turn[1] + 50, () -> {
				LeaningTree tree = leaning(helper, root);
				helper.assertTrue(tree.pieces().size() == length && tree.pose().isCracked() == (length == 4), length + " long it lies as " + tree.pose());
				helper.assertTrue(tree.pose().angle() > 30.0F && tree.pose().y() < 0.1F, "its foot is not on the ground: " + tree.pose());
				helper.assertTrue(lying(level, root, YoungTrees.POLE) + lying(level, root, Items.STICK) == 0, "something broke off");
				for (BlockPos pos : BlockPos.betweenClosed(root.offset(2, 0, -1), root.offset(2, 1, 1))) {
					if (level.getBlockState(pos).is(Blocks.COBBLESTONE)) {
						level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
					}
				}
			});
			helper.runAfterDelay(turn[1] + 100, () -> {
				if (length == 3) {
					helper.assertTrue(felled(level, root).size() == 3, "it floats where the wall was");
				} else {
					Pose pose = leaning(helper, root).pose();
					helper.assertTrue(pose.isCracked() && Math.abs(pose.angle()) < 3.0F && Math.abs(pose.angle(4)) < 3.0F, "it floats where the wall was: " + pose);
				}
			});
		}

		helper.runAfterDelay(260, () -> {
			clear(level, root);
			helper.succeed();
		});
	}

	/** What stands so far out from the foot and so far to the side. */
	private interface Land {
		BlockState at(int out, int side, int up);
	}

	private static Land high(final IntUnaryOperator height) {
		return (out, side, up) -> up < (out < 1 ? 0 : height.applyAsInt(out)) ? EARTH : AIR;
	}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState EARTH = Blocks.DIRT.defaultBlockState();
	private static final BlockState STONE = Blocks.COBBLESTONE.defaultBlockState();
	private static final int DEEPEST = 13;

	/** On every one of these, in all four directions, and again when what held it is gone. */
	private static void fellOver(final GameTestHelper helper, final Map<String, Land> lands) {
		ServerLevel level = helper.getLevel();
		BlockPos root = helper.absolutePos(BlockPos.ZERO).atY(168);
		Land flat = high(out -> 0);
		List<String> wrong = new ArrayList<>();
		int[] count = {0};
		lands.forEach((name, land) -> {
			for (Direction to : Direction.Plane.HORIZONTAL) {
				for (int height = 2; height <= 5; height++) {
					build(level, root, to, land);
					FellingCheck.stand(level, root, height == 3 ? YoungTree.BIRCH : YoungTree.OAK, height);
					String what = height + " high to the " + to + " over " + name;
					String odd = FellingCheck.fell(level, root, to);
					if (odd != null) {
						wrong.add(what + ": " + odd);
					}

					count[0]++;
					for (int left : new int[]{0, -8}) {
						dig(level, root, left);
						odd = FellingCheck.look(level, root);
						if (odd != null) {
							wrong.add(what + " that is gone down to " + left + ": " + odd);
						}
					}

					build(level, root, to, flat);
				}
			}
		});
		meadow(helper, YoungTree.OAK);
		clean(level, root);
		Ashes.LOGGER.info("Felled {} trees over {} shapes of land", count[0], lands.size());
		helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + count[0] + " wrong: " + String.join(" | ", wrong));
		helper.succeed();
	}

	/** Takes away what holds the tree, down to there. */
	private static void dig(final ServerLevel level, final BlockPos root, final int left) {
		for (BlockPos pos : BlockPos.betweenClosed(root.offset(-9, left, -9), root.offset(9, 8, 9))) {
			BlockState state = level.getBlockState(pos);
			if ((pos.getX() != root.getX() || pos.getZ() != root.getZ()) && !state.isAir() && !state.is(YoungTrees.LEANING) && !state.is(YoungTrees.FELLED)) {
				level.setBlock(pos, AIR, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
	}

	private static void build(final ServerLevel level, final BlockPos root, final Direction to, final Land land) {
		Direction beside = to.getClockWise();
		for (int out = -2; out <= 9; out++) {
			for (int side = -7; side <= 7; side++) {
				for (int up = -DEEPEST; up <= 8; up++) {
					BlockPos pos = root.relative(to, out).relative(beside, side).above(up);
					BlockState now = level.getBlockState(pos);
					BlockState wanted = land.at(out, side, up);
					if (now != wanted) {
						level.setBlock(pos, wanted, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
					}
				}
			}
		}

		level.getEntitiesOfClass(FallingTree.class, new AABB(root).inflate(14.0)).forEach(FallingTree::discard);
	}

	/** An end that reaches nothing hangs down behind the wall, and one that reaches the ground lies there. */
	@GameTest(maxTicks = 100)
	public void aYoungTreeFitsWallsAndRoofs(final GameTestHelper helper) {
		Map<String, Land> lands = new LinkedHashMap<>();
		BlockState poles = YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true);
		BlockState planks = Blocks.OAK_PLANKS.defaultBlockState();
		for (int high = 1; high <= 3; high++) {
			int top = high;
			for (int far = 2; far <= 3; far++) {
				int at = far;
				lands.put("poles " + high + " high at " + far, (out, side, up) -> up < 0 ? EARTH : out == at && up < top ? poles : AIR);
				lands.put("a wall " + high + " high at " + far, (out, side, up) -> up < 0 ? EARTH : out == at && up < top ? STONE : AIR);
				lands.put("a fence " + high + " high at " + far, (out, side, up) -> up < 0 ? EARTH : out == at && up < top ? Blocks.OAK_FENCE.defaultBlockState() : AIR);
				lands.put("a roof on " + high + " at " + far, (out, side, up) -> up < 0 ? EARTH : out >= at && out < at + 3 && up == top ? planks : out == at + 1 && up < top ? STONE : AIR);
			}
		}

		lands.put("a boulder at 2", (out, side, up) -> up < 0 ? EARTH : out == 2 && up == 0 && side == 0 ? STONE : AIR);
		lands.put("a bush at 2", (out, side, up) -> up < 0 ? EARTH : out == 2 && up == 0 ? Baskets.WILLOW.defaultBlockState() : AIR);
		lands.put("a boulder at 3", (out, side, up) -> up < 0 ? EARTH : out == 3 && up == 0 && side == 0 ? STONE : AIR);
		lands.put("a slab at 2", (out, side, up) -> up < 0 ? EARTH : out == 2 && up == 0 ? Blocks.STONE_SLAB.defaultBlockState() : AIR);
		lands.put("a corner that sticks out", (out, side, up) -> up < 0 ? EARTH : out == 2 && up < 2 && side >= 0 ? STONE : AIR);
		fellOver(helper, lands);
	}

	@GameTest(maxTicks = 100)
	public void aYoungTreeFitsCliffs(final GameTestHelper helper) {
		Map<String, Land> lands = new LinkedHashMap<>();
		BlockState water = Blocks.WATER.defaultBlockState();
		for (int far = 1; far <= 4; far++) {
			int edge = far;
			for (int drop : new int[]{2, 4, 11}) {
				lands.put("a cliff " + drop + " deep at " + far, high(out -> out >= edge ? -drop : 0));
			}

			lands.put("water behind the edge at " + far, (out, side, up) -> out >= edge && up < 0 ? up < -3 ? EARTH : up < -1 ? water : AIR : up < 0 ? EARTH : AIR);
			lands.put("water at " + far, (out, side, up) -> up < 0 ? out >= edge && up > -4 ? water : EARTH : AIR);
		}

		lands.put("along the edge on the left", (out, side, up) -> up < (side < 0 ? -11 : 0) ? EARTH : AIR);
		lands.put("along the edge on the right", (out, side, up) -> up < (side > 0 ? -11 : 0) ? EARTH : AIR);
		lands.put("over a corner of the edge", (out, side, up) -> up < (side + out > 2 ? -11 : 0) ? EARTH : AIR);
		fellOver(helper, lands);
	}

	@GameTest(maxTicks = 100)
	public void aYoungTreeFitsHillsAndDitches(final GameTestHelper helper) {
		Map<String, Land> lands = new LinkedHashMap<>();
		for (int far = 1; far <= 3; far++) {
			int from = far;
			for (int wide = 1; wide <= 3; wide++) {
				int every = wide;
				lands.put("downhill 1 in " + wide + " at " + far, high(out -> out < from ? 0 : Math.max(-10, -1 - (out - from) / every)));
				lands.put("uphill 1 in " + wide + " at " + far, high(out -> out < from ? 0 : Math.min(8, 1 + (out - from) / every)));
				lands.put("a hill " + wide + " high at " + far, high(out -> Math.max(0, every - Math.abs(out - from - every))));
				lands.put("a ditch " + wide + " deep at " + far, high(out -> out >= from && out < from + 2 ? -every : 0));
				lands.put("a dip " + wide + " deep at " + far, high(out -> Math.min(0, Math.abs(out - from - every) - every)));
			}

			lands.put("steep down at " + far, high(out -> out < from ? 0 : Math.max(-12, -2 * (1 + out - from))));
			lands.put("steep up at " + far, high(out -> out < from ? 0 : Math.min(8, 2 * (1 + out - from))));
		}

		lands.put("sideways on a slope", (out, side, up) -> up < side ? EARTH : AIR);
		lands.put("sideways on a gentle slope", (out, side, up) -> up < Math.floorDiv(side, 2) + (side < 0 ? 1 : 0) ? EARTH : AIR);
		lands.put("aslant down", (out, side, up) -> up < (out < 1 ? 0 : -(out + side + 3) / 2 + 1) ? EARTH : AIR);
		lands.put("aslant up", (out, side, up) -> up < (out < 1 ? 0 : (out + side + 3) / 2 - 1) ? EARTH : AIR);
		fellOver(helper, lands);
	}

	/** Flat, leaning and cracked: the same strokes, and the same in the end. */
	@GameTest(maxTicks = 1200)
	public void aLeaningTreeGivesTheSame(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, -8);
		ItemStack tool = axe(helper);
		ServerPlayer player = worker(helper, root, Direction.EAST, tool);
		int[][] walls = {{0, 0}, {3, 5}, {2, 1}};
		int[] turn = {0};
		int[] since = {0};
		boolean[] leant = {false};
		helper.onEachTick(() -> {
			if (turn[0] >= walls.length) {
				return;
			}

			int now = (int) helper.getTick();
			if (since[0] == 0) {
				plant(helper, root, YoungTree.OAK, 4);
				if (walls[turn[0]][0] > 0) {
					wall(level, root, walls[turn[0]][0], walls[turn[0]][1]);
				}

				nearlyThrough(level, root);
				since[0] = now;
				leant[0] = false;
				return;
			}

			if (!isStump(level, root)) {
				// The arm may still need a moment.
				player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				hit(player, root);
				return;
			}

			BlockPos work = null;
			for (BlockPos pos : BlockPos.betweenClosed(root.offset(-6, -1, -6), root.offset(6, 6, 6))) {
				BlockState state = level.getBlockState(pos);
				leant[0] |= state.is(YoungTrees.LEANING);
				work = work == null && (state.is(YoungTrees.LEANING) || state.is(YoungTrees.FELLED)) ? pos.immutable() : work;
			}

			boolean falls = !level.getEntitiesOfClass(FallingTree.class, new AABB(root).inflate(6.0)).isEmpty();
			if (work != null) {
				player.setItemInHand(InteractionHand.MAIN_HAND, tool);
				hit(player, work);
			} else if (!falls && now - since[0] > 60) {
				int sticks = lying(level, root, Items.STICK);
				String what = "over " + Arrays.toString(walls[turn[0]]);
				helper.assertTrue(leant[0] == (turn[0] > 0), what + " it does not lie as it should");
				helper.assertTrue(lying(level, root, YoungTrees.POLE) == 4, what + " poles: " + lying(level, root, YoungTrees.POLE));
				helper.assertTrue(sticks >= 10 && sticks <= 12, what + " sticks: " + sticks);
				helper.assertTrue(lying(level, root, YoungTree.OAK.leaves().asItem()) >= 2, what + " no leafy twigs");
				clear(level, root);
				since[0] = 0;
				if (++turn[0] == walls.length) {
					helper.succeed();
				}
			}
		});
	}

	/** Something that knocks one block out of it takes only the pieces there, and the rest comes down. */
	@GameTest(maxTicks = 200)
	public void aLeaningTreeCanBeBroken(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, -9);
		helper.runAfterDelay(1, () -> {
			plant(helper, root, YoungTree.OAK, 4);
			wall(level, root, 3, 5);
			ServerPlayer player = worker(helper, root, Direction.EAST, ItemStack.EMPTY);
			nearlyThrough(level, root);
			hit(player, root);
		});
		helper.runAfterDelay(46, () -> {
			leaning(helper, root);
			BlockPos low = BlockPos.betweenClosedStream(root, root.offset(3, 1, 0)).filter(pos -> level.getBlockState(pos).is(YoungTrees.LEANING)).findFirst().orElseThrow().immutable();
			level.destroyBlock(low, true);
		});
		helper.runAfterDelay(90, () -> {
			int left = felled(level, root).size();
			for (BlockPos pos : BlockPos.betweenClosed(root.offset(-6, -2, -6), root.offset(6, 6, 6))) {
				left += level.getBlockEntity(pos) instanceof LeaningTreeBlockEntity block && block.getRenderData() instanceof LeaningTreeBlockEntity.Shown shown ? Integer.bitCount(shown.pieces()) : 0;
			}

			helper.assertTrue(left + lying(level, root, YoungTrees.POLE) == 4 && left < 4, left + " pieces are left, and " + lying(level, root, YoungTrees.POLE) + " poles");
			clear(level, root);
			helper.succeed();
		});
	}

	/** What was hacked out of the foot is tinder, once for each tree. */
	@GameTest(maxTicks = 100)
	public void chipsAreTinder(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, -10);
		helper.runAfterDelay(1, () -> {
			plant(helper, root, YoungTree.OAK, 3);
			ServerPlayer player = worker(helper, root, Direction.EAST, ItemStack.EMPTY);
			nearlyThrough(level, root);
			hit(player, root);
			for (int time = 0; time < 3; time++) {
				level.getBlockState(root).useItemOn(ItemStack.EMPTY, level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(root), Direction.UP, root, false));
			}

			ItemStack chips = new ItemStack(YoungTrees.WOOD_CHIPS);
			helper.assertTrue(player.getInventory().countItem(YoungTrees.WOOD_CHIPS) == 2, "they gave " + player.getInventory().countItem(YoungTrees.WOOD_CHIPS));
			helper.assertTrue(player.getInventory().countItem(YoungTree.OAK.bark()) == 0, "chips became bark");
			helper.assertTrue(chips.is(Ashes.itemTag("tinder")) && chips.is(Ashes.itemTag("bedding")), "they are good for nothing");
			// Whatever takes bark does not take them. A new job for them belongs into this list only if it needs no sheet of bark.
			Set<String> jobs = new HashSet<>(chips.typeHolder().tags().filter(tag -> tag.location().getNamespace().equals(Ashes.MOD_ID)).map(tag -> tag.location().getPath()).toList());
			helper.assertTrue(jobs.equals(Set.of("tinder", "bedding")), "they are used as " + jobs);
			helper.assertTrue(isStump(level, root), "the stump is gone");
			helper.assertTrue(Block.getDrops(level.getBlockState(root), level, root, null, null, ItemStack.EMPTY).size() == 1, "they are there again");
		});
		helper.runAfterDelay(40, () -> {
			clear(level, root);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 300)
	public void itLiesOnASlopeAndOnWater(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, 5);
		plant(helper, root, YoungTree.OAK, 3);
		ServerPlayer player = worker(helper, root, Direction.EAST, ItemStack.EMPTY);
		for (BlockPos pos : BlockPos.betweenClosed(root.offset(1, 0, -2), root.offset(6, 0, 2))) {
			level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
		}

		nearlyThrough(level, root);
		hit(player, root);
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(level.getBlockState(root.offset(3, 1, 0)).is(YoungTrees.FELLED), "it does not lie up the slope");
			plant(helper, root, YoungTree.OAK, 3);
			for (BlockPos pos : BlockPos.betweenClosed(root.offset(1, -1, -2), root.offset(5, -1, 2))) {
				level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}

			nearlyThrough(level, root);
			hit(player, root);
		});
		helper.runAfterDelay(80, () -> {
			helper.assertTrue(level.getBlockState(root.east(3)).is(YoungTrees.FELLED) && level.getFluidState(root.east(3).below()).is(FluidTags.WATER), "it does not float");
			clear(level, root);
			helper.succeed();
		});
	}

	/** The world is closed in the second that it falls. */
	@GameTest(maxTicks = 100)
	public void aFallingTreeIsSaved(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, 6);
		plant(helper, root, YoungTree.SPRUCE, 4);
		ServerPlayer player = worker(helper, root, Direction.SOUTH, ItemStack.EMPTY);
		nearlyThrough(level, root);
		hit(player, root);
		helper.runAfterDelay(5, () -> {
			FallingTree falls = level.getEntitiesOfClass(FallingTree.class, new AABB(root).inflate(1.0)).getFirst();
			TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
			falls.saveWithoutId(saved);
			falls.discard();
			FallingTree again = new FallingTree(YoungTrees.FALLING, level);
			again.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()));
			again.setUUID(UUID.randomUUID());
			helper.assertTrue(again.parts().equals(falls.parts()), "it lost something: " + falls.parts() + " became " + again.parts());
			level.addFreshEntity(again);
		});
		helper.runAfterDelay(60, () -> {
			helper.assertTrue(felled(level, root).size() == 4 && level.getBlockState(root.south(4)).getValue(FelledTrunkBlock.KIND) == YoungTree.SPRUCE, "it never landed");
			clear(level, root);
			helper.succeed();
		});
	}

	/** The leaves of a tall tree beside it stay where they are. */
	@GameTest(maxTicks = 100)
	public void aNeighbourKeepsItsLeaves(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, 7);
		ServerPlayer player = worker(helper, root, Direction.WEST, ItemStack.EMPTY);
		plant(helper, root, YoungTree.BIRCH, 4);
		BlockPos old = root.offset(4, 2, 0);
		level.setBlockAndUpdate(old, YoungTree.BIRCH.log().defaultBlockState());
		level.setBlockAndUpdate(old.west(), YoungTree.BIRCH.leaves().defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
		nearlyThrough(level, root);
		hit(player, root);
		helper.runAfterDelay(30, () -> {
			long leaves = BlockPos.betweenClosedStream(root.offset(-5, 0, -5), root.offset(5, 6, 5)).filter(pos -> level.getBlockState(pos).is(YoungTree.BIRCH.leaves())).count();
			helper.assertTrue(leaves == 1 && level.getBlockState(old.west()).is(YoungTree.BIRCH.leaves()), leaves + " leaves are left");
			clear(level, root);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void aCutHazelSproutsAgain(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos root = glade(helper, 8);
		plant(helper, root, YoungTree.HAZEL, 2);
		ServerPlayer player = worker(helper, root, Direction.WEST, ItemStack.EMPTY);
		nearlyThrough(level, root);
		hit(player, root);
		helper.assertTrue(isStump(level, root) && YoungTrunkBlock.lives(level.getBlockState(root)), "the stump is dead");
		helper.runAfterDelay(30, () -> {
			RandomSource random = level.getRandom();
			for (int i = 0; i < 5000 && isStump(level, root); i++) {
				// Not through the block state, so that it is warm whatever the season of the other tests.
				YoungTrees.TRUNK.performBonemeal(level, random, root, level.getBlockState(root), null);
			}

			helper.assertTrue(level.getBlockState(root).getValue(YoungTrunkBlock.PART) == Part.FOOT, "it stays a stump");
			// Any other kind only rots away, and the forest brings a new one.
			level.setBlockAndUpdate(root, level.getBlockState(root).setValue(YoungTrunkBlock.KIND, YoungTree.OAK).setValue(YoungTrunkBlock.PART, Part.STUMP));
			helper.assertFalse(YoungTrunkBlock.lives(level.getBlockState(root)), "the stump of an oak lives");
			clear(level, root);
			helper.succeed();
		});
	}

	@GameTest
	public void onlyAStumpIsDugOut(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 1));
		BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
		BlockState young = YoungTrees.TRUNK.defaultBlockState();
		helper.assertTrue(young.getDestroyProgress(player, level, at) == 0.0F, "it breaks under a hand");
		BlockState stump = young.setValue(YoungTrunkBlock.PART, Part.STUMP);
		float hand = stump.getDestroyProgress(player, level, at);
		player.setItemInHand(InteractionHand.MAIN_HAND, axe(helper));
		helper.assertTrue(hand > 0.0F && stump.getDestroyProgress(player, level, at) > 2.0F * hand, "an axe does not help");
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
