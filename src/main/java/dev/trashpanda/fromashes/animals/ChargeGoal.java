package dev.trashpanda.fromashes.animals;

import dev.trashpanda.fromashes.wildlife.Posture;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/** Runs at whoever hurt it, hits, backs off for a moment and comes again. */
final class ChargeGoal extends Goal {
	private static final int PAUSE = 35;
	private static final double SPEED = 1.7;
	private static final double LOSES_INTEREST = 20.0;
	private static final double KNOCKBACK = 0.9;

	private final PathfinderMob mob;
	private final Species species;
	private int nextHit;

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
		if (this.mob instanceof WildAnimal animal) {
			animal.setPosture(Posture.CHARGE);
			animal.soundAngry();
		}
	}

	@Override
	public void stop() {
		if (this.mob instanceof WildAnimal animal) {
			animal.leave(Posture.CHARGE);
		}

		this.mob.getNavigation().stop();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		Player target = Animals.hates(this.mob);
		if (target == null || this.mob.distanceToSqr(target) > LOSES_INTEREST * LOSES_INTEREST) {
			Animals.calmDown(this.mob);
			return;
		}

		this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
		if (this.mob.tickCount < this.nextHit) {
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
			DamageSource blow = this.mob.damageSources().mobAttack(this.mob);
			if (target.hurtServer(level, blow, this.species.damage())) {
				target.knockback(KNOCKBACK, this.mob.getX() - target.getX(), this.mob.getZ() - target.getZ(), blow, this.species.damage(), false);
			}
		}
	}
}
