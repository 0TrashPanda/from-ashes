package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.fire.Pile;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Campfires from the first tinder to the last ash. */
public class CampfireScreenshots implements FabricClientGameTest {
	private static final String[] WOODS = {"minecraft:oak_log", "minecraft:birch_log", "minecraft:spruce_log", "minecraft:cherry_log", "minecraft:dark_oak_log", "minecraft:pale_oak_log"};

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("gamemode creative @a");
			server.runCommand("time set 3000");

			row(world, false, new Fire().tinder("from-ashes:birch_bark"), new Fire().tinder("from-ashes:birch_bark", "minecraft:short_dry_grass"),
				new Fire().tinder("from-ashes:birch_bark", "minecraft:short_dry_grass").sticks(2), new Fire().tinder("from-ashes:birch_bark", "minecraft:short_dry_grass").sticks(6));
			shot(context, world, "campfire_build_1", false);
			row(world, false, laid().logs(1, 0, 0), laid().logs(2, 0, 0), laid().logs(4, 0, 0), laid().logs(6, 0, 0));
			shot(context, world, "campfire_build_2", false);
			row(world, false, laid().wood("minecraft:birch_log", 3), laid().wood("minecraft:spruce_log", 3), laid().wood("from-ashes:pole", 5), laid().wood("minecraft:charcoal", 4));
			shot(context, world, "campfire_woods", false);

			row(world, true, laid().light(1), laid().light(2), laid().light(2).logs(2, 0, 0), laid().light(3).logs(4, 0, 0));
			shot(context, world, "campfire_catching", false);
			row(world, true, burning().wood("minecraft:birch_log", 1).light(3), burning().wood("minecraft:spruce_log", 3).light(3), burning().wood("from-ashes:pole", 6).light(3), burning().logs(6, 0, 0).light(3));
			shot(context, world, "campfire_burning", false);
			row(world, true, new Fire().logs(4, 1, 2).light(3).embers(3000, 4000), new Fire().logs(4, 2, 2).light(3).embers(5000, 9000), new Fire().logs(3, 3, 3).light(3).embers(7000, 14000),
				new Fire().embers(7000, 20000));
			shot(context, world, "campfire_burning_down", false);
			row(world, false, new Fire().embers(7000, 20000), new Fire().embers(7000, 20000).banked(), new Fire().embers(0, 20000), new Fire().embers(7000, 20000).tinder("minecraft:short_dry_grass").sticks(3));
			shot(context, world, "campfire_embers", false);

			server.runCommand("time set 18000");
			row(world, true, new Fire().embers(7000, 20000), laid().light(2), burning().wood("minecraft:birch_log", 2).light(3), burning().logs(5, 0, 0).light(3));
			shot(context, world, "campfire_night", false);
			row(world, true, burning().logs(4, 0, 0).light(3));
			server.runCommand("setblock 4 -59 3 from-ashes:cooking_pot[hanging=true,content=stew,boiling=true]");
			shot(context, world, "campfire_pot", true);
			server.runCommand("setblock 4 -59 3 air");
			server.runCommand("time set 3000");
			// A pot over a fire that has just caught, a big one, one that burns down, and embers.
			row(world, true, laid().light(2), burning().logs(6, 0, 0).light(3), new Fire().logs(3, 3, 3).light(3).embers(7000, 14000), new Fire().embers(7000, 20000));
			for (int i = 0; i < 4; i++) {
				server.runCommand("setblock %d -59 3 from-ashes:cooking_pot[hanging=true,content=raw,boiling=true]".formatted(2 * i - 2));
			}

			shot(context, world, "campfire_pots", false);
			server.runCommand("fill -2 -59 3 4 -59 3 air");
			row(world, true, burning().logs(5, 0, 0).light(3), laid().light(2), burning().logs(2, 0, 0).light(3), burning().wood("from-ashes:pole", 4).light(3));
			for (int i = 0; i < 4; i++) {
				server.runCommand("data merge block %d -60 3 {Items:[{Slot:0b,id:\"beef\"},{Slot:1b,id:\"cod\"},{Slot:2b,id:\"beef\"}],CookingTotalTimes:[I;600,600,600,600]}".formatted(2 * i - 2));
			}

