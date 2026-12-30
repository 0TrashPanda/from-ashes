package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.wildlife.Antlers;
import dev.trashpanda.fromashes.wildlife.Posture;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The moose: calm, until somebody comes too close. The world of the tests is at the start of spring. */
public class MooseTests {
	private static final BlockPos CORNER = new BlockPos(1, 1, 1);
	private static final BlockPos MIDDLE = new BlockPos(4, 1, 4);
	private static final double OUT_OF_THE_WAY = 16.0;

	@GameTest(maxTicks = 300)
	public void aCowWarnsBeforeSheStrikes(final GameTestHelper helper) {
		ServerPlayer player = SmallGameTests.field(helper, CORNER);
		WildAnimal cow = withCalf(helper);
		int[] threatens = new int[1];
		helper.onEachTick(() -> {
			if (player.getHealth() == player.getMaxHealth() && cow.posture() == Posture.CHARGE) {
				threatens[0]++;
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(player.getHealth() < player.getMaxHealth(), "it lets you stand next to its calf: " + cow.posture());
			helper.assertTrue(threatens[0] > 40, "it only warned for " + threatens[0] + " ticks");
		});
	}

	@GameTest(maxTicks = 300)
	public void aCowLeavesItAtThatWhenYouGo(final GameTestHelper helper) {
		ServerPlayer player = SmallGameTests.field(helper, CORNER);
		WildAnimal cow = withCalf(helper);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(cow.posture() == Posture.CHARGE, "it does not mind"))
			.thenExecute(() -> {
				Vec3 away = player.position().subtract(cow.position()).normalize().scale(OUT_OF_THE_WAY);
				player.setPos(cow.position().add(away));
			})
			.thenWaitUntil(() -> helper.assertTrue(cow.posture() != Posture.CHARGE && cow.posture() != Posture.KICK, "it does not calm down"))
			.thenSucceed();
	}

