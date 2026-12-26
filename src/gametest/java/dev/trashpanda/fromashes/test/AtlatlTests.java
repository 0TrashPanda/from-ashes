package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ThrownSpear;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class AtlatlTests {
	private static final BlockPos FEET = new BlockPos(4, 1, 1);
	private static final int FULL_SWING = 25;

	/** Looks south, along the test, with an atlatl in the hand and this many spears in the bag. */
	private static ServerPlayer hunter(final GameTestHelper helper, final Block ground, final int spears) {
		for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 0, 7)) {
			helper.setBlock(pos, ground);
		}

		ServerPlayer player = TestPlayers.survival(helper, FEET);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.ATLATL));
		var materials = helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY);
		for (int i = 0; i < spears; i++) {
			player.getInventory().setItem(9 + i, ToolItems.SPEAR.assemble(new ToolParts(materials.getOrThrow(Materials.key("flint")),
				materials.getOrThrow(Materials.key("wood")), materials.getOrThrow(Materials.key("plant_fibre")))));
		}

		return player;
	}

	private static void swing(final ServerPlayer player, final float yRot, final float xRot, final int ticks) {
		player.setYRot(yRot);
		player.setXRot(xRot);
		ItemStack atlatl = player.getMainHandItem();
		atlatl.use(player.level(), player, InteractionHand.MAIN_HAND);
		if (player.isUsingItem()) {
			atlatl.releaseUsing(player.level(), player, atlatl.getUseDuration(player) - ticks);
			player.stopUsingItem();
		}
	}

	private static int spears(final ServerPlayer player) {
		return player.getInventory().countItem(ToolItems.SPEAR);
	}

	@GameTest(maxTicks = 100)
	public void aThrownSpearWoundsAndCanBeTakenBack(final GameTestHelper helper) {
		ServerPlayer player = hunter(helper, Blocks.DIRT, 1);
		var cow = helper.spawnWithNoFreeWill(EntityTypes.COW, FEET.south(4));
		float before = cow.getHealth();
		swing(player, 0.0F, 12.0F, FULL_SWING);
		helper.assertTrue(spears(player) == 0, "the spear is still in the bag");
		helper.assertTrue(player.getMainHandItem().getDamageValue() == 1, "the atlatl does not wear");
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(cow.getHealth() < before - 6.0F, "it hardly hurts: " + cow.getHealth() + " of " + before))
			.thenExecute(() -> helper.assertTrue(cow.hasEffect(Wounds.BLEEDING), "it does not bleed"))
			.thenIdle(30)
			.thenExecute(() -> {
				var spear = helper.getEntities(ToolItems.THROWN_SPEAR).getFirst();
				player.snapTo(spear.position());
				spear.playerTouch(player);
				helper.assertTrue(spears(player) == 1, "it cannot be taken back");
				helper.assertTrue(spear.getPickupItemStackOrigin().getDamageValue() == 2, "the point is worn by " + spear.getPickupItemStackOrigin().getDamageValue());
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void rockWearsASpearMoreThanSoil(final GameTestHelper helper) {
		ServerPlayer player = hunter(helper, Blocks.DIRT, 2);
		helper.setBlock(FEET.below().south(4), Blocks.STONE);
		helper.setBlock(FEET.below().south(5), Blocks.STONE);
		helper.setBlock(FEET.below().south(3), Blocks.STONE);
		swing(player, 0.0F, 22.0F, FULL_SWING);
		swing(player, 0.0F, 80.0F, FULL_SWING);
		helper.startSequence()
			.thenIdle(20)
			.thenExecute(() -> {
				var wear = helper.getEntities(ToolItems.THROWN_SPEAR).stream().map(ThrownSpear::getPickupItemStackOrigin).map(ItemStack::getDamageValue).sorted().toList();
				helper.assertTrue(wear.equals(List.of(1, 4)), "worn by " + wear);
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 60)
	public void aWornOutSpearLeavesItsStick(final GameTestHelper helper) {
		ServerPlayer player = hunter(helper, Blocks.STONE, 1);
		ItemStack spear = player.getInventory().getItem(9);
		spear.setDamageValue(spear.getMaxDamage() - 1);
		swing(player, 0.0F, 40.0F, FULL_SWING);
		helper.succeedWhen(() -> {
			helper.assertItemEntityPresent(Items.STICK);
			helper.assertTrue(helper.getEntities(ToolItems.THROWN_SPEAR).isEmpty(), "the spear is still there");
		});
	}

	@GameTest
	public void noThrowWithoutASpearOrASwing(final GameTestHelper helper) {
		ServerPlayer player = hunter(helper, Blocks.DIRT, 0);
		player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
		helper.assertFalse(player.isUsingItem(), "swings an empty atlatl");
		ServerPlayer hasty = hunter(helper, Blocks.DIRT, 1);
		swing(hasty, 0.0F, 0.0F, 3);
		helper.assertTrue(spears(hasty) == 1 && helper.getEntities(ToolItems.THROWN_SPEAR).isEmpty(), "a twitch throws a spear");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void itReachesFishUnderWater(final GameTestHelper helper) {
		ServerPlayer player = hunter(helper, Blocks.STONE, 1);
		for (BlockPos pos : BlockPos.betweenClosed(2, 1, 3, 6, 3, 7)) {
			boolean edge = pos.getX() == 2 || pos.getX() == 6 || pos.getZ() == 3 || pos.getZ() == 7;
			helper.setBlock(pos, edge ? Blocks.GLASS : Blocks.WATER);
		}

		var fish = helper.spawnWithNoFreeWill(EntityTypes.SALMON, new BlockPos(4, 1, 5));
		fish.setNoGravity(true);
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 4.0, 3.3)));
		var to = fish.getBoundingBox().getCenter().subtract(player.getEyePosition());
		swing(player, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())), FULL_SWING);
		helper.succeedWhen(() -> helper.assertTrue(fish.isDeadOrDying(), "the fish lives"));
	}
}