			shot(context, world, "campfire_food", false);
		}
	}

	private static Fire laid() {
		return new Fire().tinder("from-ashes:birch_bark", "minecraft:short_dry_grass").sticks(6);
	}

	private static Fire burning() {
		return new Fire().sticks(5).embers(500, 1500);
	}

	private static void row(final TestSingleplayerContext world, final boolean lit, final Fire... fires) {
		long now = world.getServer().computeOnServer(server -> server.overworld().getOverworldClockTime());
		world.getServer().runCommand("fill -4 -60 1 8 -58 6 air");
		for (int i = 0; i < fires.length; i++) {
			Pile pile = fires[i].pile(now);
			String saved = Pile.CODEC.encodeStart(NbtOps.INSTANCE, pile).getOrThrow().toString();
			world.getServer().runCommand("setblock %d -60 3 campfire[lit=%s]{\"fabric:attachments\":{\"from-ashes:fire_pile\":%s}}".formatted(4 - 2 * i, lit && pile.isLit(), saved));
		}
	}

	private static void shot(final ClientGameTestContext context, final TestSingleplayerContext world, final String name, final boolean close) {
		world.getServer().runCommand("gamemode spectator @a");
		world.getServer().runCommand(close ? "tp @a 5.2 -59.9 0.3 24 23" : "tp @a 1.5 -58.4 -1.9 0 29");
		context.runOnClient(client -> {
			client.options.fov().set(close ? 60 : 30);
			client.options.vignette().set(false);
		});
		context.waitTicks(45);
		world.getConnection().waitForChunksRender();
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(close ? 1200 : 1800, close ? 900 : 620));
	}

	/** Writes down what lies in a fire. */
	private static final class Fire {
		private final List<Pile.Piece> pieces = new ArrayList<>();
		private int embers;
		private int ash;
		private boolean banked;

		private Fire add(final String item, final Pile.Kind kind, final int full, final int stage) {
			int place = (int) this.pieces.stream().filter(piece -> piece.kind() == kind).count();
			int left = switch (stage) {
				case 0 -> full;
				case 1 -> full * 7 / 10;
				case 2 -> full * 4 / 10;
				default -> full / 6;
			};
			this.pieces.add(new Pile.Piece(Identifier.parse(item), kind, place, full, left, 0, false));
			return this;
		}

		private Fire tinder(final String... items) {
			for (String item : items) {
				this.add(item, Pile.Kind.TINDER, 200, 0);
			}

			return this;
		}

		private Fire sticks(final int count) {
			for (int i = 0; i < count; i++) {
				this.add("minecraft:stick", Pile.Kind.KINDLING, 500, 0);
			}

			return this;
		}

		private Fire logs(final int count, final int stage, final int laterStage) {
			for (int i = 0; i < count; i++) {
				this.add(WOODS[i], Pile.Kind.LOG, 9_600, i < 2 ? stage : laterStage);
			}

			return this;
		}

		private Fire wood(final String item, final int count) {
			for (int i = 0; i < count; i++) {
				this.add(item, item.endsWith("_log") ? Pile.Kind.LOG : item.endsWith("charcoal") ? Pile.Kind.LUMP : Pile.Kind.THIN, 6_000, 0);
			}

			return this;
		}

		/** 1 lights the tinder, 2 the sticks too, 3 everything. */
		private Fire light(final int until) {
			this.pieces.replaceAll(piece -> new Pile.Piece(piece.item(), piece.kind(), piece.place(), piece.full(), piece.left(), 0, until > Math.min(2, piece.kind().ordinal())));
			return this;
		}

		private Fire embers(final int embers, final int ash) {
			this.embers = embers;
			this.ash = ash;
			return this;
		}

		private Fire banked() {
			this.banked = true;
			return this;
		}

		private Pile pile(final long clock) {
			return new Pile(List.copyOf(this.pieces), this.embers, this.banked, this.ash, 0, clock);
		}
	}
}
