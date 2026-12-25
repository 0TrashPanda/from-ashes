package dev.trashpanda.fromashes.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Sits on its eggs most of the time, and leaves them now and then to eat. */
final class BroodGoal extends Goal {
	private static final int SITS = 1_200;
	private static final int EATS = 300;
	private static final int GIVES_UP = 400;
	private static final double ON_FOOT = 12.0;
	private static final double CLOSE = 0.55;

	private final WildBird bird;
	private int next;
	private int until;
	private boolean sitting;

	BroodGoal(final WildBird bird) {
		this.bird = bird;
		this.setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		return this.bird.nest() != null && this.bird.tickCount >= this.next && this.hasEggs();
	}

	private boolean hasEggs() {
		BlockPos nest = this.bird.nest();
		return nest != null && this.bird.level().hasChunkAt(nest) && NestBlock.hasEggs(this.bird.level().getBlockState(nest));
	}

	@Override
	public boolean canContinueToUse() {
		return this.bird.tickCount < this.until && this.hasEggs();
	}

	@Override
	public void start() {
		this.sitting = false;
		this.until = this.bird.tickCount + GIVES_UP;
		this.go();
	}

	private Vec3 place() {
		return Vec3.atBottomCenterOf(this.bird.nest());
	}

	private void go() {
		Vec3 to = this.place();
		if (Math.abs(to.y - this.bird.getY()) > 1.5 || this.bird.distanceToSqr(to) > ON_FOOT * ON_FOOT) {
			this.bird.flyTo(to);
		} else {
			this.bird.getNavigation().moveTo(to.x, to.y, to.z, 0, 1.0);
		}
	}

	@Override
	public void tick() {
		Vec3 to = this.place();
		if (this.sitting) {
			return;
		}

		if (this.bird.position().distanceToSqr(to) < CLOSE * CLOSE) {
			this.sitting = true;
			this.until = this.bird.tickCount + SITS / 2 + this.bird.getRandom().nextInt(SITS);
			this.bird.getNavigation().stop();
			this.bird.setPos(to);
			this.bird.setPosture(Posture.REST);
		} else if (this.bird.getNavigation().isDone()) {
			this.go();
		}
	}

	@Override
	public void stop() {
		this.next = this.bird.tickCount + (this.sitting ? EATS + this.bird.getRandom().nextInt(EATS) : 60);
		this.bird.leave(Posture.REST);
	}
}
