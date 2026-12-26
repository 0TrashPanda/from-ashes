package dev.trashpanda.fromashes.land;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The big land of new worlds. The world type "normal" points to our own noise settings and dimension type, and a world remembers which
 * ones it was made with. So worlds from before the big land still generate with vanilla's, and nothing in them changes.
 */
public final class LandGeneration implements AshesModule {
	public static final ResourceKey<DimensionType> DIMENSION = ResourceKey.create(Registries.DIMENSION_TYPE, Ashes.id("overworld"));
	public static final ResourceKey<NoiseGeneratorSettings> SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS, Ashes.id("overworld"));
	private static volatile double size = 1.0;

	@Override
	public void initialize() {
		Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, Ashes.id("land"), LandFunction.CODEC);
		// Before the levels are made, because they ask for the land right away.
		ServerLifecycleEvents.SERVER_STARTING.register(server -> size = remember(server));
	}

	/** The land of a world. World generation and {@link #start} must use the same random source, or they would mean different worlds. */
	static NearbyLand land(final PositionalRandomFactory random) {
		return NearbyLand.of(random.at(0, 0, 0).nextLong(), size);
	}

	/** The land of a world that has it. */
	public static Land of(final RandomState random) {
		return land(random.getOrCreateRandomFactory(LandFunction.RANDOM)).land();
	}

	/** Where a new world starts. */
	public static ChunkPos start(final RandomState random) {
		int[] place = LandStart.find(of(random));
		return new ChunkPos(place[0] >> 4, place[1] >> 4);
	}

	/** The size is kept with the world, so that changing the config never tears an existing one apart. */
	private static double remember(final MinecraftServer server) {
		double wanted = AshesConfig.get().landSize;
		Path file = server.getWorldPath(LevelResource.ROOT).resolve("from-ashes-land-size.txt");
		try {
			if (Files.exists(file)) {
				return Double.parseDouble(Files.readString(file).trim());
			}

			Files.writeString(file, Double.toString(wanted));
		} catch (IOException | NumberFormatException e) {
			Ashes.LOGGER.error("Could not read or write {}, the land gets size {}", file, wanted, e);
		}

		return wanted;
	}
}
