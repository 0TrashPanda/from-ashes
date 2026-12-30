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

import java.util.Map;

/** Each moose by itself, from close by and from all sides, on the move, in water, and what is made of its antlers. */
public class MoosePortraits implements FabricClientGameTest {
	private static final Map<String, String> WHO = Map.of("bull", "Male:1b,Antlers:3", "cow", "Male:0b", "calf", "Age:-20000");
	private static final Map<String, Integer> SIDES = Map.of("side", 90, "quarter", 140, "front", 180, "behind", 35);

	/** An afternoon in autumn, when bulls have their antlers. */
	private static final int AUTUMN = 30 * 24000 + 9000;

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			for (String command : new String[] {"gamemode creative @a", "gamerule send_command_feedback false", "time set " + AUTUMN, "execute as @p at @s run tp @s 0.5 ~ 0.5 0 4"}) {
				server.runCommand(command);
			}

			Screenshots.showHud(context, false);
			context.waitTicks(5);
			for (var who : WHO.entrySet()) {
				String away = who.getKey().equals("calf") ? "2.6" : "4.8";
				for (var side : SIDES.entrySet()) {
					this.clear(server);
					server.runCommand("execute at @p run summon from-ashes:moose ~ ~ ~%s {NoAI:1b,Rotation:[%df,0f],%s}".formatted(away, side.getValue(), who.getValue()));
					context.waitTicks(8);
					shot(context, who.getKey() + "_" + side.getKey());
				}
			}

