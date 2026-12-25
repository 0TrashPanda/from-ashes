package dev.trashpanda.fromashes.trunks;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** Where a bough comes from: any of the blocks that touch it, also over an edge or a corner. */
public enum From implements StringRepresentable {
	DOWN(0, -1, 0),
	WEST(-1, 0, 0),
	NORTH(0, 0, -1),
	SOUTH(0, 0, 1),
	EAST(1, 0, 0),
	UP(0, 1, 0),
	DOWN_WEST(-1, -1, 0),
	DOWN_NORTH(0, -1, -1),
	DOWN_SOUTH(0, -1, 1),
	DOWN_EAST(1, -1, 0),
	NORTH_WEST(-1, 0, -1),
	SOUTH_WEST(-1, 0, 1),
	NORTH_EAST(1, 0, -1),
	SOUTH_EAST(1, 0, 1),
	UP_WEST(-1, 1, 0),
	UP_NORTH(0, 1, -1),
	UP_SOUTH(0, 1, 1),
	UP_EAST(1, 1, 0),
	DOWN_NORTH_WEST(-1, -1, -1),
	DOWN_SOUTH_WEST(-1, -1, 1),
	DOWN_NORTH_EAST(1, -1, -1),
	DOWN_SOUTH_EAST(1, -1, 1),
	UP_NORTH_WEST(-1, 1, -1),
	UP_SOUTH_WEST(-1, 1, 1),
	UP_NORTH_EAST(1, 1, -1),
	UP_SOUTH_EAST(1, 1, 1);

	private final int x;
	private final int y;
	private final int z;

	From(final int x, final int y, final int z) {
		this.x = x;
		this.y = y;
		this.z = z;
	}

	public int x() {
		return this.x;
	}

	public int y() {
		return this.y;
	}

	public int z() {
		return this.z;
	}

	public BlockPos of(final BlockPos bough) {
		return bough.offset(this.x, this.y, this.z);
	}

	static From between(final BlockPos bough, final BlockPos root) {
		for (From from : values()) {
			if (from.of(bough).equals(root)) {
				return from;
			}
		}

		throw new IllegalArgumentException(root + " does not touch " + bough);
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
