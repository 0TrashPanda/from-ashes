package dev.trashpanda.fromashes.core;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What somebody picks comes to them, and does not stay behind in the tree. */
public final class HandPicked {
	/** Vanilla's own blocks that give something when they are used. Ours call {@link #drop} themselves. */
	public static final TagKey<Block> WHEN_USED = Ashes.blockTag("comes_to_hand_when_used");
	/** What grows or hangs high up and is picked by breaking it. */
	public static final TagKey<Block> WHEN_BROKEN = Ashes.blockTag("comes_to_hand_when_broken");

	/** Half as wide as an item. */
	private static final double HALF = 0.125;
	/** Vanilla lets an item appear in its block or just outside the side that was clicked. */
	private static final double AROUND = 0.5;
	private static final double STEP = 0.125;
	/** It flies to the chest, so far under the eyes. */
	private static final double UNDER_EYES = 0.4;
	/** So that a handful does not fly as one. */
	private static final double SPREAD = 0.2;

	private HandPicked() {
	}

	/** @param at where the plant was touched */
	public static void drop(final ServerLevel level, final BlockPos pos, final ItemStack stack, final Player player, final Vec3 at) {
		Block.popResource(level, pos, stack);
		bring(level, pos, player, at);
	}

	/** After a player used a block. */
	public static void used(final Level level, final BlockPos pos, final Player player, final Vec3 at) {
		if (level instanceof ServerLevel server && level.getBlockState(pos).is(WHEN_USED)) {
			bring(server, pos, player, at);
		}
	}

	/** After a player broke a block and it gave what it gives. */
	public static void broken(final ServerLevel level, final BlockPos pos, final BlockState state, final Player player) {
		if (state.is(WHEN_BROKEN)) {
			bring(level, pos, player, Vec3.atCenterOf(pos));
		}
	}

	/** Sends what has just come out of a block to the player. */
	private static void bring(final ServerLevel level, final BlockPos pos, final Player player, final Vec3 at) {
		Vec3 eyes = player.getEyePosition();
		Vec3 from = firstRoom(level, at, eyes);
		RandomSource random = level.getRandom();
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(AROUND), item -> item.tickCount == 0)) {
			Vec3 to = eyes.add(SPREAD * (random.nextFloat() - 0.5), -UNDER_EYES, SPREAD * (random.nextFloat() - 0.5));
			item.setPos(from);
			item.setDeltaMovement(Toss.speed(from, to));
		}
	}

	/** The first place on the way to the eyes where an item is not in anything. The player saw what they picked, so that way is open. */
	private static Vec3 firstRoom(final ServerLevel level, final Vec3 at, final Vec3 eyes) {
		Vec3 way = eyes.subtract(at);
		int steps = (int) Math.ceil(at.distanceTo(eyes) / STEP);
		for (int step = 0; step < steps; step++) {
			Vec3 feet = at.add(way.scale((double) step / steps)).add(0.0, -HALF, 0.0);
			if (level.noCollision(new AABB(feet.add(-HALF, 0.0, -HALF), feet.add(HALF, 2.0 * HALF, HALF)))) {
				return feet;
			}
		}

		return eyes.add(0.0, -HALF, 0.0);
	}
}
