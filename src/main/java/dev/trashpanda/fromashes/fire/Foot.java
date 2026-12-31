package dev.trashpanda.fromashes.fire;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Where the foot of a fire tool stands, as everybody else sees it. Whoever is close enough kneels right at the fire and works in the tinder.
 * Arms are short, so from further away, or above a pit, it is done on a hearth board on the ground, next to a tuft of tinder.
 *
 * @param at    seen from the feet of the player
 * @param x     with z: the way there
 * @param reach from the middle of the kneeling body
 * @param moved how far the body is shown nearer to the fire than it is, so that it kneels at the right place
 * @param board whether it stands on a board
 */
public record Foot(Vec3 at, float x, float z, double reach, double moved, boolean board) {
	/** Tinder lies this high in its block. */
	public static final double TINDER = 0.45;
	/** The foot goes a little into it. */
	public static final double INTO = 0.25;
	/** Stones are struck in the air, this far above where a drill would stand. */
	public static final double ABOVE = 0.25;
	/** From the middle of the tinder to a body that kneels right at the fire, and from there to the tool. */
	private static final double AT_FIRE = 0.69;
	private static final double TO_TINDER = 0.61;
	private static final double TO_BOARD = 0.55;
	/** The board has to lie beside the fire, not in it. */
	private static final double BESIDE = 0.65 + TO_BOARD;
	private static final double MOST_MOVED = 0.6;
	/** Tinder that is lower than this is out of reach. */
	private static final double LOWEST = -0.4;
	private static final double HIGHEST = 1.3;

	/** @param target what they are trying to light, or nothing if that is not known exactly */
	public static Foot of(final Player player, final Vec3 feet, final @Nullable BlockPos target) {
		float yaw = player.getYRot() * Mth.DEG_TO_RAD;
		Vec3 tinder = target == null ? Vec3.ZERO : Vec3.atLowerCornerWithOffset(target, 0.5, TINDER - INTO, 0.5).subtract(feet);
		double distance = tinder.horizontalDistance();
		boolean known = distance > 0.05;
		float x = known ? (float) (tinder.x / distance) : -Mth.sin(yaw);
		float z = known ? (float) (tinder.z / distance) : Mth.cos(yaw);
		boolean board = !known || distance > AT_FIRE + MOST_MOVED || tinder.y < LOWEST;
		double moved = !known ? 0.0 : board ? Math.min(0.0, distance - BESIDE) : distance - AT_FIRE;
		moved = Math.max(moved, -MOST_MOVED);
		double reach = board ? TO_BOARD : TO_TINDER;
		double out = moved + reach;
		return new Foot(new Vec3(x * out, board ? 0.0 : Math.min(tinder.y, HIGHEST), z * out), x, z, reach, moved, board);
	}
}
