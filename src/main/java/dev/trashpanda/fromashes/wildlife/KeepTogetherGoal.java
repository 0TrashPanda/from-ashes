package dev.trashpanda.fromashes.wildlife;

import net.minecraft.world.entity.ai.goal.Goal;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

/** Whoever strays too far from the others walks back, and the young stay close to a mother. */
final class KeepTogetherGoal extends Goal {
	private static final int LOOK = 40;
	private static final double SEES = 32.0;
	private static final double LOST = 48.0;
	private static final double FAR = 9.0;
	private static final double FAR_FOR_YOUNG = 3.5;
	/** Goes closer than it has to, so that it does not turn back after every step. */
	private static final double NEAR = 0.6;
	private static final double YOUNG_HURRY = 1.2;

	private final WildAnimal animal;
	private @Nullable WildAnimal other;
	private int nextLook;

	KeepTogetherGoal(final WildAnimal animal) {
		this.animal = animal;
		this.setFlags(EnumSet.of(Flag.MOVE));
	}

	private double far() {
		return this.animal.isBaby() ? FAR_FOR_YOUNG : FAR;
	}

	@Override
	public boolean canUse() {
		if (this.animal.tickCount < this.nextLook || !this.animal.isBaby() && this.animal.kind().has(Habit.LONER)) {
			return false;
		}

		this.nextLook = this.animal.tickCount + LOOK + this.animal.getRandom().nextInt(LOOK);
		boolean young = this.animal.isBaby();
		this.other = this.animal.herd(SEES).stream().filter(each -> !each.isBaby() && !(young && each.isMale()))
			.min(Comparator.comparingDouble(this.animal::distanceToSqr)).orElse(null);
		return this.other != null && this.animal.distanceTo(this.other) > this.far();
	}

	@Override
	public boolean canContinueToUse() {
		return this.other != null && this.other.isAlive() && this.animal.distanceTo(this.other) > NEAR * this.far() && this.animal.distanceTo(this.other) < LOST;
	}

	@Override
	public void start() {
		this.follow();
	}

	@Override
	public void tick() {
		if (this.animal.getNavigation().isDone() || this.animal.getRandom().nextInt(this.adjustedTickDelay(20)) == 0) {
			this.follow();
		}
	}

	private void follow() {
		this.animal.getNavigation().moveTo(this.other, this.animal.isBaby() ? YOUNG_HURRY : 1.0);
	}

	@Override
	public void stop() {
		this.other = null;
		this.animal.getNavigation().stop();
	}
}
