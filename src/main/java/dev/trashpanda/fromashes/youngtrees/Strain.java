package dev.trashpanda.fromashes.youngtrees;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** What somebody does to a young tree that still stands: bends it by hand, or cuts around its foot. */
public enum Strain implements StringRepresentable {
	NONE(null, 0.0F, 1.0F),
	/** Only a ring in the bark. */
	RINGED(null, 0.0F, 0.85F),
	NOTCHED(null, 0.0F, 0.6F),
	/** It hardly holds. The next cut brings it down, or a push. */
	THIN(null, 0.0F, 0.34F),
	PUSHED_NORTH(Direction.NORTH, Strain.PUSHED, 1.0F),
	PUSHED_EAST(Direction.EAST, Strain.PUSHED, 1.0F),
	PUSHED_SOUTH(Direction.SOUTH, Strain.PUSHED, 1.0F),
	PUSHED_WEST(Direction.WEST, Strain.PUSHED, 1.0F),
	BENT_NORTH(Direction.NORTH, Strain.BENT, 1.0F),
	BENT_EAST(Direction.EAST, Strain.BENT, 1.0F),
	BENT_SOUTH(Direction.SOUTH, Strain.BENT, 1.0F),
	BENT_WEST(Direction.WEST, Strain.BENT, 1.0F),
	/** It springs back, and a little too far. */
	BACK_NORTH(Direction.NORTH, Strain.BACK, 1.0F),
	BACK_EAST(Direction.EAST, Strain.BACK, 1.0F),
	BACK_SOUTH(Direction.SOUTH, Strain.BACK, 1.0F),
	BACK_WEST(Direction.WEST, Strain.BACK, 1.0F);

	/** How many cuts it takes: one to each notch, and one more. */
	static final int CUTS = 4;

	private static final float PUSHED = 0.55F;
	private static final float BENT = 1.0F;
	private static final float BACK = -0.3F;
	/** How far a trunk gives way for each block it is high, times that height again. */
	private static final float GIVES = 0.055F;
	private static final Strain[] ALL = values();
	private static final int SIDES = 4;

	private final @Nullable Direction leans;
	private final float far;
	private final float left;

	Strain(final @Nullable Direction leans, final float far, final float left) {
		this.leans = leans;
		this.far = far;
		this.left = left;
	}

	/** Which way it was pushed, or null. */
	public @Nullable Direction leans() {
		return this.leans;
	}

	/** How far it leans that way, so many blocks above the ground. */
	public float lean(final float height) {
		return this.far * GIVES * height * height;
	}

	/** Which part of its thickness still holds in the notch. */
	public float left() {
		return this.left;
	}

	public boolean isNotched() {
		return this.left < 1.0F;
	}

	/** After one more cut. Null: it falls. */
	@Nullable Strain deeper() {
		return switch (this) {
			case RINGED -> NOTCHED;
			case NOTCHED -> THIN;
			case THIN -> null;
			default -> RINGED;
		};
	}

	static Strain pushed(final Direction to) {
		return switch (to) {
			case NORTH -> PUSHED_NORTH;
			case EAST -> PUSHED_EAST;
			case SOUTH -> PUSHED_SOUTH;
			case WEST -> PUSHED_WEST;
			default -> NONE;
		};
	}

	/** What comes after it, without anybody doing anything. */
	Strain next() {
		return this.leans == null || this.far == BACK ? NONE : ALL[this.ordinal() + SIDES];
	}

	/** In ticks. */
	int lasts() {
		return this.far == BENT ? 5 : 2;
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
