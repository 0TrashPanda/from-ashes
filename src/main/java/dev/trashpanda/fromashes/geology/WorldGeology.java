package dev.trashpanda.fromashes.geology;

import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** Finds the {@link Geology} that belongs to a level. */
public final class WorldGeology {
	private static final Identifier RANDOM = Ashes.id("geology");
	private static final Map<RandomState, Geology> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

	private WorldGeology() {
	}

	public static Geology of(final ServerLevel level) {
		return of(level.getChunkSource().randomState());
	}

	/** While ground is being made, when there is no level to ask. */
	public static Geology of(final RandomState random) {
		return CACHE.computeIfAbsent(random, state -> of(state.getOrCreateRandomFactory(RANDOM)));
	}

	/** Terrain generation and {@link #of(ServerLevel)} must use the same random source, or loose rocks would not match the ground. */
	static Geology of(final PositionalRandomFactory random) {
		return new Geology(random.at(0, 0, 0).nextLong());
	}

	static Identifier randomId() {
		return RANDOM;
	}
}
