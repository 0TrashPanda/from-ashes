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
	WEATHERED_BASALT(Rock.BASALT, Map.of(MALACHITE, 20, NATIVE_COPPER, 4, HEMATITE, 2, MAGNETITE, 2));

	private final Rock rock;
	private final Map<Mineral, Integer> percent;

	RockVariety(final Rock rock, final Map<Mineral, Integer> percent) {
		this.rock = rock;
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

	/** What it is a variety of. */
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

	/** What is not mineral. */
	public int rockPercent() {
		return 100 - this.percent.values().stream().mapToInt(Integer::intValue).sum();
	}
}
