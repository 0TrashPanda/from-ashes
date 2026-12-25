package dev.trashpanda.fromashes.client.weather;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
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
final class FarThunder {
	/** Real bolts strike in the chunks around a player. */
	private static final double NEAREST = 200.0;
	private static final double FARTHEST = 3_000.0;
	private static final double HEARD = 2_200.0;
	private static final int CELL = 192;
	/** A cell flashes about every this many ticks. */
	private static final int RARE = 500;
	/** Blocks for each tick. */
	private static final double SOUND = 17.0;
	private static final int LASTS = 9;

	/** @param seed for the shape of the bolt */
	record Flash(double x, double z, long start, long seed, float strength) {
		/** Flickers and fades. */
		float light(final double time) {
			double age = time - this.start;
			return age < 0.0 || age > LASTS ? 0.0F : this.strength * (float) ((1.0 - age / LASTS) * (0.6 + 0.4 * Math.cos(age * 2.6)));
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

		SkyMap map = FarSky.latest();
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
				FarSky.at(x, z, 1.0F, spot);
				if (spot.thunder < 0.35F || distance < NEAREST || distance > FARTHEST) {
					continue;
				}

				FLASHES.add(new Flash(x, z, time, random, 0.6F + 0.4F * (random >>> 50 & 15) / 15.0F));
				if (distance < HEARD) {
					float near = 1.0F - (float) (distance / HEARD);
					RUMBLES.add(new Rumble(time + (long) (distance / SOUND), x, z, 0.08F + 0.8F * near * near, 0.5F + 0.35F * near));
				}
			}
		}
	}

	/** Close to the player, because the game would not play it from there, but in the right direction. */
	private static void play(final Rumble rumble, final Vec3 camera, final RandomSource random) {
		Vec3 from = new Vec3(rumble.x - camera.x, 0.0, rumble.z - camera.z).normalize().scale(4.0).add(camera);
		Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(SoundEvents.LIGHTNING_BOLT_THUNDER.location(), SoundSource.WEATHER, rumble.volume,
			rumble.pitch * (0.92F + 0.16F * random.nextFloat()), RandomSource.create(random.nextLong()), false, 0, SoundInstance.Attenuation.LINEAR, from.x, from.y, from.z, false));
	}
}