			for (Posture posture : new Posture[] {Posture.CHARGE, Posture.KICK, Posture.GRAZE, Posture.CALL}) {
				this.clear(server);
				server.runCommand("execute at @p run summon from-ashes:moose ~ ~ ~6 {NoAI:1b,Rotation:[125f,0f],Male:1b,Antlers:3}");
				context.waitTicks(3);
				server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(WildAnimal.class), animal -> true).forEach(animal -> animal.setPosture(posture)));
				context.waitTicks(30);
				shot(context, "pose_" + posture.pose());
			}

			// In summer, with antlers that grow, and dead.
			for (int antlers = 1; antlers < 3; antlers++) {
				this.clear(server);
				server.runCommand("execute at @p run summon from-ashes:moose ~ ~ ~4 {NoAI:1b,Rotation:[135f,0f],Male:1b,Antlers:%d}".formatted(antlers));
				context.waitTicks(8);
				shot(context, "velvet_" + antlers);
			}

			for (var who : WHO.entrySet()) {
				this.clear(server);
				server.runCommand("execute at @p run summon from-ashes:moose ~1 ~ ~4 {NoAI:1b,Rotation:[90f,0f],%s}".formatted(who.getValue()));
				context.waitTicks(5);
				server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 18");
				server.runCommand("kill @e[type=from-ashes:moose]");
				// A calf is gone a moment later.
				context.waitTicks(who.getKey().equals("calf") ? 16 : 40);
				shot(context, "dead_" + who.getKey());
				// With the eyes just above the grass, from the side of the legs and from the side of the back.
				server.runCommand("attribute @p minecraft:scale base set 0.15");
				for (int side = 0; side < 2; side++) {
					this.clear(server);
					server.runCommand("execute at @p run summon from-ashes:moose ~%d ~ ~4 {NoAI:1b,Rotation:[%df,0f],%s}".formatted(1 - 2 * side, 90 - 180 * side, who.getValue()));
					context.waitTicks(5);
					server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 0");
					server.runCommand("kill @e[type=from-ashes:moose]");
					context.waitTicks(who.getKey().equals("calf") ? 16 : 40);
					shot(context, "low_" + who.getKey() + "_" + side);
				}

				server.runCommand("attribute @p minecraft:scale base reset");
				server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 4");
			}

			this.clear(server);
			this.moves(context, server, "walk", 1.0);
			this.moves(context, server, "gallop", 1.8);
			server.runCommand("execute at @p run fill ~-14 ~-2 ~4 ~14 ~-1 ~16 water");
			this.moves(context, server, "wade", 1.0);
			server.runCommand("execute at @p run fill ~-14 ~-2 ~4 ~14 ~-1 ~16 grass_block");

			// Between trees, in their shade.
			for (int tree = 0; tree < 14; tree++) {
				int x = tree * 7 % 19 - 9;
				int z = 6 + tree * 5 % 11;
				server.runCommand("execute at @p run fill ~%d ~ ~%d ~%d ~8 ~%d spruce_log".formatted(x, z, x, z));
			}

			server.runCommand("execute at @p run fill ~-14 ~7 ~2 ~14 ~9 ~20 spruce_leaves[persistent=true] keep");
			server.runCommand("execute at @p run fill ~-1 ~ ~4 ~1 ~5 ~9 air");
			server.runCommand("execute at @p run summon from-ashes:moose ~ ~ ~6 {NoAI:1b,Rotation:[140f,0f],Male:1b,Antlers:3}");
			context.waitTicks(40);
			shot(context, "wood");
			server.runCommand("execute at @p run fill ~-14 ~ ~2 ~14 ~9 ~20 air");
			this.clear(server);
			server.runCommand("execute at @p run summon mannequin ~-0.8 ~ ~2.4 {Rotation:[215f,0f],hide_description:1b,equipment:{mainhand:{id:\"from-ashes:antler_spade\"}}}");
			server.runCommand("execute at @p run summon mannequin ~0.9 ~ ~2.4 {Rotation:[150f,0f],hide_description:1b,equipment:{mainhand:{id:\"from-ashes:moose_antler\"}}}");
			context.waitTicks(10);
			shot(context, "held");
			this.clear(server);
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 38");
			server.runCommand("execute at @p run setblock ~ ~ ~2 from-ashes:moose_antler[facing=north]");
			server.runCommand("execute at @p run setblock ~-1 ~ ~2 from-ashes:moose_antler[facing=east]");
			for (int step = 0; step < 3; step++) {
				server.runCommand("execute at @p run setblock ~1 ~-1 ~%d dirt".formatted(1 + step));
				server.runCommand("execute at @p run setblock ~1 ~ ~%d from-ashes:tracks[kind=moose,facing=south]".formatted(1 + step));
			}

			context.waitTicks(10);
			shot(context, "ground");
			// Left on dirt, in the middle old ones on grass, right on thin snow.
			server.runCommand("execute at @p run fill ~-2 ~ ~1 ~2 ~ ~4 air");
			server.runCommand("execute at @p run fill ~-1 ~ ~1 ~-1 ~ ~4 snow");
			for (int step = 1; step < 4; step++) {
				server.runCommand("execute at @p run setblock ~1 ~ ~%d from-ashes:tracks[kind=moose,facing=south]".formatted(step));
				server.runCommand("execute at @p run setblock ~ ~ ~%d from-ashes:tracks[kind=moose,facing=south,faded=true]".formatted(step));
				server.runCommand("execute at @p run setblock ~-1 ~1 ~%d from-ashes:tracks[kind=moose,facing=south,on_snow=true]".formatted(step));
			}

			context.waitTicks(10);
			shot(context, "prints");
			server.runCommand("item replace entity @p hotbar.0 with from-ashes:antler_spade");
			server.runCommand("item replace entity @p hotbar.1 with from-ashes:moose_antler");
			server.runCommand("item replace entity @p hotbar.2 with from-ashes:antler");
			server.runCommand("item replace entity @p hotbar.3 with minecraft:iron_shovel");
			server.runCommand("item replace entity @p hotbar.4 with from-ashes:moose_spawn_egg");
			Screenshots.showHud(context, true);
			context.waitTicks(10);
			shot(context, "hotbar");
		}
	}

	private void clear(final TestServerContext server) {
		server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(Entity.class), entity -> !(entity instanceof Player)).forEach(Entity::discard));
	}

	private void moves(final ClientGameTestContext context, final TestServerContext server, final String name, final double speed) {
		this.clear(server);
		server.runCommand("execute at @p run summon from-ashes:moose ~9 ~ ~7 {Rotation:[90f,0f],Male:1b,Antlers:3}");
		context.waitTicks(4);
		server.runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(WildAnimal.class), animal -> true).forEach(animal -> {
			animal.getGoalSelector().removeAllGoals(goal -> true);
			animal.getNavigation().moveTo(animal.getX() - 18.0, animal.getY(), animal.getZ(), speed);
		}));
		int wait = (int) (36 / speed);
		context.waitTicks(wait);
		for (int each = 0; each < 3; each++) {
			context.waitTicks(5);
			shot(context, name + "_" + each);
		}
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of("portrait_" + name).disableCounterPrefix().withSize(1280, 720));
	}
}
