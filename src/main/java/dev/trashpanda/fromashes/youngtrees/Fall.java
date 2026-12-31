package dev.trashpanda.fromashes.youngtrees;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Where a tree comes to lie: away from who cut it. What is weak breaks under it, and what is strong stops it. It stays one tree: it leans on what stopped it,
 * or it cracks there and hangs over it.
 *
 * @param to     the way it falls
 * @param from   how it was before
 * @param hits   when something stops it
 * @param rests  where it stays. Only different from the last one if it cracks
 * @param breaks what it knocks down on its way
 * @param flat   whether it lies along whole blocks, on the ground
 */
record Fall(Direction to, Pose from, Pose hits, Pose rests, List<Cell> breaks, boolean flat) {
	/** It lies best as high as it stood, or a step lower or higher. */
	private static final int[] HEIGHTS = {0, -1, 1, -2};
	/** Its lower end begins this far from the foot, see {@link Part#FOOT}: there was the cut. */
	static final double BEGINS = 0.2;
	/** On top of the stump. */
	private static final double ON_STUMP_X = 0.6;
	private static final double ON_STUMP_Y = 0.375;
	private static final int DEEPEST = 24;
	/** Steeper than this it does not stay, if there is room beside it. */
	private static final float TOO_STEEP = 72.0F;
	private static final float HANGS = -88.0F;
	private static final double STEP = 0.5;
	private static final double SAMPLE = 1.0 / 16.0;
	private static final double SKIN = 0.03;
	/** So close to flat is flat. */
	private static final double LEVEL = 1.5;
	private static final double SHORTEST_END = 0.4;
	/** Whatever is thicker holds a broken end that lies on it. */
	private static final double THIN_WALL = 0.6;
	/** How far a bend may stand above a thin wall if the end behind it reaches the ground, and if it is too short for that. */
	private static final double HIGHEST_BEND = 0.5;
	private static final double LOW_BEND = 0.17;

	/** So many blocks out from the stump, and up from its foot. */
	record Cell(int out, int up) {
	}

	/** What a falling tree meets. */
	enum Thing {
		/** Air, and plants that lie flat under it. */
		FREE,
		/** Branches of other trees bend aside, but it cannot come to rest in them. */
		BENDS,
		/** A torch or a rope. It breaks, and holds nothing up. */
		LOOSE,
		/** It breaks, as long as the tree has weight left. */
		WEAK,
		STRONG
	}

	/** The land around the foot. */
	interface Ground {
		Thing at(Direction to, int out, int up);

		/** Whether something can lie on top of this. */
		boolean carries(Direction to, int out, int up);

		/** Whether what is there, if anything is, reaches this point. See {@link Pose} for how it is measured. */
		boolean fills(Direction to, double x, double y);
	}

	/** Falls from where it stood. */
	static Fall find(final Direction away, final List<Piece> tree, final Ground ground) {
		Fall straight = along(away, tree, Pose.STANDS, tree.size(), ground);
		if (straight != null && straight.hits.angle() < TOO_STEEP) {
			return straight;
		}

		// It strikes something high right beside it, and slides off it to the side.
		for (Direction side : new Direction[]{away.getClockWise(), away.getCounterClockWise()}) {
			Fall aside = along(side, tree, Pose.STANDS, tree.size(), ground);
			if (aside != null && aside.flat) {
				return aside;
			}
		}

		return straight == null ? new Fall(away, Pose.STANDS, Pose.STANDS, Pose.STANDS, List.of(), false) : straight;
	}

	/**
	 * That way, whatever stands there.
	 *
	 * @param force how many weak things it can break
	 * @return null where it finds no place at all
	 */
	static @Nullable Fall along(final Direction to, final List<Piece> tree, final Pose from, final int force, final Ground ground) {
		boolean stood = from.equals(Pose.STANDS);
		if (stood) {
			for (int up : HEIGHTS) {
				Fall flat = flat(to, tree, from, 1, up, force, ground);
				if (flat != null) {
					return flat;
				}
			}
		}

		double x = stood ? 1.0 : from.x();
		double y;
		if (stood && carries(ground, to, x + 0.1, 0.1)) {
			x = ON_STUMP_X;
			y = ON_STUMP_Y;
		} else {
			y = drop(to, x, stood ? ON_STUMP_Y : from.y() + 2 * SAMPLE, ground);
			if (Double.isNaN(y)) {
				return null;
			}

			if (!stood && !from.isCracked() && Math.abs(y - Math.round(y)) < SAMPLE) {
				Fall flat = flat(to, tree, from, (int) Math.max(0, Math.round(x)), (int) Math.round(y), force, ground);
				if (flat != null) {
					return flat;
				}
			}
		}

		return leaning(to, tree, from, x, y, force, ground);
	}

	private static boolean carries(final Ground ground, final Direction to, final double x, final double y) {
		return ground.at(to, Mth.floor(x), Mth.floor(y)).compareTo(Thing.WEAK) >= 0 && ground.fills(to, x, y);
	}

