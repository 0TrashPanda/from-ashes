package dev.trashpanda.fromashes.land;

/** The shape of the great land: continents, mountain ranges with foothills, and valleys that slope to the sea. Does not touch Minecraft. */
public final class Land {
	public static final int SEA = 63;
	/** Over how many blocks the slope of the smooth land is measured. */
	private static final int STEP = 8;
	/** How deep gullies are for their width. */
	private static final double CUT = 0.11;
	/** Above this height over the sea mountains grow more slowly, so none reaches the top of the world. */
	private static final double BENDS_FROM = 330.0;
	private static final double BEND = 80.0;
	/** From how close below the side of a river valley it already bends the ground. */
	private static final double SOFT = 6.0;

	private final double size;
	private final double tall;
	private final SlopeNoise warpX;
	private final SlopeNoise warpZ;
	private final SlopeNoise continents;
	private final SlopeNoise belts;
	private final SlopeNoise gaps;
	private final SlopeNoise age;
	private final SlopeNoise massifs;
	private final SlopeNoise summits;
	private final SlopeNoise hills;
	private final SlopeNoise hilliness;
	private final SlopeNoise valleys;
	private final SlopeNoise variety;
	private final Gullies gullies;
	private final RiverMap rivers;

	/** What the land is like at one place. */
	public static final class Place {
		/** Height of the ground in blocks. */
		public double height;
		/** Below 0 is sea, 1 is far inland. */
		public double inland;
		/** From 0 in the lowlands to 1 in the heart of a range. */
		public double uplift;
		/** From 0 at the bottom of the valleys to 1 on the crests. */
		public double crest;
		/** From 0 for an old, round range to 1 for a young, sharp one. */
		public double young;
		/** How close to the middle of a lowland river, 1 in the water. */
		public double river;
		/** From 0 on a valley floor to 1 outside of the broad valleys. */
		public double aside;
		/** From -1 to 1, to give places of the same shape a different look. */
		public double variety;
		/** The closest river, or null when none is near. */
		public RiverMap.Water water;
	}

	/**
	 * @param size how wide everything is: 2 makes continents, ranges and valleys twice as wide and the slopes half as steep
	 * @param tall how high mountains are
	 * @param rivers whether rivers run from the mountains to the sea. The first worlds with the big land had only creeks behind the coast
	 */
	public Land(final long seed, final double size, final double tall, final boolean rivers) {
		this.size = size;
		this.tall = tall;
		this.warpX = new SlopeNoise(seed, 101);
		this.warpZ = new SlopeNoise(seed, 102);
		this.continents = new SlopeNoise(seed, 103);
		this.belts = new SlopeNoise(seed, 104);
		this.gaps = new SlopeNoise(seed, 105);
		this.age = new SlopeNoise(seed, 106);
		this.massifs = new SlopeNoise(seed, 107);
		this.summits = new SlopeNoise(seed, 108);
		this.hills = new SlopeNoise(seed, 109);
		this.hilliness = new SlopeNoise(seed, 110);
		this.valleys = new SlopeNoise(seed, 111);
		this.variety = new SlopeNoise(seed, 113);
		this.gullies = new Gullies(seed, 112);
		this.rivers = rivers ? new RiverMap(seed, size, (x, z) -> this.dry(x, z).height) : null;
	}

	static double ramp(final double value, final double from, final double to) {
		return Math.clamp((value - from) / (to - from), 0.0, 1.0);
	}

	static double smooth(final double t) {
		return t * t * (3.0 - 2.0 * t);
	}

	public Place at(final int blockX, final int blockZ) {
		Place place = this.dry(blockX, blockZ);
		RiverMap.Water water = this.water(blockX, blockZ);
		if (water == null) {
			return place;
		}

		place.water = water;
		if (place.height > water.valley - SOFT) {
			double part = 1.0 - smooth(ramp(water.edge, 110.0, RiverMap.REACH));
			double lower = soft(place.height, water.valley);
			// Beside the water the ground stays dry.
			lower = water.edge > 0.0 ? Math.max(lower, Math.min(place.height, water.bank + 1.2)) : lower;
			place.height -= part * (place.height - lower);
		}

		// Low ground beside the water is a natural dam, or the river would run out of its bed.
		if (water.level > RiverMap.SEA_TOP && water.edge > 0.0) {
			place.height = Math.max(place.height, water.bank + 1.5 - 0.35 * Math.max(0.0, water.edge - 4.0));
		}

		place.river = 1.0 - ramp(water.edge, -1.0, 3.0);
		return place;
	}

