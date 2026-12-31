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
	/** How far a rain cloud has grown up here, from 0 at its edge to 1 in its heart. */
	public float grown;
	/** Mist close to the ground. */
	public float mist;
	/** Where the wind blows to, and how hard: a length of 1 is a storm. */
	public float windX;
	public float windZ;
	/** The height of the underside of the clouds. */
	public float cloudBase = CloudHeight.USUAL;

	/** Nothing but a breeze. */
	void clear() {
		this.cover = this.rain = this.thunder = this.grown = this.mist = 0.0F;
		this.windX = 0.15F;
		this.windZ = 0.0F;
		this.cloudBase = CloudHeight.USUAL;
	}

	/** The height of the underside of the clouds. */
	public float cloudBase() {
		return this.cloudBase;
	}

	/** The height of the highest towers. */
	public float cloudTop() {
		return this.cloudBase + CloudHeight.thickness(this.cover, this.rain, this.thunder, this.grown);
	}

	/** Which part of the rain or snow is still falling at a height. 1 below the cloud, 0 above it. */
	public float falls(final double y) {
		return y < CloudHeight.LOWEST ? 1.0F : CloudHeight.falls(y, this.cloudBase, CloudHeight.thickness(this.cover, this.rain, this.thunder, this.grown));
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
