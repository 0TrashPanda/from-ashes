package dev.trashpanda.fromashes.core;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TossTest {
	private static final Vec3 CHEST = new Vec3(0.5, 65.2, 0.5);
	/** Out of a crown, from beside the player, and from under someone who sits in the tree. */
	private static final List<Vec3> PLACES = List.of(new Vec3(1.5, 68.5, 2.5), new Vec3(4.5, 65.0, 0.5), new Vec3(-1.0, 62.0, -2.0), new Vec3(0.5, 69.0, 0.5));

	@Test
	void itReachesWhoeverPickedIt() {
		for (Vec3 from : PLACES) {
			Vec3 at = from;
			Vec3 speed = Toss.speed(from, CHEST);
			for (int tick = 0; tick < Toss.TICKS; tick++) {
				speed = speed.add(0.0, -Toss.FALLS, 0.0);
				at = at.add(speed);
				speed = speed.scale(Toss.KEEPS);
			}

			assertEquals(0.0, at.distanceTo(CHEST), 1.0E-6, "from " + from);
		}
	}

	/** Under the line of sight there may be more leaves. */
	@Test
	void itNeverComesUnderTheLineOfSight() {
		Vec3 from = PLACES.getFirst();
		Vec3 at = from;
		Vec3 speed = Toss.speed(from, CHEST);
		for (int tick = 1; tick < Toss.TICKS; tick++) {
			speed = speed.add(0.0, -Toss.FALLS, 0.0);
			at = at.add(speed);
			speed = speed.scale(Toss.KEEPS);
			double along = (at.x - from.x) / (CHEST.x - from.x);
			double line = from.y + along * (CHEST.y - from.y);
			assertTrue(at.y >= line - 1.0E-6 && at.y < line + 1.0, "at " + at + " in tick " + tick);
		}
	}
}
