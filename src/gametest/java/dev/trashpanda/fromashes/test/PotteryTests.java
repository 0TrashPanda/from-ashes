package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.pottery.ClayWorkBlock;
import dev.trashpanda.fromashes.pottery.Pottery;
import dev.trashpanda.fromashes.pottery.Shape;
import dev.trashpanda.fromashes.pottery.UnfiredBlock;
import dev.trashpanda.fromashes.pottery.UnfiredBlockEntity;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class PotteryTests {
	private static final BlockPos WORK = new BlockPos(2, 1, 2);

	@GameTest
	public void theAmountOfClayDecidesTheShape(final GameTestHelper helper) {
		helper.setBlock(WORK.below(), Blocks.STONE);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CLAY_BALL, 5));
		click(helper, player, WORK.below());
		helper.assertBlockProperty(WORK, ClayWorkBlock.CLAY, 1);
		for (int more = 0; more < 4; more++) {
			helper.useBlock(WORK, player);
		}

		helper.assertTrue(player.getMainHandItem().isEmpty(), "clay is left");
		helper.useBlock(WORK, player);
		helper.assertBlockProperty(WORK, UnfiredBlock.SHAPE, Shape.JUG);
		helper.assertBlockProperty(WORK, UnfiredBlock.STAGE, UnfiredBlock.Stage.WET);
		helper.getLevel().destroyBlock(helper.absolutePos(WORK), true);
		helper.assertItemEntityCountIs(Items.CLAY_BALL, WORK, 2.0, 5);
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void aTrenchOfPotsIsFiredTogether(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 4, 1, 4).forEach(pos -> helper.setBlock(pos, Blocks.DIRT));
		BlockPos next = WORK.east();
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 2, 1));
		for (BlockPos pos : new BlockPos[]{WORK, next}) {
			helper.setBlock(pos, Pottery.UNFIRED.defaultBlockState().setValue(UnfiredBlock.SHAPE, pos == WORK ? Shape.POT : Shape.JAR));
			hold(player, Items.OAK_LOG);
			helper.useBlock(pos, player);
			helper.assertBlockProperty(pos, UnfiredBlock.STAGE, UnfiredBlock.Stage.WET);
			progress(helper, pos, 7_199.0F);
		}

		helper.startSequence()
			.thenIdle(45)
			.thenExecute(() -> {
				for (BlockPos pos : new BlockPos[]{WORK, next}) {
					helper.assertBlockProperty(pos, UnfiredBlock.STAGE, UnfiredBlock.Stage.DRY);
					helper.useBlock(pos, player);
					hold(player, Items.OAK_LOG);
					helper.useBlock(pos, player);
					hold(player, Items.OAK_LOG);
					helper.assertBlockProperty(pos, UnfiredBlock.STAGE, UnfiredBlock.Stage.READY);
				}

				hold(player, Fires.LIT_TORCH);
				click(helper, player, WORK);
				helper.assertBlockProperty(WORK, UnfiredBlock.LIT, true);
			})
			.thenIdle(45)
			.thenExecute(() -> {
				helper.assertBlockProperty(next, UnfiredBlock.LIT, true);
				progress(helper, WORK, 5_999.0F);
				progress(helper, next, 5_999.0F);
			})
			.thenIdle(45)
			.thenExecute(() -> {
				helper.assertBlockPresent(Pottery.FIRED, WORK);
				helper.assertBlockProperty(next, UnfiredBlock.SHAPE, Shape.JAR);
				player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				helper.useBlock(WORK, player);
				helper.useBlock(next, player);
				helper.assertTrue(player.getInventory().countItem(Pottery.fired(Shape.POT)) == 1 && player.getInventory().countItem(Pottery.fired(Shape.JAR)) == 1, "no pots");
			})
			.thenSucceed();
	}

	@GameTest
	public void logsNeedAPit(final GameTestHelper helper) {
		helper.setBlock(WORK.below(), Blocks.DIRT);
		helper.setBlock(WORK, Pottery.UNFIRED.defaultBlockState().setValue(UnfiredBlock.STAGE, UnfiredBlock.Stage.DRY));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		hold(player, Items.OAK_LOG);
		helper.useBlock(WORK, player);
		helper.assertBlockProperty(WORK, UnfiredBlock.STAGE, UnfiredBlock.Stage.DRY);
		helper.assertTrue(player.getMainHandItem().getCount() == 1, "the log is gone");
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		helper.useBlock(WORK, player);
		helper.assertTrue(player.getInventory().countItem(Pottery.unfired(Shape.BOWL)) == 1, "not picked up");
		helper.succeed();
	}

	private static void hold(final ServerPlayer player, final Item item) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
	}

	/** The events that come before a block's own reaction are not part of the helper's click. */
	static void click(final GameTestHelper helper, final ServerPlayer player, final BlockPos pos) {
		BlockPos at = helper.absolutePos(pos);
		UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
	}

	private static void progress(final GameTestHelper helper, final BlockPos pos, final float progress) {
		UnfiredBlockEntity pot = helper.getBlockEntity(pos, UnfiredBlockEntity.class);
		var registries = helper.getLevel().registryAccess();
		CompoundTag tag = pot.saveCustomOnly(registries);
		tag.putFloat("progress", progress);
		pot.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
	}
}
