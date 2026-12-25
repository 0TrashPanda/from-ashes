package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.balance.Balance;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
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

/** No pictures: lets days pass in a real forest, before and after somebody killed everything there, and writes in the log who lives there. */
public class BalanceCensus implements FabricClientGameTest {
	private static final int DAY = 24_000;
	private static final int PART = 400;

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		// The game tests turn it off when they are loaded.
		AshesConfig.get().animalsInBalance = true;
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			// As in a normal game, so that whole valleys are loaded.
			context.runOnClient(client -> client.options.renderDistance().set(14));
			server.runCommand("gamemode spectator @a");
			server.runCommand("gamerule spawn_monsters false");
			for (String land : new String[] {"plains", "taiga"}) {
				server.runOnServer(minecraft -> {
					ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
					var biome = ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(land));
					BlockPos pos = player.level().findClosestBiome3d(each -> each.is(biome), new BlockPos(4000, 64, 1000), 12000, 64, 64).getFirst();
					player.level().getChunk(pos);
					player.connection.teleport(pos.getX(), player.level().getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) + 20, pos.getZ(), 0.0F, 30.0F);
				});
				context.waitTicks(900);
				report(server, land + " new");
				for (int day = 1; day <= 4; day++) {
					// Every other day without it, to see what it costs.
					AshesConfig.get().animalsInBalance = day % 2 == 0;
					pass(context, server);
					report(server, land + " after " + day + " quiet days");
				}

				server.runOnServer(minecraft -> {
					ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
					player.level().getEntities(EntityTypeTest.forClass(Animal.class), animal -> true).forEach(animal -> animal.kill(player.level()));
				});
				context.waitTicks(40);
				report(server, land + " all killed");
				for (int day = 1; day <= 18; day++) {
					pass(context, server);
					if (day % 6 == 0) {
						report(server, land + " " + day + " days later");
					}
				}
			}
		}
	}

	private static void pass(final ClientGameTestContext context, final TestServerContext server) {
		long began = System.nanoTime();
		// Vanilla's own sprint waits for the pictures of the client.
		for (int part = 0; part < DAY / PART; part++) {
			server.runOnServer(minecraft -> {
				for (int tick = 0; tick < PART; tick++) {
					minecraft.overworld().tick(() -> true);
					minecraft.clockManager().tick();
				}
			});
			context.waitTicks(1);
		}

		Ashes.LOGGER.info("Balance: {} ms per tick", (System.nanoTime() - began) / 1_000_000.0 / DAY);
	}

	private static void report(final TestServerContext server, final String when) {
		server.runOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			Map<String, Integer> here = new TreeMap<>();
			player.level().getEntities(EntityTypeTest.forClass(Animal.class), Animal::isAlive).forEach(animal -> here.merge(animal.getType().toShortString(), 1, Integer::sum));
			Ashes.LOGGER.info("Balance {}: {} | {}", when, here, Balance.describe(player.level(), player.blockPosition()).replaceAll("\\R[^:]+: 1\\.00, 0, 0; 0, 0", "").replaceAll("\\R", "; "));
		});
	}
}
