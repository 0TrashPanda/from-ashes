package dev.trashpanda.fromashes.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/** Runs to the nearest trunk, up the far side of danger, and stays between the leaves until it is quiet. */
final class ClimbGoal extends Goal {
	private static final int FAR = 9;
	private static final int TALL = 3;
	private static final int RETRY = 60;
	private static final int RUNS = 120;
	private static final int HIDES = 400;
	private static final int LONGEST = 1_600;
	private static final double QUIET = 14.0;
	private static final double UP = 0.24;
	private static final double DOWN = 0.13;
	private static final double SPRINT = 2.0;

	private enum Stage {
		RUN, UP, HIDE, DOWN
	}

	private final WildAnimal animal;
	private @Nullable BlockPos trunk;
	private Direction side = Direction.NORTH;
	private Stage stage = Stage.RUN;
	private int since;
	private int began;
	private int nextTry;
	private boolean done;

	ClimbGoal(final WildAnimal animal) {
		this.animal = animal;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
	}

	/** Whether there is a tree to flee to, or it is up there already. */
	boolean flee() {
		if (this.trunk == null && this.animal.tickCount >= this.nextTry) {
			this.nextTry = this.animal.tickCount + RETRY;
			this.find();
		}

		return this.trunk != null;
	}

	private void find() {
		Level level = this.animal.level();
		for (BlockPos pos : BlockPos.withinManhattan(this.animal.blockPosition(), FAR)) {
			if (!this.isLog(pos) || !this.isLog(pos.above(TALL))) {
				continue;
			}

			for (Direction way : Direction.Plane.HORIZONTAL) {
				BlockPos beside = pos.relative(way);
				if (level.getBlockState(beside).getCollisionShape(level, beside).isEmpty() && level.getBlockState(beside.below()).isFaceSturdy(level, beside.below(), Direction.UP)
					&& level.getBlockState(beside.above()).getCollisionShape(level, beside.above()).isEmpty()) {
					this.trunk = pos.immutable();
					this.side = way;
					return;
				}
			}
		}
	}

	private boolean isLog(final BlockPos pos) {
		return this.animal.level().getBlockState(pos).is(BlockTags.LOGS);
	}

	@Override
	public boolean canUse() {
		return this.trunk != null;
	}

	@Override
	public boolean canContinueToUse() {
		return !this.done;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		this.done = false;
		this.began = this.animal.tickCount;
		this.next(Stage.RUN);
		this.run();
	}

	private void next(final Stage now) {
		this.stage = now;
		this.since = this.animal.tickCount;
	}

	private void run() {
		BlockPos beside = this.trunk.relative(this.side);
		this.animal.getNavigation().moveTo(beside.getX() + 0.5, beside.getY(), beside.getZ() + 0.5, 0, SPRINT);
	}

	/** Against the bark. */
	private Vec3 spot() {
		double out = 0.52 + 0.5 * this.animal.getBbWidth();
		return Vec3.atBottomCenterOf(this.trunk).add(out * this.side.getStepX(), 0.0, out * this.side.getStepZ());
	}

	@Override
	public void tick() {
		// Every other tick the game does not ask first whether it goes on, so the trunk stays until stop().
		if (this.done) {
			return;
		}

		int time = this.animal.tickCount - this.since;
		Vec3 aside = this.spot().subtract(this.animal.position()).multiply(1.0, 0.0, 1.0);
		if (this.stage == Stage.RUN) {
			if (aside.length() < 0.9 && Math.abs(this.trunk.getY() - this.animal.getY()) < 1.5) {
				this.animal.getNavigation().stop();
				this.animal.setLoose(true);
				this.animal.setPosture(Posture.CLIMB);
				this.next(Stage.UP);
			} else if (time > RUNS) {
				this.done = true;
			} else if (this.animal.getNavigation().isDone()) {
				this.run();
			}

			return;
		}

		BlockPos beside = new BlockPos(this.trunk.getX(), Mth.floor(this.animal.getY() + 0.6), this.trunk.getZ());
		boolean bark = this.isLog(beside);
		double rise = 0.0;
		switch (this.stage) {
			case UP -> {
				rise = UP;
				if (!bark || !this.isLog(beside.above()) || this.animal.verticalCollision && time > 5) {
					rise = 0.0;
					this.next(Stage.HIDE);
				}
			}
			case HIDE -> {
				if (!bark) {
					// Somebody felled its tree.
					this.done = true;
					return;
				}

				boolean quiet = !this.animal.level().hasNearbyAlivePlayer(this.animal.getX(), this.animal.getY(), this.animal.getZ(), QUIET);
				if (time > HIDES && (quiet || this.animal.tickCount - this.began > LONGEST)) {
					this.next(Stage.DOWN);
				}
			}
			default -> {
				rise = -DOWN;
				if (this.animal.onGround() || !bark || this.animal.getY() <= this.trunk.getY() + 0.05) {
					this.done = true;
					return;
				}
			}
		}

		this.animal.setDeltaMovement(new Vec3(0.4 * aside.x, rise, 0.4 * aside.z));
		float yaw = this.side.getOpposite().toYRot();
		this.animal.setYRot(yaw);
		this.animal.yBodyRot = yaw;
		this.animal.yHeadRot = yaw;
	}

	@Override
	public void stop() {
		this.trunk = null;
		this.nextTry = this.animal.tickCount + RETRY;
		this.animal.setLoose(false);
		this.animal.leave(Posture.CLIMB);
	}
}
