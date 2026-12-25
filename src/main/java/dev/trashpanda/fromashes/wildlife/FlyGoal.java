package dev.trashpanda.fromashes.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Up, across and down again. No path is searched: it stays above whatever the height map says is ahead, slips through leaves and turns
 * aside at a trunk. That keeps a whole flock in the air cheap.
 */
final class FlyGoal extends Goal {
	private static final int LONGEST = 700;
	private static final int LEAVES_AFTER = 360;
	/** Blocks around the place where it starts to come down. */
	private static final double GLIDES = 14.0;
	private static final double SLOPE = 0.55;
	private static final double AHEAD = 9.0;
	private static final double CLIMBS = 0.42;
	private static final double SINKS = 0.38;
	private static final double TURNS = 0.13;
	private static final double TURNS_NEAR = 0.3;
	private static final int DODGES = 12;
	private static final double HIGH_UP = 45.0;
	private static final double RISES = 0.22;

	private final WildBird bird;
	private int time;
	private int dodging;
	private double dodge;

	FlyGoal(final WildBird bird) {
		this.bird = bird;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
	}

	@Override
	public boolean canUse() {
		WildBird.Flight flight = this.bird.flight();
		return flight != null && this.bird.level().getGameTime() >= flight.starts();
	}

	@Override
	public boolean canContinueToUse() {
		return this.bird.flight() != null;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		this.time = 0;
		this.dodging = 0;
		this.bird.getNavigation().stop();
		this.bird.setLoose(true);
		this.bird.setPosture(Posture.FLY);
		this.bird.soundTakeOff();
	}

	@Override
	public void stop() {
		this.bird.setLoose(false);
		this.bird.setDeltaMovement(this.bird.getDeltaMovement().scale(0.2));
		this.bird.leave(Posture.FLY);
		this.bird.land();
	}

	@Override
	public void tick() {
		WildBird.Flight flight = this.bird.flight();
		if (flight == null || !(this.bird.level() instanceof ServerLevel level)) {
			return;
		}

		this.time++;
		Vec3 at = this.bird.position();
		double speed = this.bird.kind().wings().speed();
		if (flight.leaves()) {
			Vec3 place = flight.inFormation(this.time * speed);
			Vec3 next = at.add(this.bird.getDeltaMovement().scale(20.0));
			if (this.time > LEAVES_AFTER || !WildBird.isAwake(level, BlockPos.containing(next))) {
				this.bird.isGone(level, flight.to());
				return;
			}

			double height = Math.max(flight.to().y + Math.min(HIGH_UP, this.time * RISES), this.top(level, at) + 6.0);
			Vec3 to = place.subtract(at).multiply(1.0, 0.0, 1.0).add(flight.way().scale(12.0));
			// Those behind hurry until they are in line.
			this.steer(to, speed * Math.clamp(to.length() / 12.0, 0.7, 1.35), height - at.y, TURNS);
			return;
		}

		Vec3 to = flight.to().subtract(at).multiply(1.0, 0.0, 1.0);
		double far = to.length();
		boolean down = this.time > 20 && (this.bird.onGround() || this.bird.swims() && this.bird.isInWater());
		if (far < 0.7 && Math.abs(flight.to().y - at.y) < 0.6 || down || this.time > LONGEST) {
			this.bird.land();
			return;
		}

		double height = flight.to().y + SLOPE * Math.max(0.0, far - 0.5);
		if (far > GLIDES) {
			Vec3 ahead = at.add(to.scale(AHEAD / far));
			double land = Math.max(Math.max(this.top(level, at), this.top(level, ahead)), Math.min(flight.to().y, at.y));
			height = Math.min(height, land + this.bird.kind().wings().high());
			height = Math.max(height, land + 1.5);
		}

		this.steer(to, speed * Math.clamp(far / 7.0, 0.2, 1.0), height - at.y, far > GLIDES ? TURNS : TURNS_NEAR);
	}

	private double top(final ServerLevel level, final Vec3 at) {
		int x = Mth.floor(at.x);
		int z = Mth.floor(at.z);
		return level.hasChunkAt(x, z) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : this.bird.getY();
	}

	private void steer(final Vec3 to, final double speed, final double up, final double turns) {
		if (this.bird.horizontalCollision && this.dodging <= 0) {
			this.dodging = DODGES;
			this.dodge = (this.bird.getRandom().nextBoolean() ? 1.0 : -1.0) * (1.1 + 0.7 * this.bird.getRandom().nextDouble());
		}

		Vec3 way = to.lengthSqr() < 1.0E-4 ? Vec3.ZERO : to.normalize();
		double rise = Math.clamp(0.14 * up, -SINKS, CLIMBS);
		if (this.dodging > 0) {
			this.dodging--;
			way = way.yRot((float) this.dodge);
			rise = Math.max(rise, 0.25);
		}

		Vec3 old = this.bird.getDeltaMovement();
		Vec3 now = new Vec3(Mth.lerp(turns, old.x, way.x * speed), Mth.lerp(0.35, old.y, rise), Mth.lerp(turns, old.z, way.z * speed));
		this.bird.setDeltaMovement(now);
		if (now.horizontalDistanceSqr() > 1.0E-3) {
			float yaw = (float) (Mth.atan2(now.z, now.x) * Mth.RAD_TO_DEG) - 90.0F;
			this.bird.setYRot(Mth.rotLerp(0.4F, this.bird.getYRot(), yaw));
			this.bird.yBodyRot = this.bird.getYRot();
			this.bird.yHeadRot = this.bird.getYRot();
		}

		if (this.time % this.bird.kind().wings().beat() == 0) {
			this.bird.soundWings();
		}
	}
}
