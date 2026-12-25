package dev.trashpanda.fromashes.youngtrees;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** Of a young tree, from the ground up. */
public enum Part implements StringRepresentable {
	/** What a cut hazel leaves in the ground. */
	STUMP(8.0, 4.0),
	FOOT(7.0, 16.0),
	STEM(6.0, 16.0),
	TOP(4.0, 16.0);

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
