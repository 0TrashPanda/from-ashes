package dev.trashpanda.fromashes.thoughts;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MindTest {
	private final Mind<String> mind = new Mind<>();

	@BeforeEach
	void arrive() {
		this.mind.pass(Mind.ARRIVING, true);
	}

	@Test
	void aThoughtComesAMomentLater() {
		this.mind.notice("cord");
		assertNull(this.mind.next());
		this.mind.pass(Mind.SETTLES, true);
		assertEquals("cord", this.mind.next());
		assertNull(this.mind.next());
	}

	@Test
	void theNewestComesFirstAndTheRestWaits() {
		this.mind.notice("stone");
		this.mind.pass(10, true);
		this.mind.notice("cord");
		this.mind.pass(Mind.SETTLES, true);
		assertEquals("cord", this.mind.next());
		this.mind.thought();
		this.mind.pass(Mind.QUIET - 1, true);
		assertNull(this.mind.next());
		this.mind.pass(1, true);
		assertEquals("stone", this.mind.next());
	}

	@Test
	void seeingItAgainDoesNotPutItOff() {
		for (int i = 0; i < 3; i++) {
			this.mind.notice("tree");
			this.mind.pass(Mind.SETTLES / 3, true);
		}

		assertEquals("tree", this.mind.next());
	}

	@Test
	void dangerHoldsItBackWithoutForgetting() {
		this.mind.notice("herbs");
		this.mind.pass(10 * Mind.FORGETS, false);
		this.mind.pass(Mind.SETTLES, true);
		assertNull(this.mind.next(), "no breather after the danger");
		this.mind.pass(Mind.BREATHER, true);
		assertEquals("herbs", this.mind.next());
	}

	@Test
	void whatIsLongPastIsDropped() {
		this.mind.notice("berry");
		this.mind.pass(Mind.FORGETS + 1, true);
		assertTrue(this.mind.isEmpty());
	}
}
