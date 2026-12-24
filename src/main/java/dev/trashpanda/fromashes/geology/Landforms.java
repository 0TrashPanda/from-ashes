package dev.trashpanda.fromashes.geology;

/**
 * How the rock below shapes the land. Takes the height the land would have had and changes it a little: basalt becomes plateaus,
 * limestone and sandstone become steps that follow their beds, and granite stays round but loses its soil.
 *
 * <p>It is a hint. Low land keeps its shape, some areas show nothing at all, and it fades out before the rock changes. The rock itself
 * does not depend on any of this: {@link Geology} decides, and this only reads it. Does not touch Minecraft.
 */
public final class Landforms {
	/** Land up to here keeps its shape, so coasts, rivers and low plains stay as they were. */
	public static final int LOW_LAND = 68;
	/** No height moves further than this. */
	public static final float MOST = 14.0F;
	/** How sharp the edge of a step is. 1 changes nothing. */
	private static final int SHARPNESS = 12;
	/** How much steeper than before the slope just above the low land may get. */
	private static final float RISE = 2.5F;
	private static final float FADE = 0.06F;
	private static final float FLOW = 30.0F;
	/** Halfway up a bed, so small bumps do not reach the next one. */
	private static final float ON_LIMESTONE = Geology.LIMESTONE_BED * 0.6F;
	private static final float ON_SANDSTONE = Geology.LIMESTONE_BED + (Geology.BED_CYCLE - Geology.LIMESTONE_BED) * 0.55F;
	private static final int THIN_SOIL_FROM = 74;
	private static final int THINNEST_SOIL_FROM = 120;

	private final Geology geology;
	private final LatticeNoise strength;
	private final LatticeNoise tables;
	private final LatticeNoise flows;
	private final LatticeNoise bare;

	public Landforms(final Geology geology) {
		this.geology = geology;
		this.strength = new LatticeNoise(geology.seed(), 14, 420.0F);
		this.tables = new LatticeNoise(geology.seed(), 15, 800.0F);
		this.flows = new LatticeNoise(geology.seed(), 16, 600.0F);
		this.bare = new LatticeNoise(geology.seed(), 17, 11.0F);
	}

	/** The new height of land that would have been this high. Higher land always stays higher, so water still finds its way down. */
	public float shape(final int x, final int z, final float height) {
		if (height <= LOW_LAND) {
			return height;
		}

		Geology.Column column = this.geology.column(x, z);
		float volcanic = Geology.ramp(column.region(), Geology.VOLCANIC_ABOVE, Geology.VOLCANIC_ABOVE + FADE);
		// Region borders lean, so the granite is a bit closer up here.
		float sedimentary = Geology.ramp(column.region(), Geology.GRANITIC_ABOVE - 0.03F, Geology.GRANITIC_ABOVE - 0.03F - FADE);
		float strength = (volcanic + sedimentary) * this.strength(x, z);
		if (strength == 0.0F) {
			return height;
		}

		float steps;
		if (volcanic > 0.0F) {
			steps = steps(height, 12.0F * this.flows.sample(x, z), FLOW);
		} else {
			float level = height + column.fold();
			float sandstone = this.sandstoneTables(x, z);
			steps = (1.0F - sandstone) * steps(level, ON_LIMESTONE, Geology.BED_CYCLE) + sandstone * steps(level, ON_SANDSTONE, Geology.BED_CYCLE) - column.fold();
		}

		float shaped = height + strength * (steps - height);
		return Math.max(LOW_LAND, Math.min(shaped, LOW_LAND + RISE * (height - LOW_LAND)));
	}

	/** Granite weathers slowly, so the soil on it is thin and the rock shows through, more so higher up. */
	public boolean isBare(final Geology.Column column, final int x, final int y, final int z) {
		if (y < THIN_SOIL_FROM || column.rock(y) != Rock.GRANITE) {
			return false;
		}

		float cover = 0.55F - 0.4F * Geology.ramp(y, THIN_SOIL_FROM, THINNEST_SOIL_FROM);
		return this.bare.sample(x, z) * this.strength(x, z) > cover;
	}

	/** From 0, where the land shows nothing, to 1. */
	float strength(final int x, final int z) {
		return Geology.ramp(this.strength.sample(x, z), -0.3F, 0.05F);
	}

	/** 0 where the flat land lies on limestone, 1 where it lies on sandstone. */
	float sandstoneTables(final int x, final int z) {
		return Geology.ramp(this.tables.sample(x, z), -0.05F, 0.05F);
	}

	/** Flat around {@code flat} and every {@code apart} blocks above and below it, steep halfway. */
	private static float steps(final float height, final float flat, final float apart) {
		float half = apart / 2.0F;
		float middle = (float) Math.floor((height - flat) / apart + 0.5F) * apart + flat;
		float away = (height - middle) / half;
		float bent = away;
		for (int i = 1; i < SHARPNESS; i++) {
			bent *= Math.abs(away);
		}

		return middle + bent * half;
	}
}
