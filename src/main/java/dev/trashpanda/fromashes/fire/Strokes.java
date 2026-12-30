package dev.trashpanda.fromashes.fire;

/**
 * How the hands move while they make fire. The server takes its sound and smoke from this and the client its pictures, so both land on the
 * same strokes. A stroke ends at every whole number.
 */
public enum Strokes {
	/** A stick rubbed between two palms, one stroke for each way that it turns. */
	PALMS(28, 0.4F),
	/** A stick spun by the cord of a bow, one stroke for each way that the bow goes. */
	BOW(12, 0.35F),
	/** Flint struck past pyrite. */
	STRIKE(4, 0.15F);

	/** The palms slide down during so many strokes, and start again at the top. */
	static final int SLIDE = 7;
	/** The last part of a slide, in which the hands go back up. */
	private static final float BACK_UP = 1.0F / SLIDE;
	/** The part of a stroke with the flint in which it is lifted. The rest is the blow. */
	private static final float RAISED = 0.75F;
	/** For rounding: the last stroke ends with the attempt. */
	private static final float CLOSE = 1.0E-3F;

	private final int count;
	private final float hurry;

	/**
	 * @param count strokes in one attempt
	 * @param hurry how much slower than usual they begin, and how much faster they end
	 */
	Strokes(final int count, final float hurry) {
		this.count = count;
		this.hurry = hurry;
	}

	public int count() {
		return this.count;
	}

	/** How many strokes are done after so many of the ticks of an attempt. */
	public float at(final float elapsed, final int ticks) {
		float part = Math.clamp(elapsed / ticks, 0.0F, 1.0F);
		return this.count * part * (1.0F - this.hurry + this.hurry * part);
	}

	/** Whether a stroke ends in this tick. The first tick is 1. */
	public boolean lands(final int tick, final int ticks) {
		return (int) (this.at(tick, ticks) + CLOSE) > (int) (this.at(tick - 1, ticks) + CLOSE);
	}

	/** To and fro between -1 and 1, still for a moment at the end of each stroke. */
	public static float sway(final float stroke) {
		return (float) -Math.cos(Math.PI * stroke);
	}

	/** How far down the stick the palms are, from 0 to 1. */
	public static float slide(final float stroke) {
		float part = stroke / SLIDE % 1.0F;
		float down = 1.0F - BACK_UP;
		return part < down ? smooth(part / down) : 1.0F - smooth((part - down) / BACK_UP);
	}

	/** How high the flint is lifted, from 0 where it hits to 1. */
	public static float lift(final float stroke) {
		float part = stroke % 1.0F;
		if (part < RAISED) {
			return smooth(part / RAISED);
		}

		float blow = (part - RAISED) / (1.0F - RAISED);
		return 1.0F - blow * blow;
	}

	private static float smooth(final float part) {
		return part * part * (3.0F - 2.0F * part);
	}
}
