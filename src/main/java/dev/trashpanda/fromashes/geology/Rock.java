package dev.trashpanda.fromashes.geology;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** The rocks the ground is made of. */
public enum Rock implements StringRepresentable {
	LIMESTONE,
	SANDSTONE,
	GRANITE,
	BASALT;

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
