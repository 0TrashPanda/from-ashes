package dev.trashpanda.fromashes.youngtrees;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntUnaryOperator;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FallTest {
	private static final int TALL = 4;
	private static final Direction AWAY = Direction.NORTH;

	/** Flat land, with things on it. All but the stump fill their block. */
	private static final class Land implements Fall.Ground {
		private final Map<Direction, Map<Fall.Cell, Fall.Thing>> things = new HashMap<>();
		private final int floor;
		/** Walls of poles are half a block thick. */
		private boolean thin;

		private Land(final int floor) {
			this.floor = floor;
		}

		private static Land of(final IntUnaryOperator height) {
			Land land = new Land(0);
			for (int out = 1; out < 20; out++) {
				int high = height.applyAsInt(out);
				for (int up = high; up < 0; up++) {
					land.with(AWAY, out, up, Fall.Thing.FREE);
				}

				land.wall(AWAY, out, high);
			}

			return land;
		}

		private boolean isIn(final double x, final double y) {
			return this.at(AWAY, Mth.floor(x), Mth.floor(y)) == Fall.Thing.STRONG && this.fills(AWAY, x, y);
		}

		private Land with(final Direction to, final int out, final int up, final Fall.Thing thing) {
			this.things.computeIfAbsent(to, side -> new HashMap<>()).put(new Fall.Cell(out, up), thing);
			return this;
		}

		private Land wall(final Direction to, final int out, final int high) {
			for (int up = 0; up < high; up++) {
				this.with(to, out, up, Fall.Thing.STRONG);
			}

			return this;
		}

		@Override
		public Fall.Thing at(final Direction to, final int out, final int up) {
			if (out == 0 && up == 0) {
				return Fall.Thing.STRONG;
			}

			return this.things.getOrDefault(to, Map.of()).getOrDefault(new Fall.Cell(out, up), out > 0 && up < this.floor || out <= 0 && up < 0 ? Fall.Thing.STRONG : Fall.Thing.FREE);
		}

		@Override
		public boolean carries(final Direction to, final int out, final int up) {
			return this.at(to, out, up).compareTo(Fall.Thing.WEAK) >= 0 && !(this.thin && up >= 0 && out > 0);
		}

		@Override
		public boolean fills(final Direction to, final double x, final double y) {
			// The stump is no whole block.
			if (this.thin && y > 0.0 && x > 1.0) {
				return this.at(to, Mth.floor(x), Mth.floor(y)) == Fall.Thing.STRONG && Mth.frac(x) >= 0.25 && Mth.frac(x) <= 0.75;
			}

			return Mth.floor(x) == 0 && Mth.floor(y) == 0 ? Math.abs(x - 0.5) < 3.0 / 16.0 && y < 6.0 / 16.0 : this.at(to, Mth.floor(x), Mth.floor(y)).compareTo(Fall.Thing.LOOSE) >= 0;
		}
	}

	private static Fall find(final int length, final Land land) {
		return Fall.find(AWAY, Piece.tree(length), land);
	}

	private static Fall find(final Land land) {
		return find(TALL, land);
	}

	/** It never lies in something, and always on something. */
	private static void restsOn(final Fall fall, final int length, final Land land) {
		Pose pose = fall.rests();
		boolean near = false;
		for (double along = Fall.BEGINS; along < length; along += 0.05) {
			for (double up : new double[]{0.06, 0.15}) {
				double x = pose.x(along, up);
				double y = pose.y(along, up);
				Fall.Cell cell = new Fall.Cell(Mth.floor(x), Mth.floor(y));
				assertTrue(cell.out() == 0 || fall.breaks().contains(cell) || !land.carries(fall.to(), cell.out(), cell.up()), "it goes through " + cell + " as " + pose);
			}

			near |= along > 1.0 && land.carries(fall.to(), Mth.floor(pose.x(along, -0.12)), Mth.floor(pose.y(along, -0.12)));
		}

		assertTrue(near, "it hangs in the air as " + pose);
	}

	@Test
	void itFallsAwayAndLiesFlat() {
		for (int step : new int[]{0, -1, 1}) {
			Fall fall = find(new Land(step));
			assertTrue(fall.flat());
			assertEquals(AWAY, fall.to());
			assertEquals(new Pose(1.0F, step, 0.0F, Pose.WHOLE, 0.0F), fall.rests());
			assertEquals(List.of(), fall.breaks());
		}
	}

	@Test
	void weakThingsBreakAndDoNotStopIt() {
		Fall fall = find(new Land(0).with(AWAY, 2, 0, Fall.Thing.WEAK).with(AWAY, 3, 0, Fall.Thing.LOOSE).with(AWAY, 4, 0, Fall.Thing.WEAK));
		assertTrue(fall.flat());
		assertEquals(List.of(new Fall.Cell(2, 0), new Fall.Cell(3, 0), new Fall.Cell(4, 0)), fall.breaks());
	}

	@Test
	void aHighWallTurnsItAside() {
		assertEquals(Direction.EAST, find(new Land(0).wall(AWAY, 1, 5)).to());
		assertEquals(Direction.WEST, find(new Land(0).wall(AWAY, 1, 5).wall(Direction.EAST, 3, 5)).to());
	}

	/** Its top strikes the wall, with nothing behind it that could break it. */
	@Test
	void itLeansOnAHighWall() {
		Land land = new Land(0).wall(AWAY, 3, 5);
		Fall fall = find(land);
		assertEquals(AWAY, fall.to());
		assertFalse(fall.rests().isCracked());
		assertTrue(fall.rests().angle() > 50.0F && fall.rests().angle() < 65.0F, "it leans at " + fall.rests());
		restsOn(fall, TALL, land);
	}

	@Test
	void aShortOneLeansOnALowWall() {
		Land land = new Land(0).wall(AWAY, 3, 2);
		Fall fall = find(3, land);
		assertFalse(fall.rests().isCracked(), "it cracked: " + fall.rests());
		assertEquals(48.0F, fall.rests().angle(), 5.0F);
		restsOn(fall, 3, land);
	}

	@Test
	void aTallOneCracksOverALowWall() {
		Land land = new Land(0).wall(AWAY, 2, 1);
		Fall fall = find(land);
		assertTrue(fall.rests().isCracked(), "it does not crack: " + fall.rests());
		assertFalse(fall.hits().isCracked(), "it cracks before it strikes");
		assertTrue(fall.rests().bent() < -20.0F, "it does not hang: " + fall.rests());
		restsOn(fall, TALL, land);
	}

	@Test
	void itCracksOverALedge() {
		Land land = new Land(0);
		for (int out = 3; out < 9; out++) {
			for (int up = -1; up >= -4; up--) {
				land.with(AWAY, out, up, Fall.Thing.FREE);
			}
		}

		Fall fall = find(5, land);
		assertTrue(fall.rests().isCracked(), "it does not crack: " + fall.rests());
		assertEquals(0.0F, fall.rests().angle());
		assertEquals(2.0F, fall.rests().crack(), 0.2F);
		restsOn(fall, 5, land);
	}

	/** Every shape of land that a tree may fall on, by how high the ground is so many blocks out. */
	private static Map<String, Land> lands() {
		Map<String, Land> lands = new TreeMap<>();
		for (int out = 1; out <= 5; out++) {
			int from = out;
			for (int high = 1; high <= 3; high++) {
				int up = high;
				Land thin = Land.of(x -> x == from ? up : 0);
				thin.thin = true;
				lands.put("a thin wall " + high + " high at " + out, thin);
				lands.put("a thick wall " + high + " high at " + out, Land.of(x -> x == from ? up : 0));
				lands.put("a step up of " + high + " at " + out, Land.of(x -> x >= from ? up : 0));
				lands.put("a hill " + high + " high at " + out, Land.of(x -> Math.max(0, up - Math.abs(x - from - up))));
				lands.put("a flat hill " + high + " high at " + out, Land.of(x -> Math.max(0, up - Math.max(0, Math.abs(x - from - up) - 1))));
				lands.put("a ditch " + high + " deep at " + out, Land.of(x -> x >= from && x < from + up ? -up : 0));
				lands.put("a wide ditch " + high + " deep at " + out, Land.of(x -> x >= from && x < from + 2 + up ? -up : 0));
				lands.put("a dip " + high + " deep at " + out, Land.of(x -> Math.min(0, Math.abs(x - from - up) - up)));
			}

			for (int deep : new int[]{2, 3, 4, 6, 12, 30}) {
				lands.put("a cliff " + deep + " deep at " + out, Land.of(x -> x >= from ? -deep : 0));
			}

			for (int wide = 1; wide <= 3; wide++) {
				int every = wide;
				lands.put("down by 1 in " + wide + " at " + out, Land.of(x -> x < from ? 0 : -1 - (x - from) / every));
				lands.put("up by 1 in " + wide + " at " + out, Land.of(x -> x < from ? 0 : 1 + (x - from) / every));
			}

			lands.put("down by 2 at " + out, Land.of(x -> x < from ? 0 : -2 * (1 + x - from)));
			lands.put("up by 2 at " + out, Land.of(x -> x < from ? 0 : 2 * (1 + x - from)));
		}

		return lands;
	}

	/** Neither part goes through anything, the first lies on something, and the end behind a crack lies on something too or hangs down. */
	@Test
	void itFitsEveryLand() {
		List<String> wrong = new ArrayList<>();
		lands().forEach((name, land) -> {
			for (int length = 2; length <= 6; length++) {
				List<Piece> tree = Piece.tree(length);
				Fall fall = Fall.along(AWAY, tree, Pose.STANDS, length, land);
				if (fall == null) {
					wrong.add(length + " long over " + name + ": no place");
					continue;
				}

				String what = length + " long over " + name + ": " + fall.rests();
				String odd = odd(tree, fall.rests(), land);
				if (odd != null) {
					wrong.add(what + " " + odd);
				}

				Fall again = Fall.along(AWAY, tree, fall.rests(), 0, land);
				if (!fall.flat() && (again == null || Math.abs(fall.rests().angle() - again.rests().angle()) > 2.0F || Math.abs(fall.rests().angle(length) - again.rests().angle(length)) > 3.0F
					|| Math.abs(fall.rests().y() - again.rests().y()) > 0.1F)) {
					wrong.add(what + " does not stay but becomes " + (again == null ? null : again.rests()));
				}
			}
		});
		assertEquals(List.of(), wrong, wrong.size() + " wrong:\n" + String.join("\n", wrong));
	}

	/** What is wrong with how it lies, or null. */
	private static @Nullable String odd(final List<Piece> tree, final Pose pose, final Land land) {
		double first = -1.0;
		double last = -1.0;
		for (double along = Fall.BEGINS; along <= tree.size() - 0.05; along += 0.02) {
			double middle = tree.get(Math.min(tree.size() - 1, (int) along)).radius();
			for (double up : new double[]{0.08, middle, 2.0 * middle - 0.05}) {
				double x = pose.x(along, up);
				double y = pose.y(along, up);
				if (x >= 1.0 && land.isIn(x, y)) {
					return "goes into the land at " + x + " " + y;
				}
			}

			if (land.isIn(pose.x(along, -0.07), pose.y(along, -0.07)) || along + 0.08 > tree.size() && Stream.of(0.0, middle, 2.0 * middle).anyMatch(up -> land.isIn(pose.x(tree.size() + 0.07, up - 0.1), pose.y(tree.size() + 0.07, up - 0.1)))) {
				first = first < 0.0 ? along : first;
				last = along;
			}
		}

		if (first < 0.0) {
			return "hangs in the air";
		}

		double weight = 0.0;
		double pull = 0.0;
		double from = pose.isCracked() ? pose.crack() : 0.0;
		for (double along = from; along < tree.size(); along += 0.01) {
			double heavy = tree.get((int) along).weight();
			weight += heavy;
			pull += along * heavy;
		}

		boolean wide = pose.isCracked() && (last - pose.crack()) * Math.cos(Math.toRadians(pose.angle(tree.size()))) > 0.55;
		return last < pull / weight - 0.1 && pose.angle(tree.size()) > Fall.DRAPED + 1.0 && !wide ? "sticks out at " + pose.angle(tree.size()) : null;
	}

	/** Without a swing, and with most of it on this side. */
	@Test
	void strengthDecides() {
		assertFalse(Fall.cracks(Piece.tree(TALL), 45.0, 40.0, 2.5));
		assertTrue(Fall.cracks(Piece.tree(TALL), 90.0, 40.0, 1.5));
		// Without its crown there is less behind it.
		List<Piece> bare = Piece.tree(3).stream().map(piece -> new Piece(piece.part(), Trim.BARE)).toList();
		assertFalse(Fall.cracks(bare, 90.0, 45.0, 1.4));
	}

	/** Thatch on walls: the trunk lies in the hole that it broke, and the walls stay. */
	@Test
	void aRoofBreaksWhereItIsStruck() {
		Land hut = new Land(0).wall(AWAY, 2, 2);
		for (int out = 2; out < 8; out++) {
			hut.with(AWAY, out, 2, Fall.Thing.WEAK);
		}

		Fall fall = find(hut);
		assertEquals(AWAY, fall.to());
		assertTrue(!fall.breaks().isEmpty() && fall.breaks().size() <= 3, "it broke " + fall.breaks());
		assertTrue(fall.rests().y(TALL, 0.0) > 1.9, "it is not on the roof: " + fall.rests());
		restsOn(fall, TALL, hut);
	}

	@Test
	void oneTreeNeverBreaksAWholeHut() {
		Land heap = new Land(0);
		for (int out = 1; out <= TALL; out++) {
			for (int up = 0; up <= TALL; up++) {
				heap.with(AWAY, out, up, Fall.Thing.WEAK);
			}
		}

		assertTrue(find(heap).breaks().size() <= TALL);
	}

	/** Looking at it again changes nothing, and without the wall it lies on the ground. */
	@Test
	void itStaysUntilTheWallIsGone() {
		for (int length = 2; length <= 5; length++) {
			for (int out = 1; out <= 4; out++) {
				for (int high = 1; high <= 3; high++) {
					Land land = new Land(0).wall(AWAY, out, high);
					Fall fall = Fall.along(AWAY, Piece.tree(length), Pose.STANDS, length, land);
					assertNotNull(fall);
					String what = length + " long over " + high + " at " + out + ": " + fall.rests();
					Fall again = Fall.along(AWAY, Piece.tree(length), fall.rests(), 0, land);
					assertNotNull(again, what);
					assertEquals(fall.rests().angle(), again.rests().angle(), 2.0F, what + " became " + again.rests());
					assertEquals(fall.rests().angle(length), again.rests().angle(length), 3.0F, what + " became " + again.rests());
					Fall down = Fall.along(AWAY, Piece.tree(length), fall.rests(), 0, new Land(0));
					assertNotNull(down, what);
					// Its foot may still be on the stump.
					assertTrue(down.rests().y() < 0.4F, what);
					assertEquals(0.0F, down.rests().angle(), 35.0F, what + " became " + down.rests());
					assertEquals(0.0, down.rests().y(length, 0.0), 0.25, what + " became " + down.rests());
				}
			}
		}
	}
}
