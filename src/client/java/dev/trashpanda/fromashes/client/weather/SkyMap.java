package dev.trashpanda.fromashes.client.weather;

import dev.trashpanda.fromashes.weather.LocalWeather;
import dev.trashpanda.fromashes.weather.Sky;
import net.minecraft.util.Mth;

/** The sky for some kilometres around the player at one moment, as a grid. Never changes, so it can be made on another thread. */
final class SkyMap {
	private static final int STEP = 64;
	private static final int SIZE = 101;
	/** How far it reaches to each side. */
	static final int REACH = SIZE / 2 * STEP;

	private static final int COVER = 0;
	private static final int RAIN = 1;
	private static final int THUNDER = 2;
	private static final int MIST = 3;
	private static final int GROUND = 4;
	private static final int VALUES = 5;

	private final int west;
	private final int north;
	private final float[] values = new float[SIZE * SIZE * VALUES];
	/** The most of each kind anywhere, to know when there is nothing to draw. */
	final float mostRain;
	final float mostCover;
	final float mostMist;
	final float mostThunder;

	/** What is known about one spot. */
	static final class Spot {
		float cover;
		float rain;
		float thunder;
		float mist;
		float ground;
	}

	SkyMap(final LocalWeather.View view, final double aroundX, final double aroundZ) {
		this.west = (Mth.floor(aroundX / STEP) - SIZE / 2) * STEP;
		this.north = (Mth.floor(aroundZ / STEP) - SIZE / 2) * STEP;
		Sky sky = new Sky();
		float rain = 0.0F;
		float cover = 0.0F;
		float mist = 0.0F;
		float thunder = 0.0F;
		int at = 0;
		for (int z = 0; z < SIZE; z++) {
			for (int x = 0; x < SIZE; x++) {
				view.at(this.west + x * STEP, this.north + z * STEP, sky);
				this.values[at + COVER] = sky.cover;
				this.values[at + RAIN] = sky.rain;
				this.values[at + THUNDER] = sky.thunder;
				this.values[at + MIST] = sky.mist;
				this.values[at + GROUND] = view.ground(this.west + x * STEP, this.north + z * STEP);
				at += VALUES;
				rain = Math.max(rain, sky.rain);
				cover = Math.max(cover, sky.cover);
				mist = Math.max(mist, sky.mist);
				thunder = Math.max(thunder, sky.thunder);
			}
		}

		this.mostRain = rain;
		this.mostCover = cover;
		this.mostMist = mist;
		this.mostThunder = thunder;
	}

	/** Adds this moment to a spot. Two moments with shares that make 1 give the one in between. */
	void add(final double x, final double z, final float share, final Spot out) {
		float gridX = (float) Math.clamp((x - this.west) / STEP, 0.0, SIZE - 1.001);
		float gridZ = (float) Math.clamp((z - this.north) / STEP, 0.0, SIZE - 1.001);
		int left = (int) gridX;
		int top = (int) gridZ;
		float right = gridX - left;
		float down = gridZ - top;
		int at = (top * SIZE + left) * VALUES;
		this.add(at, share * (1.0F - right) * (1.0F - down), out);
		this.add(at + VALUES, share * right * (1.0F - down), out);
		this.add(at + SIZE * VALUES, share * (1.0F - right) * down, out);
		this.add(at + (SIZE + 1) * VALUES, share * right * down, out);
	}

	private void add(final int at, final float share, final Spot out) {
		out.cover += share * this.values[at + COVER];
		out.rain += share * this.values[at + RAIN];
		out.thunder += share * this.values[at + THUNDER];
		out.mist += share * this.values[at + MIST];
		out.ground += share * this.values[at + GROUND];
	}
}
