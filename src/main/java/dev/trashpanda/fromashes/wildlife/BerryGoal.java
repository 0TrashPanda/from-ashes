package dev.trashpanda.fromashes.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/** Goes to a bush with ripe berries and strips it. Where bushes are bare, somebody was faster than you. */
final class BerryGoal extends Goal {
	private static final int LOOK = 300;
	/** Something came between. It has not forgotten the bush. */
	private static final int LOOK_AGAIN = 40;
	private static final int NEAR = 9;
	private static final int PATIENCE = 300;
	private static final int TAKES = 60;
	private static final double REACH = 2.2;
	private static final int RIPE = 2;
	private static final int BARE = 1;

	private final WildAnimal animal;
	private @Nullable BlockPos bush;
	private int nextLook;
	private int began;
	private int eating;

	BerryGoal(final WildAnimal animal) {
		this.animal = animal;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private boolean isRipe(final BlockPos pos) {
		BlockState state = this.animal.level().getBlockState(pos);
		return state.is(Blocks.SWEET_BERRY_BUSH) && state.getValue(SweetBerryBushBlock.AGE) >= RIPE;
	}

	@Override
	public boolean canUse() {
		if (this.animal.tickCount < this.nextLook) {
			return false;
		}

		this.nextLook = this.animal.tickCount + LOOK + this.animal.getRandom().nextInt(LOOK);
		// The nearest come first.
		for (BlockPos pos : BlockPos.withinManhattan(this.animal.blockPosition(), NEAR)) {
			if (this.isRipe(pos)) {
				this.bush = pos.immutable();
				return true;
			}
		}

		return false;
	}

	@Override
	public boolean canContinueToUse() {
		return this.bush != null && this.animal.tickCount - this.began < PATIENCE && this.isRipe(this.bush);
	}

	@Override
	public void start() {
		this.began = this.animal.tickCount;
		this.eating = 0;
	}

	@Override
	public void tick() {
		this.animal.getLookControl().setLookAt(this.bush.getX() + 0.5, this.bush.getY() + 0.4, this.bush.getZ() + 0.5);
		if (!this.bush.closerToCenterThan(this.animal.position(), REACH)) {
			if (this.animal.getNavigation().isDone()) {
				this.animal.getNavigation().moveTo(this.bush.getX() + 0.5, this.bush.getY(), this.bush.getZ() + 0.5, 1, 1.0);
			}

			return;
		}

		this.animal.getNavigation().stop();
		this.animal.setPosture(Posture.GRAZE);
		if (this.eating == 0) {
			this.eating = this.animal.tickCount;
		} else if (this.animal.tickCount - this.eating > TAKES && this.animal.level() instanceof ServerLevel level) {
			level.setBlock(this.bush, level.getBlockState(this.bush).setValue(SweetBerryBushBlock.AGE, BARE), Block.UPDATE_CLIENTS);
			level.playSound(null, this.bush, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.NEUTRAL, 0.8F, 0.8F);
			this.bush = null;
		}
	}

	@Override
	public void stop() {
		if (this.bush != null && this.animal.tickCount - this.began < PATIENCE && this.isRipe(this.bush)) {
			this.nextLook = this.animal.tickCount + LOOK_AGAIN;
		}

		this.bush = null;
		this.animal.getNavigation().stop();
		this.animal.leave(Posture.GRAZE);
	}
}
