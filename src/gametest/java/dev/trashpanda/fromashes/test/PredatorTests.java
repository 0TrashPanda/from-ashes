package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.wildlife.Posture;
import dev.trashpanda.fromashes.wildlife.Ways;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import java.util.Set;

/** Bears, lynxes and wolverines, and vanilla's wolves next to them. */
public class PredatorTests {
	private static final BlockPos CORNER = new BlockPos(1, 1, 1);
	private static final BlockPos MIDDLE = new BlockPos(4, 1, 4);

	@GameTest(maxTicks = 300)
	public void aMotherBearWarnsFirst(final GameTestHelper helper) {
		ServerPlayer player = SmallGameTests.field(helper, CORNER);
		WildAnimal bear = helper.spawn(Wildlife.BROWN_BEAR, new BlockPos(6, 1, 6));
		WildAnimal cub = helper.spawn(Wildlife.BROWN_BEAR, new BlockPos(7, 1, 6));
		cub.setBaby(true);
		int[] threatens = new int[1];
		helper.onEachTick(() -> {
			if (player.getHealth() == player.getMaxHealth() && bear.posture() == Posture.CHARGE) {
				threatens[0]++;
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(player.getHealth() < player.getMaxHealth(), "it lets you stand next to its cub: " + bear.posture());
			helper.assertTrue(threatens[0] > 40, "it only warned for " + threatens[0] + " ticks");
		});
	}

	@GameTest(maxTicks = 100)
	public void aBearAloneRunsAway(final GameTestHelper helper) {
		ServerPlayer player = SmallGameTests.field(helper, CORNER);
		WildAnimal bear = helper.spawn(Wildlife.BROWN_BEAR, MIDDLE);
		double before = bear.distanceTo(player);
		helper.succeedWhen(() -> helper.assertTrue(bear.distanceTo(player) > before + 2.5, "it stays"));
	}

	@GameTest(maxTicks = 600)
	public void aBearSleepsUntilYouComeTooClose(final GameTestHelper helper) {
		fence(helper);
		// Under a roof it does not look for a better place.
		BlockPos.betweenClosed(1, 5, 1, 6, 5, 6).forEach(pos -> helper.setBlock(pos, Blocks.BIRCH_PLANKS));
		WildAnimal bear = helper.spawn(Wildlife.BROWN_BEAR, new BlockPos(5, 1, 5));
		helper.onEachTick(() -> bear.setSleepy(true));
		ServerPlayer[] player = new ServerPlayer[1];
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(bear.isAsleep() && bear.posture() == Posture.REST, "it does not sleep"))
			.thenExecute(() -> {
				// The corner farthest from where it lies.
				BlockPos lies = bear.blockPosition().subtract(helper.absolutePos(BlockPos.ZERO));
				player[0] = TestPlayers.survival(helper, new BlockPos(lies.getX() > 3 ? 1 : 6, 1, lies.getZ() > 3 ? 1 : 6));
			})
			.thenExecuteFor(60, () -> helper.assertTrue(bear.isAsleep(), "it hears everything: " + bear.posture() + " " + bear.distanceTo(player[0])))
			.thenExecute(() -> player[0].setPos(bear.position().add(player[0].position().subtract(bear.position()).normalize().scale(1.6))))
			.thenWaitUntil(() -> helper.assertTrue(!bear.isAsleep() && bear.posture() == Posture.CHARGE, "it sleeps on"))
			.thenSucceed();
	}

