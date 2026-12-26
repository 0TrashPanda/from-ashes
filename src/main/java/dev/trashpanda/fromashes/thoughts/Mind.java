package dev.trashpanda.fromashes.thoughts;

import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * What one player is about to think: one thing at a time, with quiet in between. What is urgent comes first, and then the newest, because it is about what
 * the player is doing now. A thought that waited too long, or no longer fits when its turn comes, is dropped; it was never thought, so it comes back the
 * next time.
 *
 * @param <T> a thought
 * @param <W> where it came up
 */
final class Mind<T, W> {
	/** A thought comes a moment after you see something. If you turn out to know it already by then, it never comes. */
	static final int SETTLES = 30;
	/** From the start of one thought to the start of the next. */
	static final int QUIET = 240;
	/** The same before an urgent one. By then the last one can be read. */
	static final int SOON = 100;
	/** After waking up in the world. */
	static final int ARRIVING = 100;
	/** After danger has passed. */
	static final int BREATHER = 80;
	static final int FORGETS = 1_800;

	private final Map<T, Waiting<W>> waiting = new LinkedHashMap<>();
	/** Stands still while the hands are full, so a fight does not make you forget anything. */
	private int clock;
	private int rest = ARRIVING;
	private int urgentRest = ARRIVING;

	void notice(final T thought, final W where, final boolean urgent) {
		Waiting<W> before = this.waiting.get(thought);
		this.waiting.put(thought, new Waiting<>(before == null ? this.clock : before.first, this.clock, where, urgent));
	}

	/** Lets time pass. */
	void pass(final int ticks, final Mood mood) {
		if (mood != Mood.CALM) {
			this.rest = Math.max(this.rest, BREATHER);
		}

		if (mood == Mood.BUSY) {
			return;
		}

		this.clock += ticks;
		this.urgentRest = Math.max(0, this.urgentRest - ticks);
		if (mood == Mood.CALM) {
			this.rest = Math.max(0, this.rest - ticks);
		}

		this.waiting.values().removeIf(waiting -> this.clock - waiting.last > FORGETS);
	}

	/** Takes the next thought out, if it is time for one. */
	@Nullable T next(final Fits<T, W> fits) {
		for (T next = this.first(); next != null; next = this.first()) {
			Waiting<W> waited = this.waiting.remove(next);
			if (fits.test(next, waited.where, this.clock - waited.last)) {
				return next;
			}
		}

		return null;
	}

	private @Nullable T first() {
		T first = null;
		Waiting<W> best = null;
		for (Map.Entry<T, Waiting<W>> entry : this.waiting.entrySet()) {
			Waiting<W> waiting = entry.getValue();
			boolean ready = this.clock - waiting.first >= SETTLES && (waiting.urgent ? this.urgentRest : this.rest) == 0;
			if (ready && (best == null || (waiting.urgent == best.urgent ? waiting.last >= best.last : waiting.urgent))) {
				first = entry.getKey();
				best = waiting;
			}
		}

		return first;
	}

	/** The thought was thought, so now it is quiet for a while. */
	void thought() {
		this.rest = QUIET;
		this.urgentRest = SOON;
	}

	boolean isEmpty() {
		return this.waiting.isEmpty();
	}

	Set<T> waiting() {
		return Set.copyOf(this.waiting.keySet());
	}

	enum Mood {
		CALM,
		/** Bleeding or freezing: only what is urgent comes to mind. */
		WORRIED,
		/** Fighting, falling or asleep: nothing does. */
		BUSY
	}

	/** Whether a thought is still about now. */
	interface Fits<T, W> {
		/** @param ago ticks since it last came up */
		boolean test(T thought, W where, int ago);
	}

	private record Waiting<W>(int first, int last, W where, boolean urgent) {
	}
}
