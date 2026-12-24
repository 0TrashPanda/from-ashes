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
	private static final int SEDIMENT_FLOOR = -20;
	private static final int LAVA_FLOOR = -36;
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
	}

	public Column column(final int x, final int z) {
		return new Column(x, z);
	}

	/** Which rock a body of a mineral has where it is this rich. The limits are chosen so that a body as a whole holds about as much as its concentration says. */
	static RockVariety variety(final Mineral mineral, final float concentration) {
		return switch (mineral) {
			case FLINT -> concentration < 0.2F ? RockVariety.CHALK : concentration < 0.52F ? RockVariety.FLINTY_LIMESTONE : RockVariety.CHERT;
			case HEMATITE -> concentration < 0.2F ? RockVariety.RUSTY_SANDSTONE : RockVariety.BANDED_IRONSTONE;
			case NATIVE_COPPER -> concentration < 0.2F ? RockVariety.BUBBLY_BASALT : RockVariety.COPPER_LODE;
			case MALACHITE -> concentration < 0.35F ? RockVariety.WEATHERED_BASALT : RockVariety.COPPER_LODE;
			case PYRITE -> concentration < 0.12F ? RockVariety.GRANITE : RockVariety.PYRITE_VEIN;
			case QUARTZ, CALCITE, MICA, MAGNETITE -> throw new IllegalArgumentException(mineral + " has no bodies");
		};
	}

	long seed() {
		return this.seed;
	}

	/** 0 at {@code from}, 1 at {@code to}. */
	static float ramp(final float value, final float from, final float to) {
		return Math.clamp((value - from) / (to - from), 0.0F, 1.0F);
	}

	/** Everything that is the same from top to bottom. Reuse it when looking at several heights. */
	public final class Column {
		private final int x;
		private final int z;
		private final float region;
		private final float fold;
		private final boolean dyke;
		private final float flint;
		private final float iron;
		private final float copper;
		private final float pyrite;
		private final boolean stained;

		private Column(final int x, final int z) {
			this.x = x;
			this.z = z;
			this.region = Geology.this.regions.sample(x, z) + 0.15F * Geology.this.regionEdges.sample(x, z);
			this.fold = 14.0F * Geology.this.folds.sample(x, z) + 4.0F * Geology.this.smallFolds.sample(x, z);
			this.dyke = Math.abs(Geology.this.dykes.sample(x, z)) < 0.03F;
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

		/** How many blocks the beds are bent down here. */
		float fold() {
			return this.fold;
		}

		public Rock rock(final int y) {
			// Region borders lean, so they do not look like walls.
			float region = this.region + (y - 64) * 0.0008F;
			float level = y + this.fold;

			if (region > VOLCANIC_ABOVE) {
				return level < LAVA_FLOOR ? Rock.GRANITE : Rock.BASALT;
			}

			if (region > GRANITIC_ABOVE || level < SEDIMENT_FLOOR) {
				return this.dyke ? Rock.BASALT : Rock.GRANITE;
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
			Rock rock = this.rock(y);
			Mineral mineral = this.mainMineral(rock, y);
			float concentration = this.inHost(mineral, y);
			return concentration < VISIBLE ? RockVariety.plain(rock) : Geology.variety(mineral, concentration);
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
			float streaks = 0.8F + 0.35F * Geology.this.richness.sample(this.x, y, this.z);
			return Math.clamp(body * streaks + 0.06F * Geology.this.grain.sample(this.x, y, this.z), 0.0F, 1.0F);
		}

		private float copper(final int y, final boolean mainForm) {
			if (this.copper == 0.0F) {
				return 0.0F;
			}

			float body = this.copper * ramp(Geology.this.copperDepth.sample(this.x, y, this.z), -0.5F, 0.1F);
			return mainForm ? body : body * 0.1F;
		}

		private boolean oxidised(final int y) {
			return y + this.fold > OXIDISED_ABOVE;
		}
	}
}
