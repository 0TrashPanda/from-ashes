package dev.trashpanda.fromashes.hauling;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * An entity that players can take hold of and move by hand. It decides how it moves; {@link Hauling} knows who holds it, and the client
 * keeps the player at the place it gives.
 */
public interface Hauled {
	/** Whether somebody who comes from here takes hold at the side, and not at the end. It stays that way until they let go. */
	boolean isHeldAtTheSide(Vec3 holder);

	/** Where a holder walks. Asked every tick on both sides, so it may only depend on what both know. */
	Stand stand(Vec3 holder, boolean side);

	/** Where the hands are. */
	Vec3 grip(Vec3 holder);

	/**
	 * One tick of pushing, pulling or holding back. Server only.
	 *
	 * @param walk  where the player wants to go, zero when standing still
	 * @param pace  how fast they would walk without a load, in blocks per tick
	 * @param hands how many players hold the same load
	 * @return how hard it was, from 0 to 1
	 */
	float haul(ServerPlayer player, boolean side, Vec3 walk, double pace, int hands);

	/** Things that are tied together are one load. */
	default boolean isOneLoadWith(final Entity other) {
		return other == this;
	}

	/**
	 * @param feet   the spot itself
	 * @param toward the direction from there to the load, flat and of length one
	 * @param climbs whether the height of the spot counts, as on a slope of rails. Otherwise the player walks on what is there
	 */
	record Stand(Vec3 feet, Vec3 toward, boolean climbs) {
	}
}
