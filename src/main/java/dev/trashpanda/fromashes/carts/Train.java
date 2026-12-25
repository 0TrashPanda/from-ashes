package dev.trashpanda.fromashes.carts;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Carts tied together move as one. The first cart in the direction of travel rolls by the normal rules of the rails, and the others
 * go exactly where it went. That keeps them at the same distance in curves and on slopes, which springs between the carts would not.
 */
final class Train {
	static final int LONGEST = 8;
	static final double SPACING = 1.55;
	private static final double SLACKENS = 0.04;
	static final double SLOPE = 0.0078125;
	private static final double STILL = 0.0005;

	/** The first one leads. */
	private final List<MineCart> carts;
	/** Distance of each cart to the one before it. */
	private double[] gaps;
	/** Where the leader has been, the newest first. */
	private final List<Vec3> trail = new ArrayList<>();
	/** Speed that was added since the last tick, forward or backward. */
	private double pushed;
	private long lastTick = -1L;

	private Train(final List<MineCart> carts) {
		this.carts = carts;
		this.startTrail();
	}

	/** Everything tied to a cart, in order. Null when a part of it is not loaded. */
	static Train of(final MineCart cart, final ServerLevel level) {
		List<MineCart> carts = new ArrayList<>(List.of(cart));
		for (int end = 0; end < 2; end++) {
			while (true) {
				MineCart last = carts.getLast();
				Link onward = null;
				for (Link link : last.links()) {
					if (carts.stream().noneMatch(known -> known.getUUID().equals(link.other()))) {
						onward = link;
					}
				}

				if (onward == null) {
					break;
				}

				if (!(level.getEntity(onward.other()) instanceof MineCart next) || next.isRemoved()) {
					return null;
				}

				carts.add(next);
			}

			Collections.reverse(carts);
		}

		return new Train(carts);
	}

	int size() {
		return this.carts.size();
	}

	boolean contains(final MineCart cart) {
		return this.carts.contains(cart);
	}

	boolean isWhole() {
		return this.carts.stream().noneMatch(MineCart::isRemoved);
	}

	boolean isLedBy(final MineCart cart) {
		return this.carts.getFirst() == cart;
	}

	/** An empty cart counts once, a full one three times. */
	double mass() {
		return this.carts.stream().mapToDouble(MineCart::mass).sum();
	}

	/** Speeds the whole train up, along the way the pushed cart faces. */
	void push(final MineCart cart, final double x, final double z) {
		Vec3 ahead = this.ahead(this.carts.indexOf(cart));
		this.pushed += x * ahead.x + z * ahead.z;
	}

	/** How fast a cart moves in a direction, with what was added in this tick. */
	double speed(final MineCart cart, final Vec3 way) {
		Vec3 front = this.ahead(0);
		Vec3 movement = this.carts.getFirst().getDeltaMovement();
		double speed = movement.horizontalDistance() * (movement.x * front.x + movement.z * front.z < 0.0 ? -1.0 : 1.0) + this.pushed;
		return speed * Math.signum(this.ahead(this.carts.indexOf(cart)).dot(way));
	}

	/** What the slopes under all carts add to the speed each tick, forward or backward. */
	private double pull() {
		double all = 0.0;
		for (int i = 0; i < this.carts.size(); i++) {
			all += SLOPE * this.carts.get(i).downhill().dot(this.ahead(i));
		}

		return all / this.carts.size();
	}

	/** The same, seen from one cart in the direction it is pushed. */
	double pull(final MineCart cart, final Vec3 way) {
		return this.pull() * Math.signum(this.ahead(this.carts.indexOf(cart)).dot(way));
	}

	/** Every cart asks for this, and the first one to ask in a tick moves them all. */
	void tick(final ServerLevel level) {
		if (this.lastTick == level.getGameTime()) {
			return;
		}

		this.lastTick = level.getGameTime();
		MineCart leader = this.carts.getFirst();
		Vec3 ahead = this.ahead(0);
		Vec3 movement = leader.getDeltaMovement();
		double speed = movement.horizontalDistance() * (movement.x * ahead.x + movement.z * ahead.z < 0.0 ? -1.0 : 1.0) + this.pushed + this.slopes();
		this.pushed = 0.0;
		if (speed < -STILL) {
			this.turnAround();
			speed = -speed;
			leader = this.carts.getFirst();
			ahead = this.ahead(0);
		}

		speed = Math.max(0.0, speed);
		leader.setDeltaMovement(ahead.x * speed, leader.getDeltaMovement().y, ahead.z * speed);
		Vec3 before = leader.position();
		leader.roll();
		Vec3 now = leader.position();
		if (now.distanceToSqr(before) > 1.0E-6) {
			this.trail.addFirst(now);
			this.follow(now.distanceTo(before));
		}
	}

	/** The leader feels only its own slope. This is the difference the others make. */
	private double slopes() {
		return this.pull() - SLOPE * this.carts.getFirst().downhill().dot(this.ahead(0));
	}

	private void turnAround() {
		Collections.reverse(this.carts);
		this.startTrail();
	}

	/** Until the leader has moved, the others stand where they stand. */
	private void startTrail() {
		this.trail.clear();
		this.gaps = new double[this.carts.size()];
		for (int i = 0; i < this.carts.size(); i++) {
			this.trail.add(this.carts.get(i).position());
			this.gaps[i] = i == 0 ? 0.0 : this.carts.get(i).position().distanceTo(this.carts.get(i - 1).position());
		}
	}

	private void follow(final double moved) {
		double behind = 0.0;
		for (int i = 1; i < this.carts.size(); i++) {
			// A rope that was tied at another length gets there slowly. Growing, a cart stands still at most.
			this.gaps[i] += Math.clamp(SPACING - this.gaps[i], -SLACKENS, Math.min(SLACKENS, moved / this.carts.size()));
			behind += this.gaps[i];
			this.carts.get(i).pulledTo(this.onTrail(behind));
		}

		double length = 0.0;
		for (int point = 1; point < this.trail.size(); point++) {
			length += this.trail.get(point).distanceTo(this.trail.get(point - 1));
			if (length > behind + SPACING) {
				this.trail.subList(point + 1, this.trail.size()).clear();
				break;
			}
		}
	}

	private Vec3 onTrail(final double behind) {
		double left = behind;
		for (int point = 1; point < this.trail.size(); point++) {
			Vec3 from = this.trail.get(point - 1);
			Vec3 to = this.trail.get(point);
			double step = to.distanceTo(from);
			if (step >= left && step > 0.0) {
				return from.lerp(to, left / step);
			}

			left -= step;
		}

		return this.trail.getLast();
	}

	/** The way a cart faces: to the one before it. */
	private Vec3 ahead(final int index) {
		int front = Math.max(1, index);
		return this.carts.get(front - 1).position().subtract(this.carts.get(front).position()).multiply(1.0, 0.0, 1.0).normalize();
	}
}
