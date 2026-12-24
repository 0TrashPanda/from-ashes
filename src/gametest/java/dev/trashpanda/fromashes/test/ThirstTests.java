package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.fire.Campfires;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.thirst.Thirst;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class ThirstTests {
	private static final BlockPos TARGET = new BlockPos(3, 1, 3);

	@GameTest(maxTicks = 100)
	public void handsScoopWaterButNotEndlessly(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		pool(helper);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(Thirst.affects(player), "not thirsty yet"))
			.thenExecute(() -> {
				Thirst.set(player, 10.0F);
				look(helper, player);
				Drinking.sip(player);
				Drinking.sip(player);
				Drinking.sip(player);
				float water = Thirst.of(player);
				helper.assertTrue(Math.abs(water - 11.0F) < 0.6F || Math.abs(water - 9.5F) < 0.1F, "three sips at once give " + water);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
				helper.assertTrue(!Drinking.canSip(player), "drinks with a full hand");
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void aBowlIsFilledAndEmptied(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		pool(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL, 2));
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(Thirst.affects(player), "not thirsty yet"))
			.thenExecute(() -> {
				look(helper, player);
				player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
				helper.assertTrue(count(player, Drinking.WATER_BOWL) == 1 && count(player, Items.BOWL) == 1, "the bowl was not filled");
				Thirst.set(player, 5.0F);
				ItemStack left = Drinking.WATER_BOWL.finishUsingItem(Drinking.bowlOf(WaterQuality.CLEAN), helper.getLevel(), player);
				helper.assertTrue(left.is(Items.BOWL), "the bowl is gone");
				helper.assertTrue(Math.abs(Thirst.of(player) - 11.0F) < 0.1F, "a bowl gives " + (Thirst.of(player) - 5.0F));
				Drinking.WATER_BOWL.finishUsingItem(Drinking.bowlOf(WaterQuality.SALT), helper.getLevel(), player);
				helper.assertTrue(Thirst.of(player) < 9.0F, "salt water helps");
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void snowIsScoopedLayerByLayer(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.setBlock(TARGET.below(), Blocks.STONE);
		helper.setBlock(TARGET, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL));
		click(helper, player);
		helper.assertTrue(player.getMainHandItem().get(Drinking.WATER) == WaterQuality.SNOW, "no snow in the bowl");
		helper.assertTrue(helper.getBlockState(TARGET).getValue(SnowLayerBlock.LAYERS) == 2, "the snow did not shrink");
		player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		helper.assertTrue(!player.isUsingItem(), "eats snow");
		helper.succeed();
	}

	@GameTest(maxTicks = 700)
	public void fireMakesWaterSafeButNotFresh(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.setBlock(TARGET, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		Campfires.setFuel(helper.getBlockEntity(TARGET, CampfireBlockEntity.class), 6_000);
		player.setItemInHand(InteractionHand.MAIN_HAND, Drinking.bowlOf(WaterQuality.SALT));
		click(helper, player);
		helper.assertTrue(count(player, Drinking.WATER_BOWL) == 1, "salt water can be boiled");
		player.setItemInHand(InteractionHand.MAIN_HAND, Drinking.bowlOf(WaterQuality.STILL));
		click(helper, player);
		helper.assertTrue(player.getMainHandItem().isEmpty(), "the bowl is not on the fire");
		helper.succeedWhen(() -> helper.assertTrue(
			helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(TARGET)).inflate(3.0)).stream()
				.anyMatch(entity -> entity.getItem().get(Drinking.WATER) == WaterQuality.CLEAN), "not boiled yet"));
	}

	@GameTest(maxTicks = 300)
	public void withoutWaterYouWeakenAndDie(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.onEachTick(() -> {
			if (Thirst.affects(player)) {
				Thirst.set(player, 0.0F);
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(player.getHealth() < player.getMaxHealth(), "thirst does not hurt");
			helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < 0.095, "still as quick");
		});
	}

	/** Water held in by stone. */
	private static void pool(final GameTestHelper helper) {
		for (BlockPos pos : BlockPos.betweenClosed(TARGET.offset(-1, -1, -1), TARGET.offset(1, -1, 1))) {
			helper.setBlock(pos.immutable(), Blocks.STONE);
		}

		helper.setBlock(TARGET.below(), Blocks.WATER);
	}

	private static void look(final GameTestHelper helper, final ServerPlayer player) {
		player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atLowerCornerWithOffset(helper.absolutePos(TARGET.below()), 0.5, 0.85, 0.5));
	}

	private static void click(final GameTestHelper helper, final ServerPlayer player) {
		BlockPos target = helper.absolutePos(TARGET);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(target), Direction.UP, target, false));
	}

	private static int count(final ServerPlayer player, final Item item) {
		return player.getInventory().countItem(item);
	}

	private static ServerPlayer player(final GameTestHelper helper) {
		Block floor = Blocks.STONE;
		helper.setBlock(new BlockPos(2, 0, 3), floor);
		helper.setBlock(new BlockPos(1, 0, 3), floor);
		return TestPlayers.survival(helper, new BlockPos(1, 1, 3));
	}
}
