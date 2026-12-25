package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.plants.Plants;
import dev.trashpanda.fromashes.traps.SnareBlock;
import dev.trashpanda.fromashes.traps.TrapBlockEntity;
import dev.trashpanda.fromashes.traps.Traps;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

public class TrapTests {
	private static final BlockPos TRAP = new BlockPos(5, 1, 5);

	/** In its own round, because animals stay away while any player is close, also those of other tests. */
	@GameTest(maxTicks = 700, environment = "from-ashes-test:nobody_near")
	public void baitLuresARabbitIntoASnare(final GameTestHelper helper) {
		ground(helper);
		helper.setBlock(TRAP, Traps.SNARE);
		bait(helper, TRAP);
		helper.spawn(EntityTypes.RABBIT, new BlockPos(1, 1, 1));
		helper.succeedWhen(() -> {
			helper.assertBlockProperty(TRAP, SnareBlock.STAGE, SnareBlock.Stage.HOLDING);
			helper.assertTrue(helper.getBlockEntity(TRAP, TrapBlockEntity.class).bait().isEmpty(), "the bait is still there");
		});
	}

	@GameTest(maxTicks = 700, environment = "from-ashes-test:nobody_near")
	public void baitLuresAPigIntoAPit(final GameTestHelper helper) {
		pit(helper);
		bait(helper, new BlockPos(5, 3, 5));
		Mob pig = helper.spawn(EntityTypes.PIG, new BlockPos(1, 4, 1));
		helper.succeedWhen(() -> {
			helper.assertTrue(pig.getY() < helper.absolutePos(new BlockPos(0, 3, 0)).getY(), "still up there");
			helper.assertTrue(pig.hasEffect(Wounds.BLEEDING), "unharmed");
		});
	}

	@GameTest(maxTicks = 700, environment = "from-ashes-test:nobody_near")
	public void acornsLureAPig(final GameTestHelper helper) {
		lures(helper, EntityTypes.PIG, Plants.ACORN);
	}

	@GameTest(maxTicks = 700, environment = "from-ashes-test:nobody_near")
	public void milletLuresAChicken(final GameTestHelper helper) {
		lures(helper, EntityTypes.CHICKEN, Plants.MILLET);
	}

	@GameTest(maxTicks = 700, environment = "from-ashes-test:nobody_near")
	public void cherriesLureAFox(final GameTestHelper helper) {
		lures(helper, EntityTypes.FOX, Plants.CHERRIES);
	}

	private static void lures(final GameTestHelper helper, final EntityType<? extends Mob> animal, final Item food) {
		ground(helper);
		helper.setBlock(TRAP, Traps.SNARE);
		bait(helper, TRAP, food);
		helper.spawn(animal, new BlockPos(1, 1, 1));
		helper.succeedWhen(() -> helper.assertTrue(helper.getBlockEntity(TRAP, TrapBlockEntity.class).bait().isEmpty(), "the bait is still there"));
	}

