package dev.trashpanda.fromashes.wildlife;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Whether an animal can get to another one. */
public final class Ways {
	/** Closer than this it sees whether there is a way. */
	private static final double KNOWS_THE_WAY = 13.0;
	private static final double CLOSE = 2.5;

	private Ways() {
	}

	/** Not what lies behind a fence or swims where it is deep. */
	public static boolean canGetTo(final Mob mob, final LivingEntity other) {
		Path path = mob.getNavigation().createPath(other, 1);
		if (path == null || path.canReach()) {
			return path != null;
		}

		Node end = path.getEndNode();
		double left = end == null ? mob.distanceTo(other) : other.position().distanceTo(Vec3.atBottomCenterOf(end.asBlockPos()));
		double distance = mob.distanceTo(other);
		return left <= CLOSE || distance > KNOWS_THE_WAY && left < distance;
	}
}
