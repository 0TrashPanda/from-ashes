package dev.trashpanda.fromashes.pottery;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** What clay can become. More clay makes a bigger pot. */
public enum Shape implements StringRepresentable {
	BOWL(3),
	JUG(5),
	POT(6),
	JAR(8);

	static final int MOST_CLAY = JAR.clay;

	private final int clay;

	Shape(final int clay) {
		this.clay = clay;
	}

	int clay() {
		return this.clay;
	}

	/** What exactly this much clay makes. */
	static @Nullable Shape of(final int clay) {
		for (Shape shape : values()) {
			if (shape.clay == clay) {
				return shape;
			}
		}

		return null;
	}

	/** The smallest shape that needs more than this. */
	static @Nullable Shape after(final int clay) {
		for (Shape shape : values()) {
			if (shape.clay > clay) {
				return shape;
			}
		}

		return null;
	}

	Component displayName() {
		return Component.translatable("pottery.from-ashes." + this.getSerializedName());
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