	/** The water of the rivers near a place, or null. */
	public RiverMap.Water water(final int blockX, final int blockZ) {
		return this.rivers == null ? null : this.rivers.at(blockX, blockZ);
	}

	/** The lower of two heights, without an edge where they meet. */
	private static double soft(final double height, final double most) {
		double near = Math.max(0.0, SOFT - Math.abs(height - most)) / SOFT;
		return Math.min(height, most) - near * near * 1.5;
	}

	/** The land without its rivers. */
	Place dry(final int blockX, final int blockZ) {
		Place place = new Place();
		double height = this.smoothLand(blockX, blockZ, place);
		if (height > 0.0) {
			// How steep the smooth land is, before water works on it.
			double slopeX = (this.smoothLand(blockX + STEP, blockZ, null) - height) / STEP;
			double slopeZ = (this.smoothLand(blockX, blockZ + STEP, null) - height) / STEP;
			height = this.eroded(blockX, blockZ, height, slopeX, slopeZ, place);
		}

		double river = this.rivers != null ? 0.0 : place.river * (1.0 - ramp(height, 8.0, 16.0));
		place.river = river;
		height = height * (1.0 - river) - 6.0 * river;
		place.height = SEA + (height < BENDS_FROM ? height : BENDS_FROM + BEND * (1.0 - Math.exp((BENDS_FROM - height) / BEND)));
		place.variety = this.variety.value(blockX / 520.0, blockZ / 520.0);
		return place;
	}

	private double eroded(final double x, final double z, final double smooth, final double startX, final double startZ, final Place place) {
		double height = smooth;
		double slopeX = startX;
		double slopeZ = startZ;
		double[] wave = new double[2];
		double length = 700.0 * this.size;
		double sharp = 0.15 + 0.75 * place.young * place.uplift;
		double shore = ramp(smooth, 2.0, 40.0);
		double relief = 0.0;
		for (int octave = 0; octave < 5; octave++) {
			double steep = Math.sqrt(slopeX * slopeX + slopeZ * slopeZ);
			double acrossX = steep > 1.0E-6 ? -slopeZ / steep : 1.0;
			double acrossZ = steep > 1.0E-6 ? slopeX / steep : 0.0;
			this.gullies.wave(x / length + octave * 7.7, z / length - octave * 3.3, acrossX, acrossZ, wave);
			// Water needs a slope to dig. Steeper slopes get deeper gullies, up to a point.
			double depth = shore * length * CUT * steep * steep / (0.10 + steep * steep);
			double round = 0.5 * wave[0] - 0.5;
			double crested = -Math.sqrt(Math.max(0.0, 0.5 - 0.5 * wave[0]));
			height += depth * (sharp * crested + (1.0 - sharp) * round + 0.45);
			relief = octave == 0 ? wave[0] : relief;
			double turn = -wave[1] * depth * Math.PI * 0.9 / length;
			slopeX += turn * acrossX;
			slopeZ += turn * acrossZ;
			length *= 0.47;
		}

		place.crest = Math.clamp(0.75 * place.crest + 0.25 * (0.5 + 0.5 * relief), 0.0, 1.0);
		return Math.max(height, Math.min(smooth, 1.0));
	}

