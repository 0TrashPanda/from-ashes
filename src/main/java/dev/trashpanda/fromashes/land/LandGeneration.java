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
	private static final String WITH_RIVERS = " rivers";
	private static volatile Shape shape = new Shape(1.0, true);

	/** What a world was made with. The first worlds with the big land had no long rivers. */
	private record Shape(double size, boolean rivers) {
		private static Shape read(final String text) {
			boolean rivers = text.endsWith(WITH_RIVERS);
			return new Shape(Double.parseDouble(rivers ? text.substring(0, text.length() - WITH_RIVERS.length()) : text), rivers);
		}

		private String written() {
			return this.size + (this.rivers ? WITH_RIVERS : "");
		}
	}

	@Override
	public void initialize() {
		Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, Ashes.id("land"), LandFunction.CODEC);
		// Before the levels are made, because they ask for the land right away.
		ServerLifecycleEvents.SERVER_STARTING.register(server -> shape = remember(server));
	}

	/** The land of a world. World generation and {@link #start} must use the same random source, or they would mean different worlds. */
	static NearbyLand land(final PositionalRandomFactory random) {
		Shape now = shape;
		return NearbyLand.of(random.at(0, 0, 0).nextLong(), now.size, now.rivers);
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

	/** Size and rivers are kept with the world, so that changing the config never tears an existing one apart. */
	private static Shape remember(final MinecraftServer server) {
		Shape wanted = new Shape(AshesConfig.get().landSize, true);
		Path file = server.getWorldPath(LevelResource.ROOT).resolve("from-ashes-land-size.txt");
		try {
			if (Files.exists(file)) {
				return Shape.read(Files.readString(file).trim());
			}

			Files.writeString(file, wanted.written());
		} catch (IOException | NumberFormatException e) {
			Ashes.LOGGER.error("Could not read or write {}, the land gets {}", file, wanted, e);
		}

		return wanted;
	}
}
