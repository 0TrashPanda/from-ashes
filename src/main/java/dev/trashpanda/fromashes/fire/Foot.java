package dev.trashpanda.fromashes.fire;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Where the foot of a fire tool stands, as everybody else sees it. Arms are short: from close by it stands on the tinder, and otherwise on a
 * small board on the ground before the knees.
 *
 * @param at    seen from the feet of the player
 * @param x     with z: the way there
 * @param board whether it stands on a board
 */
public record Foot(Vec3 at, float x, float z, boolean board) {
	/** Tinder lies this high in its block. */
	public static final double TINDER = 0.45;
	/** The foot goes a little into it. */
	public static final double INTO = 0.15;
	/** From the middle of a kneeling body to the board, and leaning over to the tinder. */
	private static final double REACH = 0.62;
	private static final double FURTHEST = 0.72;
	/** From here on there is room for the board before the fire. */
	private static final double FAR = 1.2;
	private static final double LOWEST = -0.25;
	private static final double HIGHEST = 1.3;
	/** Stones are struck in the air, this far above where a drill would stand. */
	public static final double ABOVE = 0.25;

	/** @param target what they are trying to light, or nothing if that is not known exactly */
	public static Foot of(final Player player, final Vec3 feet, final @Nullable BlockPos target) {
		float yaw = player.getYRot() * Mth.DEG_TO_RAD;
		Vec3 tinder = target == null ? Vec3.ZERO : Vec3.atLowerCornerWithOffset(target, 0.5, TINDER, 0.5).subtract(feet);
		double distance = tinder.horizontalDistance();
		boolean known = distance > 0.05;
		float x = known ? (float) (tinder.x / distance) : -Mth.sin(yaw);
		float z = known ? (float) (tinder.z / distance) : Mth.cos(yaw);
		boolean board = !known || distance > FAR;
		double out = board ? REACH : Math.min(distance, FURTHEST);
		return new Foot(new Vec3(x * out, board ? 0.0 : Math.clamp(tinder.y - INTO, LOWEST, HIGHEST), z * out), x, z, board);
	}
}
