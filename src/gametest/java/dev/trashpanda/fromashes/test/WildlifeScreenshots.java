package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.wildlife.Posture;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;

/** Red deer and wild boar on a flat field: every posture from the front and from the side. */
public class WildlifeScreenshots implements FabricClientGameTest {
	private static final String[][] ROW = {
		{"red_deer", "Male:1b,Antlers:3"}, {"red_deer", "Male:0b"}, {"red_deer", "Age:-20000"}, {"wild_boar", "Male:1b"}, {"wild_boar", "Age:-20000"}
	};
	private static final String[][] STAGS = {
		{"red_deer", "Male:1b,Antlers:0"}, {"red_deer", "Male:1b,Antlers:1"}, {"red_deer", "Male:1b,Antlers:2"}, {"red_deer", "Male:1b,Antlers:3"}, {"red_deer", "Male:1b,Antlers:4"}
	};

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode creative @a");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("time set noon");
			Screenshots.showHud(context, false);
			server.runCommand("execute as @p at @s run tp @s 0.5 ~ 0.5 0 12");
			context.waitTicks(5);
			this.line(context, server, ROW, 0, "side", 90);
			this.line(context, server, ROW, 0, "front", 180);
			this.line(context, server, ROW, 0, "three_quarter", 145);
			this.line(context, server, STAGS, 0, "antlers", 150);
			this.line(context, server, ROW, 1, "graze", 100);
			this.line(context, server, ROW, 2, "alert", 130);
			this.line(context, server, ROW, 3, "charge", 110);
			this.line(context, server, ROW, 4, "call", 110);
			this.dead(context, server);
			this.ground(context, server);
			this.running(context, server);
		}
	}

	private void line(final ClientGameTestContext context, final TestServerContext server, final String[][] animals, final int posture, final String name, final int turn) {
		this.put(server, animals, turn);
		context.waitTicks(10);
		server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(WildAnimal.class), animal -> true)
			.forEach(animal -> animal.setPosture(Posture.values()[posture])));
		context.waitTicks(40);
		shot(context, "wildlife_" + name);
	}

	private void put(final TestServerContext server, final String[][] animals, final int turn) {
		server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(Entity.class), entity -> !(entity instanceof Player)).forEach(Entity::discard));
		double x = 4.6;
		for (String[] animal : animals) {
			server.runCommand("execute at @p run summon from-ashes:%s ~%s ~ ~6 {NoAI:1b,Rotation:[%df,0f],%s}".formatted(animal[0], x, turn, animal[1]));
			x -= 2.3;
		}
	}

	private void dead(final ClientGameTestContext context, final TestServerContext server) {
		this.put(server, ROW, 90);
		context.waitTicks(5);
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 25");
		server.runCommand("kill @e[type=from-ashes:red_deer]");
		server.runCommand("kill @e[type=from-ashes:wild_boar]");
		context.waitTicks(40);
		shot(context, "wildlife_dead");
	}

	private void ground(final ClientGameTestContext context, final TestServerContext server) {
		this.put(server, new String[0][], 0);
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 35");
		server.runCommand("execute at @p run fill ~-6 ~-1 ~2 ~6 ~-1 ~9 sand");
		server.runCommand("execute at @p run fill ~0 ~ ~2 ~6 ~ ~9 snow");
		int x = -4;
		for (String kind : new String[] {"deer", "boar"}) {
			for (int step = 0; step < 5; step++) {
				server.runCommand("execute at @p run setblock ~%d ~ ~%d from-ashes:tracks[kind=%s,facing=south,faded=%s]".formatted(x, 3 + step, kind, step < 2));
				server.runCommand("execute at @p run setblock ~%d ~1 ~%d from-ashes:tracks[kind=%s,facing=south,on_snow=true,faded=%s]".formatted(x + 5, 3 + step, kind, step < 2));
			}

			x += 2;
		}

		server.runCommand("execute at @p run setblock ~-1 ~ ~3 from-ashes:antler[facing=north]");
		server.runCommand("execute at @p run setblock ~-1 ~ ~5 from-ashes:antler[facing=east]");
		context.waitTicks(20);
		shot(context, "wildlife_ground");
	}

	/** What they do when somebody comes. The log says how far they get. */
	private void running(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~40 0 5");
		this.put(server, new String[0][], 0);
		for (int i = 0; i < 6; i++) {
			server.runCommand("execute at @p run summon from-ashes:red_deer ~%d ~ ~%d {Male:%db,Antlers:3}".formatted(i * 3 - 8, 20 + i % 3 * 3, i == 0 ? 1 : 0));
		}

		context.waitTicks(10);
		server.runCommand("gamemode survival @a");
		context.getInput().holdKey(options -> options.keyUp);
		for (int moment = 1; moment < 7; moment++) {
			context.waitTicks(moment == 1 ? 25 : 6);
			shot(context, "wildlife_running_" + moment);
		}

		for (int seconds = 0; seconds < 20; seconds += 5) {
			int at = seconds;
			server.runOnServer(minecraft -> {
				var player = minecraft.getPlayerList().getPlayers().getFirst();
				StringBuilder far = new StringBuilder();
				player.level().getEntitiesOfClass(WildAnimal.class, player.getBoundingBox().inflate(200.0))
					.forEach(deer -> far.append(" (").append(deer.getBlockX() - player.getBlockX()).append(", ").append(deer.getBlockZ() - player.getBlockZ()).append(")"));
				Ashes.LOGGER.info("Deer after {} s:{}", at, far);
			});
			context.waitTicks(100);
		}
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1920, 1080));
	}
}
