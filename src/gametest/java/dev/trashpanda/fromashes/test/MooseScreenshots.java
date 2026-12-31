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

/** A bull, a cow and a calf on a flat field, next to a stag and a person to see how large they are: every posture, from close by, the antlers through the year, and the prints. */
public class MooseScreenshots implements FabricClientGameTest {
	private static final double APART = 3.9;
	private static final String[][] FAMILY = {
		{"moose", "Male:1b,Antlers:3"}, {"moose", "Male:0b"}, {"moose", "Age:-20000"}, {"red_deer", "Male:1b,Antlers:3"}, {null}
	};
	private static final String[][] BULLS = {
		{"moose", "Male:1b,Antlers:0"}, {"moose", "Male:1b,Antlers:1"}, {"moose", "Male:1b,Antlers:2"}, {"moose", "Male:1b,Antlers:4"}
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
			server.runCommand("execute as @p at @s run tp @s 0.5 ~ 0.5 0 8");
			context.waitTicks(5);
			this.line(context, server, FAMILY, Posture.CALM, "side", 90);
			this.line(context, server, FAMILY, Posture.CALM, "front", 180);
			this.line(context, server, FAMILY, Posture.CALM, "quarter", 140);
			this.line(context, server, FAMILY, Posture.GRAZE, "graze", 110);
			this.line(context, server, FAMILY, Posture.CHARGE, "charge", 140);
			this.line(context, server, FAMILY, Posture.KICK, "kick", 120);
			this.line(context, server, FAMILY, Posture.CALL, "call", 110);
			this.line(context, server, BULLS, Posture.CALM, "antlers", 150);
			this.put(server, FAMILY, 100);
			context.waitTicks(5);
			server.runCommand("kill @e[type=!player,type=!mannequin]");
			context.waitTicks(40);
			shot(context, "moose_dead");
			// As you would meet it.
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 -8");
			this.close(context, server, Posture.CALM, "close", 160);
			this.close(context, server, Posture.CHARGE, "close_charge", 180);
			this.close(context, server, Posture.KICK, "close_kick", 170);
			this.ground(context, server);
		}
	}

	private void line(final ClientGameTestContext context, final TestServerContext server, final String[][] animals, final Posture posture, final String name, final int turn) {
		this.put(server, animals, turn);
		context.waitTicks(10);
		server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(WildAnimal.class), animal -> true).forEach(animal -> animal.setPosture(posture)));
		context.waitTicks(30);
		shot(context, "moose_" + name);
	}

	private void close(final ClientGameTestContext context, final TestServerContext server, final Posture posture, final String name, final int turn) {
		this.put(server, new String[0][], 0);
		server.runCommand("execute at @p run summon from-ashes:moose ~ ~ ~4.6 {NoAI:1b,Rotation:[%df,0f],Male:1b,Antlers:3}".formatted(turn));
		context.waitTicks(10);
		server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(WildAnimal.class), animal -> true).forEach(animal -> animal.setPosture(posture)));
		context.waitTicks(30);
		shot(context, "moose_" + name);
	}

	private void put(final TestServerContext server, final String[][] animals, final int turn) {
		server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(Entity.class), entity -> !(entity instanceof Player)).forEach(Entity::discard));
		double x = 0.5 * APART * (animals.length - 1);
		for (String[] animal : animals) {
			if (animal[0] == null) {
				server.runCommand(String.format(Locale.ROOT, "execute at @p run summon mannequin ~%.2f ~ ~10.5 {Rotation:[180f,0f],CustomNameVisible:0b,hide_description:1b}", x));
				continue;
			}

			server.runCommand(String.format(Locale.ROOT, "execute at @p run summon from-ashes:%s ~%.2f ~ ~10.5 {NoAI:1b,Rotation:[%df,0f],%s}", animal[0], x, turn, animal[1]));
			x -= APART;
		}
	}

	private void ground(final ClientGameTestContext context, final TestServerContext server) {
		this.put(server, new String[0][], 0);
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 38");
		server.runCommand("execute at @p run fill ~-4 ~-1 ~2 ~4 ~-1 ~7 sand");
		int x = -2;
		for (String kind : new String[] {"moose", "deer"}) {
			for (int step = 0; step < 3; step++) {
				server.runCommand("execute at @p run setblock ~%d ~ ~%d from-ashes:tracks[kind=%s,facing=south]".formatted(x, 2 + step, kind));
			}

			x += 1;
		}

		server.runCommand("execute at @p run setblock ~1 ~ ~3 from-ashes:moose_antler[facing=north]");
		server.runCommand("execute at @p run setblock ~3 ~ ~3 from-ashes:antler[facing=north]");
		context.waitTicks(20);
		shot(context, "moose_ground");
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1920, 1080));
	}
}
