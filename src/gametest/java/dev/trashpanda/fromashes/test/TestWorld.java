package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.SeasonEvents;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.function.Supplier;

/**
 * All game tests share one world. It lies at a random place, and the rounds with their own time or weather come in a random order.
 * This keeps the place, the order and chance out of the results. The screenshots have worlds of their own and are left alone.
 */
public class TestWorld implements ModInitializer {
	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			if (server instanceof GameTestServer) {
				// Otherwise the world lies anywhere from the coldest to the hottest place. This puts it in the middle.
				AshesConfig.get().blocksFromHotToCold = Integer.MAX_VALUE;
				// Ice melts, plants grow and seasons catch up by chance. Tests that need it call randomTick themselves.
				server.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 0, server);
				// While a round waits for its chunks, hours can pass, and a test at midnight would start in the morning.
				server.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
			}
		});
		ServerTickEvents.START_LEVEL_TICK.register(level -> {
			if (level.getServer() instanceof GameTestServer) {
				// Rain takes five seconds to stop, and would still darken the sky in the next round.
				level.setRainLevel(level.getServer().getWeatherData().isRaining() ? 1.0F : 0.0F);
			}
		});
	}

	/** The tests of one environment share a clock, so this looks at one moment and puts it back within the tick. */
	static <T> T at(final ServerLevel level, final long time, final Supplier<T> look) {
		var clocks = level.getServer().clockManager();
		var clock = level.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
		long before = clocks.getInstance(clock).totalTicks();
		clocks.setTotalTicks(clock, time);
		level.environmentAttributes().invalidateTickCache();
		try {
			return look.get();
		} finally {
			clocks.setTotalTicks(clock, before);
			level.environmentAttributes().invalidateTickCache();
		}
	}

	/** What a chunk missed, grown as fast as in a normal world. */
	static void catchUp(final ServerLevel level, final LevelChunk chunk, final long since) {
		int speed = level.getGameRules().get(GameRules.RANDOM_TICK_SPEED);
		level.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 3, level.getServer());
		try {
			SeasonEvents.RETURN.invoker().catchUp(level, chunk, since);
		} finally {
			level.getGameRules().set(GameRules.RANDOM_TICK_SPEED, speed, level.getServer());
		}
	}
}
