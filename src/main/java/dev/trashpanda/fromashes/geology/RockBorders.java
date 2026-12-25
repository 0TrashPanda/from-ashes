package dev.trashpanda.fromashes.geology;

/**
 * What lies where two rocks meet. {@link Geology} draws the bodies and beds as smooth shapes. This makes their borders uneven, and puts rock in between that
 * holds some of both. It moves nothing by more than a few blocks, and as often one way as the other.
 *
 * <p>Distances are in blocks: 0 on the border, positive inside the rock that is asked about.
 */
final class RockBorders {
	/** Nothing further from a border than this is changed. */
	private static final float REACH = 13.0F;
	private static final float BED_REACH = 4.5F;
	/** The most that borders are moved. */
	private static final float WAVES = 2.0F;
	private static final float CRUMBS = 2.7F;
	/** A field that is nearly flat has no clear border, and dividing by its slope would put one far away. */
	private static final float FLATTEST_REGION = 0.0015F;
	private static final float FLATTEST_DYKE = 0.005F;
	/** The steepest that the regions can be, to see soon that no border is near. */
	private static final float STEEPEST_REGION = 0.0075F;
	private static final float STEEPEST_DYKE = 0.024F;

	/** Beds bend up and down over a few steps. */
	private final LatticeNoise waves;
	private final LatticeNoise crumbs;
	/** Flat pockets of one bed in the other. */
	private final LatticeNoise lenses;
	private final LatticeNoise uneven;

	RockBorders(final Geology geology) {
		this.waves = new LatticeNoise(geology.seed(), 41, 13.0F, 9.0F);
		this.crumbs = new LatticeNoise(geology.seed(), 42, 3.3F, 2.3F);
		this.lenses = new LatticeNoise(geology.seed(), 43, 9.0F, 1.9F);
		this.uneven = new LatticeNoise(geology.seed(), 44, 3.1F, 2.1F);
	}

	Lines lines(final int x, final int z) {
		return new Lines(this.waves.line(x, z), this.crumbs.line(x, z), this.lenses.line(x, z), this.uneven.line(x, z));
	}

	static RockVariety variety(final Geology.Column column, final int y) {
		float region = column.region(y);
		float level = y + column.fold();
		float granite = granite(column, region, level);
		if (granite < -REACH) {
			return beds(column, y, level);
		}

		float basalt = basalt(column, region, level);
		if (granite > REACH && Math.abs(basalt) > REACH) {
			return variety(column, basalt > 0.0F ? Rock.BASALT : Rock.GRANITE, y);
		}

		float moved = column.borders().moved(y);
		if (granite + moved < -3.0F) {
			return beds(column, y, level);
		}

		// Granite pushed up into the beds. It broke them, and its own skin was squeezed.
		if (granite + moved < 2.5F) {
			return RockVariety.BROKEN_ROCK;
		}

		// Dykes are narrow, so their sides move less.
		float inside = basalt + (region > Geology.VOLCANIC_ABOVE ? 1.0F : 0.7F) * moved;
		if (inside > 0.0F) {
			boolean pieces = inside < 4.0F && column.borders().lenses.sample(y) > 0.1F + 0.15F * inside;
			return pieces ? RockVariety.BASALT_WITH_GRANITE : variety(column, Rock.BASALT, y);
		}

		if (inside > -0.9F) {
			return RockVariety.BAKED_GRANITE;
		}

		RockVariety variety = variety(column, Rock.GRANITE, y);
		if (variety != RockVariety.GRANITE) {
			return variety;
		}

		// The heat got further in some places than in others.
		if (inside > -2.2F - 2.2F * column.borders().lenses.sample(y)) {
			return RockVariety.BAKED_GRANITE;
		}

		return granite + 1.5F * moved < 7.0F ? RockVariety.GNEISS : variety;
	}

	/** Inside the granite, or the basalt that came through it, seen from the beds. */
	private static float granite(final Geology.Column column, final float region, final float level) {
		float below = Geology.SEDIMENT_FLOOR - level;
		float across = region - Geology.GRANITIC_ABOVE;
		return Math.max(below, blocks(across, STEEPEST_REGION, column, true));
	}

	/** Inside the basalt, seen from the granite. */
	private static float basalt(final Geology.Column column, final float region, final float level) {
		float body = Math.min(level - Geology.LAVA_FLOOR, blocks(region - Geology.VOLCANIC_ABOVE, STEEPEST_REGION, column, true));
		return region > Geology.VOLCANIC_ABOVE ? body : Math.max(body, blocks(Geology.DYKE - Math.abs(column.dyke()), STEEPEST_DYKE, column, false));
	}

	/** Turns a difference in a field into blocks. Only looks closer when the border may be near. */
	private static float blocks(final float difference, final float steepest, final Geology.Column column, final boolean region) {
		float atLeast = difference / steepest;
		if (Math.abs(atLeast) > REACH) {
			return atLeast;
		}

		return difference / (region ? Math.max(FLATTEST_REGION, column.regionSlope()) : Math.max(FLATTEST_DYKE, column.dykeSlope()));
	}

	private static RockVariety beds(final Geology.Column column, final int y, final float level) {
		float up = level - Geology.BED_CYCLE * (float) Math.floor(level / Geology.BED_CYCLE);
		float limestone = up < Geology.LIMESTONE_BED ? Math.min(up, Geology.LIMESTONE_BED - up) : -Math.min(up - Geology.LIMESTONE_BED, Geology.BED_CYCLE - up);
		if (Math.abs(limestone) > BED_REACH + WAVES) {
			return variety(column, limestone > 0.0F ? Rock.LIMESTONE : Rock.SANDSTONE, y);
		}

		float inside = limestone + column.borders().moved(y);
		float deep = Math.abs(inside);
		// Pockets of the other bed, the more the closer it is.
		float pocket = deep < BED_REACH ? column.borders().lenses.sample(y) - 0.09F * deep : 0.0F;
		if (pocket > 0.3F) {
			inside = -inside;
			deep = 0.0F;
		}

		RockVariety variety = variety(column, inside > 0.0F ? Rock.LIMESTONE : Rock.SANDSTONE, y);
		boolean plain = variety == RockVariety.LIMESTONE || variety == RockVariety.SANDSTONE;
		if (deep < (plain ? 1.6F : 0.6F) || plain && pocket > 0.12F) {
			return inside > 0.0F ? RockVariety.SANDY_LIMESTONE : RockVariety.LIMY_SANDSTONE;
		}

		return variety;
	}

	private static RockVariety variety(final Geology.Column column, final Rock rock, final int y) {
		return column.variety(rock, y, column.hasBody(rock) ? column.borders().uneven.sample(y) : 0.0F);
	}

	/** The noise at one place. */
	record Lines(LatticeNoise.Line waves, LatticeNoise.Line crumbs, LatticeNoise.Line lenses, LatticeNoise.Line uneven) {
		/** How far a border is moved here. */
		private float moved(final int y) {
			return WAVES * this.waves.sample(y) + CRUMBS * this.crumbs.sample(y);
		}
	}
}
