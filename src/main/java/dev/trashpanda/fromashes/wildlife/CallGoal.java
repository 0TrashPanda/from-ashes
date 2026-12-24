package dev.trashpanda.fromashes.wildlife;

import dev.trashpanda.fromashes.climate.Seasons;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** In the rut the males stand still, lift their heads and roar. You hear it long before you see them. */
final class CallGoal extends Goal {
	/** About once a minute. */
	private static final int SELDOM = 1_200;
	private static final int TAKES = 50;

	private final WildAnimal animal;
	private int until;

	CallGoal(final WildAnimal animal) {
		this.animal = animal;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return this.animal.isMale() && !this.animal.isBaby() && this.animal.getRandom().nextInt(reducedTickDelay(SELDOM)) == 0
			&& Seasons.now(this.animal.level()).season() == this.animal.kind().calls();
	}

	@Override
	public boolean canContinueToUse() {
		return this.animal.tickCount < this.until;
	}

	@Override
	public void start() {
		this.until = this.animal.tickCount + TAKES;
		this.animal.getNavigation().stop();
		this.animal.setPosture(Posture.CALL);
		this.animal.soundCall();
	}

	@Override
	public void stop() {
		this.animal.leave(Posture.CALL);
	}
}