	@GameTest
	public void aBullLosesItsShovels(final GameTestHelper helper) {
		SmallGameTests.field(helper, CORNER);
		WildAnimal bull = bull(helper, MIDDLE);
		TestWorld.at(helper.getLevel(), 0L, () -> {
			bull.liveByCalendar(helper.getLevel());
			return bull;
		});
		helper.assertTrue(bull.antlers() == Antlers.NONE, "still there: " + bull.antlers());
		long lying = BlockPos.betweenClosedStream(0, 1, 0, 7, 1, 7).filter(pos -> helper.getBlockState(pos).is(Wildlife.MOOSE_ANTLER_BLOCK)).count();
		helper.assertTrue(lying == 2, "there are " + lying + " on the ground");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void itDoesNotHopWhenItDies(final GameTestHelper helper) {
		SmallGameTests.field(helper, CORNER);
		WildAnimal bull = bull(helper, MIDDLE);
		// Without gravity it stays wherever the game puts it.
		bull.setNoAi(true);
		double ground = bull.getY();
		bull.kill(helper.getLevel());
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(bull.getBbHeight() < 1.5F, "it still stands");
			helper.assertTrue(Math.abs(bull.getY() - ground) < 0.01, "it hangs " + (bull.getY() - ground) + " above the ground");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void cowsAreSmallerThanBulls(final GameTestHelper helper) {
		SmallGameTests.field(helper, CORNER);
		WildAnimal bull = bull(helper, new BlockPos(2, 1, 2));
		WildAnimal cow = helper.spawnWithNoFreeWill(Wildlife.MOOSE, new BlockPos(5, 1, 5));
		cow.setBaby(false);
		cow.setMale(false);
		bull.liveByCalendar(helper.getLevel());
		cow.liveByCalendar(helper.getLevel());
		// Their size changes with the next tick.
		helper.succeedWhen(() -> helper.assertTrue(bull.getBbHeight() > 2.4F && cow.getBbHeight() < 2.4F && cow.getBbHeight() > 2.0F, bull.getBbHeight() + " and " + cow.getBbHeight()));
	}

	@GameTest(maxTicks = 700)
	public void aBullGivesMeatForWeeks(final GameTestHelper helper) {
		ServerPlayer player = SmallGameTests.field(helper, CORNER);
		WildAnimal bull = bull(helper, new BlockPos(3, 1, 3));
		bull.kill(helper.getLevel());
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
		helper.startSequence()
			.thenExecuteFor(600, () -> {
				if (!bull.isRemoved()) {
					UseEntityCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, bull, null);
				}
			})
			.thenExecute(() -> {
				var inventory = player.getInventory();
				helper.assertTrue(bull.isRemoved(), "something is left");
				helper.assertTrue(inventory.countItem(Butchering.LARGE_RAW_HIDE) == 2 && inventory.countItem(Wildlife.VENISON) == 16
					&& inventory.countItem(Wildlife.MOOSE_ANTLER) == 2 && inventory.countItem(Wildlife.ANTLER) == 0, "parts are missing");
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 1500)
	public void aMooseEatsWhatGrowsAroundIt(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 7, 0, 7).forEach(pos -> helper.setBlock(pos, Blocks.GRASS_BLOCK));
		BlockPos.betweenClosed(0, 1, 0, 7, 2, 7).forEach(pos -> {
			if (pos.getX() % 7 == 0 || pos.getZ() % 7 == 0) {
				helper.setBlock(pos, Blocks.BIRCH_PLANKS);
			} else if (pos.getY() == 1) {
				helper.setBlock(pos, Blocks.FERN);
			}
		});
		WildAnimal moose = helper.spawn(Wildlife.MOOSE, MIDDLE);
		moose.setBaby(false);
		// There are people in the tests next door.
		moose.befriend();
		moose.getGoalSelector().removeAllGoals(goal -> goal instanceof TemptGoal);
		helper.succeedWhen(() -> helper.assertTrue(moose.posture() == Posture.GRAZE, "it stands in its food and starves"));
	}

	@GameTest
	public void aShovelDigsBetterThanAStick(final GameTestHelper helper) {
		var soil = Blocks.DIRT.defaultBlockState();
		helper.assertTrue(new ItemStack(Wildlife.ANTLER_SPADE).getDestroySpeed(soil) > new ItemStack(ToolItems.DIGGING_STICK).getDestroySpeed(soil), "it is no better");
		helper.succeed();
	}

	@GameTest
	public void mooseLiveInColdWoodsAndByTheWater(final GameTestHelper helper) {
		helper.assertTrue(WildlifeTests.lives(helper, Biomes.TAIGA, Wildlife.MOOSE), "none in the taiga");
		helper.assertTrue(WildlifeTests.lives(helper, Biomes.SWAMP, Wildlife.MOOSE) && WildlifeTests.lives(helper, Biomes.RIVER, Wildlife.MOOSE), "none by the water");
		helper.assertTrue(!WildlifeTests.lives(helper, Biomes.PLAINS, Wildlife.MOOSE) && !WildlifeTests.lives(helper, Biomes.JUNGLE, Wildlife.MOOSE), "moose where it is open or hot");
		int warmest = AshesConfig.get().blocksFromHotToCold / 2;
		helper.assertTrue(Wildlife.isCoolEnough(Wildlife.MOOSE, new BlockPos(0, 64, 0)) && Wildlife.isCoolEnough(Wildlife.MOOSE, new BlockPos(0, 64, -warmest)), "too warm at the start");
		helper.assertTrue(!Wildlife.isCoolEnough(Wildlife.MOOSE, new BlockPos(0, 64, warmest)), "moose in a hot swamp");
		helper.succeed();
	}

	private static WildAnimal withCalf(final GameTestHelper helper) {
		WildAnimal cow = helper.spawn(Wildlife.MOOSE, new BlockPos(5, 1, 5));
		cow.setBaby(false);
		cow.setMale(false);
		WildAnimal calf = helper.spawn(Wildlife.MOOSE, new BlockPos(7, 1, 6));
		calf.setBaby(true);
		return cow;
	}

	private static WildAnimal bull(final GameTestHelper helper, final BlockPos pos) {
		WildAnimal bull = helper.spawnWithNoFreeWill(Wildlife.MOOSE, pos);
		bull.setBaby(false);
		bull.setMale(true);
		bull.setAntlers(Antlers.HARD);
		return bull;
	}
}
