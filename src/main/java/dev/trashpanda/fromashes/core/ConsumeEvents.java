package dev.trashpanda.fromashes.core;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Fabric has no event for eating and drinking, so this is one. */
@FunctionalInterface
public interface ConsumeEvents {
	/** A player finished eating or drinking something. The stack still holds it. Server only. */
	Event<ConsumeEvents> CONSUMED = EventFactory.createArrayBacked(ConsumeEvents.class, listeners -> (player, stack) -> {
		for (ConsumeEvents listener : listeners) {
			listener.onConsumed(player, stack);
		}
	});

	void onConsumed(ServerPlayer player, ItemStack stack);
}
