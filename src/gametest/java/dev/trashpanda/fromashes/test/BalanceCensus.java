package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.balance.Balance;
import dev.trashpanda.fromashes.core.Ashes;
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

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamemode spectator @a");
			server.runCommand("gamerule spawn_monsters false");
			for (String land : new String[] {"forest", "plains", "taiga"}) {
				server.runOnServer(minecraft -> {
					ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
					var biome = ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(land));
					BlockPos pos = player.level().findClosestBiome3d(each -> each.is(biome), new BlockPos(0, 64, 0), 12000, 64, 64).getFirst();
					player.level().getChunk(pos);
					player.connection.teleport(pos.getX(), player.level().getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) + 20, pos.getZ(), 0.0F, 30.0F);
				});
				context.waitTicks(300);
				report(server, land + " new");
				for (int day = 1; day <= 3; day++) {
					pass(context, server);
					report(server, land + " after " + day + " quiet days");
				}

				server.runOnServer(minecraft -> {
					ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
					player.level().getEntities(EntityTypeTest.forClass(Animal.class), animal -> true).forEach(animal -> animal.kill(player.level()));
				});
				context.waitTicks(40);
				report(server, land + " all killed");
				for (int day = 1; day <= 14; day++) {
					pass(context, server);
					if (day % 2 == 0) {
						report(server, land + " " + day + " days later");
					}
				}
			}
		}
	}

	private static void pass(final ClientGameTestContext context, final TestServerContext server) {
		long until = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) + DAY;
		server.runCommand("tick sprint " + DAY);
		for (int waited = 0; waited < 3_000 && server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) < until; waited++) {
			context.waitTicks(20);
		}
	}

	private static void report(final TestServerContext server, final String when) {
		server.runOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			Map<String, Integer> here = new TreeMap<>();
			player.level().getEntities(EntityTypeTest.forClass(Animal.class), Animal::isAlive).forEach(animal -> here.merge(animal.getType().toShortString(), 1, Integer::sum));
			Ashes.LOGGER.info("Balance {}: {} | {}", when, here, Balance.describe(player.level(), player.blockPosition()).replaceAll("\\R", "; "));
		});
	}
}
