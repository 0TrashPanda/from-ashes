package dev.trashpanda.fromashes.test;

import com.mojang.authlib.GameProfile;
import dev.trashpanda.fromashes.carts.CartMenu;
import dev.trashpanda.fromashes.carts.Carts;
import dev.trashpanda.fromashes.carts.MineCart;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.hauling.Hauled;
import dev.trashpanda.fromashes.hauling.Hauling;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;

/** Pushes carts with the real keys of a real client: takes pictures of the hands, and measures whether the walk is smooth, also with a bad connection. */
public class HaulingScreenshots implements FabricClientGameTest {
	private static final int TRACK = 30;
	private static ServerPlayer friend;

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		context.getInput().resizeWindow(1280, 720);
		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode survival @a");
			Vec3 home = server.computeOnServer(minecraft -> build(minecraft));
			context.waitTicks(60);

			click(context, server, home);
			walk(context, server, home, "empty", 0, 0, 1);
			walk(context, server, home, "full", MineCart.SLOTS, 0, 1);
			walk(context, server, home, "full, with 4 ticks each way", MineCart.SLOTS, 4, 1);
			walk(context, server, home, "full, in bursts of 3 ticks", MineCart.SLOTS, 2, 3);
			pictures(context, server, home);
			corner(context, server, home);
			together(context, server, home);
		}
	}

	/** A long straight track, then a slope of three steps, and a corner next to it. */
	private static Vec3 build(final MinecraftServer server) {
		ServerPlayer player = player(server);
		Vec3 home = Vec3.atBottomCenterOf(player.blockPosition());
		run(server, home, "fill ~-6 ~ ~-3 ~6 ~5 ~42 air");
		run(server, home, "fill ~-6 ~-1 ~-3 ~6 ~-1 ~42 from-ashes:basalt_soil");
		run(server, home, "fill ~ ~ ~-1 ~ ~ ~" + TRACK + " from-ashes:wooden_rail[shape=north_south]");
		for (int step = 0; step < 3; step++) {
			int z = TRACK + 1 + step;
			run(server, home, "setblock ~ ~" + step + " ~" + z + " from-ashes:wooden_rail[shape=ascending_south]");
			run(server, home, "fill ~-1 ~" + step + " ~" + (z + 1) + " ~1 ~" + step + " ~38 from-ashes:basalt_soil");
		}

		run(server, home, "fill ~ ~3 ~" + (TRACK + 4) + " ~ ~3 ~38 from-ashes:wooden_rail[shape=north_south]");
		run(server, home, "fill ~4 ~ ~-1 ~4 ~ ~5 from-ashes:wooden_rail[shape=north_south]");
		run(server, home, "setblock ~4 ~ ~6 from-ashes:wooden_rail[shape=north_west]");
		run(server, home, "fill ~3 ~ ~6 ~1 ~ ~6 from-ashes:wooden_rail[shape=east_west]");
		return home;
	}

	private static void run(final MinecraftServer server, final Vec3 at, final String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput().withPosition(at), command);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** One cart, and the player behind it. */
	private static void place(final ClientGameTestContext context, final TestServerContext server, final Vec3 cartAt, final int load, final float pitch) {
		server.runOnServer(minecraft -> {
			ServerPlayer player = player(minecraft);
			player.level().getEntitiesOfClass(MineCart.class, player.getBoundingBox().inflate(80.0)).forEach(old -> {
				old.clearContent();
				old.discard();
			});
			MineCart cart = Carts.CART.create(player.level(), EntitySpawnReason.COMMAND);
			cart.setInitialPos(cartAt.x, cartAt.y + 0.0625, cartAt.z);
			for (int stack = 0; stack < load; stack++) {
				cart.insert(new ItemStack(GeologyBlocks.chunk(Rock.GRANITE), 8));
			}

			player.level().addFreshEntity(cart);
			player.connection.teleport(cartAt.x, cartAt.y, cartAt.z - 1.5, 0.0F, pitch);
			player.getFoodData().setFoodLevel(20);
		});
		context.waitTicks(20);
	}

	/** A click opens the cart, and holding the button does not. */
	private static void click(final ClientGameTestContext context, final TestServerContext server, final Vec3 home) {
		place(context, server, home.add(0.0, 0.0, 2.0), 10, 40.0F);
		context.getInput().holdKeyFor(options -> options.keyUse, 2);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.containerMenu instanceof CartMenu), "a click does not open the cart");
		context.runOnClient(client -> client.player.closeContainer());
		context.waitTicks(5);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(15);
		check(context.computeOnClient(client -> Hauling.heldBy(client.player) != null && client.gui.screen() == null), "holding the button does not take hold");
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(5);
		check(context.computeOnClient(client -> Hauling.heldBy(client.player) == null && client.gui.screen() == null), "it does not let go");
	}

	private static void check(final boolean right, final String problem) {
		if (!right) {
			throw new AssertionError(problem);
		}
	}

	/** Pushes over the flat part and up the slope, and looks at every step of the player. */
	private static void walk(final ClientGameTestContext context, final TestServerContext server, final Vec3 home, final String name, final int load, final int late, final int bursts) {
		place(context, server, home.add(0.0, 0.0, 1.0), load, 40.0F);
		Slow slow = new Slow(late, bursts);
		if (late > 0) {
			server.runOnServer(minecraft -> slow.start(player(minecraft)));
		}

		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(12 + 2 * late);
		context.getInput().holdKey(options -> options.keyUp);
		double worst = 0.0;
		double nearest = 9.0;
		double furthest = 0.0;
		double fastest = 0.0;
		double before = 0.0;
		int started = -1;
		int stops = 0;
		int ticks = 0;
		StringBuilder steps = new StringBuilder();
		for (; ticks < 420; ticks++) {
			context.waitTick();
			Vec3[] now = context.computeOnClient(client -> {
				Entity cart = Hauling.heldBy(client.player);
				return cart == null ? null : new Vec3[]{client.player.position(), cart.position(), client.player.position().subtract(client.player.xo, client.player.yo, client.player.zo)};
			});
			check(now != null, name + ": lost the cart after " + ticks);
			double step = now[2].horizontalDistance();
			double gap = now[1].subtract(now[0]).horizontalDistance();
			started = started < 0 && step > 0.02 ? ticks : started;
			if (ticks > 30 + 2 * late) {
				worst = Math.max(worst, Math.abs(step - before));
				nearest = Math.min(nearest, gap);
				furthest = Math.max(furthest, gap);
				stops += step < 0.03 ? 1 : 0;
			}

			fastest = Math.max(fastest, step);
			before = step;
			steps.append(String.format(java.util.Locale.ROOT, "%.3f/%.2f/%.1f ", step, now[0].y - home.y, now[1].z - home.z));
			if (now[1].z > home.z + TRACK + 5) {
				break;
			}
		}

		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(5 + 2 * late);
		if (late > 0) {
			server.runOnServer(minecraft -> slow.stop());
			context.waitTicks(20);
		}

		Ashes.LOGGER.info("Pushing {}: starts after {} ticks, {} ticks in all, fastest {}, worst jerk {}, {} stops, gap {} to {}", name, started, ticks, fastest, worst, stops, nearest, furthest);
		Ashes.LOGGER.info("Steps {}: {}", name, steps);
		check(ticks < 420, name + " did not get up the slope");
		check(stops < 3 * bursts - 2, name + " stutters");
	}

	private static void pictures(final ClientGameTestContext context, final TestServerContext server, final Vec3 home) {
		Screenshots.showHud(context, true);
		place(context, server, home.add(0.0, 0.0, 6.0), MineCart.SLOTS, 25.0F);
		shoot(context, "push_before");
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(15);
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(25);
		shoot(context, "push_hands");
		context.getInput().lookAt(0.0F, 5.0F);
		context.waitTicks(3);
		shoot(context, "push_hands_ahead");
		context.getInput().lookAt(0.0F, 45.0F);
		context.waitTicks(3);
		shoot(context, "push_hands_down");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.getInput().lookAt(0.0F, 15.0F);
		context.waitTicks(3);
		shoot(context, "push_from_behind");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(10);
		shoot(context, "push_let_go");
	}

	/** Forward stays forward: the view turns with the cart. */
	private static void corner(final ClientGameTestContext context, final TestServerContext server, final Vec3 home) {
		place(context, server, home.add(4.0, 0.0, 3.0), 10, 25.0F);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(12);
		context.getInput().holdKey(options -> options.keyUp);
		for (int i = 0; i < 36; i++) {
			context.waitTick();
			if (i == 24) {
				shoot(context, "push_corner");
			}
		}

		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keyUse);
		float turned = context.computeOnClient(client -> client.player.getYRot());
		check(Math.abs(turned - 90.0F) < 15.0F, "the view turned to " + turned);
		context.waitTicks(5);
	}

	/** Somebody else pushes from behind, seen from the side. Their client is not real, so the test keeps them at their place. */
	private static void together(final ClientGameTestContext context, final TestServerContext server, final Vec3 home) {
		place(context, server, home.add(0.0, 0.0, 6.0), MineCart.SLOTS, 0.0F);
		server.runOnServer(minecraft -> {
			ServerPlayer player = player(minecraft);
			MineCart cart = player.level().getEntitiesOfClass(MineCart.class, player.getBoundingBox().inflate(8.0)).getFirst();
			CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "friend"), false);
			friend = new ServerPlayer(minecraft, player.level(), cookie.gameProfile(), cookie.clientInformation());
			Connection connection = new Connection(PacketFlow.SERVERBOUND);
			new EmbeddedChannel(connection);
			minecraft.getPlayerList().placeNewPlayer(connection, friend, cookie);
			TestPlayers.loaded(friend);
			friend.setGameMode(GameType.SURVIVAL);
			friend.snapTo(cart.getX(), home.y, cart.getZ() - 1.3, 0.0F, 15.0F);
			player.connection.teleport(cart.getX() - 2.6, home.y, cart.getZ() - 0.6, -90.0F, 18.0F);
			Hauling.takeHold(friend, cart);
			ServerTickEvents.END_SERVER_TICK.register(ticked -> {
				Hauled.Stand stand = friend == null ? null : Hauling.stand(friend);
				if (stand != null) {
					friend.setPos(stand.feet());
					friend.setYRot(0.0F);
					friend.setYHeadRot(0.0F);
				}
			});
		});
		context.waitTicks(30);
		shoot(context, "push_friend");
		server.runOnServer(minecraft -> friend.setLastClientInput(new Input(true, false, false, false, false, false, false)));
		context.waitTicks(12);
		shoot(context, "push_friend_walking");
		server.runOnServer(minecraft -> {
			friend.setLastClientInput(Input.EMPTY);
			ServerPlayer player = player(minecraft);
			Entity cart = Hauling.heldBy(friend);
			player.connection.teleport(cart.getX() - 1.6, home.y, cart.getZ(), -90.0F, 40.0F);
		});
		context.waitTicks(20);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(15);
		context.getInput().lookAt(-20.0F, 25.0F);
		context.waitTicks(3);
		shoot(context, "push_side_by_side");
		context.getInput().releaseKey(options -> options.keyUse);
		server.runOnServer(minecraft -> friend = null);
	}

	private static void shoot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
	}

	/** A connection that is some ticks late, both ways, and lets packets through only every so many ticks. */
	private static final class Slow extends ChannelDuplexHandler {
		private final int late;
		private final int bursts;
		private final Deque<Waiting> queue = new ArrayDeque<>();
		private ServerPlayer player;
		private int now;
		private boolean over;

		private Slow(final int late, final int bursts) {
			this.late = late;
			this.bursts = bursts;
		}

		private void start(final ServerPlayer slowed) {
			this.player = slowed;
			channel().pipeline().addBefore("packet_handler", "slow", this);
			ServerTickEvents.END_SERVER_TICK.register(server -> {
				if (!this.over) {
					channel().eventLoop().execute(() -> {
						if (++this.now % this.bursts == 0) {
							this.release(this.now - this.late);
						}
					});
				}
			});
		}

		private io.netty.channel.Channel channel() {
			try {
				for (var field : Connection.class.getDeclaredFields()) {
					if (io.netty.channel.Channel.class.isAssignableFrom(field.getType())) {
						field.setAccessible(true);
						return (io.netty.channel.Channel) field.get(connection(this.player));
					}
				}
			} catch (IllegalAccessException exception) {
				throw new AssertionError(exception);
			}

			throw new AssertionError("no channel");
		}

		private static Connection connection(final ServerPlayer player) {
			try {
				var field = net.minecraft.server.network.ServerCommonPacketListenerImpl.class.getDeclaredField("connection");
				field.setAccessible(true);
				return (Connection) field.get(player.connection);
			} catch (ReflectiveOperationException exception) {
				throw new AssertionError(exception);
			}
		}

		private void stop() {
			this.over = true;
			channel().eventLoop().execute(() -> {
				this.release(Integer.MAX_VALUE);
				channel().pipeline().remove(this);
			});
		}

		private void release(final int until) {
			while (!this.queue.isEmpty() && this.queue.peek().tick() <= until) {
				this.queue.poll().run().run();
			}
		}

		@Override
		public void channelRead(final ChannelHandlerContext context, final Object message) {
			this.queue.add(new Waiting(this.now, () -> context.fireChannelRead(message)));
		}

		@Override
		public void write(final ChannelHandlerContext context, final Object message, final ChannelPromise promise) {
			this.queue.add(new Waiting(this.now, () -> context.writeAndFlush(message, promise)));
		}

		private record Waiting(int tick, Runnable run) {
		}
	}
}
