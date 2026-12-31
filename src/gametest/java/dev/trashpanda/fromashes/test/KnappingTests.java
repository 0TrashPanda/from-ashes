package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.knapping.HandKnapping;
import dev.trashpanda.fromashes.knapping.KnappedShape;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.IntPredicate;

/** A shard on the leg, and what comes off it. */
public class KnappingTests {
	private static final BlockPos AT = new BlockPos(1, 1, 1);

	private static Holder<Material> material(final GameTestHelper helper, final String name) {
		return helper.getLevel().registryAccess().getOrThrow(ResourceKey.create(Materials.REGISTRY, Ashes.id(name)));
	}

	private static ServerPlayer worker(final GameTestHelper helper, final ItemStack tool, final ItemStack piece) {
		ServerPlayer player = TestPlayers.survival(helper, AT);
		player.setItemInHand(InteractionHand.MAIN_HAND, tool);
		player.setItemInHand(InteractionHand.OFF_HAND, piece);
		return player;
	}

	private static KnappedShape shape(final ServerPlayer player) {
		return player.getOffhandItem().get(HandKnapping.SHAPE);
	}

	/** Hits the next rough spot of the edge. */
	private static boolean strike(final ServerPlayer player, final boolean left, final IntPredicate rows) {
		KnappedShape shape = shape(player);
		for (int y = 0; shape != null && y < KnappedShape.HEIGHT; y++) {
			for (int i = 0; i < KnappedShape.WIDTH / 2; i++) {
				int x = left ? i : KnappedShape.WIDTH - 1 - i;
				if (rows.test(y) && shape.isEdge(x, y) && shape.shade(x, y) < 0) {
					HandKnapping.strike(player, new HandKnapping.Blow(x, y, 0.5F));
					return true;
				}
			}
		}

		return false;
	}

