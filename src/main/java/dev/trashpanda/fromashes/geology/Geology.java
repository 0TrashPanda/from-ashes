package dev.trashpanda.fromashes.geology;

import org.jspecify.annotations.Nullable;

/**
 * What the ground consists of at any position. Everything follows from the world seed, so terrain generation and
 * loose rocks on the surface always agree. It only decides which block goes where. What a block consists of stands in {@link RockVariety}.
 *
 * <p>There are no ore blocks. A mineral fills a large body of rock, often more than a hundred blocks across, and gets gradually
 * richer towards the middle. You find the edge, follow it inwards and open a quarry. Bodies follow the rock and the processes that
 * made them, not depth: flint in limestone, iron through whole beds of sandstone, copper in basalt,
 * pyrite in granite. Above {@link #OXIDISED_ABOVE}
 * air and water have turned copper into green malachite; below it the metal itself remains.
 */
public final class Geology {
	/** From this concentration on, you can see the mineral in the rock. */
	public static final float VISIBLE = 0.05F;
	/** Flint never fills the limestone; there is always chalk between the nodules. */
	private static final float MOST_FLINT = 0.6F;
	private static final float MOST_PYRITE = 0.75F;
	private static final int OXIDISED_ABOVE = 45;
	static final int BED_CYCLE = 36;
	static final int LIMESTONE_BED = 20;
	static final int SEDIMENT_FLOOR = -20;
	static final int LAVA_FLOOR = -36;
	static final float DYKE = 0.03F;
	/** How much richer or poorer a single block in a body can be than the rock around it. */
	private static final float MIXED = 0.13F;
	/** Slopes are measured over this many blocks. */
	private static final int SPAN = 4;
	static final float VOLCANIC_ABOVE = 0.23F;
	static final float GRANITIC_ABOVE = 0.03F;

	private final long seed;
	private final LatticeNoise regions;
	private final LatticeNoise regionEdges;
	private final LatticeNoise folds;
	private final LatticeNoise smallFolds;
	private final LatticeNoise dykes;
	private final LatticeNoise flintField;
	private final LatticeNoise ironField;
	private final LatticeNoise copperField;
	private final LatticeNoise copperDepth;
	private final LatticeNoise richness;
	private final LatticeNoise grain;
	private final LatticeNoise stains;
	private final LatticeNoise pyriteField;
	private final LatticeNoise weathering;
	private final RockBorders borders;

	public Geology(final long seed) {
		this.seed = seed;
		this.regions = new LatticeNoise(seed, 1, 700.0F);
		this.regionEdges = new LatticeNoise(seed, 2, 140.0F);
		this.folds = new LatticeNoise(seed, 3, 180.0F);
		this.smallFolds = new LatticeNoise(seed, 4, 45.0F);
		this.dykes = new LatticeNoise(seed, 5, 130.0F);
		this.ironField = new LatticeNoise(seed, 6, 300.0F);
		this.copperField = new LatticeNoise(seed, 7, 300.0F);
		this.stains = new LatticeNoise(seed, 8, 9.0F);
		this.flintField = new LatticeNoise(seed, 9, 220.0F);
		this.copperDepth = new LatticeNoise(seed, 10, 90.0F, 50.0F);
		this.richness = new LatticeNoise(seed, 11, 26.0F, 9.0F);
		this.grain = new LatticeNoise(seed, 12, 1.7F);
		this.pyriteField = new LatticeNoise(seed, 13, 220.0F);
		this.weathering = new LatticeNoise(seed, 40, 3.7F, 2.2F);
		this.borders = new RockBorders(this);
	}

	public Column column(final int x, final int z) {
		return new Column(x, z);
	}

	/** Which rock a body of a mineral has where it is this rich. The limits are chosen so that a body as a whole holds about as much as its concentration says. */
	static RockVariety variety(final Mineral mineral, final float concentration) {
		return switch (mineral) {
			case FLINT -> concentration < 0.2F ? RockVariety.CHALK : concentration < 0.45F ? RockVariety.FLINTY_LIMESTONE : RockVariety.CHERT;
			case HEMATITE -> concentration < 0.13F ? RockVariety.RUSTY_SANDSTONE : RockVariety.BANDED_IRONSTONE;
			case NATIVE_COPPER -> concentration < 0.2F ? RockVariety.BUBBLY_BASALT : RockVariety.COPPER_LODE;
			case MALACHITE -> concentration < 0.35F ? RockVariety.WEATHERED_BASALT : RockVariety.GREEN_COPPER_ROCK;
			case PYRITE -> concentration < 0.11F ? RockVariety.GRANITE : RockVariety.PYRITE_VEIN;
			case QUARTZ, CALCITE, MICA, MAGNETITE -> throw new IllegalArgumentException(mineral + " has no bodies");
		};
	}

