package dev.trashpanda.fromashes.youngtrees;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** Of a young tree, from the ground up. */
public enum Part implements StringRepresentable {
	/** The torn end that stays in the ground when it is cut. */
	STUMP(6.0, 6.0),
	FOOT(5.0, 16.0),
	STEM(4.0, 16.0),
	TOP(3.0, 16.0);

	private final double width;
	private final double height;

	Part(final double width, final double height) {
		this.width = width;
		this.height = height;
	}

	/** In sixteenths of a block. */
	public double width() {
		return this.width;
	}

	public double height() {
		return this.height;
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
