package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.geology.Geology;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.RockVariety;
import dev.trashpanda.fromashes.geology.WorldGeology;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Locale;

/** Every rock side by side, what 64 blocks give, and a wall cut into a body of each mineral, from where you would stand. */
public class RockScreenshots implements FabricClientGameTest {
	/** From left to right, in three rows. */
	private static final RockVariety[][] ROWS = {
		{RockVariety.GRANITE, RockVariety.PYRITE_VEIN, RockVariety.BASALT, RockVariety.BUBBLY_BASALT, RockVariety.COPPER_LODE, RockVariety.WEATHERED_BASALT, RockVariety.GREEN_COPPER_ROCK},
		{RockVariety.LIMESTONE, RockVariety.CHALK, RockVariety.FLINTY_LIMESTONE, RockVariety.CHERT, RockVariety.SANDSTONE, RockVariety.RUSTY_SANDSTONE, RockVariety.BANDED_IRONSTONE},
		{RockVariety.SANDY_LIMESTONE, RockVariety.LIMY_SANDSTONE, RockVariety.BROKEN_ROCK, RockVariety.GNEISS, RockVariety.BAKED_GRANITE, RockVariety.BASALT_WITH_GRANITE}
	};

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
			server.runCommand("time set 438000");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			Screenshots.showHud(context, false);
			server.runCommand("tp @a 0.5 254 -5.0 0 2");
			context.waitTicks(40);
			server.runCommand("fill -20 250 -4 20 250 20 grass_block");
			for (int row = 0; row < ROWS.length; row++) {
				for (int i = 0; i < ROWS[row].length; i++) {
					int x = (row < 2 ? 8 : 7) - 3 * i;
					server.runCommand("fill " + x + " " + (251 + 3 * row) + " 7 " + (x + 2) + " " + (253 + 3 * row) + " 7 " + BuiltInRegistries.BLOCK.getKey(GeologyBlocks.rock(ROWS[row][i])));
				}
			}

			context.waitTicks(100);
			take(context, "rocks");
			for (RockVariety variety : new RockVariety[]{RockVariety.GRANITE, RockVariety.BANDED_IRONSTONE, RockVariety.COPPER_LODE}) {
				mined(context, world, variety);
			}

			for (Mineral mineral : Mineral.WITH_BODIES) {
				cut(context, world, mineral);
			}
		}
	}

	/** Mines a stack of blocks into an empty inventory. */
	private static void mined(final ClientGameTestContext context, final TestSingleplayerContext world, final RockVariety variety) {
		world.getServer().runCommand("gamemode survival @a");
		int left = world.getServer().computeOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			player.getInventory().clearContent();
			int over = 0;
			for (int i = 0; i < 64; i++) {
				for (ItemStack stack : Block.getDrops(GeologyBlocks.rock(variety).defaultBlockState(), minecraft.overworld(), player.blockPosition(), null, player, new ItemStack(Items.IRON_PICKAXE))) {
					player.getInventory().add(stack);
					over += stack.getCount();
				}
			}

			return over;
		});
		Ashes.LOGGER.info("64 blocks of {}: {} left over", variety, left);
		context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		context.waitTicks(10);
		// The screen only fits the window as it is.
		context.takeScreenshot(TestScreenshotOptions.of("mined_" + variety.name().toLowerCase(Locale.ROOT)).disableCounterPrefix());
		context.setScreen(() -> null);
		world.getServer().runCommand("clear @a");
		world.getServer().runCommand("gamemode spectator @a");
	}

	/** Digs into the middle of the nearest body and looks at the wall. */
	private static void cut(final ClientGameTestContext context, final TestSingleplayerContext world, final Mineral mineral) {
		var server = world.getServer();
		int y = mineral == Mineral.NATIVE_COPPER ? 34 : 70;
		BlockPos spot = server.computeOnServer(minecraft -> {
			var source = minecraft.overworld().getChunkSource();
			Geology geology = WorldGeology.of(minecraft.overworld());
			for (int radius = 0; radius < 9000; radius += 16) {
				for (int side = -radius; side <= radius; side += 16) {
					for (BlockPos pos : new BlockPos[]{new BlockPos(side, y, radius), new BlockPos(side, y, -radius), new BlockPos(radius, y, side), new BlockPos(-radius, y, side)}) {
						if (geology.column(pos.getX(), pos.getZ()).concentration(mineral, y) > 0.42F
							&& source.getGenerator().getFirstFreeHeight(pos.getX(), pos.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, minecraft.overworld(), source.randomState()) > y + 4) {
							return pos;
						}
					}
				}
			}

			throw new AssertionError("no rich " + mineral + " near spawn");
		});
		String at = "execute positioned " + spot.getX() + " " + (y - 6) + " " + spot.getZ() + " run ";
		server.runCommand(at + "tp @a ~ ~2 ~-14 0 -12");
		context.waitTicks(40);
		for (int part = -24; part < 24; part += 12) {
			for (int up = 0; up < 80; up += 40) {
				server.runCommand(at + "fill ~" + part + " ~" + up + " ~-24 ~" + (part + 11) + " ~" + (up + 39) + " ~ air");
			}
		}

		server.runCommand(at + "tp @a ~ ~2 ~-14 0 -12");
		context.waitTicks(60);
		world.getConnection().waitForChunksRender();
		take(context, "cliff_" + mineral.name().toLowerCase(Locale.ROOT));
	}

	private static void take(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1600, 900));
	}
}
