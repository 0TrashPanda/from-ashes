package dev.trashpanda.fromashes.core;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;

/** How hard a body works right now. Whoever makes players work says so here, and what it costs is up to thirst, warmth and food. */
public final class Effort {
	private static final AttachmentType<Work> WORK = AttachmentRegistry.create(Ashes.id("effort"));
	/** Work that nobody mentions for this many ticks is over. */
	private static final int LASTS = 5;
	/** One hard push does not make you sweat: this part of the change counts each tick. */
	private static final float SETTLES = 0.05F;
	/** Food for a tick of the hardest work. Sprinting takes about twice as much. */
	private static final float HUNGER = 0.015F;

	private Effort() {
	}

	/** Call this every tick of the work. From 0, standing around, to 1, all you have. */
	public static void work(final ServerPlayer player, final float effort) {
		player.setAttached(WORK, new Work(before(player) + (Math.clamp(effort, 0.0F, 1.0F) - before(player)) * SETTLES, player.level().getGameTime()));
		player.causeFoodExhaustion(HUNGER * effort);
	}

	/** From 0 to 1. Running counts as hard work too. */
	public static float of(final ServerPlayer player) {
		return player.isSprinting() ? 1.0F : before(player);
	}

	private static float before(final ServerPlayer player) {
		Work work = player.getAttached(WORK);
		return work == null || Math.abs(player.level().getGameTime() - work.tick()) > LASTS ? 0.0F : work.effort();
	}

	private record Work(float effort, long tick) {
	}
}
