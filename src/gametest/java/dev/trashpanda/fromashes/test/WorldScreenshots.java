package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.trashpanda.fromashes.baskets.Baskets;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.geology.Geology;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.WorldGeology;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Opens a new normal world in the real client, so broken models and terrain show up, and takes pictures to look at. */
public class WorldScreenshots implements FabricClientGameTest {
	private static final List<String> ITEMS = List.of(
		"flint_chunk", "malachite_chunk", "native_copper_chunk", "hematite_chunk", "granite_chunk", "obsidian_chunk", "plant_fibre", "cord", "digging_stick"
	);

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
			server.runCommand("time set noon");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode creative @a");
			for (int slot = 0; slot < ITEMS.size(); slot++) {
				server.runCommand("item replace entity @a hotbar." + slot + " with from-ashes:" + ITEMS.get(slot));
			}

			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			shot(context, "spawn");
			context.getInput().pressKey(InputConstants.KEY_F1);

			String[][] places = {{"north", "0 -10000"}, {"middle", "3000 3000"}, {"south", "0 10000"}};
			for (String[] place : places) {
				server.runCommand("gamerule send_command_feedback true");
				String[] xz = place[1].split(" ");
				server.runCommand("execute positioned " + xz[0] + " 100 " + xz[1] + " run fromashes here");
				server.runCommand("execute positioned " + xz[0] + " 100 " + xz[1] + " run fromashes survey 8");
				server.runCommand("gamerule send_command_feedback false");
				server.runCommand("execute positioned " + xz[0] + " 0 " + xz[1] + " positioned over world_surface run tp @a ~ ~25 ~ 0 25");
				context.waitTicks(20);
				world.getConnection().waitForChunksRender();
				shot(context, place[0]);
			}

			server.runCommand("gamemode spectator @a");
			server.runOnServer(minecraft -> {
				ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
				var river = player.level().findClosestBiome3d(biome -> biome.is(BiomeTags.IS_RIVER), new BlockPos(0, 64, 0), 6400, 32, 64);
				BlockPos pos = Objects.requireNonNull(river, "no river").getFirst();
				player.snapTo(pos.getX(), 85.0, pos.getZ(), 0.0F, 45.0F);
				player.connection.teleport(pos.getX(), 85.0, pos.getZ(), 0.0F, 45.0F);
			});
			context.waitTicks(40);
			world.getConnection().waitForChunksRender();
			shot(context, "river");
			server.runOnServer(minecraft -> {
				int willow = countWillow(minecraft.getPlayerList().getPlayers().getFirst());
				Ashes.LOGGER.info("Willow by the river: {}", willow);
				if (willow == 0) {
					throw new AssertionError("no willow by the river");
				}
			});

			server.runCommand("gamemode creative @a");
			this.quarry(context, world, Mineral.HEMATITE);
			this.quarry(context, world, Mineral.MALACHITE);

			// A wall of every rock and concentration, from close by and from far away.
			String[] rows = {"flint_limestone", "hematite_sandstone", "native_copper_basalt", "malachite_basalt", "pyrite_granite"};
			String[] plain = {"limestone", "sandstone", "basalt", "basalt", "granite"};
			server.runCommand("execute as @a at @s run tp @s 0 220 -6 0 0");
			context.waitTicks(20);
			server.runCommand("fill -12 218 -40 12 218 4 grass_block");
			for (int row = 0; row < rows.length; row++) {
				int y = 219 + row * 2;
				server.runCommand("fill -10 " + y + " 4 9 " + (y + 1) + " 4 from-ashes:" + plain[row]);
				for (int amount = 1; amount <= 4; amount++) {
					int x = -10 + amount * 4;
					server.runCommand("fill " + x + " " + y + " 4 " + (x + 3) + " " + (y + 1) + " 4 from-ashes:" + rows[row] + "[amount=" + amount + "]");
				}
			}

			String[] ground = {"limestone_soil", "sandstone_soil", "granite_soil", "basalt_soil", "iron_stained_soil", "copper_stained_soil"};
			for (int i = 0; i < ground.length; i++) {
				server.runCommand("fill " + (-9 + i * 3) + " 218 -3 " + (-7 + i * 3) + " 218 1 from-ashes:" + ground[i]);
			}

			String[] loose = {"limestone", "sandstone", "granite", "basalt", "obsidian", "flint", "hematite", "native_copper", "malachite", "pyrite"};
			for (int i = 0; i < loose.length; i++) {
				server.runCommand("setblock " + (-9 + i * 2) + " 219 -1 from-ashes:loose_" + loose[i]);
			}

			server.runCommand("setblock 5 219 1 from-ashes:flat_boulder");
			server.runCommand("tp @a 0.5 222 -7 0 14");
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			shot(context, "wall_near");
			server.runCommand("tp @a 0.5 222 -38 0 0");
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			shot(context, "wall_far");
		}
	}

	/** Finds the nearest rich body of a mineral, digs into it and looks at the face. */
	private void quarry(final ClientGameTestContext context, final TestSingleplayerContext world, final Mineral mineral) {
		var server = world.getServer();
		BlockPos spot = server.computeOnServer(minecraft -> {
			Geology geology = WorldGeology.of(minecraft.overworld());
			for (int radius = 0; radius < 6000; radius += 16) {
				for (int side = -radius; side <= radius; side += 16) {
					for (BlockPos pos : new BlockPos[]{new BlockPos(side, 72, radius), new BlockPos(side, 72, -radius), new BlockPos(radius, 72, side), new BlockPos(-radius, 72, side)}) {
						if (geology.column(pos.getX(), pos.getZ()).concentration(mineral, 72) > 0.85F
							&& minecraft.overworld().getChunk(pos).getHeight(Heightmap.Types.OCEAN_FLOOR, pos.getX() & 15, pos.getZ() & 15) > 78) {
							return pos;
						}
					}
				}
			}

			throw new AssertionError("no rich " + mineral + " near spawn");
		});
		String at = "execute positioned " + spot.getX() + " " + spot.getY() + " " + spot.getZ() + " run ";
		server.runCommand(at + "tp @a ~ ~4 ~-22 0 5");
		context.waitTicks(40);
		for (int part = -24; part < 24; part += 12) {
			server.runCommand(at + "fill ~" + part + " ~-6 ~-30 ~" + (part + 11) + " ~50 ~ air");
		}

		server.runCommand(at + "tp @a ~ ~4 ~-22 0 5");
		context.waitTicks(20);
		world.getConnection().waitForChunksRender();
		shot(context, "quarry_" + mineral.name().toLowerCase(Locale.ROOT));
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
	}

	private static int countWillow(final ServerPlayer player) {
		int willow = 0;
		for (int x = -80; x <= 80; x++) {
			for (int z = -80; z <= 80; z++) {
				BlockPos pos = player.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.blockPosition().offset(x, 0, z));
				willow += player.level().getBlockState(pos).is(Baskets.WILLOW) ? 1 : 0;
			}
		}

		return willow;
	}
}