	/** How far its lower end falls. */
	private static double drop(final Direction to, final double x, final double from, final Ground ground) {
		for (double y = Math.round(from / SAMPLE) * SAMPLE; y > from - DEEPEST; y -= SAMPLE) {
			for (double out = 0.05; out < 0.3; out += 0.1) {
				if (carries(ground, to, x + out, y - SAMPLE / 2.0)) {
					return y;
				}
			}
		}

		return Double.NaN;
	}

	/** Whether it stays on these. A hole in the middle does no harm, and one piece may stick out at each end. */
	static boolean holds(final boolean[] carried) {
		int count = 0;
		int first = -1;
		int last = -1;
		for (int i = 0; i < carried.length; i++) {
			if (carried[i]) {
				count++;
				first = first < 0 ? i : first;
				last = i;
			}
		}

		return 2 * count >= carried.length && count > 0 && first <= 1 && last >= carried.length - 2;
	}

	/** On the ground, block by block. Null where that does not go. */
	private static @Nullable Fall flat(final Direction to, final List<Piece> tree, final Pose from, final int first, final int up, final int force, final Ground ground) {
		int length = tree.size();
		Set<Cell> breaks = new LinkedHashSet<>();
		int weak = 0;
		boolean[] carried = new boolean[length];
		for (int i = 0; i < length; i++) {
			int out = first + i;
			for (int at = Math.max(up, reach(from, length, i)); at >= up; at--) {
				Thing thing = ground.at(to, out, at);
				if (thing == Thing.STRONG || thing == Thing.BENDS && at == up || thing == Thing.WEAK && ++weak > force) {
					return null;
				}

				if (thing == Thing.WEAK || thing == Thing.LOOSE) {
					breaks.add(new Cell(out, at));
				}
			}

			carried[i] = ground.carries(to, out, up - 1);
		}

		Pose rests = new Pose(first, up, 0.0F, Pose.WHOLE, 0.0F);
		// Beside a higher place its foot stays down.
		return holds(carried) && (carried[0] || up <= 0) ? new Fall(to, from, rests, rests, List.copyOf(breaks), true) : null;
	}

	/** How high the tree reaches above this piece's place while it tips over. */
	private static int reach(final Pose from, final int length, final int piece) {
		return from.equals(Pose.STANDS) ? Mth.floor(Math.sqrt(length * length - (piece + 1.0) * (piece + 1.0))) : Mth.floor(from.y(piece + 0.5, SKIN));
	}

	/** What is broken so far, and how much more it can break. */
	private static final class Force {
		private final Set<Cell> breaks = new LinkedHashSet<>();
		private int left;

		private Force(final int left) {
			this.left = left;
		}

		/** Whether something there holds it. */
		private boolean stops(final Direction to, final double x, final double y, final Ground ground) {
			Cell cell = new Cell(Mth.floor(x), Mth.floor(y));
			Thing thing = ground.at(to, cell.out, cell.up);
			if (thing == Thing.FREE || thing == Thing.BENDS || this.breaks.contains(cell) || !ground.fills(to, x, y)) {
				return false;
			}

			if (thing == Thing.LOOSE || thing == Thing.WEAK && this.left > 0) {
				this.breaks.add(cell);
				this.left -= thing == Thing.WEAK ? 1 : 0;
				return false;
			}

			return true;
		}
	}

	/**
	 * Something turned down until it touches.
	 *
	 * @param touches how far out that is. Zero: it touches nothing
	 */
	private record Turn(double angle, double touches) {
	}

	private static @Nullable Turn turn(final Direction to, final double x, final double y, final double begins, final double length, final double from, final Force force, final Ground ground) {
		double angle = from;
		// Where it is may be taken by now. Then it goes up until it is free.
		Force none = new Force(0);
		while (touches(to, x, y, begins, length, angle, none, ground) > 0.0 && touches(to, x, y, begins, length, angle, force, ground) > 0.0) {
			angle += STEP;
			if (angle > 90.0) {
				return null;
			}
		}

		while (angle > HANGS) {
			double touches = touches(to, x, y, begins, length, angle - STEP, force, ground);
			if (touches > 0.0) {
				return new Turn(angle, touches);
			}

			angle -= STEP;
		}

		return new Turn(angle, 0.0);
	}

	private static double touches(final Direction to, final double x, final double y, final double begins, final double length, final double angle, final Force force, final Ground ground) {
		double cos = Math.cos(Math.toRadians(angle));
		double sin = Math.sin(Math.toRadians(angle));
		double touches = 0.0;
		for (double along = begins; along <= length; along += SAMPLE) {
			if (force.stops(to, x + along * cos - SKIN * sin, y + along * sin + SKIN * cos, ground)) {
				touches = along;
			}
		}

		return touches;
	}

