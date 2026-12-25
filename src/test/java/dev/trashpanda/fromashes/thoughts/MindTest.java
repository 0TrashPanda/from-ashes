package dev.trashpanda.fromashes.thoughts;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jspecify.annotations.Nullable;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MindTest {
	private final Mind<String, String> mind = new Mind<>();

	@BeforeEach
	void arrive() {
		this.mind.pass(Mind.ARRIVING, Mind.Mood.CALM);
	}

	@Test
	void aThoughtComesAMomentLater() {
		this.mind.notice("cord", "home", false);
		assertNull(this.next());
		this.mind.pass(Mind.SETTLES, Mind.Mood.CALM);
		assertEquals("cord", this.next());
		assertNull(this.next());
	}

	@Test
	void theNewestComesFirstAndTheRestWaits() {
		this.mind.notice("stone", "home", false);
		this.mind.pass(10, Mind.Mood.CALM);
		this.mind.notice("cord", "home", false);
		this.mind.pass(Mind.SETTLES, Mind.Mood.CALM);
		assertEquals("cord", this.next());
		this.mind.thought();
		this.mind.pass(Mind.QUIET - 1, Mind.Mood.CALM);
		assertNull(this.next());
		this.mind.pass(1, Mind.Mood.CALM);
		assertEquals("stone", this.next());
	}

	@Test
	void seeingItAgainDoesNotPutItOff() {
		for (int i = 0; i < 3; i++) {
			this.mind.notice("tree", "home", false);
			this.mind.pass(Mind.SETTLES / 3, Mind.Mood.CALM);
		}

		assertEquals("tree", this.next());
	}

	@Test
	void dangerHoldsItBackWithoutForgetting() {
		this.mind.notice("herbs", "home", false);
		this.mind.pass(10 * Mind.FORGETS, Mind.Mood.BUSY);
		this.mind.pass(Mind.SETTLES, Mind.Mood.CALM);
		assertNull(this.next(), "no breather after the danger");
		this.mind.pass(Mind.BREATHER, Mind.Mood.CALM);
		assertEquals("herbs", this.next());
	}

	@Test
	void whatIsLongPastIsDropped() {
		this.mind.notice("berry", "home", false);
		this.mind.pass(Mind.FORGETS + 1, Mind.Mood.CALM);
		assertTrue(this.mind.isEmpty());
	}

	@Test
	void whatIsUrgentComesFirstAndSooner() {
		this.mind.notice("stone", "home", false);
		this.mind.pass(Mind.SETTLES, Mind.Mood.CALM);
		assertEquals("stone", this.next());
		this.mind.thought();
		this.mind.notice("thirsty", "home", true);
		this.mind.notice("cord", "home", false);
		this.mind.pass(Mind.SOON - 1, Mind.Mood.CALM);
		assertNull(this.next(), "the last one cannot be read yet");
		this.mind.pass(1, Mind.Mood.CALM);
		assertEquals("thirsty", this.next());
		this.mind.thought();
		this.mind.pass(Mind.QUIET, Mind.Mood.CALM);
		assertEquals("cord", this.next());
	}

	@Test
	void whoIsWorriedThinksOfNothingElse() {
		this.mind.notice("cord", "home", false);
		this.mind.notice("bleeding", "home", true);
		this.mind.pass(Mind.SETTLES, Mind.Mood.WORRIED);
		assertEquals("bleeding", this.next());
		this.mind.thought();
		this.mind.pass(2 * Mind.QUIET, Mind.Mood.WORRIED);
		assertNull(this.next());
		this.mind.pass(Mind.QUIET, Mind.Mood.CALM);
		assertEquals("cord", this.next());
	}

	@Test
	void whatNoLongerFitsIsSkippedAndCanComeBack() {
		this.mind.notice("willow", "river", false);
		this.mind.pass(10, Mind.Mood.CALM);
		this.mind.notice("wolves", "hill", false);
		this.mind.pass(Mind.SETTLES, Mind.Mood.CALM);
		assertEquals("willow", this.mind.next((thought, where, ago) -> {
			assertEquals(thought.equals("willow") ? Mind.SETTLES + 10 : Mind.SETTLES, ago);
			return where.equals("river");
		}));
		assertTrue(this.mind.isEmpty());
		this.mind.notice("wolves", "river", false);
		assertEquals(Set.of("wolves"), this.mind.waiting());
	}

	private @Nullable String next() {
		return this.mind.next((thought, where, ago) -> true);
	}
}
