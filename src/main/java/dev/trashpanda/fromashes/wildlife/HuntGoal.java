package dev.trashpanda.fromashes.wildlife;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

/** Once a day a hungry hunter looks for prey, comes close, and runs. Often it gets nothing. What it kills lies there like any dead animal. */
final class HuntGoal extends Goal {
	private static final int LOOK = 100;
	private static final double SMELLS = 22.0;
	/** Blocks from which it runs instead of walks. */
	private static final double RUNS_FROM = 6.5;
	private static final int PATIENCE = 500;
	private static final int OUT_OF_BREATH = 70;
	private static final int TRIES_AGAIN = 1_200;
	/** So many of the nearest it thinks about. */
	private static final int CHOICES = 3;
	private static final double WALK = 1.0;
	private static final double CREEP = 0.7;
	private static final double SPRINT = 2.3;
	private static final double PREY_SPRINT = 2.2;
	private static final double REACH = 0.7;
	/** With a paw into the water. */
	private static final double REACH_FISH = 1.6;
	private static final float SLOW_BIRD = 0.5F;
	private static final float BITE = 40.0F;
	private static final float BOLD = 0.25F;
	private static final double STARTLES = 8.0;
	private static final double FLEES = 14.0;

	private final WildAnimal animal;
	private @Nullable LivingEntity prey;
	private int nextLook;
	private int began;
	private int ran;

	HuntGoal(final WildAnimal animal) {
		this.animal = animal;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (this.animal.tickCount < this.nextLook || this.animal.isBaby() || !this.animal.isHungry() || !this.animal.onGround() && !this.animal.isInWater()) {
			return false;
		}

		this.nextLook = this.animal.tickCount + LOOK + this.animal.getRandom().nextInt(LOOK);
		this.prey = this.animal.level().getEntitiesOfClass(LivingEntity.class, this.animal.getBoundingBox().inflate(SMELLS, 6.0, SMELLS),
			each -> each.isAlive() && this.eats(each) && Wildlife.MAY_HUNT.invoker().mayHunt(this.animal, each)).stream()
			.sorted(Comparator.comparingDouble(this.animal::distanceToSqr)).limit(CHOICES).filter(each -> Ways.canGetTo(this.animal, each)).findFirst().orElse(null);
		return this.prey != null;
	}

	/** The young of large animals only now and then. */
	private boolean eats(final LivingEntity other) {
		return other.is(this.animal.kind().prey()) || other.isBaby() && other.is(this.animal.kind().weakPrey()) && this.animal.getRandom().nextFloat() < BOLD;
	}

	@Override
	public boolean canContinueToUse() {
		return this.prey != null && this.prey.isAlive() && this.animal.tickCount - this.began < PATIENCE
			&& (this.ran == 0 || this.animal.tickCount - this.ran < OUT_OF_BREATH) && this.animal.distanceTo(this.prey) < 2.0 * SMELLS;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		this.began = this.animal.tickCount;
		this.ran = 0;
		if (this.stalks()) {
			this.animal.setPosture(Posture.CHARGE);
		}
	}

	private boolean stalks() {
		return this.animal.kind().has(Habit.STALKS);
	}

	@Override
	public void tick() {
		this.animal.getLookControl().setLookAt(this.prey, 30.0F, 30.0F);
		if (this.ran == 0 && this.animal.distanceTo(this.prey) < RUNS_FROM) {
			this.ran = this.animal.tickCount;
			this.animal.leave(Posture.CHARGE);
			this.startle();
		}

		boolean running = this.ran > 0;
		if (this.animal.tickCount % (running ? 4 : 15) == 0 || this.animal.getNavigation().isDone()) {
			this.animal.getNavigation().moveTo(this.prey, running ? SPRINT : this.stalks() ? CREEP : WALK);
		}

		double reach = this.prey instanceof AbstractFish ? REACH_FISH : REACH;
		if (this.animal.level() instanceof ServerLevel level && this.animal.getBoundingBox().inflate(reach).intersects(this.prey.getBoundingBox())) {
			this.seize(level);
		}
	}

	/** It hears the last steps, and so do those around it. */
	private void startle() {
		Vec3 way = this.prey.position().subtract(this.animal.position()).multiply(1.0, 0.0, 1.0).normalize();
		if (!(this.prey instanceof WildAnimal first)) {
			return;
		}

		first.herd(STARTLES).forEach(other -> run(other, way));
		if (!(first instanceof WildBird) || this.animal.getRandom().nextFloat() > SLOW_BIRD) {
			run(first, way);
		}
	}

	private static void run(final WildAnimal animal, final Vec3 way) {
		if (!(animal instanceof WildBird bird && bird.takeOff(way))) {
			Vec3 to = animal.position().add(way.scale(FLEES));
			animal.getNavigation().moveTo(to.x, to.y, to.z, PREY_SPRINT);
		}
	}

	private void seize(final ServerLevel level) {
		this.animal.setHungry(false);
		if (this.prey instanceof AbstractFish) {
			level.playSound(null, this.prey.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.NEUTRAL, 0.5F, 1.2F);
			level.playSound(null, this.animal.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.8F, 0.7F);
			this.prey.discard();
		} else {
			this.prey.hurtServer(level, this.animal.damageSources().mobAttack(this.animal), BITE);
		}
	}

	@Override
	public void stop() {
		// Something came between before it even ran.
		boolean disturbed = this.ran == 0 && this.prey != null && this.prey.isAlive() && this.animal.tickCount - this.began < PATIENCE;
		this.nextLook = this.animal.tickCount + (disturbed ? LOOK : TRIES_AGAIN);
		this.prey = null;
		this.animal.getNavigation().stop();
		this.animal.leave(Posture.CHARGE);
	}
}
