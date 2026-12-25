package dev.trashpanda.fromashes.traps;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/** Smells food on a trap and goes there, as long as nobody is standing around. */
final class BaitGoal extends Goal {
	private static final double SMELLS = 20.0;
	private static final double SHY = 9.0;
	private static final int LOOK = 80;
	private static final int PATIENCE = 600;
	private static final double REACH = 1.1;

	private final Animal animal;
	private @Nullable TrapBlockEntity trap;
	private int nextLook;
	private int since;

	BaitGoal(final Animal animal) {
		this.animal = animal;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (this.animal.tickCount < this.nextLook || this.animal.getTarget() != null || this.animal instanceof TamableAnimal pet && pet.isTame()) {
			return false;
		}

		this.nextLook = this.animal.tickCount + LOOK + this.animal.getRandom().nextInt(LOOK);
		this.trap = Traps.nearestBait(this.animal, SMELLS);
		return this.trap != null && this.isQuiet();
	}

	@Override
	public boolean canContinueToUse() {
		return this.trap != null && !this.trap.isRemoved() && this.trap.isArmed() && this.animal.tickCount - this.since < PATIENCE && this.isQuiet();
	}

	private boolean isQuiet() {
		BlockPos pos = this.trap.getBlockPos();
		return !this.animal.level().hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SHY);
	}

	@Override
	public void start() {
		this.since = this.animal.tickCount;
	}

	@Override
	public void stop() {
		this.trap = null;
		this.animal.getNavigation().stop();
	}

	@Override
	public void tick() {
		boolean snare = this.trap.getBlockState().is(Traps.SNARE);
		Vec3 food = Vec3.atBottomCenterOf(this.trap.getBlockPos()).add(0.0, snare ? 0.0 : 1.0, 0.0);
		this.animal.getLookControl().setLookAt(food);
		if (this.animal.position().distanceToSqr(food) > REACH * REACH) {
			if (this.animal.getNavigation().isDone()) {
				this.animal.getNavigation().moveTo(food.x, food.y, food.z, 0, 1.0);
			}
		} else if (this.animal.position().distanceToSqr(food) > 0.1 && (Traps.fitsSnare(this.animal) || !snare)) {
			// Paths end next to small things. The last step is the one that matters.
			this.animal.getMoveControl().setWantedPosition(food.x, food.y, food.z, 1.0);
		} else if (this.animal.level() instanceof ServerLevel level) {
			this.trap.eatBait();
			level.playSound(null, this.animal.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.6F, 1.1F);
			if (snare) {
				// Too big for it, and careless.
				level.setBlock(this.trap.getBlockPos(), this.trap.getBlockState().setValue(SnareBlock.STAGE, SnareBlock.Stage.SPRUNG), Block.UPDATE_ALL);
			}
		}
	}
}
