package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.fire.Campfires;
import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.harvest.Harvesting;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class FireTests {
	private static final BlockPos FIRE = new BlockPos(3, 1, 3);

	@GameTest
	public void aPlacedCampfireIsUnlit(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		hold(player, Items.CAMPFIRE, 1);
		helper.setBlock(FIRE.below(), Blocks.STONE);
		click(helper, player, FIRE.below());
		helper.assertBlockPresent(Blocks.CAMPFIRE, FIRE);
		helper.assertTrue(!lit(helper), "it burns at once");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void aFireBurnsItsFuelAndLeavesEmbers(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		campfire(helper, true, 40);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(!lit(helper), "still burning"))
			.thenExecute(() -> {
				hold(player, Harvesting.PLANT_FIBRE, 4);
				click(helper, player, FIRE);
				helper.assertTrue(!lit(helper), "it burns without fuel");
				hold(player, Items.OAK_LOG, 2);
				click(helper, player, FIRE);
				helper.assertTrue(player.getMainHandItem().getCount() == 1, "the log was not used");
				hold(player, Harvesting.PLANT_FIBRE, 4);
				click(helper, player, FIRE);
				helper.assertTrue(lit(helper), "tinder does not wake the embers");
				helper.assertTrue(player.getMainHandItem().getCount() == 3, "the tinder was not used");
				helper.assertTrue(Campfires.fuel(entity(helper)) > 5_900, "the log is not in the fire");
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 1200)
	public void aHandDrillLightsAFire(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		campfire(helper, false, 1200);
		hold(player, Fires.HAND_DRILL, 1);
		click(helper, player, FIRE);
		helper.assertTrue(!player.isUsingItem(), "it works without tinder");
		player.getInventory().setItem(20, new ItemStack(Harvesting.PLANT_FIBRE, 2));
		helper.onEachTick(() -> {
			player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atLowerCornerWithOffset(helper.absolutePos(FIRE), 0.5, 0.2, 0.5));
			if (!lit(helper) && !player.isUsingItem()) {
				click(helper, player, FIRE);
			}

			player.doTick();
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(lit(helper), "no fire yet");
			helper.assertTrue(player.getInventory().getItem(20).getCount() == 1, "the tinder was not used");
			helper.assertTrue(player.getMainHandItem().getDamageValue() > 0, "the drill does not wear");
		});
	}

	@GameTest
	public void fireSpreadsByTorch(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		campfire(helper, true, 1200);
		hold(player, Fires.TORCH, 3);
		click(helper, player, FIRE);
		helper.assertTrue(count(player, Fires.TORCH) == 2 && count(player, Fires.LIT_TORCH) == 1, "one torch should burn");
		campfire(helper, false, 1200);
		hold(player, Fires.LIT_TORCH, 1);
		click(helper, player, FIRE);
		helper.assertTrue(lit(helper), "a torch does not light a campfire");
		helper.assertTrue(player.getMainHandItem().is(Fires.LIT_TORCH), "the torch is gone");
		campfire(helper, false, 0);
		click(helper, player, FIRE);
		helper.assertTrue(!lit(helper), "a campfire without fuel was lit");
		helper.succeed();
	}

	@GameTest
	public void torchesDoNotGetNewByMovingThem(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.setBlock(FIRE.below(), Blocks.STONE);
		ItemStack old = new ItemStack(Fires.LIT_TORCH);
		old.setDamageValue(500);
		player.setItemInHand(InteractionHand.MAIN_HAND, old);
		click(helper, player, FIRE.below());
		BlockState placed = helper.getBlockState(FIRE);
		helper.assertTrue(placed.is(Fires.STANDING_TORCH) && placed.getValue(BlockStateProperties.LIT), "no burning torch");
		ItemStack taken = drops(helper, placed);
		helper.assertTrue(taken.is(Fires.LIT_TORCH) && Math.abs(taken.getDamageValue() - 500) <= 52, "it comes back at " + taken.getDamageValue());

		// The last stage: burnt out, and then only a stick.
		helper.setBlock(FIRE, placed.setValue(BlockStateProperties.AGE_15, 15));
		helper.getBlockState(FIRE).tick(helper.getLevel(), helper.absolutePos(FIRE), helper.getLevel().getRandom());
		BlockState burnt = helper.getBlockState(FIRE);
		helper.assertTrue(burnt.is(Fires.STANDING_TORCH) && !burnt.getValue(BlockStateProperties.LIT) && burnt.getLightEmission() == 0, "still burning");
		helper.assertTrue(drops(helper, burnt).is(Items.STICK), "a burnt torch should be a stick");
		hold(player, Fires.LIT_TORCH, 1);
		click(helper, player, FIRE);
		helper.assertTrue(!helper.getBlockState(FIRE).getValue(BlockStateProperties.LIT), "a burnt torch burns again");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void aCarriedTorchBurnsDownAndDrowns(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack last = new ItemStack(Fires.LIT_TORCH);
		last.setDamageValue(last.getMaxDamage() - 1);
		player.getInventory().setItem(10, last);
		helper.onEachTick(player::doTick);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(player.getInventory().getItem(10).is(Items.STICK), "it still burns"))
			.thenSucceed();
	}

	@GameTest
	public void recipesShowUpInTheRecipeBook(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getInventory().add(new ItemStack(Items.STICK));
		helper.succeedWhen(() -> {
			for (String recipe : List.of("hand_drill", "torch", "axe")) {
				helper.assertTrue(player.getRecipeBook().contains(ResourceKey.create(Registries.RECIPE, Ashes.id(recipe))), recipe + " stays unknown");
			}
		});
	}

	private static void campfire(final GameTestHelper helper, final boolean lit, final int fuel) {
		helper.setBlock(FIRE, Blocks.AIR);
		helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, lit));
		Campfires.setFuel(entity(helper), fuel);
	}

	private static CampfireBlockEntity entity(final GameTestHelper helper) {
		return helper.getBlockEntity(FIRE, CampfireBlockEntity.class);
	}

	private static boolean lit(final GameTestHelper helper) {
		return helper.getBlockState(FIRE).getValue(CampfireBlock.LIT);
	}

	private static ItemStack drops(final GameTestHelper helper, final BlockState state) {
		List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(FIRE), null, null, ItemStack.EMPTY);
		return drops.size() == 1 ? drops.getFirst() : ItemStack.EMPTY;
	}

	private static int count(final Player player, final Item item) {
		return player.getInventory().countItem(item);
	}

	private static void hold(final ServerPlayer player, final Item item, final int count) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, count));
	}

	/** Through the same door as a real click, so the events run too. */
	private static void click(final GameTestHelper helper, final ServerPlayer player, final BlockPos pos) {
		BlockPos target = helper.absolutePos(pos);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(target).add(0.0, 0.5, 0.0), Direction.UP, target, false));
	}

	private static ServerPlayer player(final GameTestHelper helper) {
		helper.setBlock(new BlockPos(1, 0, 3), Blocks.STONE);
		return TestPlayers.survival(helper, new BlockPos(1, 1, 3));
	}
}
