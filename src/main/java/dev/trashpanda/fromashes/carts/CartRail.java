package dev.trashpanda.fromashes.carts;

import net.minecraft.world.level.block.RailBlock;

/** A rail that decides how fast and how far a cart rolls on it. Every other rail counts as iron. */
public final class CartRail extends RailBlock {
	private final double fastest;
	private final double keeps;

	/** The top speed in blocks per tick, and the part of its speed a cart keeps each tick. */
	public CartRail(final double fastest, final double keeps, final Properties properties) {
		super(properties);
		this.fastest = fastest;
		this.keeps = keeps;
	}

	double fastest() {
		return this.fastest;
	}

	double keeps() {
		return this.keeps;
	}
}
