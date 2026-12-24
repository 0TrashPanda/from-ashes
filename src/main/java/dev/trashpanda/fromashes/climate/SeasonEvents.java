package dev.trashpanda.fromashes.climate;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

/** For everything outside that slowly changes with the year. */
public final class SeasonEvents {
	/** A random column of a chunk near a player. Each column gets its turn about every three minutes. */
	public static final Event<Column> COLUMN = EventFactory.createArrayBacked(Column.class, listeners -> (level, pos) -> {
		for (Column listener : listeners) {
			listener.tick(level, pos);
		}
	});
	/** Nobody was near a chunk for more than a day, and now someone is. */
	public static final Event<Return> RETURN = EventFactory.createArrayBacked(Return.class, listeners -> (level, chunk, since) -> {
		for (Return listener : listeners) {
			listener.catchUp(level, chunk, since);
		}
	});

	private SeasonEvents() {
	}

	@FunctionalInterface
	public interface Column {
		void tick(ServerLevel level, BlockPos column);
	}

	@FunctionalInterface
	public interface Return {
		void catchUp(ServerLevel level, LevelChunk chunk, long since);
	}
}
