package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Conditions;
import dev.trashpanda.fromashes.tracking.MarkBlock;
import dev.trashpanda.fromashes.tracking.Tracking;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class TrackingTests {
	@GameTest(maxTicks = 60)
	public void animalsLeavePrintsOnSand(final GameTestHelper helper) {
		walk(helper, EntityTypes.COW, Blocks.SAND, false, MarkBlock.Kind.HOOF, false);
	}

	@GameTest(maxTicks = 60)
	public void deerHaveTheirOwnPrints(final GameTestHelper helper) {
		walk(helper, Wildlife.RED_DEER, Blocks.SAND, false, MarkBlock.Kind.DEER, false);
	}

	@GameTest(maxTicks = 60)
	public void mooseHaveTheirOwnPrints(final GameTestHelper helper) {
		walk(helper, Wildlife.MOOSE, Blocks.SAND, false, MarkBlock.Kind.MOOSE, false);
	}

	@GameTest(maxTicks = 60)
	public void boarHaveTheirOwnPrints(final GameTestHelper helper) {
		walk(helper, Wildlife.WILD_BOAR, Blocks.SAND, false, MarkBlock.Kind.BOAR, false);
	}

	@GameTest(maxTicks = 60)
	public void printsLieOnTopOfThinSnow(final GameTestHelper helper) {
		walk(helper, EntityTypes.WOLF, Blocks.STONE, true, MarkBlock.Kind.PAW, false);
	}

	@GameTest(maxTicks = 60)
	public void aHurtAnimalLeavesBlood(final GameTestHelper helper) {
		walk(helper, EntityTypes.PIG, Blocks.STONE, false, MarkBlock.Kind.BLOOD, true);
	}

	@GameTest
	public void marksFadeAndThenDisappear(final GameTestHelper helper) {
		BlockPos at = new BlockPos(1, 1, 1);
		helper.setBlock(at.below(), Blocks.SAND);
		helper.setBlock(at, Tracking.MARK);
		var level = helper.getLevel();
		helper.getBlockState(at).tick(level, helper.absolutePos(at), level.getRandom());
		helper.assertTrue(helper.getBlockState(at).getValue(MarkBlock.FADED), "not faded");
		helper.getBlockState(at).tick(level, helper.absolutePos(at), level.getRandom());
		helper.assertBlockPresent(Blocks.AIR, at);
		helper.succeed();
	}

	@GameTest
	public void marksGoWithTheGroundUnderThem(final GameTestHelper helper) {
		BlockPos at = new BlockPos(1, 1, 1);
		helper.setBlock(at.below(), Blocks.SAND);
		helper.setBlock(at, Tracking.MARK);
		helper.setBlock(at.below(), Blocks.AIR);
		helper.assertBlockPresent(Blocks.AIR, at);
		helper.succeed();
	}

	private static void walk(final GameTestHelper helper, final EntityType<? extends Mob> type, final Block ground, final boolean snow,
		final MarkBlock.Kind kind, final boolean bleeds) {
		BlockPos.betweenClosed(0, 0, 0, 7, 0, 7).forEach(pos -> helper.setBlock(pos, ground));
		if (snow) {
			BlockPos.betweenClosed(0, 1, 0, 7, 1, 7).forEach(pos -> helper.setBlock(pos, Blocks.SNOW));
		}

		Mob mob = helper.spawnWithNoFreeWill(type, new BlockPos(1, 1, 3));
		mob.setNoAi(false);
		if (bleeds) {
			mob.addEffect(Conditions.quiet(Wounds.BLEEDING, 1_000, 1));
		}

		helper.onEachTick(() -> mob.getMoveControl().setWantedPosition(helper.absolutePos(new BlockPos(6, 1, 3)).getX() + 0.5, mob.getY(), mob.getZ(), 1.0));
		helper.succeedWhen(() -> {
			int y = snow ? 2 : 1;
			boolean found = BlockPos.betweenClosedStream(0, y, 0, 7, y, 7).map(helper::getBlockState)
				.anyMatch(state -> state.is(Tracking.MARK) && state.getValue(MarkBlock.KIND) == kind && state.getValue(MarkBlock.ON_SNOW) == snow);
			helper.assertTrue(found, "no marks");
		});
	}
}
