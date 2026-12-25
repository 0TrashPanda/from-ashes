package dev.trashpanda.fromashes.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

/** Lies down: for a nap now and then, or for the whole winter, if possible under something. Anything more important wakes it. */
final class RestGoal extends Goal {
	private static final int SELDOM = 900;
	private static final int NAP = 700;
	private static final int LONGER = 1_200;
	/** Ticks before one that was woken in winter lies down again. */
	private static final int AWAKE = 900;
	private static final int WALKS = 300;
	private static final int SEARCHES = 10;
	private static final int SNORES = 90;

	private final WildAnimal animal;
	private final boolean winter;
	private int until;
	private int nextTry;
	private int arrives;

	RestGoal(final WildAnimal animal, final boolean winter) {
		this.animal = animal;
		this.winter = winter;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
	}

	@Override
	public boolean canUse() {
		return this.animal.onGround() && !this.animal.isInWater() && (this.winter ? this.animal.isSleepy() && this.animal.tickCount >= this.nextTry
			: this.animal.getRandom().nextInt(reducedTickDelay(SELDOM)) == 0);
	}

	@Override
	public boolean canContinueToUse() {
		return !this.animal.isInWater() && (this.winter ? this.animal.isSleepy() : this.animal.tickCount < this.until);
	}

	@Override
	public void start() {
		this.until = this.animal.tickCount + NAP + this.animal.getRandom().nextInt(LONGER);
		this.arrives = 0;
		this.animal.getNavigation().stop();
		Vec3 den = this.winter ? this.den() : null;
		if (den != null && this.animal.getNavigation().moveTo(den.x, den.y, den.z, 1.0)) {
			this.arrives = this.animal.tickCount + WALKS;
		}
	}

	/** The young lie down beside their mother, the others under a roof of leaves or stone. */
	private @Nullable Vec3 den() {
		if (this.animal.isBaby()) {
			return this.animal.herd(16.0).stream().filter(other -> !other.isBaby()).min(Comparator.comparingDouble(this.animal::distanceToSqr))
				.map(WildAnimal::position).orElse(null);
		}

		if (!this.isOpen(this.animal.position())) {
			return null;
		}

		for (int search = 0; search < SEARCHES; search++) {
			Vec3 spot = LandRandomPos.getPos(this.animal, 14, 5);
			if (spot != null && !this.isOpen(spot)) {
				return spot;
			}
		}

		return null;
	}

	private boolean isOpen(final Vec3 spot) {
		return this.animal.level().canSeeSky(BlockPos.containing(spot).above());
	}

	@Override
	public void tick() {
		if (this.animal.tickCount < this.arrives && !this.animal.getNavigation().isDone()) {
			return;
		}

		this.arrives = 0;
		this.animal.getNavigation().stop();
		this.animal.setPosture(Posture.REST);
		if (this.winter) {
			this.animal.setAsleep(true);
			if (this.animal.getRandom().nextInt(this.adjustedTickDelay(SNORES)) == 0) {
				this.animal.soundSnore();
			}
		}
	}

	@Override
	public void stop() {
		this.nextTry = this.animal.tickCount + AWAKE;
		this.animal.setAsleep(false);
		this.animal.leave(Posture.REST);
	}
}
