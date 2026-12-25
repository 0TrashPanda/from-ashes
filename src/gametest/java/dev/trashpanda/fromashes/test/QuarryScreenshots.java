package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.fire.Campfires;
import dev.trashpanda.fromashes.quarry.FireSetting;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;

/** A fire against a cliff with pyrite: cold, sooty, glowing, and after the water. Then hammer and chisel. */
public class QuarryScreenshots implements FabricClientGameTest {
	private static final BlockPos FIRE = new BlockPos(0, 201, 7);

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			server.runCommand("time set 438000");
			Screenshots.showHud(context, false);
			server.runCommand("tp @a 1.8 201 3.2 20 14");
			context.waitTicks(40);
			server.runCommand("fill -12 200 -4 12 200 20 from-ashes:granite");
			server.runCommand("fill -12 201 8 12 206 14 from-ashes:granite");
			server.runCommand("fill -3 201 8 3 204 11 from-ashes:pyrite_vein");
			server.runCommand("fill -12 201 6 -3 206 8 from-ashes:granite");
			server.runCommand("fill 4 201 7 8 203 7 from-ashes:granite_cobble");
			server.runCommand("setblock 0 201 7 campfire[lit=true]");
			for (int stage = 1; stage <= FireSetting.GLOWS; stage++) {
				int heat = FireSetting.HOT * stage / FireSetting.GLOWS + 60;
				server.runOnServer(minecraft -> {
					CampfireBlockEntity campfire = (CampfireBlockEntity) minecraft.overworld().getBlockEntity(FIRE);
					Campfires.setFuel(campfire, 12_000);
					FireSetting.heat(campfire, heat);
				});
				context.waitTicks(40);
				world.getConnection().waitForChunksRender();
				shot(context, "fire_setting_" + stage);
			}

			server.runCommand("time set 450000");
			server.runOnServer(minecraft -> {
				CampfireBlockEntity campfire = (CampfireBlockEntity) minecraft.overworld().getBlockEntity(FIRE);
				Campfires.setFuel(campfire, 12_000);
				FireSetting.heat(campfire, FireSetting.HOT + 600);
			});
			context.waitTicks(40);
			shot(context, "fire_setting_night");
			server.runCommand("time set 438000");
			server.runOnServer(minecraft -> FireSetting.heat((CampfireBlockEntity) minecraft.overworld().getBlockEntity(FIRE), FireSetting.HOT + 600));
			context.waitTicks(20);
			server.runCommand("setblock 0 202 7 water");
			context.waitTicks(22);
			shot(context, "fire_setting_steam");
			server.runCommand("setblock 0 202 7 air");
			context.waitTicks(80);
			world.getConnection().waitForChunksRender();
			shot(context, "fire_setting_cracked");

			server.runCommand("gamemode creative @a");
			server.runCommand("item replace entity @a weapon.mainhand with from-ashes:hammer");
			server.runCommand("item replace entity @a weapon.offhand with from-ashes:chisel[from-ashes:material=\"from-ashes:granite\"]");
			server.runCommand("setblock -1 201 5 from-ashes:pyrite_vein");
			server.runCommand("tp @a -0.5 201 2.6 0 28");
			Screenshots.showHud(context, true);
			context.waitTicks(20);
			context.getInput().holdKeyFor(options -> options.keyUse, 170);
			context.takeScreenshot(TestScreenshotOptions.of("chiselling").disableCounterPrefix());
		}

		Screenshots.showHud(context, false);
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1920, 1080));
	}
}
