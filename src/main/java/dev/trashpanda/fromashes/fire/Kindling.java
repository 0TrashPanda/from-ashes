package dev.trashpanda.fromashes.fire;

import dev.trashpanda.fromashes.core.Ignitable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Everything that takes a real attempt to light: campfires, and what other modules pile up. */
final class Kindling {
	private Kindling() {
	}

	static boolean canLight(final BlockState state) {
		return CampfireBlock.canLight(state) || state.getBlock() instanceof Ignitable pile && pile.canIgnite(state);
	}

	/** @param flame a torch, which also lights thin sticks. A spark needs tinder */
	static @Nullable Component problem(final Level level, final BlockPos pos, final boolean flame) {
		return level.getBlockState(pos).getBlock() instanceof Ignitable pile ? pile.whyNot(level, pos) : Campfires.problem(level, pos, flame);
	}

	/** A campfire is lit in the tinder that lies in it. For anything else you bring your own. */
	static boolean hasOwnTinder(final BlockState state) {
		return !(state.getBlock() instanceof Ignitable);
	}

	static void light(final ServerLevel level, final BlockPos pos, final @Nullable Player player) {
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof Ignitable pile) {
			pile.ignite(level, pos, state);
		} else {
			Campfires.light(level, pos, player);
		}
	}
}