	@GameTest(maxTicks = 1200)
	public void aStickAndABoneMakeASpearHead(final GameTestHelper helper) {
		ServerPlayer player = worker(helper, new ItemStack(Items.STICK), ToolItems.SHARD.of(material(helper, "flint"), 5));
		// One piece can wear out before the head is done, and then the flakes cut.
		player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER, 16));
		HandKnapping.start(player);
		helper.assertTrue(shape(player) != null && player.getOffhandItem().getCount() == 1, "not one shard in the hand");
		helper.assertTrue(player.getInventory().countItem(ToolItems.SHARD) == 5, "shards got lost: " + player.getInventory().countItem(ToolItems.SHARD));
		IntPredicate sides = y -> !KnappedShape.isTip(y) && y < 34;
		boolean[] knife = new boolean[1];
		helper.onEachTick(() -> {
			if (shape(player) == null) {
				player.setItemInHand(InteractionHand.OFF_HAND, ToolItems.SHARD.of(material(helper, "flint"), 1));
				HandKnapping.start(player);
			}

			if (shape(player).made() == KnappedShape.Made.SPEAR_HEAD) {
				return;
			}

			knife[0] |= shape(player).made() == KnappedShape.Made.KNIFE_BLADE;
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
			if (!strike(player, false, sides) && !strike(player, true, sides)) {
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE));
				if (!strike(player, false, KnappedShape::isTip) && !strike(player, true, KnappedShape::isTip)) {
					// The stick spoiled this one.
					player.setItemInHand(InteractionHand.OFF_HAND, ToolItems.SHARD.of(material(helper, "flint"), 1));
					HandKnapping.start(player);
				}
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(knife[0], "it was never a knife blade");
			helper.assertTrue(shape(player) != null && shape(player).made() == KnappedShape.Made.SPEAR_HEAD, "no spear head yet");
			HandKnapping.stop(player);
			ItemStack head = player.getOffhandItem();
			helper.assertTrue(head.is(ToolItems.SPEAR_HEAD) && material(helper, "flint").equals(head.get(Materials.MATERIAL)) && !head.has(HandKnapping.SHAPE), "got " + head);
			helper.assertTrue(!player.hasEffect(Wounds.BLEEDING), "the leather did not help");
		});
	}

	@GameTest(maxTicks = 1200)
	public void aStickAloneIsEnough(final GameTestHelper helper) {
		ServerPlayer player = worker(helper, new ItemStack(Items.STICK), ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER, 16));
		helper.onEachTick(() -> {
			if (shape(player) != null && shape(player).made() == KnappedShape.Made.SPEAR_HEAD) {
				return;
			}

			// A slip may spoil a shard, then the next one gets its turn.
			if (shape(player) == null || !strike(player, false, y -> y < 34) && !strike(player, true, y -> y < 34)) {
				player.setItemInHand(InteractionHand.OFF_HAND, ToolItems.SHARD.of(material(helper, "flint"), 1));
				HandKnapping.start(player);
			}
		});
		helper.succeedWhen(() -> helper.assertTrue(shape(player) != null && shape(player).made() == KnappedShape.Made.SPEAR_HEAD, "no spear head yet"));
	}

	@GameTest
	public void theClientCannotCheat(final GameTestHelper helper) {
		ServerPlayer player = worker(helper, new ItemStack(Items.STICK), ToolItems.SHARD.of(material(helper, "flint"), 1));
		HandKnapping.start(player);
		KnappedShape raw = shape(player);
		HandKnapping.strike(player, new HandKnapping.Blow(14, 20, 0.0F));
		HandKnapping.strike(player, new HandKnapping.Blow(-5, 900, 9.0F));
		helper.assertTrue(raw.equals(shape(player)), "hit the middle, or nothing");
		helper.assertTrue(strike(player, false, y -> y == 20) && !raw.equals(shape(player)), "nothing came off");
		KnappedShape once = shape(player);
		strike(player, false, y -> y > 11 && y < 34);
		helper.assertTrue(once.equals(shape(player)), "two blows in one tick");
		helper.succeed();
	}

	@GameTest
	public void unfinishedWorkWaits(final GameTestHelper helper) {
		ServerPlayer player = worker(helper, new ItemStack(Items.STICK), ToolItems.SHARD.of(material(helper, "flint"), 1));
		HandKnapping.start(player);
		HandKnapping.stop(player);
		helper.assertTrue(player.getOffhandItem().is(ToolItems.SHARD) && shape(player) == null, "an untouched shard no longer stacks");
		HandKnapping.start(player);
		strike(player, false, y -> y == 20);
		KnappedShape before = shape(player);
		HandKnapping.stop(player);
		HandKnapping.start(player);
		helper.assertTrue(before.equals(shape(player)), "the work was lost");
		helper.succeed();
	}

	@GameTest
	public void onlyStoneThatFlakes(final GameTestHelper helper) {
		helper.assertTrue(HandKnapping.canKnap(ToolItems.KNIFE_BLADE.of(material(helper, "obsidian"), 1)), "a blade can become a spear head");
		helper.assertTrue(!HandKnapping.canKnap(ToolItems.KNIFE_BLADE.of(material(helper, "copper"), 1)), "copper does not flake");
		helper.assertTrue(!HandKnapping.canKnap(ToolItems.SPEAR_HEAD.of(material(helper, "flint"), 1)), "a spear head is done");
		ServerPlayer player = worker(helper, new ItemStack(Items.STICK), ToolItems.KNIFE_BLADE.of(material(helper, "obsidian"), 1));
		HandKnapping.start(player);
		helper.assertTrue(shape(player).made() == KnappedShape.Made.KNIFE_BLADE, "it forgot that it is a blade");
		HandKnapping.stop(player);
		helper.assertTrue(player.getOffhandItem().is(ToolItems.KNIFE_BLADE), "got " + player.getOffhandItem());
		helper.succeed();
	}

	@GameTest(maxTicks = 1200)
	public void bareLegsGetCut(final GameTestHelper helper) {
		ServerPlayer player = worker(helper, new ItemStack(Items.STICK), ItemStack.EMPTY);
		helper.onEachTick(() -> {
			if (shape(player) == null) {
				player.setItemInHand(InteractionHand.OFF_HAND, ToolItems.SHARD.of(material(helper, "obsidian"), 1));
				HandKnapping.start(player);
			}

			if (!strike(player, false, y -> true) && !strike(player, true, y -> true)) {
				player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			}
		});
		helper.succeedWhen(() -> helper.assertTrue(player.hasEffect(Wounds.BLEEDING), "no cut yet"));
	}
}
