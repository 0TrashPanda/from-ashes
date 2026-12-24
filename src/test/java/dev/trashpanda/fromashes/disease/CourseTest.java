package dev.trashpanda.fromashes.disease;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourseTest {
	private static Course pass(Course course, final int seconds, final float warmth, final float wetness) {
		for (int i = 0; i < seconds; i++) {
			course = course.after(course.clock() + 20, warmth, wetness);
		}

		return course;
	}

	@Test
	void shiveringLongEnoughMakesIll() {
		Course fresh = new Course(0, 0, 0L);
		assertTrue(pass(fresh, 170, -0.7F, 0.0F).exposure() < Course.CATCHES_CHILL);
		assertEquals(Course.CATCHES_CHILL, pass(fresh, 180, -0.7F, 0.0F).exposure());
		assertEquals(Course.CATCHES_CHILL, pass(fresh, 90, -0.7F, 1.0F).exposure());
		assertEquals(0, pass(fresh, 600, -0.3F, 1.0F).exposure());
		// Warming up in time saves you.
		assertEquals(0, pass(pass(fresh, 100, -0.7F, 0.0F), 100, 0.0F, 0.0F).exposure());
	}

	@Test
	void aSeasonWithoutFreshFoodGivesScurvy() {
		Course course = new Course(0, 0, 0L);
		for (int half = 0; half < 23; half++) {
			course = course.after(course.clock() + Course.DAY / 2, 0.0F, 0.0F);
		}

		assertEquals(-1, course.scurvy());
		course = course.after(course.clock() + Course.DAY / 2, 0.0F, 0.0F);
		assertEquals(0, course.scurvy());
		assertEquals(-1, course.ateFresh().scurvy());
		for (int half = 0; half < 40; half++) {
			course = course.after(course.clock() + Course.DAY / 2, 0.0F, 0.0F);
		}

		assertEquals(1, course.scurvy());
		assertEquals(-1, course.ateFresh().ateFresh().scurvy());
	}

	@Test
	void aClockThatWasSetBackChangesLittle() {
		Course course = new Course(0, 500, 90_000L).after(10L, 0.0F, 0.0F);
		assertEquals(500, course.stale());
		assertEquals(10L, course.clock());
	}
}