	@GameTest(maxTicks = 1200)
	public void aBearStripsBerryBushes(final GameTestHelper helper) {
		fence(helper);
		helper.setBlock(MIDDLE, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));
		WildAnimal bear = helper.spawn(Wildlife.BROWN_BEAR, new BlockPos(2, 1, 2));
		undisturbed(bear);
		bear.setHungry(false);
		helper.succeedWhen(() -> helper.assertBlockProperty(MIDDLE, SweetBerryBushBlock.AGE, 1));
	}

	@GameTest(maxTicks = 2000)
	public void aBearCatchesFish(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 7, 1, 7).forEach(pos -> helper.setBlock(pos, Blocks.DIRT));
		BlockPos.betweenClosed(4, 1, 1, 6, 1, 6).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
		BlockPos.betweenClosed(0, 2, 0, 7, 3, 7).forEach(pos -> {
			if (pos.getX() % 7 == 0 || pos.getZ() % 7 == 0) {
				helper.setBlock(pos, Blocks.BIRCH_PLANKS);
			}
		});
		Mob fish = helper.spawn(EntityTypes.SALMON, new BlockPos(5, 1, 4));
		WildAnimal bear = helper.spawn(Wildlife.BROWN_BEAR, new BlockPos(1, 2, 4));
		undisturbed(bear);
		bear.setHungry(true);
		helper.succeedWhen(() -> helper.assertTrue(fish.isRemoved(), "the salmon swims on"));
	}

	@GameTest
	public void aHunterSeesWhetherThereIsAWay(final GameTestHelper helper) {
		fence(helper);
		BlockPos.betweenClosed(3, 1, 1, 3, 2, 6).forEach(pos -> helper.setBlock(pos, Blocks.BIRCH_PLANKS));
		WildAnimal hare = helper.spawnWithNoFreeWill(Wildlife.HARE, new BlockPos(6, 1, 5));
		WildAnimal bear = helper.spawn(Wildlife.BROWN_BEAR, new BlockPos(1, 1, 5));
		bear.setOnGround(true);
		helper.assertTrue(!Ways.canGetTo(bear, hare), "through a wall");
		BlockPos.betweenClosed(3, 1, 1, 3, 2, 3).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
		helper.assertTrue(Ways.canGetTo(bear, hare), "it does not find the way around");
		helper.succeed();
	}

	@GameTest(maxTicks = 1500)
	public void aLynxCreepsUpAndLeavesTheRest(final GameTestHelper helper) {
		fence(helper);
		WildAnimal lynx = helper.spawn(Wildlife.LYNX, CORNER);
		WildAnimal hare = helper.spawnWithNoFreeWill(Wildlife.HARE, new BlockPos(6, 1, 6));
		lynx.setHungry(true);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(Butchering.isCarcass(hare), "it caught nothing"))
			.thenWaitUntil(() -> helper.assertTrue(!Butchering.hasMeat(hare) && !hare.isRemoved(), "it does not eat"))
			.thenSucceed();
	}

	@GameTest(maxTicks = 400)
	public void aWolverineEatsWhatIsDeadAndKeepsIt(final GameTestHelper helper) {
		fence(helper);
		WildAnimal wolverine = helper.spawn(Wildlife.WOLVERINE, CORNER);
		Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE);
		cow.kill(helper.getLevel());
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(wolverine.posture() == Posture.GRAZE && wolverine.distanceTo(cow) < 3.5, "it does not eat"))
			.thenExecute(() -> SmallGameTests.field(helper, new BlockPos(6, 1, 6)))
			.thenWaitUntil(() -> helper.assertTrue(wolverine.posture() == Posture.CHARGE, "it gives its food away"))
			.thenSucceed();
	}

	@GameTest(maxTicks = 200)
	public void wolvesHuntHaresAndLeaveBearsAlone(final GameTestHelper helper) {
		fence(helper);
		Wolf wolf = helper.spawn(EntityTypes.WOLF, CORNER);
		WildAnimal bear = helper.spawnWithNoFreeWill(Wildlife.BROWN_BEAR, new BlockPos(2, 1, 5));
		WildAnimal deer = helper.spawnWithNoFreeWill(Wildlife.RED_DEER, new BlockPos(5, 1, 2));
		WildAnimal hare = helper.spawnWithNoFreeWill(Wildlife.HARE, new BlockPos(6, 1, 6));
		helper.succeedWhen(() -> {
			helper.assertTrue(wolf.getTarget() != bear && wolf.getTarget() != deer, "it is after something too strong");
			helper.assertTrue(Butchering.isCarcass(hare), "it leaves the hare alone");
		});
	}

	@GameTest(maxTicks = 700)
	public void aBearGivesFatAndClaws(final GameTestHelper helper) {
		SmallGameTests.cutUp(helper, helper.spawnWithNoFreeWill(Wildlife.BROWN_BEAR, new BlockPos(3, 1, 3)), new ItemStack(Butchering.LARGE_RAW_HIDE), new ItemStack(Butchering.RAW_HIDE), new ItemStack(Wildlife.BEAR_MEAT, 6),
			new ItemStack(Butchering.FAT, 8), new ItemStack(Wildlife.CLAW, 4), new ItemStack(Items.BONE, 6));
	}

	/** There are people and dead animals in the tests next door, and the first day of spring can be cold enough to sleep on. */
	private static void undisturbed(final WildAnimal bear) {
		bear.befriend();
		// Trusting people, it would follow any of them who holds meat, also in the tests next door.
		bear.getGoalSelector().removeAllGoals(goal -> goal instanceof TemptGoal || Set.of("ScavengeGoal", "RestGoal").contains(goal.getClass().getSimpleName()));
	}

	private static void ground(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 7, 0, 7).forEach(pos -> helper.setBlock(pos, Blocks.GRASS_BLOCK));
	}

	private static void fence(final GameTestHelper helper) {
		ground(helper);
		BlockPos.betweenClosed(0, 1, 0, 7, 2, 7).forEach(pos -> {
			if (pos.getX() % 7 == 0 || pos.getZ() % 7 == 0) {
				helper.setBlock(pos, Blocks.BIRCH_PLANKS);
			}
		});
	}
}
