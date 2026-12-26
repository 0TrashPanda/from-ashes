package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.animals.Animals;
import dev.trashpanda.fromashes.balance.Balance;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.tracking.MarkBlock;
import dev.trashpanda.fromashes.tracking.Tracking;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.block.Blocks;

/** Hunted kinds get rare and come back. The other tests kill so many animals in one place that it is off for them. */
public class BalanceTests {
	private static final BlockPos AT = new BlockPos(3, 1, 3);

	static {
		AshesConfig.get().animalsInBalance = false;
	}

	private static void balanced(final Runnable test) {
		AshesConfig.get().animalsInBalance = true;
		try {
			test.run();
		} finally {
			AshesConfig.get().animalsInBalance = false;
		}
	}

	/** Land that no other test touches. */
	private static BlockPos far(final GameTestHelper helper, final int number) {
		BlockPos far = helper.absolutePos(AT).offset(5_000 * number, 0, 40_000);
		plains(helper, far);
		return far;
	}

	/** The test world has no animals of its own. */
	private static void plains(final GameTestHelper helper, final BlockPos pos) {
		BlockPos middle = new BlockPos((pos.getX() >> 7 << 7) + 56, helper.getLevel().getSeaLevel(), (pos.getZ() >> 7 << 7) + 56);
		helper.getLevel().getChunk(middle);
		helper.getLevel().getChunk(middle.offset(16, 0, 16));
		helper.getLevel().getChunk(middle.offset(16, 0, 0));
		helper.getLevel().getChunk(middle.offset(0, 0, 16));
		helper.getLevel().getServer().getCommands().performPrefixedCommand(helper.getLevel().getServer().createCommandSourceStack().withLevel(helper.getLevel()),
			"fillbiome %d %d %d %d %d %d minecraft:plains".formatted(middle.getX(), middle.getY(), middle.getZ(), middle.getX() + 16, middle.getY() + 8, middle.getZ() + 16));
	}

	@GameTest
	public void huntedDeerGetRareAndComeBack(final GameTestHelper helper) {
		var level = helper.getLevel();
		BlockPos here = far(helper, 1);
		balanced(() -> {
			for (int each = 0; each < 40; each++) {
				Balance.taken(level, here, Wildlife.RED_DEER);
			}

			double hunted = Balance.stock(level, here, Wildlife.RED_DEER);
			helper.assertTrue(hunted > 0.0 && hunted < 0.1, "after the hunt: " + hunted);
			helper.assertTrue(Balance.stock(level, here.offset(400, 0, 0), Wildlife.RED_DEER) == 1.0, "the next valley changed too");
			Balance.age(level, here, 6.0);
			double soon = Balance.stock(level, here, Wildlife.RED_DEER);
			helper.assertTrue(soon > hunted && soon < 0.5, "after a few days: " + soon);
			Balance.age(level, here, 60.0);
			helper.assertTrue(Balance.stock(level, here, Wildlife.RED_DEER) > 0.95, "they never come back");
		});
		helper.succeed();
	}

	@GameTest
	public void aKilledAnimalCountsAPetDoesNot(final GameTestHelper helper) {
		var level = helper.getLevel();
		ground(helper);
		balanced(() -> {
			BlockPos here = helper.absolutePos(AT);
			plains(helper, here);
			WildAnimal friend = helper.spawnWithNoFreeWill(Wildlife.RED_DEER, AT);
			friend.befriend();
			double before = Balance.stock(level, here, Wildlife.RED_DEER);
			friend.kill(level);
			helper.assertTrue(Balance.stock(level, here, Wildlife.RED_DEER) == before, "the pet counts");
			helper.spawnWithNoFreeWill(Wildlife.RED_DEER, AT).kill(level);
			helper.assertTrue(Balance.stock(level, here, Wildlife.RED_DEER) < before, "the wild one does not count");
		});
		helper.succeed();
	}

