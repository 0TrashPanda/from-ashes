package dev.trashpanda.fromashes.geology;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

import static dev.trashpanda.fromashes.geology.Mineral.CALCITE;
import static dev.trashpanda.fromashes.geology.Mineral.FLINT;
import static dev.trashpanda.fromashes.geology.Mineral.HEMATITE;
import static dev.trashpanda.fromashes.geology.Mineral.MAGNETITE;
import static dev.trashpanda.fromashes.geology.Mineral.MALACHITE;
import static dev.trashpanda.fromashes.geology.Mineral.MICA;
import static dev.trashpanda.fromashes.geology.Mineral.NATIVE_COPPER;
import static dev.trashpanda.fromashes.geology.Mineral.PYRITE;
import static dev.trashpanda.fromashes.geology.Mineral.QUARTZ;

/**
 * The blocks of natural rock, and what each consists of: a share of every mineral in percent, and rock for the rest. A block is its composition. It never
 * matters where it lies, and only world generation asks {@link Geology} which block belongs where.
 *
 * <p>Where two rocks meet lie blocks that hold some of both. They have no pieces of their own kind: what comes out are pieces of the rocks they are made of.
 *
 * <p>This is the only table. What comes out of a block also depends on how it is mined, see Extraction.
 */
public enum RockVariety {
	LIMESTONE(Rock.LIMESTONE, Map.of(FLINT, 3, CALCITE, 2, PYRITE, 1)),
	CHALK(Rock.LIMESTONE, Map.of(FLINT, 10, CALCITE, 2)),
	FLINTY_LIMESTONE(Rock.LIMESTONE, Map.of(FLINT, 35, CALCITE, 2, PYRITE, 1)),
	CHERT(Rock.LIMESTONE, Map.of(FLINT, 73, QUARTZ, 2, HEMATITE, 1)),

	SANDSTONE(Rock.SANDSTONE, Map.of(QUARTZ, 8, HEMATITE, 2, MAGNETITE, 1)),
	RUSTY_SANDSTONE(Rock.SANDSTONE, Map.of(HEMATITE, 15, QUARTZ, 6, MAGNETITE, 1)),
	BANDED_IRONSTONE(Rock.SANDSTONE, Map.of(HEMATITE, 45, MAGNETITE, 6, QUARTZ, 4)),

	GRANITE(Rock.GRANITE, Map.of(QUARTZ, 10, MICA, 3, MAGNETITE, 1, PYRITE, 1)),
	PYRITE_VEIN(Rock.GRANITE, Map.of(PYRITE, 40, QUARTZ, 20, MICA, 3, NATIVE_COPPER, 2)),

	BASALT(Rock.BASALT, Map.of(MAGNETITE, 3, NATIVE_COPPER, 1)),
	BUBBLY_BASALT(Rock.BASALT, Map.of(NATIVE_COPPER, 14, CALCITE, 3, MAGNETITE, 2, MALACHITE, 1)),
	COPPER_LODE(Rock.BASALT, Map.of(NATIVE_COPPER, 42, MALACHITE, 8, CALCITE, 5, QUARTZ, 3)),
	WEATHERED_BASALT(Rock.BASALT, Map.of(MALACHITE, 15, NATIVE_COPPER, 4, HEMATITE, 2, MAGNETITE, 2)),
	/** Water turned nearly all the copper into malachite. */
	GREEN_COPPER_ROCK(Rock.BASALT, Map.of(MALACHITE, 55, NATIVE_COPPER, 5)),

