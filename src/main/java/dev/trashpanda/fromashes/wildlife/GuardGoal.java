package dev.trashpanda.fromashes.wildlife;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

/** Makes a great noise at whatever hunts, and looks at it. As good as a watchdog for whoever lives next to it. */
final class GuardGoal extends Goal {
	private static final int LOOK = 40;
	private static final double RANGE = 20.0;
	private static final int LASTS = 80;
	private static final int QUIET = 240;
	private static final int AGAIN = 26;

	private final WildAnimal animal;
	private @Nullable LivingEntity danger;
	private int nextLook;
	private int until;

	GuardGoal(final WildAnimal animal) {
		this.animal = animal;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (this.animal.tickCount < this.nextLook || this.animal.isBaby()) {
			return false;
		}

		this.nextLook = this.animal.tickCount + LOOK;
		this.danger = this.animal.level().getEntitiesOfClass(LivingEntity.class, this.animal.getBoundingBox().inflate(RANGE, 6.0, RANGE), GuardGoal::hunts).stream()
			.filter(this.animal::hasLineOfSight).min(Comparator.comparingDouble(this.animal::distanceToSqr)).orElse(null);
		return this.danger != null;
	}

	private static boolean hunts(final LivingEntity other) {
		return other.isAlive() && (other instanceof Enemy || (other instanceof Wolf || other instanceof Fox) && !(other instanceof TamableAnimal pet && pet.isTame())
			|| other instanceof WildAnimal animal && animal.kind().has(Habit.HUNTS));
	}

	@Override
	public boolean canContinueToUse() {
		return this.animal.tickCount < this.until && this.danger != null && this.danger.isAlive();
	}

	@Override
	public void start() {
		this.until = this.animal.tickCount + LASTS;
		this.animal.getNavigation().stop();
		this.animal.setPosture(Posture.ALERT);
		this.animal.soundCall();
	}

	@Override
	public void tick() {
		this.animal.getLookControl().setLookAt(this.danger, 30.0F, 30.0F);
		if (this.animal.getRandom().nextInt(this.adjustedTickDelay(AGAIN)) == 0) {
			this.animal.soundCall();
		}
	}

	@Override
	public void stop() {
		this.nextLook = this.animal.tickCount + QUIET;
		this.danger = null;
		this.animal.leave(Posture.ALERT);
	}
}
