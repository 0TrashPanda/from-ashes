package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Makes fire with every tool like a player would, watches somebody else do it, and shows torches in every state. */
public class FireScreenshots implements FabricClientGameTest {
	private static final String[] TOOLS = {"hand_drill", "bow_drill", "flint_and_pyrite"};
	/** The first of the 18 skins has slim arms, and the last one wide arms. */
	private static final UUID SLIM = new UUID(0L, 0L);
	private static final UUID WIDE = new UUID(0L, 17L);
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
			// An evening in summer: in the cold, breath would hang in front of the work.
			server.runCommand("time set 13500");
			server.runCommand("time add season 1");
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

			// Yourself, from behind.
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(1));
			server.runCommand("tp @a 0.5 -60 1.3 0 50");
			for (CameraType view : new CameraType[]{CameraType.THIRD_PERSON_BACK}) {
				context.runOnClient(client -> client.options.setCameraType(view));
				strokes(context, server, "self_" + view.name().toLowerCase(java.util.Locale.ROOT));
			}

			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
			// As wide as it goes, and then with the other hand.
			int narrow = context.computeOnClient(client -> client.options.fov().get());
			context.runOnClient(client -> client.options.fov().set(110));
			server.runCommand("tp @a 0.5 -60 0.8 0 45");
			each(context, server, "_wide_view");
			context.runOnClient(client -> {
				client.options.fov().set(narrow);
				client.options.mainHand().set(HumanoidArm.LEFT);
				client.options.broadcastOptions();
			});
			each(context, server, "_left");
			context.runOnClient(client -> {
				client.options.mainHand().set(HumanoidArm.RIGHT);
				client.options.broadcastOptions();
			});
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

	private static void each(final ClientGameTestContext context, final TestServerContext server, final String name) {
		for (int i = 0; i < TOOLS.length; i++) {
			int slot = i;
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(slot));
			strokes(context, server, TOOLS[i] + name);
		}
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
		for (int moment = 0; moment < 8; moment++) {
			context.waitTicks(1);
			shot(context, "fire_" + name + moment);
		}
	}

	/** Somebody else at the same work: close to the fire, a step away from it, in furs, and with the fire higher or lower. */
	private static void friend(final ClientGameTestContext context, final TestServerContext server) {
		server.runOnServer(minecraft -> {
			friend = TestPlayers.join(minecraft.overworld(), "friend", SLIM);
			ServerTickEvents.END_SERVER_TICK.register(ticked -> {
				if (friend != null) {
					friend.doTick();
				}
			});
		});
		Screenshots.showHud(context, false);
		for (String tool : TOOLS) {
			look(context, server, tool, "side", 1.4, 0, "2.6 -60 2.1 95 32");
			look(context, server, tool, "front", 0.6, 0, "0.0 -60 2.4 -162 45");
			look(context, server, tool, "back", 0.6, 0, "1.9 -60 -1.2 40 30");
		}

		server.runOnServer(minecraft -> friend.setMainArm(HumanoidArm.LEFT));
		for (String tool : TOOLS) {
			look(context, server, tool, "left_side", 1.4, 0, "2.6 -60 2.1 95 32");
			look(context, server, tool, "left_front", 0.6, 0, "0.0 -60 2.4 -162 45");
		}

		server.runOnServer(minecraft -> friend.setMainArm(HumanoidArm.RIGHT));

		// The way down and the way up.
		server.runCommand("setblock 0 -60 2 campfire[lit=false]");
		server.runCommand("item replace entity friend weapon.mainhand with from-ashes:hand_drill");
		server.runCommand("tp @a[name=!friend] 2.9 -60 1.2 95 25");
		context.waitTicks(10);
		server.runOnServer(minecraft -> friend.startUsingItem(InteractionHand.MAIN_HAND));
		for (int moment = 0; moment < 6; moment++) {
			context.waitTicks(2);
			shot(context, "fire_way_down" + moment);
		}

		context.waitTicks(10);
		server.runOnServer(minecraft -> friend.stopUsingItem());
		for (int moment = 0; moment < 6; moment++) {
			context.waitTicks(2);
			shot(context, "fire_way_up" + moment);
		}

		look(context, server, "hand_drill", "higher", 1.5, 1, "2.9 -60 1.7 95 20");
		look(context, server, "hand_drill", "lower", 1.5, -1, "2.9 -60 1.7 95 25");
		server.runOnServer(minecraft -> {
			minecraft.getPlayerList().remove(friend);
			friend = TestPlayers.join(minecraft.overworld(), "friend", WIDE);
		});
		look(context, server, "hand_drill", "wide", 0.6, 0, "-1.0 -60 2.7 -145 30");
		String[] furs = {"head", "hat", "chest", "coat", "legs", "trousers", "feet", "boots"};
		for (int i = 0; i < furs.length; i += 2) {
			server.runCommand("item replace entity friend armor." + furs[i] + " with from-ashes:fur_" + furs[i + 1]);
		}

		look(context, server, "bow_drill", "furs", 0.6, 0, "2.9 -60 1.2 95 25");
		look(context, server, "bow_drill", "furs_back", 0.6, 0, "1.9 -60 -1.2 40 30");
		server.runOnServer(minecraft -> {
			ServerPlayer left = friend;
			friend = null;
			minecraft.getPlayerList().remove(left);
		});
		server.runCommand("setblock 0 -61 2 dirt");
		server.runCommand("setblock 0 -60 2 campfire[lit=false]");
		Screenshots.showHud(context, true);
	}

	private static void look(final ClientGameTestContext context, final TestServerContext server, final String tool, final String name, final double from, final int higher, final String camera) {
		server.runCommand("tp @a[name=!friend] " + camera);
		server.runCommand("item replace entity friend weapon.mainhand with from-ashes:" + tool);
		server.runCommand("setblock 0 -60 2 " + (higher == 0 ? "campfire[lit=false]" : higher > 0 ? "dirt" : "air"));
		server.runCommand("setblock 0 -59 2 " + (higher > 0 ? "campfire[lit=false]" : "air"));
		server.runCommand("setblock 0 -61 2 " + (higher < 0 ? "campfire[lit=false]" : "dirt"));
		server.runOnServer(minecraft -> {
			friend.snapTo(0.5, -60.0, from, 0.0F, higher > 0 ? 25.0F : higher < 0 ? 64.0F : from > 1.0 ? 50.0F : 40.0F);
			friend.setYHeadRot(0.0F);
		});
		context.waitTicks(12);
		server.runOnServer(minecraft -> friend.startUsingItem(InteractionHand.MAIN_HAND));
		// Late enough to smoke, and before it is over.
		context.waitTicks(tool.startsWith("flint") ? 20 : tool.startsWith("bow") ? 44 : 78);
		for (int moment = 0; moment < 6; moment++) {
			context.waitTicks(name.equals("side") ? 1 : 3);
			shot(context, "fire_" + tool + "_" + name + moment);
		}

		server.runOnServer(minecraft -> friend.stopUsingItem());
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(960, 540));
	}
}
