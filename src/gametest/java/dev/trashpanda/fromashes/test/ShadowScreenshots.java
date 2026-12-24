package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** The shadow of a post and the sun that throws it, through the year and the day. */
public class ShadowScreenshots implements FabricClientGameTest {
	private static final String[][] MOMENTS = {
		{"spring_noon", "150000"}, {"summer_noon", "438000"}, {"autumn_noon", "726000"}, {"winter_noon", "1014000"},
		{"winter_morning", "1011500"}, {"winter_evening", "1016500"}, {"winter_dusk", "1019500"}, {"summer_dusk", "443500"}, {"winter_night", "1026000"}
	};

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			server.runCommand("weather clear");
			server.runCommand("fill -8 199 -8 8 199 8 grass_block");
			server.runCommand("setblock 0 200 0 from-ashes:shadow_post");
			// Where the shadow ends on the first day of autumn and of winter.
			server.runCommand("setblock 0 200 -1 from-ashes:shadow_mark{rock:{id:\"from-ashes:basalt_chunk\",count:1},spot_x:8,spot_z:12}");
			server.runCommand("setblock 0 200 -2 from-ashes:shadow_mark{rock:{id:\"from-ashes:limestone_chunk\",count:1},spot_x:8,spot_z:6}");
			for (String[] moment : MOMENTS) {
				server.runCommand("time set " + moment[1]);
				// From above, north is up.
				server.runCommand("tp @a 0.5 203.5 -1.5 180 90");
				shot(context, "shadow_" + moment[0]);
				// To the south, where the sun is.
				server.runCommand("tp @a 0.5 200.5 -5 0 -25");
				shot(context, "sun_" + moment[0]);
			}

			server.runCommand("time set 1014000");
			server.runCommand("setblock 0 200 -1 snow[layers=2]");
			server.runCommand("setblock 0 200 -2 snow");
			server.runCommand("tp @a 2.5 201 -3 60 25");
			shot(context, "shadow_on_snow");
			server.runCommand("setblock 0 200 -1 stone");
			shot(context, "shadow_at_a_wall");
			server.runCommand("setblock 0 200 -1 air");
			server.runCommand("weather rain");
			context.waitTicks(120);
			shot(context, "shadow_in_snowfall");
		}
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.waitTicks(25);
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
