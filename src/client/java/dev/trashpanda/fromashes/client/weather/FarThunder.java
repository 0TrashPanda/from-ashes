package dev.trashpanda.fromashes.client.weather;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Lightning in storms that are too far away for real bolts. First the flash, and the thunder as much later as sound needs, so counting the
 * seconds tells how far it is. Only light and sound: nothing is hit. Everybody sees the same flashes, because they follow from the time.
 */
public final class FarThunder {
	/** Real bolts strike in the chunks around a player. */
	private static final double NEAREST = 200.0;
	private static final double FARTHEST = 3_000.0;
	private static final double HEARD = 1_800.0;
	private static final int CELL = 192;
	/** A cell flashes about every this many ticks. */
	private static final int RARE = 500;
	/** Blocks for each tick. */
	private static final double SOUND = 17.0;
	private static final int LASTS = 12;

	/** @param seed for the shape of the bolt */
	record Flash(double x, double z, long start, long seed, float strength) {
		/** Flickers and fades. */
		float light(final double time) {
			double age = time - this.start;
			return age < 0.0 || age > LASTS ? 0.0F : this.strength * (float) ((1.0 - age / LASTS) * (0.6 + 0.4 * Math.cos(age * 2.1)));
		}
	}

	private record Rumble(long when, double x, double z, float volume, float pitch) {
	}

	private static final List<Flash> FLASHES = new ArrayList<>();
	private static final List<Rumble> RUMBLES = new ArrayList<>();

	private FarThunder() {
	}

	static List<Flash> flashes() {
		return FLASHES;
	}

	static void tick(final ClientLevel level, final Vec3 camera) {
		long time = level.getGameTime();
		FLASHES.removeIf(flash -> time - flash.start > LASTS || time < flash.start);
		RUMBLES.removeIf(rumble -> {
			boolean due = time >= rumble.when;
			if (due) {
				play(rumble, camera, level.getRandom());
			}

			return due || rumble.when - time > FARTHEST / SOUND;
		});

		SkyMap map = FarSky.shown();
		if (map == null || map.mostThunder < 0.35F) {
			return;
		}

		SkyMap.Spot spot = new SkyMap.Spot();
		int cells = (int) (FARTHEST / CELL);
		int middleX = Mth.floor(camera.x / CELL);
		int middleZ = Mth.floor(camera.z / CELL);
		for (int i = middleX - cells; i <= middleX + cells; i++) {
			for (int j = middleZ - cells; j <= middleZ + cells; j++) {
				long random = Mth.getSeed(i, (int) time, j) * 0x9E3779B97F4A7C15L;
				random ^= random >>> 29;
				if (Math.floorMod(random, RARE) != 0) {
					continue;
				}

				double x = (i + (random >>> 20 & 255) / 255.0) * CELL;
				double z = (j + (random >>> 40 & 255) / 255.0) * CELL;
				double distance = Math.hypot(x - camera.x, z - camera.z);
				map.at(x, z, spot);
				if (spot.thunder < 0.35F || distance < NEAREST || distance > FARTHEST) {
					continue;
				}

				FLASHES.add(new Flash(x, z, time, random, 0.6F + 0.4F * (random >>> 50 & 15) / 15.0F));
				hear(time, x, z, distance);
			}
		}
	}

	/** The thunder of a real bolt. The game would play it equally loud from everywhere. False where nothing here keeps the time. */
	public static boolean strike(final double x, final double z) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!FarSky.isThere() || minecraft.level == null) {
			return false;
		}

		Vec3 camera = minecraft.gameRenderer.mainCamera().position();
		hear(minecraft.level.getGameTime(), x, z, Math.hypot(x - camera.x, z - camera.z));
		return true;
	}

	/** Comes as much later as it is away, softer and deeper. */
	private static void hear(final long time, final double x, final double z, final double distance) {
		if (distance < HEARD) {
			RUMBLES.add(new Rumble(time + (long) (distance / SOUND), x, z, loud(distance), 0.5F + 0.4F / (1.0F + (float) distance / 400.0F)));
		}
	}

	/** 1 beside the player, a half after 200 blocks, a tenth after 900 and nothing at the end. */
	private static float loud(final double distance) {
		return (float) ((1.0 - distance / HEARD) / (1.0 + Math.pow(distance / 230.0, 1.5)));
	}

	private static void play(final Rumble rumble, final Vec3 camera, final RandomSource random) {
		Minecraft.getInstance().getSoundManager().play(new Roll(rumble, camera, random));
	}

	/** Close to the ears, because the game would not play it from so far, but always on the side of the storm, also while the player moves on. */
	private static final class Roll extends AbstractTickableSoundInstance {
		private static final double AWAY = 4.0;

		private final Rumble rumble;

		private Roll(final Rumble rumble, final Vec3 camera, final RandomSource random) {
			super(SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, RandomSource.create(random.nextLong()));
			this.rumble = rumble;
			this.volume = rumble.volume;
			this.pitch = rumble.pitch * (0.92F + 0.16F * random.nextFloat());
			// How loud it is follows from the storm, and not from the few blocks to the ears.
			this.attenuation = Attenuation.NONE;
			this.follow(camera);
		}

		private void follow(final Vec3 camera) {
			// Above the clouds it comes from below.
			double down = Math.min(0.0, WeatherClient.here().cloudBase() - camera.y);
			Vec3 side = new Vec3(this.rumble.x - camera.x, down, this.rumble.z - camera.z);
			Vec3 at = side.lengthSqr() < AWAY * AWAY ? camera.add(side) : camera.add(side.normalize().scale(AWAY));
			this.x = at.x;
			this.y = at.y;
			this.z = at.z;
		}

		@Override
		public void tick() {
			this.follow(Minecraft.getInstance().gameRenderer.mainCamera().position());
		}
	}
}
