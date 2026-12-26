package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.wildlife.Posture;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;

import java.util.Locale;

/** Bear, lynx and wolverine on a flat field, from close by, next to a wolf: every posture and their prints. */
public class PredatorScreenshots implements FabricClientGameTest {
	private static final String[][] GROWN = {
		{"from-ashes:brown_bear", "Age:0"}, {"from-ashes:lynx", "Age:0"}, {"from-ashes:lynx", "WinterCoat:1b"}, {"from-ashes:wolverine", "Age:0"}, {"minecraft:wolf", "Age:0"}
	};
	private static final String[][] YOUNG = {{"from-ashes:brown_bear", "Age:-20000"}, {"from-ashes:lynx", "Age:-20000"}, {"from-ashes:wolverine", "Age:-20000"}};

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
			server.runCommand("execute as @p at @s run tp @s 0.5 ~ 0.5 0 22");
			context.waitTicks(5);
			this.line(context, server, GROWN, Posture.CALM, "side", 90);
			this.line(context, server, GROWN, Posture.CALM, "front", 160);
			this.line(context, server, YOUNG, Posture.CALM, "young", 130);
			this.line(context, server, GROWN, Posture.GRAZE, "graze", 110);
			this.line(context, server, GROWN, Posture.ALERT, "alert", 130);
			this.line(context, server, GROWN, Posture.CHARGE, "charge", 130);
			this.line(context, server, GROWN, Posture.REST, "rest", 110);
			this.line(context, server, GROWN, Posture.CLIMB, "climb", 110);
			this.put(server, GROWN, 100);
			context.waitTicks(5);
			server.runCommand("kill @e[type=!player]");
			context.waitTicks(40);
			shot(context, "predators_dead");
			this.ground(context, server);
		}
	}

	private void line(final ClientGameTestContext context, final TestServerContext server, final String[][] animals, final Posture posture, final String name, final int turn) {
		this.put(server, animals, turn);
		context.waitTicks(10);
		server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(WildAnimal.class), animal -> true).forEach(animal -> animal.setPosture(posture)));
		context.waitTicks(30);
		shot(context, "predators_" + name);
	}

	private void put(final TestServerContext server, final String[][] animals, final int turn) {
		server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(Entity.class), entity -> !(entity instanceof Player)).forEach(Entity::discard));
		double x = 0.85 * (animals.length - 1);
		for (String[] animal : animals) {
			server.runCommand(String.format(Locale.ROOT, "execute at @p run summon %s ~%.2f ~ ~4.2 {NoAI:1b,Rotation:[%df,0f],%s}", animal[0], x, turn, animal[1]));
			x -= 1.7;
		}
	}

	private void ground(final ClientGameTestContext context, final TestServerContext server) {
		this.put(server, new String[0][], 0);
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 38");
		server.runCommand("execute at @p run fill ~-6 ~-1 ~2 ~1 ~-1 ~9 sand");
		int x = -3;
		for (String kind : new String[] {"bear", "paw"}) {
			for (int step = 0; step < 3; step++) {
				server.runCommand("execute at @p run setblock ~%d ~ ~%d from-ashes:tracks[kind=%s,facing=south]".formatted(x, 2 + step, kind));
			}

			x += 2;
		}

		for (String kind : new String[] {"pellets", "dung", "scat"}) {
			server.runCommand("execute at @p run setblock ~%d ~ ~2 from-ashes:tracks[kind=%s]".formatted(x, kind));
			server.runCommand("execute at @p run setblock ~%d ~ ~4 from-ashes:tracks[kind=%s,faded=true]".formatted(x, kind));
			x++;
		}

		context.waitTicks(20);
		shot(context, "predators_ground");
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1920, 1080));
	}
}
