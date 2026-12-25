package dev.trashpanda.fromashes.core;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Says above the hotbar why something did not work. Nothing should ever fail without a reason. */
public final class Hints {
	private Hints() {
	}

	/** Can be called on both sides. Only the server speaks. */
	public static void say(final @Nullable Player player, final String message) {
		if (player instanceof ServerPlayer) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes." + message));
		}
	}

	/** For something that was tried on a block and does not belong there. Whoever holds a block just wants to build. */
	public static void sayUnfit(final Player player, final ItemStack held, final String message) {
		if (!(held.getItem() instanceof BlockItem)) {
			say(player, message);
		}
	}
}
