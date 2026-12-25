package dev.trashpanda.fromashes.weather;

/**
 * One front, shower or thunderstorm: born somewhere, carried along by the wind, and gone after a while.
 *
 * @param x      where its middle is halfway through its life
 * @param speedX blocks per tick
 * @param aheadX the direction it faces. A front does not always move the way it faces
 * @param length half of its size across that direction
 * @param width  half of its size along it, or how deep the rain behind a front is
 * @param rank   how much the weather has to favour it: 0 always comes, 1 never does
 * @param odd    a number of its own from 0 to 1
 */
record WeatherSystem(Kind kind, long start, long end, double x, double z, double speedX, double speedZ, double aheadX, double aheadZ, double length, double width,
	float rank, float odd) {
	enum Kind {
		FRONT, SHOWER, STORM
	}

	double x(final double time) {
		return this.x + this.speedX * (time - this.middle());
	}

	double z(final double time) {
		return this.z + this.speedZ * (time - this.middle());
	}

	private double middle() {
		return (this.start + this.end) * 0.5;
	}

	/** Grows, stays for a while and fades. */
	double strength(final double time) {
		double life = this.end - this.start;
		return WeatherPattern.smooth((time - this.start) / (life * 0.25)) * WeatherPattern.smooth((this.end - time) / (life * 0.35));
	}
}
