package dev.trashpanda.fromashes.animals;

import dev.trashpanda.fromashes.wildlife.Posture;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/** Runs at whoever hurt it, hits, backs off for a moment and comes again. Hunters and moose threaten first, and leave it at that when you step back. */
final class ChargeGoal extends Goal {
	private static final int PAUSE = 35;
	/** Ticks for which it stays up on its hind legs. */
	private static final int KICK = 12;
	private static final double SPEED = 1.7;
	private static final double LOSES_INTEREST = 20.0;
	private static final double KNOCKBACK = 0.9;

	private final PathfinderMob mob;
	private final Species species;
	/** Ticks for which it only threatens, and how close is too close for that. */
	private static final int WARNS = 50;
	private static final double TOO_CLOSE = 3.0;
	private static final int STEPS = 10;
	private static final double STEP_BACK = 0.3;
	private static final double KEEPS_AWAY = 4.0;

	private int nextHit;
	private int kicksUntil;
	private int warnsUntil;
	private double distance;

	ChargeGoal(final PathfinderMob mob, final Species species) {
		this.mob = mob;
		this.species = species;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return this.species.damage() > 0.0F && Animals.hates(this.mob) != null;
	}

	@Override
	public void start() {
		Player target = Animals.hates(this.mob);
		boolean hurt = this.mob.getLastHurtByMob() == target && target != null;
		this.warnsUntil = Animals.warns(this.mob) && !hurt ? this.mob.tickCount + WARNS : 0;
		this.distance = target == null ? 0.0 : this.mob.distanceTo(target);
		if (this.mob instanceof WildAnimal animal) {
			animal.setPosture(Posture.CHARGE);
			animal.soundAngry();
		}
	}

	@Override
	public void stop() {
		if (this.mob instanceof WildAnimal animal) {
			animal.leave(Posture.CHARGE);
			animal.leave(Posture.KICK);
		}

		this.mob.getNavigation().stop();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	/** Standing there with its ears flat. As long as you walk backwards it stays at that. */
	private boolean warns(final Player target) {
		if (this.warnsUntil == 0) {
			return false;
		}

		double now = this.mob.distanceTo(target);
		if (now > Animals.room(this.mob, this.species) + KEEPS_AWAY) {
			Animals.calmDown(this.mob);
			return true;
		}

		if (this.mob.tickCount % STEPS == 0) {
			if (now > this.distance + STEP_BACK) {
				this.warnsUntil = this.mob.tickCount + WARNS;
			}

			this.distance = now;
		}

		if (this.mob.tickCount < this.warnsUntil && now > TOO_CLOSE && this.mob.getLastHurtByMob() != target) {
			this.mob.getNavigation().stop();
			return true;
		}

		this.warnsUntil = 0;
		if (this.mob instanceof WildAnimal animal) {
			animal.soundAngry();
		}

		return false;
	}

	@Override
	public void tick() {
		Player target = Animals.hates(this.mob);
		if (target == null || this.mob.distanceToSqr(target) > LOSES_INTEREST * LOSES_INTEREST) {
			Animals.calmDown(this.mob);
			return;
		}

		this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
		if (this.kicksUntil > 0 && this.mob.tickCount >= this.kicksUntil && this.mob instanceof WildAnimal animal) {
			this.kicksUntil = 0;
			animal.setPosture(Posture.CHARGE);
		}

		if (this.warns(target) || this.mob.tickCount < this.nextHit) {
			return;
		}

		if (this.mob.tickCount % 5 == 0 || this.mob.getNavigation().isDone()) {
			this.mob.getNavigation().moveTo(target, SPEED);
		}

		if (this.mob.level() instanceof ServerLevel level && this.mob.getBoundingBox().inflate(0.6, 0.2, 0.6).intersects(target.getBoundingBox())
			&& this.mob.hasLineOfSight(target)) {
			this.nextHit = this.mob.tickCount + PAUSE;
			this.mob.getNavigation().stop();
			this.mob.playAmbientSound();
			if (Animals.kicks(this.mob) && this.mob instanceof WildAnimal animal) {
				this.kicksUntil = this.mob.tickCount + KICK;
				animal.setPosture(Posture.KICK);
			}

			DamageSource blow = this.mob.damageSources().mobAttack(this.mob);
			if (target.hurtServer(level, blow, this.species.damage())) {
				target.knockback(KNOCKBACK, this.mob.getX() - target.getX(), this.mob.getZ() - target.getZ(), blow, this.species.damage(), false);
			}
		}
	}
}