	@GameTest(maxTicks = 120)
	public void aSnaredAnimalCannotLeaveAndDiesInTheEnd(final GameTestHelper helper) {
		ground(helper);
		helper.setBlock(TRAP, Traps.SNARE);
		Mob rabbit = helper.spawn(EntityTypes.RABBIT, TRAP);
		helper.startSequence()
			.thenIdle(60)
			.thenExecute(() -> {
				helper.assertBlockProperty(TRAP, SnareBlock.STAGE, SnareBlock.Stage.HOLDING);
				helper.assertTrue(rabbit.isAlive() && rabbit.position().closerThan(Vec3.atBottomCenterOf(helper.absolutePos(TRAP)), 0.8), "it got away");
				TrapBlockEntity trap = helper.getBlockEntity(TRAP, TrapBlockEntity.class);
				CompoundTag tag = trap.saveCustomOnly(helper.getLevel().registryAccess());
				tag.putInt("held", 3_590);
				trap.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
			})
			.thenIdle(20)
			.thenExecute(() -> {
				helper.assertTrue(Butchering.isCarcass(rabbit), "it still lives");
				var state = helper.getBlockState(TRAP);
				helper.assertTrue(state.isAir() || state.getValue(SnareBlock.STAGE) == SnareBlock.Stage.SPRUNG, "the snare still holds");
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 60)
	public void aSnareIgnoresBigAnimals(final GameTestHelper helper) {
		ground(helper);
		helper.setBlock(TRAP, Traps.SNARE);
		helper.spawnWithNoFreeWill(EntityTypes.COW, TRAP);
		helper.runAfterDelay(20, () -> {
			helper.assertBlockProperty(TRAP, SnareBlock.STAGE, SnareBlock.Stage.SET);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void onlyLightAnimalsCrossAPit(final GameTestHelper helper) {
		pit(helper);
		BlockPos cover = new BlockPos(5, 3, 5);
		Mob rabbit = helper.spawnWithNoFreeWill(EntityTypes.RABBIT, cover.above());
		helper.runAfterDelay(20, () -> {
			helper.assertBlockPresent(Traps.PIT_COVER, cover);
			// It would land first and might break the stakes.
			rabbit.discard();
			Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, cover.above());
			cow.setNoAi(false);
			helper.succeedWhen(() -> {
				helper.assertBlockPresent(Blocks.AIR, cover);
				helper.assertTrue(cow.hasEffect(Wounds.DEEP_WOUND), "the stakes did not hurt");
			});
		});
	}

	/** They stand still, with one side of their body on the rim. */
	@GameTest(maxTicks = 60)
	public void aPitCatchesWhoeverBreaksTheEdge(final GameTestHelper helper) {
		pit(helper);
		Mob pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.1, 4.0, 4.1));
		pig.setNoAi(false);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(helper.relativeVec(pig.position()).y < 3.0, "a pig stands on the rim at " + helper.relativeVec(pig.position()));
			pig.discard();
			pit(helper);
			Mob horse = helper.spawnWithNoFreeWill(EntityTypes.HORSE, new Vec3(4.1, 4.0, 5.5));
			horse.setNoAi(false);
			helper.succeedWhen(() -> helper.assertTrue(helper.relativeVec(horse.position()).y < 3.0, "a horse stands on the rim at " + helper.relativeVec(horse.position())));
		});
	}

	@GameTest
	public void aCoverNeedsAnEdge(final GameTestHelper helper) {
		pit(helper);
		helper.assertBlockPresent(Traps.PIT_COVER, new BlockPos(5, 3, 5));
		for (BlockPos edge : new BlockPos[]{new BlockPos(3, 3, 5), new BlockPos(7, 3, 5), new BlockPos(5, 3, 3), new BlockPos(5, 3, 7)}) {
			helper.setBlock(edge, Blocks.AIR);
		}

		helper.succeedWhen(() -> helper.assertBlockPresent(Blocks.AIR, new BlockPos(5, 3, 5)));
	}

	private static void ground(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 7, 0, 7).forEach(pos -> helper.setBlock(pos, Blocks.GRASS_BLOCK));
	}

	/** Two deep and three wide, with stakes. */
	private static void pit(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 7, 3, 7).forEach(pos -> helper.setBlock(pos, Blocks.DIRT));
		BlockPos.betweenClosed(4, 1, 4, 6, 3, 6).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
		BlockPos.betweenClosed(4, 1, 4, 6, 1, 6).forEach(pos -> helper.setBlock(pos, Traps.STAKES));
		for (int x = 4; x <= 6; x++) {
			for (int z = 4; z <= 6; z++) {
				if (x != 5 || z != 5) {
					helper.setBlock(new BlockPos(x, 3, z), Traps.PIT_COVER);
				}
			}
		}

		helper.setBlock(new BlockPos(5, 3, 5), Traps.PIT_COVER);
	}

	private static void bait(final GameTestHelper helper, final BlockPos trap) {
		bait(helper, trap, Items.CARROT);
	}

	private static void bait(final GameTestHelper helper, final BlockPos trap, final Item food) {
		ServerPlayer player = TestPlayers.survival(helper, trap.above());
		ItemStack stack = new ItemStack(food, 2);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		helper.useBlock(trap, player);
		helper.assertTrue(stack.getCount() == 1 && helper.getBlockEntity(trap, TrapBlockEntity.class).bait().is(food), "no bait");
		player.discard();
	}
}
