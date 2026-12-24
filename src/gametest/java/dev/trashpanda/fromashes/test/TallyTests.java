package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tally.TallyBones;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.List;

public class TallyTests {
	/** Long enough for one notch, with time to spare. */
	private static final int HOLD = 60;
	/** Holding use repeats every four ticks. */
	private static final int REPEAT = 4;

	@GameTest(maxTicks = 200)
	public void aKnifeCutsOneNotchAtATime(final GameTestHelper helper) {
		ServerPlayer player = carver(helper, knife(helper), new ItemStack(Items.BONE));
		hold(helper, player, 0, 8);
		helper.runAfterDelay(12, () -> helper.assertTrue(player.getOffhandItem().is(Items.BONE), "a short press cuts a notch"));
		hold(helper, player, 30, HOLD);
		helper.runAfterDelay(30 + HOLD + 1, () -> {
			helper.assertTrue(notches(player) == 1, "holding on gave " + player.getOffhandItem());
			helper.assertTrue(player.getMainHandItem().getDamageValue() == 1, "the knife should wear by one");
		});
		// Straight away, so on the same day: the bone does not know.
		hold(helper, player, 110, HOLD);
		helper.runAfterDelay(110 + HOLD + 1, () -> {
			helper.assertTrue(notches(player) == 2, "the second time gave " + player.getOffhandItem());
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void aShardCutsAndOneBoneIsUsed(final GameTestHelper helper) {
		var flint = helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY).getOrThrow(Materials.key("flint"));
		ServerPlayer player = carver(helper, ToolItems.SHARD.of(flint, 4), new ItemStack(Items.BONE, 5));
		hold(helper, player, 0, HOLD);
		helper.runAfterDelay(HOLD + 1, () -> {
			helper.assertTrue(notches(player) == 1, "got " + player.getOffhandItem());
			helper.assertTrue(player.getInventory().countItem(Items.BONE) == 4, "bones left: " + player.getInventory().countItem(Items.BONE));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void aFullBoneTakesNoMore(final GameTestHelper helper) {
		ServerPlayer player = carver(helper, knife(helper), TallyBones.withNotches(TallyBones.ROOM));
		hold(helper, player, 0, HOLD);
		helper.runAfterDelay(HOLD + 1, () -> {
			helper.assertTrue(notches(player) == TallyBones.ROOM, "got " + notches(player));
			helper.assertTrue(player.getMainHandItem().getDamageValue() == 0, "the knife wears for nothing");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void itNeedsSomethingSharp(final GameTestHelper helper) {
		ServerPlayer player = carver(helper, new ItemStack(Items.STICK), new ItemStack(Items.BONE));
		hold(helper, player, 0, HOLD);
		helper.runAfterDelay(HOLD + 1, () -> {
			helper.assertTrue(player.getOffhandItem().is(Items.BONE), "a stick cuts bone");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void itDoesNotCountByItself(final GameTestHelper helper) {
		ServerPlayer player = carver(helper, knife(helper), TallyBones.withNotches(3));
		helper.runAfterDelay(HOLD, () -> {
			helper.assertTrue(notches(player) == 3, "got " + notches(player));
			helper.succeed();
		});
	}

	@GameTest
	public void theCountIsSaved(final GameTestHelper helper) {
		ItemStack bone = TallyBones.withNotches(17);
		var ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
		ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, bone).getOrThrow()).getOrThrow();
		helper.assertTrue(ItemStack.matches(bone, loaded) && TallyBones.notches(loaded) == 17, "got " + loaded);
		helper.succeed();
	}

	@GameTest
	public void aTallyBoneIsNoRawMaterial(final GameTestHelper helper) {
		helper.assertTrue(craft(helper, new ItemStack(Items.BONE), knife(helper)).is(ToolItems.BONE_NEEDLE), "no needle from a bone");
		helper.assertTrue(craft(helper, TallyBones.withNotches(3), knife(helper)).isEmpty(), "a needle from a tally bone");
		helper.succeed();
	}

	private static ServerPlayer carver(final GameTestHelper helper, final ItemStack tool, final ItemStack bone) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, tool);
		player.setItemInHand(InteractionHand.OFF_HAND, bone);
		return player;
	}

	/** What the server sees when a player holds the button for a while. */
	private static void hold(final GameTestHelper helper, final ServerPlayer player, final int from, final int ticks) {
		for (int tick = REPEAT; tick <= ticks; tick += REPEAT) {
			helper.runAfterDelay(from + tick, () ->
				player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND));
		}
	}

	private static int notches(final ServerPlayer player) {
		return TallyBones.notches(player.getOffhandItem());
	}

	private static ItemStack knife(final GameTestHelper helper) {
		var materials = helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY);
		return ToolItems.KNIFE.assemble(new ToolParts(materials.getOrThrow(Materials.key("flint")), materials.getOrThrow(Materials.key("wood")),
			materials.getOrThrow(Materials.key("plant_fibre"))));
	}

	private static ItemStack craft(final GameTestHelper helper, final ItemStack... parts) {
		CraftingInput input = CraftingInput.of(parts.length, 1, List.of(parts));
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
	}
}
