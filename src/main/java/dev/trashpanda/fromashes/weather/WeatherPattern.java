package dev.trashpanda.fromashes.weather;

import dev.trashpanda.fromashes.climate.ClimateMath;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * The weather of a whole world, as a calculation from its seed, the place and the time. Nothing is stored or sent: the server and every
 * player work out the same sky, and what happened yesterday can be asked today. Safe for any number of threads.
 *
 * <p>The sky is made of systems that live in space and time. The world is cut into squares and the time into spans, and each pair brings
 * forth at most one front, one shower and one thunderstorm, at a random place and moment in it. Climate and season do not move them, they
 * only decide which of them come to anything.
 */
public final class WeatherPattern {
	private static final Layer FRONTS = new Layer(WeatherSystem.Kind.FRONT, 7_000, 30_000, 44_000, 0.8);
	private static final Layer SHOWERS = new Layer(WeatherSystem.Kind.SHOWER, 1_300, 5_000, 6_500, 0.55);
	private static final Layer STORMS = new Layer(WeatherSystem.Kind.STORM, 3_200, 9_000, 13_000, 0.35);
	private static final Layer[] LAYERS = {FRONTS, SHOWERS, STORMS};
	/** The fastest wind that carries systems, in blocks per tick. */
	private static final double FASTEST = 0.2;

	/** Systems that can touch a square of the world within a span of time are looked up once and remembered. */
	private static final int TILE = 1_024;
	private static final int SPAN = 1_200;
	private static final int REMEMBERED = 1 << 10;

	private final long seed;
	private final int blocksFromHotToCold;
	private final SimplexNoise winds;
	private final SimplexNoise clouds;
	private final SimplexNoise edges;
	private final AtomicReferenceArray<Nearby> nearby = new AtomicReferenceArray<>(REMEMBERED);

	/**
	 * @param every    ticks of one span of time
	 * @param life     the usual lifetime
	 * @param variety  how much lifetimes differ
	 */
	private record Layer(WeatherSystem.Kind kind, int square, int every, int life, double variety) {
		private double longest() {
			return this.life * (1.0 + this.variety * 0.5);
		}
	}

	private record Nearby(int tileX, int tileZ, long span, WeatherSystem[] systems) {
	}

	/** Room to work in, one for each thread. */
	private static final class Scratch {
		private final RainLand.Spot here = new RainLand.Spot();
		private final RainLand.Spot there = new RainLand.Spot();
	}

	private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

	public WeatherPattern(final long seed, final int blocksFromHotToCold) {
		this.seed = mix(seed);
		this.blocksFromHotToCold = blocksFromHotToCold;
		this.winds = new SimplexNoise(new LegacyRandomSource(this.seed ^ 1));
		this.clouds = new SimplexNoise(new LegacyRandomSource(this.seed ^ 2));
		this.edges = new SimplexNoise(new LegacyRandomSource(this.seed ^ 3));
	}

