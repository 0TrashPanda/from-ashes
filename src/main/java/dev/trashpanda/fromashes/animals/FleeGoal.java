package dev.trashpanda.fromashes.animals;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Runs from people it noticed. Faster than you at first, but it tires, so following its tracks pays off. */
final class FleeGoal extends Goal {
	private static final int LOOK = 10;
	private static final int FAR = 16;
	/** Ticks of sprinting before it is worn out, and how slow it is then. */
	private static final float WIND = 300.0F;
	private static final double TIRED = 0.6;
	private static final float RECOVERS = 0.3F;

	private final PathfinderMob mob;
	private final Species species;
	private int nextLook;
	private float spent;
	private long lastTick;

	FleeGoal(final PathfinderMob mob, final Species species) {
		this.mob = mob;
		this.species = species;
		this.setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		if (Animals.hates(this.mob) != null) {
			return false;
		}

		if (this.mob.tickCount >= this.nextLook) {
			this.nextLook = this.mob.tickCount + LOOK;
			this.look(false);
		}

		return Animals.fears(this.mob) != null && !this.mob.isPassenger() && !this.mob.isVehicle();
	}

	@Override
	public boolean canContinueToUse() {
		return Animals.fears(this.mob) != null && Animals.hates(this.mob) == null;
	}

	@Override
	public void start() {
		this.breathe();
		this.run();
	}

	@Override
	public void stop() {
		this.mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		if (this.mob.tickCount >= this.nextLook) {
			this.nextLook = this.mob.tickCount + LOOK;
			this.look(true);
		}

		this.spent = Math.min(WIND, this.spent + this.adjustedTickDelay(1) * 2);
		this.lastTick = this.mob.level().getGameTime();
		this.mob.getNavigation().setSpeedModifier(this.speed());
		if (this.mob.getNavigation().isDone()) {
			this.run();
		}
	}

	/** Gets its breath back while nothing chases it. */
	private void breathe() {
		long rested = this.mob.level().getGameTime() - this.lastTick;
		this.spent = Math.max(0.0F, this.spent - RECOVERS * rested);
	}

	private double speed() {
		return this.species.sprint() * (this.spent >= WIND ? TIRED : 1.0);
	}

	private void run() {
		Player threat = Animals.fears(this.mob);
		Vec3 to = threat == null ? null : DefaultRandomPos.getPosAway(this.mob, FAR, 7, threat.position());
		if (to != null) {
			this.mob.getNavigation().moveTo(to.x, to.y, to.z, this.speed());
		}
	}

	private void look(final boolean alert) {
		if (Animals.trusts(this.mob)) {
			return;
		}

		double farthest = 1.5 * this.species.sight();
		Player player = this.mob.level().getNearestPlayer(this.mob, farthest);
		if (player != null && !player.isCreative() && !player.isSpectator() && this.notices(player, alert)) {
			Animals.frighten(this.mob, player);
		}
	}

	private boolean notices(final Player player, final boolean alert) {
		Vec3 toPlayer = player.position().subtract(this.mob.position()).multiply(1.0, 0.0, 1.0).normalize();
		double facing = this.mob.getViewVector(1.0F).multiply(1.0, 0.0, 1.0).normalize().dot(toPlayer);
		boolean still = player.getKnownMovement().horizontalDistanceSqr() < 1.0E-4;
		boolean luring = this.mob instanceof Animal animal && animal.isFood(player.getMainHandItem());
		float range = Senses.range(this.species.sight(), player.isCrouching(), still, player.isSprinting(), facing, luring, alert);
		return this.mob.distanceToSqr(player) < range * range && (alert || this.mob.hasLineOfSight(player));
	}
}