	private static @Nullable Fall leaning(final Direction to, final List<Piece> tree, final Pose from, final double x, final double y, final int strength, final Ground ground) {
		int length = tree.size();
		Force force = new Force(strength);
		double first = from.isCracked() ? from.crack() : length;
		double begins = Math.min(BEGINS, first / 2.0);
		Turn falls = turn(to, x, y, begins, first, Math.min(90.0, from.angle() + 4.0 * STEP), force, ground);
		if (falls == null) {
			return null;
		}

		double angle = Math.abs(falls.angle) < LEVEL ? 0.0 : falls.angle;
		Pose hits = new Pose((float) x, (float) y, (float) angle, Pose.WHOLE, 0.0F);
		Force none = new Force(0);
		none.breaks.addAll(force.breaks);
		Pose rests = hits;
		if (from.isCracked()) {
			rests = hangs(to, tree, hits, from.crack(), Math.min(90.0, from.angle() + from.bent() + 4.0 * STEP), none, ground).pose;
			hits = rests;
		} else if (cracks(tree, from.angle(), angle, falls.touches)) {
			rests = cracked(to, tree, hits, falls.touches + SAMPLE + SKIN / 2.0, none, ground);
		}

		force.breaks.addAll(none.breaks);
		return new Fall(to, from, hits, rests, List.copyOf(force.breaks), false);
	}

	/**
	 * How fast it is there, times what is still behind it, against how thick it is. A stiff tree that tips over turns at sqrt(3 g / length * how far its top came down).
	 *
	 * @param touches how far from its lower end it is stopped
	 */
	static boolean cracks(final List<Piece> tree, final double from, final double angle, final double touches) {
		if (touches < BEGINS || touches > tree.size() - SHORTEST_END) {
			return false;
		}

		double speed = touches * Math.sqrt(Math.max(0.0, 3.0 * (Math.sin(Math.toRadians(from)) - Math.sin(Math.toRadians(angle))) / tree.size()));
		// Flat on the ground all of it is stopped at once, and little of the swing is left for the rest.
		double blow = speed * (angle == 0.0 ? 0.5 : 1.0);
		double thick = tree.get((int) touches).part().width() / 2.0;
		double behind = moment(tree, touches, touches, tree.size());
		double tough = Labour.TOUGH * thick * thick * thick;
		// Even without any swing it does not hold everything that hangs over an edge.
		return blow * behind > tough || behind > 2.0 * tough;
	}

	/** The pull of a part of the tree around one point. */
	private static double moment(final List<Piece> tree, final double around, final double from, final double to) {
		double moment = 0.0;
		for (int i = 0; i < tree.size(); i++) {
			double low = Math.max(from, i);
			double high = Math.min(to, i + 1.0);
			if (high > low) {
				moment += tree.get(i).weight() * (high - low) * ((low + high) / 2.0 - around);
			}
		}

		return moment;
	}

	private record Hangs(Pose pose, double touches) {
	}

	/** The part behind a crack turns down on it until it lies on something. It has lost its swing, so even a roof of straw holds it. */
	private static Hangs hangs(final Direction to, final List<Piece> tree, final Pose first, final double crack, final double from, final Force force, final Ground ground) {
		Turn turn = turn(to, first.x(crack, 0.0), first.y(crack, 0.0), 2.0 * SAMPLE, tree.size() - crack, from, force, ground);
		double angle = turn == null ? first.angle() : Math.abs(turn.angle) < LEVEL ? 0.0 : turn.angle;
		return new Hangs(new Pose(first.x(), first.y(), first.angle(), (float) crack, (float) (angle - first.angle())), turn == null ? 0.0 : turn.touches);
	}

	private static Pose cracked(final Direction to, final List<Piece> tree, final Pose hits, final double at, final Force force, final Ground ground) {
		Hangs near = hangs(to, tree, hits, at, hits.angle(), force, ground);
		double edge = at + near.touches;
		double pulls = moment(tree, edge, at, tree.size());
		double held = 0.0;
		for (int i = 0; i < tree.size(); i++) {
			held += tree.get(i).weight() * Math.clamp(at - i, 0.0, 1.0);
		}

		double wide = near.touches * Math.cos(Math.toRadians(near.pose.angle(tree.size())));
		if (near.touches == 0.0 || wide > THIN_WALL && pulls <= held * near.touches) {
			return near.pose;
		}

		// A thin wall holds only the bend. It sits so low on the wall that both sides touch it, and only as high above it as the end behind it needs to reach the ground.
		Pose lowest = near.pose;
		double steep = Math.sin(Math.toRadians(hits.angle()));
		for (double up = 0.0; up <= HIGHEST_BEND; up += SAMPLE / 4.0) {
			double bend = at + up / Math.max(steep, 0.1);
			if (bend > tree.size() - SHORTEST_END) {
				break;
			}

			Hangs hangs = hangs(to, tree, hits, bend, hits.angle(), force, ground);
			if (bend + hangs.touches > tree.size() - 2.0 * SAMPLE) {
				return hangs.pose;
			}

			if (up <= LOW_BEND) {
				lowest = hangs.pose;
			}
		}

		return lowest;
	}
}
