package dev.trashpanda.fromashes.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.EnumSet;

/** Goes to the water and swims about. */
final class PaddleGoal extends Goal {
	private static final int SELDOM = 90;
	private static final int TRIES = 10;
	private static final int FAR = 12;
	private static final int HIGH = 4;

	private final WildBird bird;

	PaddleGoal(final WildBird bird) {
		this.bird = bird;
		this.setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		if (this.bird.getRandom().nextInt(reducedTickDelay(SELDOM)) != 0) {
			return false;
		}

		for (int attempt = 0; attempt < TRIES; attempt++) {
			BlockPos column = this.bird.blockPosition().offset(this.bird.getRandom().nextInt(2 * FAR + 1) - FAR, 0, this.bird.getRandom().nextInt(2 * FAR + 1) - FAR);
			if (!this.bird.level().hasChunkAt(column)) {
				continue;
			}

			BlockPos water = this.bird.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column).below();
			if (Math.abs(water.getY() - this.bird.getBlockY()) <= HIGH && this.bird.level().getFluidState(water).is(FluidTags.WATER)) {
				return this.bird.getNavigation().moveTo(water.getX() + 0.5, water.getY(), water.getZ() + 0.5, 0.8);
			}
		}

		return false;
	}

	@Override
	public boolean canContinueToUse() {
		return !this.bird.getNavigation().isDone();
	}

	@Override
	public void stop() {
		this.bird.getNavigation().stop();
	}
}