	/** Fills in the sky at a place. The time is that of the weather, which is not always that of the sun. */
	public void at(final double x, final double z, final double time, final YearDay moment, final RainLand land, final Sky out) {
		Scratch scratch = SCRATCH.get();
		float latitude = ClimateMath.latitude((int) Math.floor(z), this.blocksFromHotToCold);
		double angle = this.windAngle(x, z, time, latitude);
		double windX = Math.cos(angle);
		double windZ = Math.sin(angle);

		RainLand.Spot here = scratch.here;
		land.at(x, z, here);
		double moisture = moisture(land, here, scratch.there, x, z, windX, windZ);
		double hot = smooth((latitude - 0.15) / 0.5);
		// Close to the hottest line the year has a wet and a dry half. A desert knows neither.
		moisture = Math.clamp(moisture + 0.3 * hot * moment.warmth() * Math.min(1.0, 4.0 * here.moisture), 0.0, 1.0);

		float air = ClimateMath.dayAverage(latitude, moment.warmth(), RainLand.SEA);
		double warm = Math.clamp((air - 2.0) / 26.0, 0.0, 1.0);
		double wet = 0.03 + 1.65 * moisture * moisture + 0.45 * moisture;
		double restless = this.clouds.get(x / 6_000.0, z / 6_000.0, time / 70_000.0);
		double rising = 1.0 - warm * 0.75 * (1.0 - moment.heat());

		double fronts = 0.75 * wet * (1.0 - 0.8 * hot) * (1.0 + 0.38 * moment.autumn() - 0.25 * moment.warmth());
		double showers = (0.17 + 0.50 * warm) * wet * rising * (1.0 + 0.6 * restless);
		double storms = 0.8 * smooth((air - 9.0) / 16.0) * wet * rising * rising * (1.0 + 0.6 * restless);

		// Wobbles that every edge follows, so that no front is a straight line and no shower a circle.
		double wobbleX = 130.0 * this.edges.get(x / 620.0, z / 620.0, time / 9_000.0) + 53.0 * this.edges.get(x / 210.0, z / 210.0);
		double wobbleZ = 130.0 * this.edges.get(x / 620.0 + 91.0, z / 620.0, time / 9_000.0) + 53.0 * this.edges.get(x / 210.0, z / 210.0 + 57.0);

		double rain = 0.0;
		double thunder = 0.0;
		double grown = 0.0;
		double open = 1.0;
		double gusts = 0.0;
		for (WeatherSystem system : this.near(x, z, time)) {
			double chance = switch (system.kind()) {
				case FRONT -> fronts;
				case SHOWER -> showers;
				case STORM -> storms;
			};
			double strength = Math.min(1.0, (chance - system.rank()) / (0.3 * chance + 0.005));
			if (strength <= 0.0) {
				continue;
			}

			strength *= system.strength(time);
			// A small shower would be torn up by what only frays a big one.
			double frayed = Math.min(1.0, system.width() / 450.0);
			double dx = x + frayed * wobbleX - system.x(time);
			double dz = z + frayed * wobbleZ - system.z(time);
			double along = dx * system.aheadX() + dz * system.aheadZ();
			double across = dz * system.aheadX() - dx * system.aheadZ();
			double cover;
			double falls;
			if (system.kind() == WeatherSystem.Kind.FRONT) {
				// Heavier and lighter patches travel with the front.
				double patches = this.edges.get(along / 300.0, across / 300.0, 100.0 * system.odd());
				// Bent like a bow, with the ends trailing behind.
				double ahead = along + across * across / (2.4 * system.length());
				double ends = 1.0 - smooth((Math.abs(across) / system.length() - 0.55) / 0.45);
				double depth = system.width() * (1.0 + 0.3 * moment.autumn() - 0.45 * warm * (0.5 + 0.5 * moment.warmth()));
				double line = 1.0 - smooth((Math.abs(ahead - 170.0) - 90.0) / 230.0);
				double steady = smooth((ahead + 90.0) / 260.0) * (1.0 - smooth((ahead - depth * 0.55) / (depth * 0.45)));
				falls = strength * ends * Math.max(line * (0.75 + 0.25 * warm), steady * (0.5 + 0.14 * patches));
				grown = Math.max(grown, strength * ends * Math.max(line, steady * (0.6 + 0.4 * patches)));
				// The high clouds come long before the rain, and behind the last shower the sky opens.
				cover = strength * ends * smooth((ahead + 700.0) / 700.0) * (1.0 - smooth((ahead - depth) / 1_700.0));
				thunder = Math.max(thunder, strength * ends * line * smooth((warm - 0.6) / 0.3) * smooth((patches + 0.225) / 0.75));
				gusts = Math.max(gusts, strength * ends * (0.35 * steady + 0.6 * (1.0 - smooth((Math.abs(ahead - 330.0) - 100.0) / 420.0))));
			} else {
				double radius = Math.sqrt(along * along / (system.width() * system.width()) + across * across / (system.length() * system.length()));
				boolean storm = system.kind() == WeatherSystem.Kind.STORM;
				falls = strength * smooth((1.05 - radius) / 0.55) * (storm ? 1.0 : 0.55 + 0.4 * system.odd());
				grown = Math.max(grown, strength * smooth((1.15 - radius) / 1.15));
				// Clouds gather long before the rain begins, but they only close shortly before it, or a grey lid would hang around every shower.
				cover = strength * (0.6 * smooth((2.3 - radius) / 1.3) + 0.4 * smooth((1.45 - radius) / 0.4));
				if (storm) {
					thunder = Math.max(thunder, strength * smooth((0.95 - radius) / 0.35));
					gusts = Math.max(gusts, strength * smooth((1.6 - radius) / 0.5));
				} else {
					gusts = Math.max(gusts, 0.3 * strength * smooth((1.3 - radius) / 0.4));
				}
			}

			rain = Math.max(rain, falls);
			open *= 1.0 - cover;
		}

		double fair = 0.27 + 0.42 * restless + 0.2 * this.clouds.get(x / 1_900.0 + 40.0, z / 1_900.0, time / 16_000.0) + 0.25 * (moisture - 0.45) - 0.12 * warm;
		open *= 1.0 - Math.clamp(fair, 0.0, 0.75);
		double breeze = 0.2 + 0.1 * this.winds.get(x / 2_500.0, z / 2_500.0 + 300.0, time / 7_000.0) + 0.09 * moment.autumn();
		double wind = Math.clamp(breeze + 0.7 * gusts, 0.05, 1.0);
		out.cover = (float) Math.max(1.0 - open, Math.min(1.0, rain * 2.0));
		out.rain = (float) rain;
		out.thunder = (float) (thunder * smooth((rain - 0.15) / 0.3));
		out.grown = (float) grown;
		out.windX = (float) (windX * wind);
		out.windZ = (float) (windZ * wind);
		out.cloudBase = CloudHeight.fair(high(land, here, scratch.there, x, z, windX, windZ), moisture, moment, this.clouds.get(x / 4_500.0 + 200.0, z / 4_500.0, time / 40_000.0));
		out.mist = (float) this.mist(land, here, scratch.there, x, z, time, moment, moisture, wind, out);
	}