	/** Sand that was washed into the lime while it settled, and the other way round. */
	SANDY_LIMESTONE(Rock.LIMESTONE, Map.of(Rock.SANDSTONE, 32), Map.of(QUARTZ, 3, FLINT, 2, CALCITE, 1, HEMATITE, 1, PYRITE, 1)),
	LIMY_SANDSTONE(Rock.SANDSTONE, Map.of(Rock.LIMESTONE, 34), Map.of(QUARTZ, 5, FLINT, 1, CALCITE, 1, HEMATITE, 1, MAGNETITE, 1)),
	/** Pieces of granite and of the beds that broke when it pushed up, grown together again. */
	BROKEN_ROCK(Rock.GRANITE, Map.of(Rock.LIMESTONE, 28, Rock.SANDSTONE, 27), Map.of(QUARTZ, 6, MICA, 1, FLINT, 1, CALCITE, 1, HEMATITE, 1, MAGNETITE, 1)),
	/** Granite that was squeezed until its grains lay in bands. */
	GNEISS(Rock.GRANITE, GRANITE.percent),
	/** Granite that was baked dark by the lava next to it, with threads of basalt in its cracks. */
	BAKED_GRANITE(Rock.GRANITE, Map.of(Rock.BASALT, 10), Map.of(QUARTZ, 9, MICA, 3, MAGNETITE, 1)),
	/** Lava that tore off pieces of granite and set around them. */
	BASALT_WITH_GRANITE(Rock.BASALT, Map.of(Rock.GRANITE, 26), Map.of(QUARTZ, 3, MAGNETITE, 2, MICA, 1, NATIVE_COPPER, 1)),

	/** Rain, frost and roots have taken the top of each rock apart. It is still the same rock. */
	CRUMBLY_LIMESTONE(LIMESTONE),
	CRUMBLY_SANDSTONE(SANDSTONE),
	CRUMBLY_GRANITE(GRANITE),
	CRUMBLY_BASALT(BASALT);

	private final Rock rock;
	private final Map<Rock, Integer> rocks;
	private final Map<Mineral, Integer> percent;
	private final boolean crumbly;

	RockVariety(final Rock rock, final Map<Mineral, Integer> percent) {
		this(rock, Map.of(), percent);
	}

	RockVariety(final Rock rock, final Map<Rock, Integer> others, final Map<Mineral, Integer> percent) {
		this(rock, others, percent, false);
	}

	RockVariety(final RockVariety fresh) {
		this(fresh.rock, Map.of(), fresh.percent, true);
	}

	RockVariety(final Rock rock, final Map<Rock, Integer> others, final Map<Mineral, Integer> percent, final boolean crumbly) {
		this.rock = rock;
		this.crumbly = crumbly;
		Map<Rock, Integer> rocks = new EnumMap<>(Rock.class);
		rocks.putAll(others);
		rocks.put(rock, 100 - sum(others) - sum(percent));
		this.rocks = Collections.unmodifiableMap(rocks);
		this.percent = Collections.unmodifiableMap(new EnumMap<>(percent));
	}

	/** The ordinary form of a rock, which most of the ground is made of. */
	public static RockVariety plain(final Rock rock) {
		return switch (rock) {
			case LIMESTONE -> LIMESTONE;
			case SANDSTONE -> SANDSTONE;
			case GRANITE -> GRANITE;
			case BASALT -> BASALT;
		};
	}

	/** What is left of a rock where the weather and roots reach it. */
	public static RockVariety crumbly(final Rock rock) {
		return switch (rock) {
			case LIMESTONE -> CRUMBLY_LIMESTONE;
			case SANDSTONE -> CRUMBLY_SANDSTONE;
			case GRANITE -> CRUMBLY_GRANITE;
			case BASALT -> CRUMBLY_BASALT;
		};
	}

	/** What it is a variety of, or what most of it is. */
	public Rock rock() {
		return this.rock;
	}

	/** The minerals in it. */
	public Map<Mineral, Integer> percent() {
		return this.percent;
	}

	public int percent(final Mineral mineral) {
		return this.percent.getOrDefault(mineral, 0);
	}

	/** The rocks in it. Most have only one. Together with the minerals they are 100. */
	public Map<Rock, Integer> rocks() {
		return this.rocks;
	}

	/** Whether it has already fallen apart, so that much of it comes out as dust. */
	public boolean isCrumbly() {
		return this.crumbly;
	}

	/** Whether it lies between two rocks and holds some of both. */
	public boolean isMixed() {
		return this.rocks.size() > 1;
	}

	private static int sum(final Map<?, Integer> shares) {
		return shares.values().stream().mapToInt(Integer::intValue).sum();
	}
}
