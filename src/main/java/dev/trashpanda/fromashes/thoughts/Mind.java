package dev.trashpanda.fromashes.thoughts;

import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * What one player is about to think: one thing at a time, with quiet in between, and never in danger. The newest thought comes first, because it is about
 * what the player is doing now. One that had to wait too long is dropped; it was never thought, so it comes back the next time.
 */
final class Mind<T> {
	/** A thought comes a moment after you see something. If you turn out to know it already by then, it never comes. */
	static final int SETTLES = 30;
	/** From the start of one thought to the start of the next. */
	static final int QUIET = 500;
	/** After waking up in the world. */
	static final int ARRIVING = 100;
	/** After danger has passed. */
	static final int BREATHER = 80;
	static final int FORGETS = 1_800;

	private final Map<T, Waiting> waiting = new LinkedHashMap<>();
	/** Only counts calm moments, so a fight does not make you forget anything. */
	private int clock;
	private int rest = ARRIVING;

	void notice(final T thought) {
		Waiting before = this.waiting.get(thought);
		this.waiting.put(thought, new Waiting(before == null ? this.clock : before.first, this.clock));
	}

	/** Lets time pass. */
	void pass(final int ticks, final boolean calm) {
		if (!calm) {
			this.rest = Math.max(this.rest, BREATHER);
			return;
		}

		this.clock += ticks;
		this.rest = Math.max(0, this.rest - ticks);
		this.waiting.values().removeIf(waiting -> this.clock - waiting.last > FORGETS);
	}

	/** Takes the next thought out, if it is time for one. */
	@Nullable T next() {
		if (this.rest > 0) {
			return null;
		}

		T newest = null;
		int last = -1;
		for (Map.Entry<T, Waiting> entry : this.waiting.entrySet()) {
			if (this.clock - entry.getValue().first >= SETTLES && entry.getValue().last >= last) {
				newest = entry.getKey();
				last = entry.getValue().last;
			}
		}

		if (newest != null) {
			this.waiting.remove(newest);
		}

		return newest;
	}

	/** The thought was thought, so now it is quiet for a while. */
	void thought() {
		this.rest = QUIET;
	}

	boolean isEmpty() {
		return this.waiting.isEmpty();
	}

	Set<T> waiting() {
		return Set.copyOf(this.waiting.keySet());
	}

	private record Waiting(int first, int last) {
	}
}