	@GameTest
	public void huntersSpareWhatIsRareAndEatOnceADay(final GameTestHelper helper) {
		var level = helper.getLevel();
		ground(helper);
		Wolf wolf = helper.spawnWithNoFreeWill(EntityTypes.WOLF, AT);
		WildAnimal hare = helper.spawnWithNoFreeWill(Wildlife.HARE, new BlockPos(6, 1, 6));
		BlockPos far = far(helper, 2);
		balanced(() -> {
			hare.setPos(far.getX(), far.getY(), far.getZ());
			wolf.setTarget(hare);
			helper.assertTrue(wolf.getTarget() == hare, "it does not hunt at all");
			for (int each = 0; each < 40; each++) {
				Balance.taken(level, far, Wildlife.HARE);
			}

			wolf.setTarget(null);
			wolf.setTarget(hare);
			helper.assertTrue(wolf.getTarget() == null, "it hunts the last hare");
		});
		WildAnimal other = helper.spawnWithNoFreeWill(Wildlife.HARE, new BlockPos(1, 1, 6));
		helper.assertTrue(!Animals.leavesAlone(wolf, other), "not hungry");
		other.hurtServer(level, level.damageSources().mobAttack(wolf), 100.0F);
		helper.assertTrue(Animals.leavesAlone(wolf, hare), "it kills more than it can eat");
		hare.discard();
		helper.succeed();
	}

	@GameTest
	public void vanillaDoesNotFillThemUpAgain(final GameTestHelper helper) {
		var level = helper.getLevel();
		BlockPos here = far(helper, 3);
		balanced(() -> {
			helper.assertTrue(!Balance.allows(level, EntityTypes.COW, here), "cattle appear out of nothing");
			helper.assertTrue(Balance.allows(level, EntityTypes.ZOMBIE, here), "monsters are none of its business");
			helper.assertTrue(Balance.allows(level, EntityTypes.SQUID, here), "squids have to come by themselves");
		});
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void wildSheepLeaveTheGrassByAFireAlone(final GameTestHelper helper) {
		ground(helper);
		var sheep = helper.spawnWithNoFreeWill(EntityTypes.SHEEP, AT);
		helper.assertTrue(Balance.mayGraze(sheep), "it never grazes");
		helper.setBlock(AT.east(2), Blocks.CAMPFIRE);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(!Balance.mayGraze(sheep), "it eats the grass around the camp");
			Animals.befriend(sheep);
			helper.assertTrue(Balance.mayGraze(sheep), "a tame one goes hungry");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void foxesHuntHares(final GameTestHelper helper) {
		ground(helper);
		Fox fox = helper.spawn(EntityTypes.FOX, new BlockPos(1, 1, 1));
		WildAnimal hare = helper.spawnWithNoFreeWill(Wildlife.HARE, new BlockPos(5, 1, 5));
		helper.succeedWhen(() -> helper.assertTrue(fox.getTarget() == hare, "it does not care"));
	}

	@GameTest
	public void droppingsTellWhoLivesHere(final GameTestHelper helper) {
		droppings(helper, Wildlife.RED_DEER, new BlockPos(1, 1, 1), MarkBlock.Kind.PELLETS);
		droppings(helper, EntityTypes.COW, new BlockPos(3, 1, 1), MarkBlock.Kind.DUNG);
		droppings(helper, Wildlife.LYNX, new BlockPos(5, 1, 1), MarkBlock.Kind.SCAT);
		BlockPos floor = new BlockPos(1, 1, 5);
		helper.setBlock(floor.below(), Blocks.OAK_PLANKS);
		var cow = helper.spawnWithNoFreeWill(EntityTypes.COW, floor);
		cow.setOnGround(true);
		Tracking.drop(helper.getLevel(), cow);
		helper.assertBlockPresent(Blocks.AIR, floor);
		helper.succeed();
	}

	private static void droppings(final GameTestHelper helper, final EntityType<? extends Mob> type, final BlockPos at, final MarkBlock.Kind kind) {
		helper.setBlock(at.below(), Blocks.GRASS_BLOCK);
		var animal = helper.spawnWithNoFreeWill(type, at);
		animal.setOnGround(true);
		Tracking.drop(helper.getLevel(), animal);
		helper.assertBlockProperty(at, MarkBlock.KIND, kind);
	}

	private static void ground(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 7, 0, 7).forEach(pos -> helper.setBlock(pos, Blocks.GRASS_BLOCK));
	}
}
