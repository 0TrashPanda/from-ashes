package dev.trashpanda.fromashes.animals;

import dev.trashpanda.fromashes.wildlife.Posture;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/** Something is there. It lifts its head and looks your way for a while: the moment to stand still, before it is sure and runs. */
final class WatchGoal extends Goal {
	private static final int LOOK = 20;
	private static final int STARES = 70;
	/** Ticks before it looks up again, so that waiting pays off. */
	private static final int AT_EASE = 160;
	/** How much further than it can tell what you are. */
	private static final float UNSURE = 1.5F;

	private final WildAnimal animal;
	private final Species species;
	private @Nullable Player player;
	private int nextLook;
	private int until;

	WatchGoal(final WildAnimal animal, final Species species) {
		this.animal = animal;
		this.species = species;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (this.animal.tickCount < this.nextLook || this.animal.isAsleep() || Animals.trusts(this.animal)) {
			return false;
		}

		this.nextLook = this.animal.tickCount + LOOK;
		this.player = this.animal.level().getNearestPlayer(this.animal, 1.5 * UNSURE * this.species.open());
		return this.player != null && !this.player.isCreative() && !this.player.isSpectator() && this.wonders() && this.animal.hasLineOfSight(this.player);
	}

	private boolean wonders() {
		return this.animal.distanceTo(this.player) < UNSURE * FleeGoal.range(this.animal, this.species, this.player, false);
	}

	@Override
	public boolean canContinueToUse() {
		return this.animal.tickCount < this.until && this.player != null && this.player.isAlive();
	}

	@Override
	public void start() {
		this.until = this.animal.tickCount + STARES;
		this.animal.getNavigation().stop();
		this.animal.setPosture(Posture.ALERT);
	}

	@Override
	public void tick() {
		this.animal.getLookControl().setLookAt(this.player, 20.0F, 20.0F);
	}

	@Override
	public void stop() {
		this.nextLook = this.animal.tickCount + AT_EASE;
		this.player = null;
		this.animal.leave(Posture.ALERT);
	}
}