	/** Cold air runs into the valleys at the end of a clear, still night, and the damp in it turns into mist. */
	private double mist(final RainLand land, final RainLand.Spot here, final RainLand.Spot there, final double x, final double z, final double time, final YearDay moment,
		final double moisture, final double wind, final Sky sky) {
		double dawn = moment.dawn();
		if (dawn <= 0.0 || sky.rain > 0.3F) {
			return 0.0;
		}

		double around = 0.0;
		for (int side = 0; side < 4; side++) {
			land.at(x + (side == 0 ? 700 : side == 1 ? -700 : 0), z + (side == 2 ? 700 : side == 3 ? -700 : 0), there);
			around += there.height * 0.25;
		}

		double low = Math.max(smooth((around - here.height - 2.0) / 22.0), 0.75 * smooth((RainLand.SEA + 14.0 - here.height) / 12.0));
		double night = this.clouds.get(x / 3_000.0 + 70.0, z / 3_000.0, time / 30_000.0);
		return dawn * low * smooth((night + 0.35 + 0.8 * (moisture - 0.45) + 0.2 * moment.autumn()) / 0.6) * (1.0 - smooth((wind - 0.28) / 0.25)) * (1.0 - 0.6 * smooth((sky.cover - 0.6) / 0.4))
			* (1.0 - smooth(sky.rain / 0.3));
	}

	/** How high the land is for the clouds. They rise before the wind reaches a mountain, and come down again behind it. */
	private static double high(final RainLand land, final RainLand.Spot here, final RainLand.Spot there, final double x, final double z, final double windX, final double windZ) {
		land.at(x + windX * 600.0, z + windZ * 600.0, there);
		double highest = there.height;
		land.at(x - windX * 400.0, z - windZ * 400.0, there);
		return here.height + 0.6 * Math.max(0.0, Math.max(highest, there.height) - here.height);
	}

	/** How damp the air is that arrives here. It loses its rain where the land rises against the wind, and is dry behind the mountains. */
	private static double moisture(final RainLand land, final RainLand.Spot here, final RainLand.Spot there, final double x, final double z, final double windX, final double windZ) {
		double brought = 0.0;
		double highest = 0.0;
		double before = 0.0;
		for (int step = 0; step < 3; step++) {
			double back = step == 0 ? 450.0 : step == 1 ? 1_000.0 : 1_800.0;
			land.at(x - windX * back, z - windZ * back, there);
			brought += there.moisture / 3.0;
			highest = Math.max(highest, there.height);
			before += there.height / 3.0;
		}

		double rises = smooth((here.height - before - 8.0) / 110.0);
		double hides = smooth((highest - here.height - 35.0) / 150.0);
		return Math.clamp(0.75 * here.moisture + 0.25 * brought + 0.3 * rises - 0.35 * hides, 0.0, 1.0);
	}

	/** Where the wind goes, as an angle from east over south. Weather comes from the west, but near the hottest line from the east, as on Earth. */
	private double windAngle(final double x, final double z, final double time, final float latitude) {
		double trade = Math.PI * smooth((latitude - 0.45) / 0.4);
		return trade + 1.15 * this.winds.get(x / 11_000.0, z / 11_000.0, time / 52_000.0) + 0.25 * this.winds.get(x / 2_600.0, z / 2_600.0, time / 11_000.0);
	}

	private WeatherSystem[] near(final double x, final double z, final double time) {
		int tileX = (int) Math.floor(x / TILE);
		int tileZ = (int) Math.floor(z / TILE);
		long span = (long) Math.floor(time / SPAN);
		int slot = (int) (mix(tileX * 0x9E3779B97F4A7C15L ^ tileZ * 0x165667B19E3779F9L ^ span) >>> 54);
		Nearby found = this.nearby.get(slot);
		if (found == null || found.tileX != tileX || found.tileZ != tileZ || found.span != span) {
			found = new Nearby(tileX, tileZ, span, this.find(tileX, tileZ, span));
			this.nearby.set(slot, found);
		}

		return found.systems;
	}