	private float region(final int x, final int z) {
		return this.regions.sample(x, z) + 0.15F * this.regionEdges.sample(x, z);
	}

	/** How steep a field is, from three of its points. */
	private static float slope(final float here, final float east, final float south) {
		return (float) Math.hypot(east - here, south - here) / SPAN;
	}

	/** How far the soil reaches into the rock, or the rock into the soil, from -1 to 1. */
	float weathering(final int x, final int y, final int z) {
		return this.weathering.sample(x, y, z);
	}

	long seed() {
		return this.seed;
	}

	/** 0 at {@code from}, 1 at {@code to}. */
	static float ramp(final float value, final float from, final float to) {
		return Math.clamp((value - from) / (to - from), 0.0F, 1.0F);
	}

	/** Everything that is the same from top to bottom. Reuse it when looking at several heights, from top to bottom if you can, but only in one thread. */
	public final class Column {
		private final int x;
		private final int z;
		private final float region;
		private final float fold;
		/** How far the middle of a dyke is, on both sides of 0. */
		private final float dyke;
		private final float flint;
		private final float iron;
		private final float copper;
		private final float pyrite;
		private final boolean stained;

		/** Only what lies near a border needs these. */
		private float regionSlope = Float.NaN;
		private float dykeSlope = Float.NaN;
		private final LatticeNoise.Line richness;
		private final LatticeNoise.Line grain;
		private final LatticeNoise.Line copperDepth;
		private final RockBorders.Lines borders;

		private Column(final int x, final int z) {
			this.x = x;
			this.z = z;
			this.region = Geology.this.region(x, z);
			this.richness = Geology.this.richness.line(x, z);
			this.grain = Geology.this.grain.line(x, z);
			this.copperDepth = Geology.this.copperDepth.line(x, z);
			this.borders = Geology.this.borders.lines(x, z);
			this.fold = 14.0F * Geology.this.folds.sample(x, z) + 4.0F * Geology.this.smallFolds.sample(x, z);
			this.dyke = Geology.this.dykes.sample(x, z);
			this.flint = MOST_FLINT * ramp(Geology.this.flintField.sample(x, z), 0.25F, 0.7F);
			this.iron = ramp(Geology.this.ironField.sample(x, z), 0.33F, 0.8F);
			this.copper = ramp(Geology.this.copperField.sample(x, z), 0.33F, 0.8F);
			this.pyrite = MOST_PYRITE * ramp(Geology.this.pyriteField.sample(x, z), 0.3F, 0.75F);
			this.stained = Geology.this.stains.sample(x, z) > 0.05F;
		}

		/** Which kind of rock the area has, for {@link Landforms}. */
		float region() {
			return this.region;
		}

		/** Region borders lean, so they do not look like walls. */
		float region(final int y) {
			return this.region + (y - 64) * 0.0008F;
		}

		/** How much the region changes over one block here. */
		float regionSlope() {
			if (Float.isNaN(this.regionSlope)) {
				this.regionSlope = slope(this.region, Geology.this.region(this.x + SPAN, this.z), Geology.this.region(this.x, this.z + SPAN));
			}

			return this.regionSlope;
		}

		/** Up to {@link Geology#DYKE} away from 0 lies the basalt of a dyke, if the rock is granite. */
		float dyke() {
			return this.dyke;
		}

		float dykeSlope() {
			if (Float.isNaN(this.dykeSlope)) {
				this.dykeSlope = slope(this.dyke, Geology.this.dykes.sample(this.x + SPAN, this.z), Geology.this.dykes.sample(this.x, this.z + SPAN));
			}

			return this.dykeSlope;
		}

		RockBorders.Lines borders() {
			return this.borders;
		}

		/** How many blocks the beds are bent down here. */
		float fold() {
			return this.fold;
		}

		public Rock rock(final int y) {
			float region = this.region(y);
			float level = y + this.fold;

			if (region > VOLCANIC_ABOVE) {
				return level < LAVA_FLOOR ? Rock.GRANITE : Rock.BASALT;
			}

			if (region > GRANITIC_ABOVE || level < SEDIMENT_FLOOR) {
				return Math.abs(this.dyke) < DYKE ? Rock.BASALT : Rock.GRANITE;
			}

			return Math.floorMod((int) Math.floor(level), BED_CYCLE) < LIMESTONE_BED ? Rock.LIMESTONE : Rock.SANDSTONE;
		}

