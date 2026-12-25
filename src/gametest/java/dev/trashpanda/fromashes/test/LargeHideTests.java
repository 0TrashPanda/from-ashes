package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.hides.FrameBlock;
import dev.trashpanda.fromashes.hides.HangingBlock;
import dev.trashpanda.fromashes.hides.HideStage;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.hides.LargeFrameBlock;
import dev.trashpanda.fromashes.hides.LargeHideBlockEntity;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.youngtrees.PoleBlock;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The large frame, what is worked in it, and what that is good for. */
public class LargeHideTests {
	/** The lower left quarter. The flesh side looks north, so the right one is in the west. */
	private static final BlockPos FRAME = new BlockPos(4, 1, 4);

	@GameTest
	public void fourPolesAreLashedIntoAFrame(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos[] quarters = quarters(FRAME, Direction.NORTH);
		for (BlockPos pos : quarters) {
			helper.setBlock(pos, YoungTrees.POLES);
		}

		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Butchering.LARGE_RAW_HIDE));
		helper.assertTrue(lash(helper, player, quarters[0]) == InteractionResult.SUCCESS && helper.getBlockState(quarters[0]).is(YoungTrees.POLES), "a hide makes a frame");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Harvesting.CORD, 5));
		lash(helper, player, quarters[3]);
		for (int i = 0; i < 4; i++) {
			BlockState state = helper.getBlockState(quarters[i]);
			helper.assertTrue(state.is(Hides.LARGE_FRAME) && state.getValue(LargeFrameBlock.FACING) == Direction.NORTH, "no frame at " + i);
			helper.assertTrue(state.getValue(LargeFrameBlock.LASHED) == (i == 3), "the wrong corner is lashed: " + i);
		}

		ItemStack cord = player.getMainHandItem();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Butchering.LARGE_RAW_HIDE));
		helper.useBlock(quarters[0], player);
		helper.assertTrue(player.getMainHandItem().getCount() == 1, "a loose frame holds a hide");
		player.setItemInHand(InteractionHand.MAIN_HAND, cord);
		for (int i = 0; i < 4; i++) {
			helper.useBlock(quarters[0], player);
		}

		helper.assertTrue(cord.getCount() == 1, "four corners take four cords, left " + cord.getCount());
		use(helper, player, new ItemStack(Butchering.RAW_HIDE), quarters[0]);
		stages(helper, HideStage.EMPTY, HideStage.EMPTY, HideStage.EMPTY, HideStage.EMPTY);
		use(helper, player, new ItemStack(Butchering.LARGE_RAW_HIDE), quarters[2]);
		stages(helper, HideStage.RAW, HideStage.RAW, HideStage.RAW, HideStage.RAW);
		helper.assertTrue(player.getMainHandItem().isEmpty(), "the hide is still in the hand");
		helper.succeed();
	}

	/** Whichever way the poles stand and wherever you are, you look at the flesh side. */
	@GameTest
	public void theFleshSideIsTowardsYou(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			BlockPos[] quarters = quarters(FRAME, facing);
			for (BlockPos pos : quarters) {
				helper.setBlock(pos, YoungTrees.POLES);
			}

			player.snapTo(helper.absoluteVec(Vec3.atBottomCenterOf(FRAME.relative(facing, 2))), facing.getOpposite().toYRot(), 0.0F);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Harvesting.CORD));
			lash(helper, player, quarters[1]);
			for (BlockPos pos : quarters) {
				helper.assertTrue(helper.getBlockState(pos).is(Hides.LARGE_FRAME) && helper.getBlockState(pos).getValue(LargeFrameBlock.FACING) == facing, "wrong way round: " + facing);
			}

			player.setGameMode(GameType.CREATIVE);
			player.gameMode.destroyBlock(helper.absolutePos(quarters[0]));
			player.setGameMode(GameType.SURVIVAL);
		}

		helper.succeed();
	}

	@GameTest
	public void theWallOfAHutStaysAWall(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos.betweenClosed(2, 1, 4, 4, 2, 4).forEach(pos -> helper.setBlock(pos, YoungTrees.POLES));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Harvesting.CORD, 4));
		lash(helper, player, new BlockPos(3, 1, 4));
		helper.assertTrue(player.getMainHandItem().getCount() == 4 && helper.getBlockState(new BlockPos(3, 1, 4)).is(YoungTrees.POLES), "the wall became a frame");
		// With two poles in one place it is a wall as well.
		helper.setBlock(new BlockPos(2, 1, 4), Blocks.AIR);
		helper.setBlock(new BlockPos(2, 2, 4), Blocks.AIR);
		helper.setBlock(new BlockPos(3, 1, 4), YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true));
		lash(helper, player, new BlockPos(4, 1, 4));
		helper.assertTrue(player.getMainHandItem().getCount() == 4, "a closed wall became a frame");
		helper.setBlock(new BlockPos(3, 1, 4), YoungTrees.POLES);
		lash(helper, player, new BlockPos(4, 1, 4));
		helper.assertTrue(helper.getBlockState(new BlockPos(3, 2, 4)).is(Hides.LARGE_FRAME), "four alone are no frame");
		helper.succeed();
	}

	@GameTest
	public void aLargeHideDoesNotFitTheSmallFrame(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.setBlock(FRAME, Hides.FRAME);
		use(helper, player, new ItemStack(Butchering.LARGE_RAW_HIDE), FRAME);
		helper.assertBlockProperty(FRAME, FrameBlock.STAGE, HideStage.EMPTY);
		helper.assertTrue(player.getMainHandItem().getCount() == 1, "it was used up");
		helper.succeed();
	}

	/** Holding use in one place goes over the whole skin, and everybody sees how far it is. */
	@GameTest(maxTicks = 600)
	public void aLargeHideBecomesALargePelt(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos[] quarters = put(helper, HideStage.RAW);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
		helper.startSequence()
			.thenExecuteFor(100, () -> helper.useBlock(quarters[2], player))
			.thenExecute(() -> stages(helper, HideStage.RAW, HideStage.RAW, HideStage.FLESHED, HideStage.RAW))
			// Holding on a little too long must not take the hair off.
			.thenExecuteFor(170, () -> helper.useBlock(quarters[2], player))
			.thenExecute(() -> {
				stages(helper, HideStage.FLESHED, HideStage.FLESHED, HideStage.FLESHED, HideStage.FLESHED);
				helper.assertTrue(player.getMainHandItem().getDamageValue() == 1, "the knife does not wear");
				ItemStack fat = new ItemStack(Butchering.FAT, 4);
				use(helper, player, fat, quarters[1]);
				stages(helper, HideStage.FLESHED, HideStage.DRYING_FUR, HideStage.FLESHED, HideStage.FLESHED);
				use(helper, player, new ItemStack(ToolItems.KNIFE), quarters[0]);
				use(helper, player, new ItemStack(Fires.WOOD_ASH), quarters[0]);
				stages(helper, HideStage.FLESHED, HideStage.DRYING_FUR, HideStage.FLESHED, HideStage.FLESHED);
				use(helper, player, fat, quarters[1]);
				use(helper, player, fat, quarters[1]);
				stages(helper, HideStage.DRYING_FUR, HideStage.DRYING_FUR, HideStage.DRYING_FUR, HideStage.DRYING_FUR);
				helper.assertTrue(fat.getCount() == 1, "it takes the fat of three small hides");
				dried(helper, 9_599.0F);
			})
			.thenIdle(45)
			.thenExecute(() -> {
				stages(helper, HideStage.PELT, HideStage.PELT, HideStage.PELT, HideStage.PELT);
				use(helper, player, ItemStack.EMPTY, quarters[3]);
				helper.assertTrue(player.getInventory().countItem(Hides.LARGE_PELT) == 1, "no pelt");
				stages(helper, HideStage.EMPTY, HideStage.EMPTY, HideStage.EMPTY, HideStage.EMPTY);
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 500)
	public void ashAndBarkMakeLargeLeather(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos[] quarters = put(helper, HideStage.FLESHED);
		ItemStack ash = new ItemStack(Fires.WOOD_ASH, 5);
		use(helper, player, ash, quarters[0]);
		stages(helper, HideStage.LOOSENED, HideStage.FLESHED, HideStage.FLESHED, HideStage.FLESHED);
		for (int i = 0; i < 4; i++) {
			helper.useBlock(quarters[0], player);
		}

		stages(helper, HideStage.LOOSENED, HideStage.LOOSENED, HideStage.LOOSENED, HideStage.LOOSENED);
		helper.assertTrue(ash.getCount() == 2, "it takes the ash of three small hides, left " + ash.getCount());
		// With loose hair it is no good as a pelt.
		use(helper, player, new ItemStack(Butchering.FAT, 3), quarters[0]);
		helper.assertTrue(player.getMainHandItem().getCount() == 3, "fat on loose hair");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
		helper.startSequence()
			.thenExecuteFor(110, () -> helper.useBlock(quarters[1], player))
			.thenExecute(() -> {
				stages(helper, HideStage.BARE, HideStage.BARE, HideStage.BARE, HideStage.BARE);
				ItemStack bark = new ItemStack(Harvesting.BARK, 10);
				for (int i = 0; i < 4; i++) {
					use(helper, player, bark, quarters[i]);
				}

				helper.assertTrue(bark.getCount() == 1, "it takes the bark of three small hides, left " + bark.getCount());
				stages(helper, HideStage.DRYING_BARE, HideStage.DRYING_BARE, HideStage.DRYING_BARE, HideStage.DRYING_BARE);
				dried(helper, 9_599.0F);
			})
			.thenIdle(45)
			.thenExecute(() -> {
				use(helper, player, ItemStack.EMPTY, quarters[0]);
				helper.assertTrue(player.getInventory().countItem(Hides.LARGE_LEATHER) == 1, "no leather");
			})
			.thenSucceed();
	}

	/** Three small hides take 84 strokes a side, and so does this. */
	@GameTest(maxTicks = 400)
	public void twoPeopleWorkTwiceAsFast(final GameTestHelper helper) {
		ServerPlayer one = player(helper);
		ServerPlayer two = player(helper);
		BlockPos[] quarters = put(helper, HideStage.RAW);
		one.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
		two.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
		helper.startSequence()
			.thenExecuteFor(70, () -> {
				helper.useBlock(quarters[0], one);
				helper.useBlock(quarters[3], two);
			})
			.thenExecute(() -> stages(helper, HideStage.FLESHED, HideStage.RAW, HideStage.RAW, HideStage.FLESHED))
			.thenExecuteFor(75, () -> {
				helper.useBlock(quarters[0], one);
				helper.useBlock(quarters[3], two);
			})
			.thenExecute(() -> stages(helper, HideStage.FLESHED, HideStage.FLESHED, HideStage.FLESHED, HideStage.FLESHED))
			.thenSucceed();
	}

	@GameTest(maxTicks = 200)
	public void breakingAnyPartGivesEverythingBackOnce(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		var sequence = helper.startSequence();
		int turn = 0;
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			int broken = turn++;
			sequence.thenExecute(() -> {
				player.snapTo(helper.absoluteVec(new Vec3(1.5, 1.0, 7.0)));
				BlockPos[] quarters = put(helper, FRAME, facing, broken % 2 == 0 ? HideStage.FLESHED : HideStage.PELT);
				player.gameMode.destroyBlock(helper.absolutePos(quarters[broken]));
			}).thenIdle(2).thenExecute(() -> {
				gone(helper, facing);
				dropped(helper, YoungTrees.POLE, 4);
				dropped(helper, Harvesting.CORD, 4);
				dropped(helper, broken % 2 == 0 ? Butchering.LARGE_RAW_HIDE : Hides.LARGE_PELT, 1);
				helper.killAllEntitiesOfClass(ItemEntity.class);
			});
		}

		sequence.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void anExplosionLosesNothing(final GameTestHelper helper) {
		put(helper, HideStage.LEATHER);
		Vec3 middle = helper.absoluteVec(new Vec3(4.0, 2.0, 3.2));
		helper.getLevel().explode(null, middle.x, middle.y, middle.z, 1.5F, Level.ExplosionInteraction.BLOCK);
		helper.startSequence().thenExecute(() -> {
			gone(helper, Direction.NORTH);
			dropped(helper, YoungTrees.POLE, 4);
			dropped(helper, Harvesting.CORD, 4);
			dropped(helper, Hides.LARGE_LEATHER, 1);
		}).thenSucceed();
	}

	/** As with a chest: the frame is gone, what was in it is not. */
	@GameTest(maxTicks = 100)
	public void inCreativeModeOnlyTheHideDrops(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setGameMode(GameType.CREATIVE);
		var sequence = helper.startSequence();
		for (int quarter = 0; quarter < 4; quarter++) {
			int broken = quarter;
			sequence.thenExecute(() -> player.gameMode.destroyBlock(helper.absolutePos(put(helper, HideStage.RAW)[broken])))
				.thenIdle(2).thenExecute(() -> {
					gone(helper, Direction.NORTH);
					dropped(helper, YoungTrees.POLE, 0);
					dropped(helper, Harvesting.CORD, 0);
					dropped(helper, Butchering.LARGE_RAW_HIDE, 1);
					helper.killAllEntitiesOfClass(ItemEntity.class);
				});
		}

		sequence.thenSucceed();
	}

	@GameTest(maxTicks = 60)
	public void aPistonDoesNotTearItApart(final GameTestHelper helper) {
		put(helper, HideStage.RAW);
		helper.setBlock(FRAME.north(), Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.SOUTH));
		helper.setBlock(FRAME.north(2), Blocks.REDSTONE_BLOCK);
		helper.startSequence().thenIdle(20).thenExecute(() -> {
			stages(helper, HideStage.RAW, HideStage.RAW, HideStage.RAW, HideStage.RAW);
			dropped(helper, YoungTrees.POLE, 0);
		}).thenSucceed();
	}

	/** As a structure block would do it: every quarter moves, turns and still finds the others. */
	@GameTest
	public void itCanBeTurnedAndMirrored(final GameTestHelper helper) {
		for (Mirror mirror : Mirror.values()) {
			for (Rotation rotation : Rotation.values()) {
				BlockPos[] from = quarters(FRAME, Direction.NORTH);
				List<BlockPos> to = new ArrayList<>();
				put(helper, HideStage.FLESHED);
				BlockState[] states = Arrays.stream(from).map(helper::getBlockState).toArray(BlockState[]::new);
				for (BlockPos pos : from) {
					quietly(helper, pos, Blocks.AIR.defaultBlockState());
				}

				for (int i = 0; i < 4; i++) {
					BlockPos offset = from[i].subtract(FRAME);
					BlockPos mirrored = switch (mirror) {
						case NONE -> offset;
						case LEFT_RIGHT -> new BlockPos(offset.getX(), offset.getY(), -offset.getZ());
						case FRONT_BACK -> new BlockPos(-offset.getX(), offset.getY(), offset.getZ());
					};
					to.add(FRAME.offset(mirrored.rotate(rotation)));
					quietly(helper, to.get(i), states[i].mirror(mirror).rotate(rotation));
				}

				for (BlockPos pos : to) {
					BlockState state = helper.getBlockState(pos);
					helper.assertTrue(Block.updateFromNeighbourShapes(state, helper.getLevel(), helper.absolutePos(pos)) == state, "it falls apart: " + mirror + " " + rotation);
				}

				to.forEach(pos -> quietly(helper, pos, Blocks.AIR.defaultBlockState()));
			}
		}

		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void halfDoneWorkIsSaved(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos[] quarters = put(helper, HideStage.RAW);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
		helper.startSequence()
			.thenExecuteFor(40, () -> helper.useBlock(quarters[1], player))
			.thenExecute(() -> {
				CompoundTag saved = save(helper);
				int done = saved.getIntArray("strokes").orElseThrow()[1];
				helper.assertTrue(done >= 9 && done <= 14, "strokes: " + done);
				put(helper, HideStage.RAW);
				load(helper, saved);
				helper.assertTrue(save(helper).equals(saved), "not the same after loading");
			})
			// Less than a quarter takes from the start.
			.thenExecuteFor(50, () -> helper.useBlock(quarters[1], player))
			.thenExecute(() -> {
				stages(helper, HideStage.RAW, HideStage.FLESHED, HideStage.RAW, HideStage.RAW);
				dried(helper, 1_234.0F);
				helper.assertTrue(save(helper).getFloatOr("dried", 0.0F) == 1_234.0F, "how dry it is gets lost");
			})
			.thenSucceed();
	}

	@GameTest
	public void largeOnesCanBeCutUp(final GameTestHelper helper) {
		ItemStack knife = new ItemStack(ToolItems.KNIFE);
		three(helper, Butchering.RAW_HIDE, craft(helper, new ItemStack(Butchering.LARGE_RAW_HIDE), knife));
		three(helper, Hides.PELT, craft(helper, new ItemStack(Hides.LARGE_PELT), knife));
		three(helper, Items.LEATHER, craft(helper, new ItemStack(Hides.LARGE_LEATHER), knife));
		three(helper, Butchering.RAW_HIDE, craft(helper, new ItemStack(Butchering.LARGE_RAW_HIDE), new ItemStack(ToolItems.SHARD)));
		helper.succeed();
	}

	@GameTest
	public void largeOnesSaveSeams(final GameTestHelper helper) {
		ItemStack pelt = new ItemStack(Hides.LARGE_PELT);
		ItemStack leather = new ItemStack(Hides.LARGE_LEATHER);
		ItemStack cord = new ItemStack(Harvesting.CORD);
		ItemStack litter = new ItemStack(Items.LEAF_LITTER);
		ItemStack awl = new ItemStack(ToolItems.BONE_AWL);
		helper.assertTrue(craft(helper, pelt, cord, new ItemStack(ToolItems.BONE_NEEDLE)).is(Hides.FUR_COAT), "no coat");
		helper.assertTrue(craft(helper, leather, cord, awl).is(Items.LEATHER_CHESTPLATE), "no leather coat");
		helper.assertTrue(craft(helper, pelt, litter, litter, litter, litter, litter, litter).is(Hides.PELT_BED_ITEM), "no bed");
		ItemStack hangings = craft(helper, leather, cord, cord, awl);
		helper.assertTrue(hangings.is(Hides.LEATHER_HANGING_ITEM) && hangings.getCount() == 2, "no hangings");
		helper.assertTrue(craft(helper, pelt, cord, cord, awl).is(Hides.FUR_HANGING_ITEM), "no fur hangings");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void aHangingIsADoorOfHide(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos top = new BlockPos(4, 2, 4);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Hides.LEATHER_HANGING_ITEM, 4));
		helper.placeAt(player, player.getMainHandItem(), top.below(2), Direction.UP);
		helper.assertBlockPresent(Blocks.AIR, top);
		helper.setBlock(top.above(), YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.AXIS, Direction.Axis.X));
		// From the floor below the beam.
		helper.placeAt(player, player.getMainHandItem(), top.below(2), Direction.UP);
		helper.assertTrue(helper.getBlockState(top).is(Hides.LEATHER_HANGING) && helper.getBlockState(top.below()).getValue(HangingBlock.HALF) == DoubleBlockHalf.LOWER, "it does not hang");
		helper.assertTrue(helper.getBlockState(top).getCollisionShape(helper.getLevel(), helper.absolutePos(top)).isEmpty(), "you cannot walk through");
		helper.assertTrue(!helper.getBlockState(top.below()).isPathfindable(PathComputationType.LAND), "animals walk in");
		use(helper, player, ItemStack.EMPTY, top.below());
		helper.assertBlockProperty(top, HangingBlock.OPEN, true);
		helper.assertBlockProperty(top.below(), HangingBlock.OPEN, true);
		helper.assertTrue(helper.getBlockState(top.below()).isPathfindable(PathComputationType.LAND), "nothing walks through an open door");
		player.gameMode.destroyBlock(helper.absolutePos(top.below()));
		helper.startSequence().thenIdle(2).thenExecute(() -> {
			helper.assertBlockPresent(Blocks.AIR, top);
			dropped(helper, Hides.LEATHER_HANGING_ITEM, 1);
			helper.killAllEntitiesOfClass(ItemEntity.class);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Hides.FUR_HANGING_ITEM));
			helper.placeAt(player, player.getMainHandItem(), top.above(), Direction.DOWN);
			helper.assertTrue(helper.getBlockState(top.below()).is(Hides.FUR_HANGING), "it does not hang from the beam you point at");
			helper.getLevel().destroyBlock(helper.absolutePos(top.above()), false);
		}).thenIdle(2).thenExecute(() -> {
			helper.assertBlockPresent(Blocks.AIR, top);
			helper.assertBlockPresent(Blocks.AIR, top.below());
			dropped(helper, Hides.FUR_HANGING_ITEM, 1);
		}).thenSucceed();
	}

	private static ServerPlayer player(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 7, 0, 7).forEach(pos -> helper.setBlock(pos, Blocks.GRASS_BLOCK));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(3, 1, 2));
		player.setYRot(0.0F);
		return player;
	}

	private static BlockPos[] quarters(final BlockPos lowerLeft, final Direction facing) {
		BlockPos right = lowerLeft.relative(facing.getCounterClockWise());
		return new BlockPos[]{lowerLeft, right, lowerLeft.above(), right.above()};
	}

	private static BlockPos[] put(final GameTestHelper helper, final HideStage stage) {
		return put(helper, FRAME, Direction.NORTH, stage);
	}

	/** A firm frame with a hide in it. */
	private static BlockPos[] put(final GameTestHelper helper, final BlockPos lowerLeft, final Direction facing, final HideStage stage) {
		BlockPos[] quarters = quarters(lowerLeft, facing);
		for (int i = 0; i < 4; i++) {
			quietly(helper, quarters[i], Hides.LARGE_FRAME.defaultBlockState().setValue(LargeFrameBlock.FACING, facing).setValue(LargeFrameBlock.LASHED, true)
				.setValue(LargeFrameBlock.RIGHT, i % 2 == 1).setValue(LargeFrameBlock.HALF, i > 1 ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER).setValue(LargeFrameBlock.STAGE, stage));
		}

		return quarters;
	}

	private static void quietly(final GameTestHelper helper, final BlockPos pos, final BlockState state) {
		helper.getLevel().setBlock(helper.absolutePos(pos), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
	}

	private static InteractionResult lash(final GameTestHelper helper, final ServerPlayer player, final BlockPos pos) {
		BlockPos at = helper.absolutePos(pos);
		return UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
	}

	private static void use(final GameTestHelper helper, final ServerPlayer player, final ItemStack held, final BlockPos pos) {
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		helper.useBlock(pos, player);
	}

	private static void stages(final GameTestHelper helper, final HideStage... expected) {
		HideStage[] found = Arrays.stream(quarters(FRAME, Direction.NORTH)).map(pos -> helper.getBlockState(pos).getValue(LargeFrameBlock.STAGE)).toArray(HideStage[]::new);
		helper.assertTrue(Arrays.equals(expected, found), "expected " + Arrays.toString(expected) + ", found " + Arrays.toString(found));
	}

	private static void gone(final GameTestHelper helper, final Direction facing) {
		for (BlockPos pos : quarters(FRAME, facing)) {
			helper.assertBlockPresent(Blocks.AIR, pos);
		}
	}

	private static void dropped(final GameTestHelper helper, final Item item, final int count) {
		int found = helper.getEntities(EntityTypes.ITEM).stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
		helper.assertTrue(found == count, found + " times " + item + " instead of " + count);
	}

	private static CompoundTag save(final GameTestHelper helper) {
		return helper.getBlockEntity(FRAME, LargeHideBlockEntity.class).saveCustomOnly(helper.getLevel().registryAccess());
	}

	private static void load(final GameTestHelper helper, final CompoundTag tag) {
		helper.getBlockEntity(FRAME, LargeHideBlockEntity.class).loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
	}

	private static void dried(final GameTestHelper helper, final float dried) {
		CompoundTag tag = save(helper);
		tag.putFloat("dried", dried);
		load(helper, tag);
	}

	private static void three(final GameTestHelper helper, final Item item, final ItemStack result) {
		helper.assertTrue(result.is(item) && result.getCount() == 3, "got " + result);
	}

	private static ItemStack craft(final GameTestHelper helper, final ItemStack... ingredients) {
		List<ItemStack> grid = new ArrayList<>(List.of(ingredients));
		while (grid.size() < 9) {
			grid.add(ItemStack.EMPTY);
		}

		CraftingInput input = CraftingInput.of(3, 3, grid);
		var level = helper.getLevel();
		return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
	}
}
