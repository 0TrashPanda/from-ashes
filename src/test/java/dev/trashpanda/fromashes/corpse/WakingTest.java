package dev.trashpanda.fromashes.corpse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WakingTest {
	@Test
	void dyingAgainSoonMakesYouWeaker() {
		Weakness first = Weakness.NONE.afterDeath(1_000L);
		Weakness second = first.afterDeath(5_000L);
		assertEquals(10, first.reserves());
		assertTrue(second.reserves() < first.reserves() && second.health() < first.health());
		Weakness worst = second.afterDeath(6_000L).afterDeath(7_000L).afterDeath(8_000L);
		assertEquals(6, worst.reserves());
		assertEquals(6, worst.health());
		assertEquals(1, worst.afterDeath(40_000L).deaths());
	}

	@Test
	void bearingsAreWhereYouWouldLook() {
		assertEquals(new Bearing(50, "north"), Bearing.of(0, -52));
		assertEquals(new Bearing(50, "south"), Bearing.of(0, 48));
		assertEquals(new Bearing(350, "east"), Bearing.of(340, 20));
		assertEquals(new Bearing(80, "west"), Bearing.of(-80, 0));
		assertEquals(new Bearing(1_400, "north_east"), Bearing.of(1_000, -1_000));
		assertEquals(new Bearing(1_400, "south_west"), Bearing.of(-1_000, 1_000));
	}

	@Test
	void theBoxCoversTheWholeBody() {
		for (var head : net.minecraft.core.Direction.Plane.HORIZONTAL) {
			var middle = new net.minecraft.world.phys.Vec3(5.5, 60.0, 5.5);
			var box = Resting.box(Resting.feet(middle, head), Resting.yaw(head));
			assertEquals(middle.x, box.getCenter().x, 1.0E-6);
			assertEquals(middle.z, box.getCenter().z, 1.0E-6);
			assertEquals(1.8, Math.max(box.getXsize(), box.getZsize()), 1.0E-6);
			assertEquals(0.6, Math.min(box.getXsize(), box.getZsize()), 1.0E-6);
		}
	}
}
