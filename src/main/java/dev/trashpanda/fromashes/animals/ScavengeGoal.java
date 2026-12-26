package dev.trashpanda.fromashes.animals;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.corpse.Corpses;
import dev.trashpanda.fromashes.wildlife.Habit;
import dev.trashpanda.fromashes.wildlife.Posture;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/** Finds dead animals and eats the meat, or bodies of players and eats the food they carried. Everything else is safe. */
final class ScavengeGoal extends Goal {
	private static final double SMELLS = 20.0;
	private static final double SMELLS_FAR = 44.0;
	private static final int LOOK = 60;
	private static final int BITE = 160;
	/** Ticks it tries to get there, and how long it then leaves it. */
	private static final int PATIENCE = 500;
	private static final int GIVES_UP = 2_400;
	private static final double REACH = 2.5;

	private final PathfinderMob mob;
	private @Nullable LivingEntity body;
	private int nextLook;
	private int chewing;
	private int since;

	ScavengeGoal(final PathfinderMob mob) {
		this.mob = mob;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (this.mob.tickCount < this.nextLook || !this.mob.onGround() && !this.mob.isInWater() || this.mob.getTarget() != null || this.mob instanceof TamableAnimal pet && pet.isTame()) {
			return false;
		}

		this.nextLook = this.mob.tickCount + LOOK;
		double smells = this.mob instanceof WildAnimal animal && animal.kind().has(Habit.SCAVENGES) ? SMELLS_FAR : SMELLS;
		this.body = Butchering.nearestToEat(this.mob, smells);
		if (this.body == null) {
			this.body = Corpses.nearestWithFood(this.mob, smells);
		}

		return this.body != null;
	}

	@Override
	public boolean canContinueToUse() {
		return this.body != null && !this.body.isRemoved() && this.mob.getTarget() == null && this.mob.tickCount - this.since < PATIENCE && this.hasFood();
	}

	private boolean hasFood() {
		return this.body instanceof Mannequin player ? Corpses.hasFood(player) : Butchering.hasMeat((Mob) this.body);
	}

	@Override
	public void start() {
		this.chewing = 0;
		this.since = this.mob.tickCount;
	}

	@Override
	public void stop() {
		if (this.mob.tickCount - this.since >= PATIENCE) {
			this.nextLook = this.mob.tickCount + GIVES_UP;
		}

		if (this.mob instanceof WildAnimal animal) {
			animal.leave(Posture.GRAZE);
		}
	}

	@Override
	public void tick() {
		this.mob.getLookControl().setLookAt(this.body.getBoundingBox().getCenter());
		if (this.mob.distanceToSqr(this.body.getBoundingBox().getCenter()) > REACH * REACH) {
			if (this.mob.getNavigation().isDone()) {
				this.mob.getNavigation().moveTo(this.body, 1.1);
			}

			return;
		}

		this.since = this.mob.tickCount;
		this.mob.getNavigation().stop();
		if (this.mob instanceof WildAnimal animal) {
			animal.setPosture(Posture.GRAZE);
		}

		this.chewing += this.adjustedTickDelay(1) == 1 ? 1 : 2;
		if (this.chewing >= BITE && this.mob.level() instanceof ServerLevel level) {
			this.chewing = 0;
			ItemStack eaten = this.body instanceof Mannequin player ? Corpses.eatFrom(player) : Butchering.eatFrom((Mob) this.body);
			if (!eaten.isEmpty()) {
				level.playSound(null, this.mob.blockPosition(), SoundEvents.FOX_EAT, SoundSource.NEUTRAL, 1.0F, 0.9F);
				level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(eaten)), this.mob.getX(), this.mob.getY() + 0.3, this.mob.getZ(), 8, 0.2, 0.1, 0.2, 0.05);
			}
		}
	}
}
