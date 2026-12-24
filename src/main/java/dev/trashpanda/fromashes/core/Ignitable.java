package dev.trashpanda.fromashes.core;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A block that every fire tool and torch can light, the way they light a campfire. */
public interface Ignitable {
	boolean canIgnite(BlockState state);

	/** Why it will not burn now, or null when it will. Asked on both sides. */
	@Nullable Component whyNot(Level level, BlockPos pos);

	void ignite(ServerLevel level, BlockPos pos, BlockState state);
}