	/** The land without gullies, in blocks above the sea. */
	private double smoothLand(final double blockX, final double blockZ, final Place place) {
		double x = blockX / this.size;
		double z = blockZ / this.size;
		double wx = x + 300.0 * this.warpX.value(x / 1700.0, z / 1700.0) + 60.0 * this.warpX.value(x / 430.0 + 40.0, z / 430.0);
		double wz = z + 300.0 * this.warpZ.value(x / 1700.0, z / 1700.0) + 60.0 * this.warpZ.value(x / 430.0 + 40.0, z / 430.0);

		// Continents. The small shapes only roughen the coast, so there are few scraps of land at sea.
		double broad = 0.17 + 0.75 * this.continents.value(wx / 7500.0, wz / 7500.0) + 0.25 * this.continents.value(wx / 3400.0 + 9.0, wz / 3400.0);
		double rough = 1.0 - ramp(Math.abs(broad), 0.12, 0.4);
		double inland = broad;
		if (rough > 0.0) {
			inland += rough * (0.10 * this.continents.value(wx / 1300.0 + 5.0, wz / 1300.0) + 0.05 * this.continents.value(wx / 520.0, wz / 520.0 + 7.0) + 0.02 * this.continents.value(wx / 190.0, wz / 190.0 + 3.0));
		}

		if (place != null) {
			place.inland = inland;
		}

		if (inland <= 0.0) {
			if (place != null) {
				place.aside = 1.0;
			}

			return -46.0 * smooth(ramp(-inland, 0.0, 0.42)) - 3.0 * ramp(-inland, 0.0, 0.02);
		}

		// Ranges run along the lines where a broad noise is 0, and end where another one is low.
		double line = Math.abs(this.belts.value(wx / 7600.0, wz / 7600.0) + 0.14 * this.belts.value(wx / 2300.0, wz / 2300.0 + 11.0));
		double belt = (1.0 - ramp(line, 0.0, 0.50)) * ramp(this.gaps.value(x / 5200.0, z / 5200.0), -0.75, -0.25) * ramp(inland, 0.02, 0.32);
		double uplift = smooth(belt);
		double young = smooth(ramp(this.age.value(x / 4300.0, z / 4300.0), -0.35, 0.35));

		// Lowlands rise slowly from the coast, so water knows where to go.
		double hilly = ramp(this.hilliness.value(x / 2000.0, z / 2000.0), -0.4, 0.6);
		double hill = 0.5 + 0.5 * this.hills.value(wx / 700.0, wz / 700.0);
		double low = 2.0 + 34.0 * smooth(ramp(inland, 0.0, 0.9)) + ramp(inland, 0.01, 0.12) * ((5.0 + 38.0 * hilly) * hill * hill + (1.0 + 2.0 * hilly) * this.hills.value(x / 210.0 + 3.0, z / 210.0));
		// Broad valleys that lead to the sea.
		double course = Math.abs(this.valleys.value(wx / 3400.0, wz / 3400.0) + 0.10 * this.valleys.value(wx / 700.0, wz / 700.0 + 2.0));
		double valley = 1.0 - smooth(ramp(course, 0.0, 0.22));
		low *= 1.0 - valley * 0.75 * (1.0 - 0.8 * uplift);

		double height = low;
		double crest = 0.0;
		if (uplift > 0.0) {
			double bend = 0.34 - 0.24 * young;
			double first = ridge(this.massifs.value(wx / 2400.0, wz / 2400.0), bend);
			double second = ridge(this.massifs.value(wx / 850.0 + 20.0, wz / 850.0 - 7.0), bend);
			crest = first * (0.74 + 0.26 * second);
			double summit = 0.80 + 0.42 * this.summits.value(x / 2100.0, z / 2100.0);
			double top = (230.0 + 260.0 * young) * summit * this.tall;
			// Gentle at the foot, steep at the top.
			double profile = 0.45 * crest + 0.55 * Math.pow(crest, 2.0 + 1.6 * young);
			height += uplift * top * (0.22 + 0.78 * profile * (0.3 + 0.7 * uplift));
		}

		if (place != null) {
			place.uplift = uplift;
			place.young = young;
			place.crest = crest;
			place.aside = ramp(course, 0.016, 0.22);
			place.river = (1.0 - ramp(course, 0.004, 0.016)) * (1.0 - ramp(inland, 0.10, 0.25));
		}

		return height * smooth(ramp(inland, -0.005, 0.03)) + ramp(inland, 0.0, 0.01);
	}

	/** 1 on the lines where the noise is 0. A larger bend makes them rounder. */
	private static double ridge(final double noise, final double bend) {
		return 1.0 - (Math.sqrt(noise * noise + bend * bend) - bend) / (Math.sqrt(1.0 + bend * bend) - bend);
	}
}
