package dev.trashpanda.fromashes.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;

/** Head down, a few steps, head down again: most of the day. Those that root turn the soil over. Nothing is eaten up. */
final class GrazeGoal extends Goal {
	private static final int SELDOM = 70;
	private static final int SHORT = 80;
	private static final int LONGER = 260;
	private static final int SCRAPE = 24;

	private final WildAnimal animal;
	private int until;

	GrazeGoal(final WildAnimal animal) {
		this.animal = animal;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return this.animal.getRandom().nextInt(reducedTickDelay(SELDOM)) == 0 && this.animal.onGround() && (this.ground().is(BlockTags.DIRT) || this.animal.kind().has(Habit.SWIMS) && this.animal.isInWater());
	}

	private BlockState ground() {
		return this.animal.level().getBlockState(this.animal.blockPosition().below());
	}

	@Override
	public boolean canContinueToUse() {
		return this.animal.tickCount < this.until && this.animal.onGround();
	}

	@Override
	public void start() {
		this.until = this.animal.tickCount + SHORT + this.animal.getRandom().nextInt(LONGER);
		this.animal.getNavigation().stop();
		this.animal.setPosture(Posture.GRAZE);
	}

	@Override
	public void stop() {
		this.animal.leave(Posture.GRAZE);
	}

	@Override
	public void tick() {
		if (!this.animal.kind().has(Habit.ROOTS) || this.animal.getRandom().nextInt(this.adjustedTickDelay(SCRAPE)) != 0 || !(this.animal.level() instanceof ServerLevel level)) {
			return;
		}

		BlockState soil = this.ground();
		double reach = 0.4 + 0.5 * this.animal.getBbWidth();
		double x = this.animal.getX() - Math.sin(Math.toRadians(this.animal.yBodyRot)) * reach;
		double z = this.animal.getZ() + Math.cos(Math.toRadians(this.animal.yBodyRot)) * reach;
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, soil), x, this.animal.getY() + 0.1, z, 6, 0.12, 0.05, 0.12, 0.05);
		BlockPos nose = BlockPos.containing(x, this.animal.getY(), z);
		soil.getSounds(level).hitSound().ifPresent(sound -> level.playSound(null, nose, sound.value(), SoundSource.NEUTRAL, 0.35F, 0.7F));
	}
}
