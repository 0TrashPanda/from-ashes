package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Map;
import java.util.TreeMap;

/** No pictures: travels to many places of every kind of land, and writes in the log which animals new land comes with. */
public class WildlifeCensus implements FabricClientGameTest {
	private static final String[] LANDS = {
		"plains", "sunflower_plains", "meadow", "savanna", "forest", "birch_forest", "dark_forest", "taiga", "old_growth_spruce_taiga", "snowy_taiga", "windswept_hills", "snowy_plains", "river", "swamp",
		"flower_forest", "jungle", "sparse_jungle", "desert", "badlands", "mangrove_swamp", "cherry_grove", "grove", "beach", "stony_shore"
	};
	private static final int[][] AROUND = {{0, 0}, {4000, 1000}, {-3000, 3500}};
	/** Blocks around the player that surely are loaded. */
	private static final int COUNTS = 112;

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		AshesConfig.get().animalsInBalance = true;
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamemode spectator @a");
			Map<String, Integer> all = new TreeMap<>();
			Map<String, Integer> places = new TreeMap<>();
			for (String land : LANDS) {
				for (int[] around : AROUND) {
					boolean found = server.computeOnServer(minecraft -> {
						ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
						var biome = ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(land));
						var place = player.level().findClosestBiome3d(each -> each.is(biome), new BlockPos(around[0], 64, around[1]), 12000, 64, 64);
						if (place == null) {
							return false;
						}

						BlockPos pos = place.getFirst();
						player.level().getChunk(pos);
						player.connection.teleport(pos.getX(), player.level().getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) + 20, pos.getZ(), 0.0F, 30.0F);
						return true;
					});
					if (!found) {
						Ashes.LOGGER.info("Census {}: none near {}, {}", land, around[0], around[1]);
						continue;
					}

					context.waitTicks(200);
					world.getConnection().waitForChunksRender();
					server.runOnServer(minecraft -> {
						ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
						Map<String, Integer> here = new TreeMap<>();
						player.level().getEntities(EntityTypeTest.forClass(Animal.class), animal -> Math.abs(animal.getX() - player.getX()) < COUNTS && Math.abs(animal.getZ() - player.getZ()) < COUNTS)
							.forEach(animal -> here.merge((animal instanceof WildAnimal ? "" : "vanilla ") + animal.getType().toShortString(), 1, Integer::sum));
						here.forEach((name, count) -> {
							all.merge(name, count, Integer::sum);
							places.merge(name, 1, Integer::sum);
						});
						Ashes.LOGGER.info("Census {} at {}: {}", land, player.blockPosition().toShortString(), here);
					});
				}
			}

			Ashes.LOGGER.info("Census animals: {}", all);
			Ashes.LOGGER.info("Census places with at least one: {}", places);
		}
	}
}
