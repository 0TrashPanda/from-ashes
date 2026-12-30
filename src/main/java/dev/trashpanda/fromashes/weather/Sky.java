package dev.trashpanda.fromashes.weather;

/** What the sky does at one place and one moment. Filled in by {@link WeatherPattern}, so that asking for it a thousand times makes no garbage. */
public final class Sky {
	/** From here on it counts as rain for everything that asks yes or no. The same as in vanilla. */
	public static final float RAINS = 0.2F;
	public static final float THUNDERS = 0.35F;
	/** Less than this is only a drizzle. */
	public static final float POURS = 0.42F;

	/** How much of the sky the clouds take, from 0 to 1. */
	public float cover;
	/** From 0 for dry through 0.3 for a drizzle to 1 for a cloudburst. */
	public float rain;
	public float thunder;
	/** Mist close to the ground. */
	public float mist;
	/** Where the wind blows to, and how hard: a length of 1 is a storm. */
	public float windX;
	public float windZ;

	/** Nothing but a breeze. */
	void clear() {
		this.cover = this.rain = this.thunder = this.mist = 0.0F;
		this.windX = 0.15F;
		this.windZ = 0.0F;
	}

	public float wind() {
		return (float) Math.sqrt(this.windX * this.windX + this.windZ * this.windZ);
	}

	public Kind kind() {
		if (this.thunder > THUNDERS) {
			return Kind.THUNDERSTORM;
		}

		if (this.rain > RAINS) {
			return this.rain > 0.75F ? Kind.DOWNPOUR : this.rain > POURS ? Kind.RAIN : Kind.DRIZZLE;
		}

		return this.mist > 0.35F ? Kind.FOG : this.cover > 0.7F ? Kind.OVERCAST : this.cover > 0.3F ? Kind.CLOUDS : Kind.CLEAR;
	}

	/** Only for whoever tests or looks behind the scenes. A player sees the sky and never a name. */
	public enum Kind {
		CLEAR, CLOUDS, OVERCAST, FOG, DRIZZLE, RAIN, DOWNPOUR, THUNDERSTORM
	}
}
