package dev.trashpanda.fromashes.youngtrees;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FallTest {
	private static final int TALL = 4;
	private static final Direction AWAY = Direction.NORTH;

	/** Flat land, with things on it. */
	private static final class Land implements Fall.Ground {
		private final Map<Direction, Map<Fall.Cell, Fall.Thing>> things = new HashMap<>();
		private final int floor;

		private Land(final int floor) {
			this.floor = floor;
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
			return up < this.floor ? Fall.Thing.STRONG : this.things.getOrDefault(to, Map.of()).getOrDefault(new Fall.Cell(out, up), Fall.Thing.FREE);
		}

		@Override
		public boolean carries(final Direction to, final int out, final int up) {
			return this.at(to, out, up).compareTo(Fall.Thing.WEAK) >= 0;
		}

		@Override
		public boolean goesOn(final Direction to, final int out, final int up) {
			return this.carries(to, out + 1, up) || this.carries(to, out - 1, up);
		}
	}

	private static Fall find(final Land land) {
		return Fall.find(AWAY, TALL, TALL, land);
	}

	@Test
	void itFallsAwayAndLiesFlat() {
		for (int step : new int[]{0, -1, 1}) {
			assertEquals(new Fall(AWAY, List.of(step, step, step, step), List.of(), 1.0F), find(new Land(step)));
		}
	}

	@Test
	void weakThingsBreakAndDoNotStopIt() {
		Fall fall = find(new Land(0).with(AWAY, 2, 0, Fall.Thing.WEAK).with(AWAY, 4, 0, Fall.Thing.WEAK));
		assertEquals(List.of(0, 0, 0, 0), fall.rests());
		assertEquals(List.of(new Fall.Cell(2, 0), new Fall.Cell(4, 0)), fall.breaks());
	}

	@Test
	void aHighWallTurnsItAside() {
		assertEquals(Direction.EAST, find(new Land(0).wall(AWAY, 2, 5)).to());
		assertEquals(Direction.WEST, find(new Land(0).wall(AWAY, 2, 5).wall(Direction.EAST, 3, 5)).to());
	}

	/** Shorter, and never through the wall. */
	@Test
	void aWallFurtherAwayStopsIt() {
		Fall fall = find(new Land(0).wall(AWAY, 3, 5));
		assertEquals(AWAY, fall.to());
		assertEquals(List.of(0, 0, Fall.OFF, Fall.OFF), fall.rests());
		assertEquals(List.of(), fall.breaks());
		assertTrue(fall.angle() < 0.6F, "it goes through the wall at " + fall.angle());
	}

	@Test
	void itBreaksOverALowWall() {
		Fall fall = find(new Land(0).wall(AWAY, 3, 1));
		assertEquals(List.of(0, 0, 1, 0), fall.rests());
	}

	/** Thatch on walls: the trunk lies in the hole that it broke, and the walls stay. */
	@Test
	void aRoofBreaksWhereItIsStruck() {
		Land hut = new Land(0).wall(AWAY, 3, 2);
		for (int out = 2; out < 8; out++) {
			hut.with(AWAY, out, 2, Fall.Thing.WEAK);
		}

		Fall fall = find(hut);
		assertEquals(AWAY, fall.to());
		assertEquals(2, fall.rests().get(2));
		assertEquals(2, fall.rests().get(3));
		assertTrue(!fall.breaks().isEmpty() && fall.breaks().size() <= 3, "it broke " + fall.breaks());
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
}
