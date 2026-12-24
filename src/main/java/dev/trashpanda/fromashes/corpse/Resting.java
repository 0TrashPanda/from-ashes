package dev.trashpanda.fromashes.corpse;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** How a body lies on the ground. Its position is where the feet are. */
public final class Resting {
	private static final double LENGTH = 1.8;
	private static final double HALF_WIDTH = 0.3;
	private static final double HEIGHT = 0.4;

	private Resting() {
	}

	/** Minecraft draws a sleeping body from its feet in this direction. */
	public static AABB box(final Vec3 feet, final float yaw) {
		double angle = Math.toRadians(yaw);
		double x = -Math.cos(angle);
		double z = Math.sin(angle);
		return new AABB(feet, feet.add(x * LENGTH, HEIGHT, z * LENGTH)).inflate(HALF_WIDTH * Math.abs(z), 0.0, HALF_WIDTH * Math.abs(x));
	}

	static float yaw(final Direction head) {
		return switch (head) {
			case SOUTH -> 90.0F;
			case NORTH -> 270.0F;
			case EAST -> 180.0F;
			default -> 0.0F;
		};
	}

	/** Where the feet go when the middle of the body has to be here. */
	static Vec3 feet(final Vec3 middle, final Direction head) {
		return middle.relative(head, -LENGTH / 2.0);
	}
}
