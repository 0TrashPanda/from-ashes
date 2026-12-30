package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import org.jspecify.annotations.Nullable;

/** Makes fire with every tool like a player would, watches somebody else do it, and shows torches in every state. */
public class FireScreenshots implements FabricClientGameTest {
	private static final String[] TOOLS = {"hand_drill", "bow_drill", "flint_and_pyrite"};
	private static @Nullable ServerPlayer friend;

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		Screenshots.showHud(context, true);
		int before = context.computeOnClient(client -> client.options.guiScale().get());
		context.runOnClient(client -> client.options.guiScale().set(1));
		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode survival @a");
			server.runCommand("time set 13500");
			server.runCommand("tp @a 0.5 -60 0.5 0 35");
			server.runCommand("setblock 0 -60 2 campfire[lit=false]");
			server.runCommand("fill -4 -60 6 4 -58 6 oak_planks");
			String[] torches = {"lit=false,age=0", "lit=true,age=0", "lit=true,age=15", "lit=false,age=15"};
			for (int i = 0; i < torches.length; i++) {
				server.runCommand("setblock " + (3 - 2 * i) + " -60 4 from-ashes:torch[" + torches[i] + "]");
				server.runCommand("setblock " + (3 - 2 * i) + " -59 5 from-ashes:wall_torch[facing=north," + torches[i] + "]");
			}

			String[] items = {"hand_drill", "bow_drill", "flint_and_pyrite", "torch", "lit_torch[damage=400]", "plant_fibre", "pyrite_chunk"};
			for (int i = 0; i < items.length; i++) {
				server.runCommand("item replace entity @a hotbar." + i + " with from-ashes:" + items[i]);
			}

			server.runCommand("item replace entity @a hotbar.7 with oak_log 8");
			context.waitTicks(30);
			world.getConnection().waitForChunksRender();
			for (int i = 0; i < TOOLS.length; i++) {
				int slot = i;
				context.runOnClient(client -> client.player.getInventory().setSelectedSlot(slot));
				server.runCommand("tp @a 0.5 -60 0.5 0 35");
				strokes(context, server, TOOLS[i]);
				server.runCommand("tp @a 0.5 -60 1.6 0 60");
				strokes(context, server, TOOLS[i] + "_down");
			}

			friend(context, server);
			server.runCommand("tp @a 0.5 -60 0.5 0 35");
			server.runCommand("setblock 0 -60 2 campfire[lit=true]");
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(7));
			context.waitTicks(10);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(10);
			shot(context, "fire_fed");
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(4));
			server.runCommand("tp @a 0.5 -60 0.5 0 12");
			context.waitTicks(20);
			shot(context, "fire_torches");
		}

		context.runOnClient(client -> client.options.guiScale().set(before));
		Screenshots.showHud(context, false);
	}

	/** A few moments of one attempt, with the real button. */
	private static void strokes(final ClientGameTestContext context, final TestServerContext server, final String name) {
		context.waitTicks(10);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		moments(context, name);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		context.waitTicks(3);
		server.runCommand("setblock 0 -60 2 campfire[lit=false]");
	}

	private static void moments(final ClientGameTestContext context, final String name) {
		context.waitTicks(20);
		for (int moment = 0; moment < 4; moment++) {
			context.waitTicks(3);
			shot(context, "fire_" + name + moment);
		}
	}

	/** Somebody else at the same work: close to the fire seen from the side, and a step away from it seen from the front. */
	private static void friend(final ClientGameTestContext context, final TestServerContext server) {
		server.runOnServer(minecraft -> {
			friend = TestPlayers.join(minecraft.overworld(), "friend");
			ServerTickEvents.END_SERVER_TICK.register(ticked -> {
				if (friend != null) {
					friend.doTick();
				}
			});
		});
		Screenshots.showHud(context, false);
		String[] places = {"side", "2.6 -60 2.2 100 35", "front", "-1.1 -60 2.6 -135 40"};
		for (int i = 0; i < TOOLS.length; i++) {
			String tool = TOOLS[i];
			for (int place = 0; place < places.length; place += 2) {
				server.runCommand("tp @a[name=!friend] " + places[place + 1]);
				server.runCommand("item replace entity friend weapon.mainhand with from-ashes:" + tool);
				double from = place == 0 ? 1.4 : 0.6;
				server.runOnServer(minecraft -> {
					friend.snapTo(0.5, -60.0, from, 0.0F, 45.0F);
					friend.setYHeadRot(0.0F);
				});
				context.waitTicks(10);
				server.runOnServer(minecraft -> friend.startUsingItem(InteractionHand.MAIN_HAND));
				moments(context, tool + "_" + places[place]);
				server.runOnServer(minecraft -> friend.stopUsingItem());
			}
		}

		server.runOnServer(minecraft -> {
			ServerPlayer left = friend;
			friend = null;
			minecraft.getPlayerList().remove(left);
		});
		Screenshots.showHud(context, true);
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(960, 540));
	}
}