		/** How much of the rock at this height is the mineral, from 0 to 1. Always 0 outside its host rock. */
		public float concentration(final Mineral mineral, final int y) {
			return this.rock(y) == mineral.host() ? this.inHost(mineral, y) : 0.0F;
		}

		/** The mineral you can see in the rock at this height, if there is enough of one. */
		public @Nullable Mineral visibleMineral(final Rock rock, final int y) {
			Mineral mineral = this.mainMineral(rock, y);
			return this.inHost(mineral, y) >= VISIBLE ? mineral : null;
		}

		/** The block that belongs at this height. */
		public RockVariety variety(final int y) {
			return RockBorders.variety(this, y);
		}

		private Mineral mainMineral(final Rock rock, final int y) {
			return switch (rock) {
				case LIMESTONE -> Mineral.FLINT;
				case SANDSTONE -> Mineral.HEMATITE;
				case BASALT -> this.oxidised(y) ? Mineral.MALACHITE : Mineral.NATIVE_COPPER;
				case GRANITE -> Mineral.PYRITE;
			};
		}

		/** The mineral that discolours the soil on top of this rock: a sign of a deposit, not proof of a rich one. Pyrite rusts too, so
		 * orange ground is not always iron. */
		public @Nullable Mineral stain(final int surfaceY) {
			if (!this.stained || this.iron == 0.0F && this.copper == 0.0F && this.pyrite == 0.0F) {
				return null;
			}

			return switch (this.rock(surfaceY)) {
				case LIMESTONE, SANDSTONE -> this.iron > 0.15F ? Mineral.HEMATITE : null;
				case BASALT -> this.copper > 0.15F ? Mineral.MALACHITE : null;
				case GRANITE -> this.pyrite > 0.15F ? Mineral.PYRITE : null;
			};
		}

		/** How far into a body of this mineral the area is, from 0 outside to 1 at its heart, whatever the rock there. */
		public float field(final Mineral mineral) {
			return switch (mineral) {
				case HEMATITE -> this.iron;
				case NATIVE_COPPER, MALACHITE -> this.copper;
				case FLINT -> this.flint;
				case PYRITE -> this.pyrite;
				case QUARTZ, CALCITE, MICA, MAGNETITE -> 0.0F;
			};
		}

		/** The variety of a rock if it lies here, wherever the drawn border is. {@code uneven} mixes poorer and richer blocks, from -1 to 1. */
		RockVariety variety(final Rock rock, final int y, final float uneven) {
			Mineral mineral = this.mainMineral(rock, y);
			float concentration = this.inHost(mineral, y);
			// Little of a mineral stays close to its body.
			concentration += MIXED * ramp(concentration, 0.0F, MIXED) * uneven;
			return concentration < VISIBLE ? RockVariety.plain(rock) : Geology.variety(mineral, concentration);
		}

		/** Whether this rock can hold more than traces of its mineral here. */
		boolean hasBody(final Rock rock) {
			return switch (rock) {
				case LIMESTONE -> this.flint > 0.0F;
				case SANDSTONE -> this.iron > 0.0F;
				case GRANITE -> this.pyrite > 0.0F;
				case BASALT -> this.copper > 0.0F;
			};
		}

		private float inHost(final Mineral mineral, final int y) {
			float body = switch (mineral) {
				case FLINT -> this.flint;
				case PYRITE -> this.pyrite;
				case HEMATITE -> this.iron;
				case MALACHITE -> this.copper(y, this.oxidised(y));
				case NATIVE_COPPER -> this.copper(y, !this.oxidised(y));
				case QUARTZ, CALCITE, MICA, MAGNETITE -> 0.0F;
			};
			if (body == 0.0F) {
				return 0.0F;
			}

			// Richer and poorer streaks, and a rough edge instead of a drawn line.
			float streaks = 0.8F + 0.35F * this.richness.sample(y);
			return Math.clamp(body * streaks + 0.06F * this.grain.sample(y), 0.0F, 1.0F);
		}

		private float copper(final int y, final boolean mainForm) {
			if (this.copper == 0.0F) {
				return 0.0F;
			}

			float body = this.copper * ramp(this.copperDepth.sample(y), -0.5F, 0.1F);
			return mainForm ? body : body * 0.1F;
		}

		private boolean oxidised(final int y) {
			return y + this.fold > OXIDISED_ABOVE;
		}
	}
}