	private WeatherSystem[] find(final int tileX, final int tileZ, final long span) {
		List<WeatherSystem> found = new ArrayList<>();
		double middleX = (tileX + 0.5) * TILE;
		double middleZ = (tileZ + 0.5) * TILE;
		double from = span * (double) SPAN;
		double until = from + SPAN;
		for (Layer layer : LAYERS) {
			double reach = reach(layer) + layer.longest() * 0.5 * FASTEST + TILE * 0.75;
			int west = (int) Math.floor((middleX - reach) / layer.square);
			int east = (int) Math.floor((middleX + reach) / layer.square);
			int north = (int) Math.floor((middleZ - reach) / layer.square);
			int south = (int) Math.floor((middleZ + reach) / layer.square);
			long first = (long) Math.floor((from - layer.longest()) / layer.every);
			long last = (long) Math.floor(until / layer.every);
			for (long turn = first; turn <= last; turn++) {
				for (int i = west; i <= east; i++) {
					for (int j = north; j <= south; j++) {
						WeatherSystem system = this.make(layer, i, j, turn, from, until);
						if (system != null) {
							double dx = system.x((from + until) * 0.5) - middleX;
							double dz = system.z((from + until) * 0.5) - middleZ;
							double near = reach(layer) + SPAN * 0.5 * FASTEST + TILE * 0.75;
							if (dx * dx + dz * dz < near * near) {
								found.add(system);
							}
						}
					}
				}
			}
		}

		return found.toArray(WeatherSystem[]::new);
	}

	/** The farthest from its middle that a system can change the sky, wobbles included. */
	private static double reach(final Layer layer) {
		return 200.0 + switch (layer.kind) {
			case FRONT -> 7_200.0;
			case SHOWER -> 2.3 * 430.0;
			case STORM -> 2.3 * 800.0;
		};
	}

	/** The system of one square and one span of time, or null when it does not live between the two moments. */
	private WeatherSystem make(final Layer layer, final int i, final int j, final long turn, final double from, final double until) {
		long random = mix(this.seed + mix(i * 0x9E3779B97F4A7C15L ^ j * 0x165667B19E3779F9L) + mix(turn * 31 + layer.kind.ordinal()));
		long start = (long) ((turn + unit(random)) * layer.every);
		long end = start + (long) (layer.life * (1.0 + layer.variety * (unit(random = mix(random + 1)) - 0.5)));
		if (end <= from || start >= until) {
			return null;
		}

		double x = (i + unit(random = mix(random + 1))) * layer.square;
		double z = (j + unit(random = mix(random + 1))) * layer.square;
		double middle = (start + end) * 0.5;
		float latitude = ClimateMath.latitude((int) Math.floor(z), this.blocksFromHotToCold);
		double angle = this.windAngle(x, z, middle, latitude) + 0.4 * (unit(random = mix(random + 1)) - 0.5);
		double speed = (layer.kind == WeatherSystem.Kind.FRONT ? 0.10 : 0.12) + 0.07 * unit(random = mix(random + 1));
		double faces = angle + (layer.kind == WeatherSystem.Kind.FRONT ? 0.7 : 0.3) * (unit(random = mix(random + 1)) - 0.5);
		double size = unit(random = mix(random + 1));
		double shape = unit(random = mix(random + 1));
		double length = switch (layer.kind) {
			case FRONT -> 2_400.0 + 2_200.0 * size;
			// Many small ones and few big ones.
			case SHOWER -> 130.0 + 220.0 * size * size;
			case STORM -> 340.0 + 300.0 * size;
		};
		double width = layer.kind == WeatherSystem.Kind.FRONT ? 1_100.0 + 2_100.0 * shape * shape : length * (0.85 + 0.35 * shape);
		float rank = (float) unit(random = mix(random + 1));
		return new WeatherSystem(layer.kind, start, end, x, z, Math.cos(angle) * speed, Math.sin(angle) * speed, Math.cos(faces), Math.sin(faces), length, width, rank, (float) unit(mix(random + 1)));
	}

	static float smooth(final double value) {
		double t = Math.clamp(value, 0.0, 1.0);
		return (float) (t * t * (3.0 - 2.0 * t));
	}

	private static double unit(final long random) {
		return (random >>> 11) * 0x1.0p-53;
	}

	private static long mix(final long value) {
		long h = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
		return h ^ h >>> 31;
	}
}
