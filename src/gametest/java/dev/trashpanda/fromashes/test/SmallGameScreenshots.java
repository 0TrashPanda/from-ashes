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

import java.util.Locale;

/** Small game and birds on a flat field, from close by: every posture, prints, nests, and a flock that takes off. */
public class SmallGameScreenshots implements FabricClientGameTest {
	private static final String[][] GROWN = {
		{"hare", "Age:0"}, {"hare", "WinterCoat:1b"}, {"squirrel", "Age:0"}, {"squirrel", "WinterCoat:1b"}, {"partridge", "Age:0"}, {"wood_pigeon", "Age:0"}, {"duck", "Male:1b"}, {"duck", "Male:0b"}, {"goose", "Age:0"}
	};
	private static final String[][] YOUNG = {
		{"hare", "Age:-20000"}, {"squirrel", "Age:-20000"}, {"partridge", "Age:-20000"}, {"wood_pigeon", "Age:-20000"}, {"duck", "Age:-20000"}, {"goose", "Age:-20000"}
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
			this.line(context, server, GROWN, Posture.FLY, "fly", 130);
			this.put(server, GROWN, 100);
			context.waitTicks(5);
			server.runCommand("kill @e[type=!player]");
			context.waitTicks(40);
			shot(context, "small_dead");
			this.ground(context, server);
			this.flock(context, server);
		}
	}

	private void line(final ClientGameTestContext context, final TestServerContext server, final String[][] animals, final Posture posture, final String name, final int turn) {
		this.put(server, animals, turn);
		context.waitTicks(10);
		server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(WildAnimal.class), animal -> true).forEach(animal -> animal.setPosture(posture)));
		context.waitTicks(30);
		shot(context, "small_" + name);
	}

	private void put(final TestServerContext server, final String[][] animals, final int turn) {
		server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(Entity.class), entity -> !(entity instanceof Player)).forEach(Entity::discard));
		double x = 0.45 * (animals.length - 1);
		for (String[] animal : animals) {
			server.runCommand(String.format(Locale.ROOT, "execute at @p run summon from-ashes:%s ~%.2f ~ ~3.2 {NoAI:1b,Rotation:[%df,0f],%s}", animal[0], x, turn, animal[1]));
			x -= 0.9;
		}
	}

	private void ground(final ClientGameTestContext context, final TestServerContext server) {
		this.put(server, new String[0][], 0);
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 38");
		server.runCommand("execute at @p run fill ~-6 ~-1 ~2 ~0 ~-1 ~9 sand");
		int x = -4;
		for (String kind : new String[] {"hare", "bird", "webbed"}) {
			for (int step = 0; step < 3; step++) {
				server.runCommand("execute at @p run setblock ~%d ~ ~%d from-ashes:tracks[kind=%s,facing=south]".formatted(x, 2 + step, kind));
			}

			x++;
		}

		for (int eggs = 0; eggs < 3; eggs++) {
			server.runCommand("execute at @p run setblock ~%d ~ ~3 from-ashes:nest[eggs=%d]".formatted(eggs, eggs * 2));
		}

		server.runCommand("execute at @p run setblock ~-1 ~ ~2 from-ashes:squirrel_store");
		context.waitTicks(20);
		shot(context, "small_ground");
	}

	/** They take off when somebody comes. The log says how high and how far they get. */
	private void flock(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~40 0 -5");
		this.put(server, new String[0][], 0);
		for (int i = 0; i < 7; i++) {
			server.runCommand("execute at @p run summon from-ashes:goose ~%d ~ ~%d {Settled:1b,Male:%db}".formatted(i * 2 - 6, 14 + i % 3 * 2, i % 2));
		}

		context.waitTicks(20);
		server.runCommand("gamemode survival @a");
		context.getInput().holdKey(options -> options.keyUp);
		for (int moment = 1; moment < 13; moment++) {
			context.waitTicks(12);
			if (moment < 7) {
				shot(context, "small_flock_" + moment);
			}

			int at = moment * 12;
			server.runOnServer(minecraft -> {
				var player = minecraft.getPlayerList().getPlayers().getFirst();
				StringBuilder far = new StringBuilder();
				player.level().getEntitiesOfClass(WildAnimal.class, player.getBoundingBox().inflate(200.0))
					.forEach(bird -> far.append(" (").append(bird.getBlockX() - player.getBlockX()).append(", ").append(bird.getBlockY() - player.getBlockY()).append(", ")
						.append(bird.getBlockZ() - player.getBlockZ()).append(" ").append(bird.posture()).append(")"));
				Ashes.LOGGER.info("Geese after {} ticks:{}", at, far);
			});
		}
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1920, 1080));
	}
}
