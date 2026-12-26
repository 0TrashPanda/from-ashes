package dev.trashpanda.fromashes.masonry;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

/** What people make of rock. Every rock has all of these. */
public enum Form {
	/** Three chunks stacked into a dry wall. No tool needed, and you can take it apart again. */
	COBBLE("%s_cobble", "%s_cobble", Set.of(Shape.SLAB, Shape.STAIRS, Shape.WALL), 3),
	BRICKS("%s_bricks", "%s_brick", Set.of(Shape.SLAB, Shape.STAIRS, Shape.WALL), 3),
	POLISHED("polished_%s", "polished_%s", Set.of(Shape.SLAB, Shape.STAIRS), 3),
	/** Carved with a figure. */
	CHISELED("chiseled_%s", "chiseled_%s", Set.of(), 1),
	PILLAR("%s_pillar", "%s_pillar", Set.of(), 1),
	/** Brushed with lime where it stands. Taking it down gives the bare stone back, without the lime. */
	WHITEWASHED_COBBLE("whitewashed_%s_cobble", "whitewashed_%s_cobble", Set.of(), 3),
	WHITEWASHED_BRICKS("whitewashed_%s_bricks", "whitewashed_%s_brick", Set.of(), 3);

	private final String name;
	private final String partName;
	private final Set<Shape> shapes;
	private final int pictures;

	Form(final String name, final String partName, final Set<Shape> shapes, final int pictures) {
		this.name = name;
		this.partName = partName;
		this.shapes = shapes;
		this.pictures = pictures;
	}

	/** The whole block of this rock. */
	public String name(final String rock) {
		return this.name.formatted(rock);
	}

	public String name(final String rock, final Shape shape) {
		return this.partName.formatted(rock) + "_" + shape.id();
	}

	/** The parts you can make of the whole block. */
	public List<Shape> shapes() {
		return this.shapes.stream().sorted().toList();
	}

	/** How many pictures art/masonry_textures.py draws of it. */
	public int pictures() {
		return this.pictures;
	}

	/** What it is without its whitewash, or null if it has none. */
	public @Nullable Form bare() {
		return this == WHITEWASHED_COBBLE ? COBBLE : this == WHITEWASHED_BRICKS ? BRICKS : null;
	}

	/** Whether it is only stacked, which takes no tool, neither to build it nor to take it down. */
	public boolean isStacked() {
		return this == COBBLE || this == WHITEWASHED_COBBLE;
	}
}
