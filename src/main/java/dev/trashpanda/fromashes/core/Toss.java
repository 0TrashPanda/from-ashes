package dev.trashpanda.fromashes.core;

import net.minecraft.world.phys.Vec3;

/** How a thing that lies loose has to start to fly to somebody. */
public final class Toss {
	/** An item can be picked up ten ticks after it appears, so by then it is nearly there. */
	public static final int TICKS = 12;
	/** What an item loses and keeps of its speed in every tick in the air, as in vanilla. */
	static final double FALLS = 0.04;
	static final double KEEPS = 0.98;

	/** How far it gets in that time: with a speed of one, and by falling alone. */
	private static final double REACH;
	private static final double DROP;

	static {
		double reach = 0.0;
		double drop = 0.0;
		double speed = 1.0;
		double fall = 0.0;
		for (int tick = 0; tick < TICKS; tick++) {
			fall += FALLS;
			reach += speed;
			drop += fall;
			speed *= KEEPS;
			fall *= KEEPS;
		}

		REACH = reach;
		DROP = drop;
	}

	private Toss() {
	}

	/** The speed that takes it from one place to the other in {@link #TICKS}, in a low arc that never comes under the straight line. */
	public static Vec3 speed(final Vec3 from, final Vec3 to) {
		return to.subtract(from).add(0.0, DROP, 0.0).scale(1.0 / REACH);
	}
}
