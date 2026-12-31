package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.climate.SnowCover;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.growing.Flowers;
import dev.trashpanda.fromashes.growing.YearlyPlant;
import dev.trashpanda.fromashes.plants.CutFlowers;
import dev.trashpanda.fromashes.plants.Plants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;
import java.util.Objects;

/** Flowers through the year: a meadow, every kind in a row, the ones that bloom in winter, and a flower forest. */
public class FlowerScreenshots implements FabricClientGameTest {
	private static final int DAY = 24_000;
	private static final int SUMMER = 18;
	private static final int WINTER = 42;
	private static final int SIZE = 16;
	/** In chunks. A small one is drawn again soon after the date changes. */
	private static final int DISTANCE = 6;
	/** Low enough that the seasons are those of ordinary land. */
	private static final int Y = 72;
	private static final String[] SMALL = {"dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower",
		"lily_of_the_valley"};
	private static final String[] TALL = {"sunflower", "lilac", "rose_bush", "peony"};

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		context.runOnClient(client -> {
			client.options.renderDistance().set(DISTANCE);
			// Otherwise every frame waits for a window that is hidden.
			client.options.enableVsync().set(false);
			client.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
		});
		// A picture larger than the window shows a dark patch over an open screen.
		context.getInput().resizeWindow(1280, 720);
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamerule random_tick_speed 0");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			server.runCommand("weather clear");
			this.day(world, SUMMER);
			server.runCommand("tp @a 0 " + (Y + 4.0) + " -4 0 28");
			// Until the lines that greet a new player are gone.
			context.waitTicks(260);
			for (int y = Y; y < Y + 60; y += 5) {
				server.runCommand("fill -40 " + y + " -20 40 " + (y + 4) + " 50 air strict");
			}

			if (part("meadow")) {
				server.runOnServer(minecraft -> meadow(minecraft.overworld()));
				for (int day : new int[]{SUMMER, 31, 32, 33, 34, 35, 49, 50, 51}) {
					this.day(world, day);
					this.shot(context, world, "meadow_day_" + day);
				}

				this.day(world, 40);
				this.shot(context, world, "meadow_winter_bare");
				server.runOnServer(minecraft -> snow(minecraft.overworld(), 1));
				this.shot(context, world, "meadow_winter_thin_snow");
				server.runCommand("tp @a 0 " + (Y + 1.0) + " 3 0 25");
				this.shot(context, world, "meadow_winter_thin_snow_near");
				server.runOnServer(minecraft -> snow(minecraft.overworld(), 4));
				this.shot(context, world, "meadow_winter_deep_snow_near");
				server.runOnServer(minecraft -> snow(minecraft.overworld(), 0));
			}

			if (part("rows")) {
				server.runOnServer(minecraft -> rows(minecraft.overworld()));
				server.runCommand("tp @a 0.5 " + (Y + 1.4) + " 2 0 22");
				for (int day : new int[]{SUMMER, 32, 40}) {
					this.day(world, day);
					this.shot(context, world, "rows_day_" + day);
				}

				// A sunflower looks to the east.
				server.runCommand("tp @a 7.5 " + (Y + 0.8) + " 9.5 110 12");
				for (int day : new int[]{SUMMER, 33, 40}) {
					this.day(world, day);
					this.shot(context, world, "tall_day_" + day);
				}
			}

			if (part("winter")) {
				server.runOnServer(minecraft -> winterFlowers(minecraft.overworld()));
				server.runCommand("tp @a 0.5 " + (Y + 0.2) + " 3.6 0 24");
				this.day(world, SUMMER);
				this.shot(context, world, "winter_flowers_beside_others");
				this.day(world, 46);
				this.shot(context, world, "winter_flowers_close");
				server.runOnServer(minecraft -> snow(minecraft.overworld(), 1));
				this.shot(context, world, "winter_flowers_in_snow");
				server.runCommand("tp @a 0.5 " + (Y + 1.0) + " -1 0 18");
				this.shot(context, world, "winter_flowers_in_snow_away");
				server.runOnServer(minecraft -> snow(minecraft.overworld(), 0));

				server.runCommand("setblock 0 " + Y + " 8 from-ashes:drying_rack");
				server.runCommand("setblock 2 " + Y + " 8 from-ashes:drying_rack");
				server.runCommand("gamemode survival @a");
				server.runOnServer(minecraft -> {
					ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
					int slot = 0;
					for (var dried : CutFlowers.DRIED.values()) {
						player.getInventory().setItem(slot++, new ItemStack(dried, 1 + slot));
					}

					player.getInventory().setItem(slot, new ItemStack(CutFlowers.DRY_STALKS, 5));
				});
				server.runOnServer(minecraft -> {
					for (int x : new int[]{0, 2}) {
						var rack = (dev.trashpanda.fromashes.preserving.RackBlockEntity) Objects.requireNonNull(minecraft.overworld().getBlockEntity(new BlockPos(x, Y, 8)));
						var tag = rack.saveCustomOnly(minecraft.registryAccess());
						var ops = minecraft.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
						var list = new net.minecraft.nbt.ListTag();
						List<ItemStack> hung = x == 0 ? List.of(new ItemStack(net.minecraft.world.item.Items.POPPY), new ItemStack(net.minecraft.world.item.Items.CORNFLOWER),
							new ItemStack(net.minecraft.world.item.Items.SUNFLOWER), new ItemStack(net.minecraft.world.item.Items.ALLIUM)) : CutFlowers.DRIED.values().stream().skip(3).limit(4).map(ItemStack::new).toList();
						for (int i = 0; i < 4; i++) {
							var item = (net.minecraft.nbt.CompoundTag) ItemStack.CODEC.encodeStart(ops, hung.get(i)).getOrThrow();
							item.putByte("Slot", (byte) i);
							list.add(item);
						}

						tag.put("Items", list);
						rack.loadCustomOnly(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, minecraft.registryAccess(), tag));
						rack.setChanged();
						minecraft.overworld().sendBlockUpdated(rack.getBlockPos(), rack.getBlockState(), rack.getBlockState(), Block.UPDATE_ALL);
					}
				});
				server.runCommand("tp @a 1.5 " + (Y + 0.0) + " 5.6 0 22");
				Screenshots.showHud(context, true);
				this.day(world, SUMMER);
				this.shot(context, world, "dried_flowers");
				context.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
				this.shot(context, world, "dried_flowers_inventory");
				context.setScreen(() -> null);
				Screenshots.showHud(context, false);
				server.runCommand("gamemode spectator @a");
			}

			if (part("snowdrop")) {
				server.runCommand("gamemode spectator @a");
				server.runOnServer(minecraft -> snowdrops(minecraft.overworld()));
				this.day(world, 47);
				for (String ground : List.of("grass", "snow")) {
					server.runOnServer(minecraft -> snow(minecraft.overworld(), ground.equals("snow") ? 1 : 0));
					server.runCommand("tp @a 0.5 " + (Y - 0.2) + " 3.4 0 26");
					this.shot(context, world, "snowdrop_" + ground + "_close");
					server.runCommand("tp @a 0.5 " + (Y + 0.2) + " -2.5 0 12");
					this.shot(context, world, "snowdrop_" + ground + "_8_blocks");
				}

				server.runOnServer(minecraft -> snow(minecraft.overworld(), 0));
			}

			if (part("count")) {
				// One at a time, so that the chunks of one place can go before those of the next come.
				server.runOnServer(minecraft -> count(minecraft.overworld(), "flower forest", new BlockPos(1840, 0, 613)));
				context.waitTicks(200);
				server.runOnServer(minecraft -> count(minecraft.overworld(), "east of it", new BlockPos(2144, 0, 613)));
				context.waitTicks(200);
				server.runOnServer(minecraft -> count(minecraft.overworld(), "meadow", nearest(minecraft.overworld(), Biomes.MEADOW, new BlockPos(-3000, 64, -1000))));
				context.waitTicks(200);
				server.runOnServer(minecraft -> count(minecraft.overworld(), "forest", nearest(minecraft.overworld(), Biomes.FOREST, new BlockPos(-1500, 64, 2500))));
			}

			if (part("forest")) {
				// Land as it is made, first seen near the end of winter, when all three bloom.
				this.day(world, 47);
				server.runOnServer(minecraft -> {
					ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
					ServerLevel level = player.level();
					BlockPos forest = Objects.requireNonNull(level.findClosestBiome3d(biome -> biome.is(Biomes.FLOWER_FOREST), new BlockPos(0, 64, 0), 9000, 32, 64), "no flower forest").getFirst();
					BlockPos view = view(level, forest);
					Ashes.LOGGER.info("Flower forest at {}", view);
					player.connection.teleport(view.getX() + 0.5, view.getY() + 5.0, view.getZ() - 9.0, 0.0F, 25.0F);
				});
				context.waitTicks(100);
				for (int day : new int[]{47, SUMMER, 31, 32, 40, 50, 53}) {
					this.day(world, day);
					server.runOnServer(FlowerScreenshots::settle);
					this.shot(context, world, "flower_forest_day_" + day);
				}

				this.day(world, 47);
				for (var kind : List.of(Plants.SNOWDROP, Plants.WINTER_ACONITE, Plants.CHRISTMAS_ROSE)) {
					server.runOnServer(minecraft -> visit(minecraft.getPlayerList().getPlayers().getFirst(), kind));
					context.waitTicks(100);
					server.runOnServer(FlowerScreenshots::settle);
					this.shot(context, world, "wild_" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(kind).getPath());
				}
			}
		}
	}

	/** {@code ASHES_FLOWERS} names one part: meadow, rows, winter, snowdrop, count or forest. */
	private static boolean part(final String name) {
		String only = System.getenv("ASHES_FLOWERS");
		return only == null || only.isEmpty() || only.equals(name);
	}

	private void day(final TestSingleplayerContext world, final int day) {
		world.getServer().runCommand("time set " + (day * DAY + 6_000));
	}

	private void shot(final ClientGameTestContext context, final TestSingleplayerContext world, final String name) {
		context.waitTicks(50);
		world.getConnection().waitForChunksRender();
		context.takeScreenshot(TestScreenshotOptions.of("flowers_" + name).disableCounterPrefix().withSize(1280, 720));
	}

	private static void set(final ServerLevel level, final int x, final int z, final String block) {
		var source = level.getServer().createCommandSourceStack().withSuppressedOutput();
		level.getServer().getCommands().performPrefixedCommand(source, "setblock " + x + " " + Y + " " + z + " " + block);
		if (List.of(TALL).contains(block) || block.equals("tall_grass")) {
			level.getServer().getCommands().performPrefixedCommand(source, "setblock " + x + " " + Y + " " + z + " " + block + "[half=lower] strict");
			level.getServer().getCommands().performPrefixedCommand(source, "setblock " + x + " " + (Y + 1) + " " + z + " " + block + "[half=upper] strict");
		}
	}

	private static void ground(final ServerLevel level) {
		var source = level.getServer().createCommandSourceStack().withSuppressedOutput();
		level.getServer().getCommands().performPrefixedCommand(source, "fill -16 " + Y + " -4 16 " + (Y + 2) + " 28 air");
		level.getServer().getCommands().performPrefixedCommand(source, "fill -40 " + (Y - 1) + " -20 40 " + (Y - 1) + " 50 grass_block");
	}

	private static void meadow(final ServerLevel level) {
		ground(level);
		RandomSource random = RandomSource.createThreadLocalInstance(7);
		for (int x = -SIZE; x <= SIZE; x++) {
			for (int z = 0; z <= 28; z++) {
				float roll = random.nextFloat();
				if (roll < 0.3F) {
					// Kinds stand together, as in a meadow of vanilla.
					set(level, x, z, SMALL[Math.floorMod((x + 40) / 5 + (z + 2) / 6 * 5 + random.nextInt(2), SMALL.length)]);
				} else if (roll < 0.33F) {
					set(level, x, z, TALL[random.nextInt(TALL.length)]);
				} else if (roll < 0.37F) {
					set(level, x, z, (random.nextBoolean() ? "wildflowers" : "pink_petals") + "[flower_amount=" + (1 + random.nextInt(4)) + "]");
				} else if (roll < 0.62F) {
					set(level, x, z, random.nextInt(6) == 0 ? "tall_grass" : "short_grass");
				} else if (roll < 0.65F) {
					set(level, x, z, "short_dry_grass");
				}
			}
		}
	}

	private static void rows(final ServerLevel level) {
		ground(level);
		for (int i = 0; i < SMALL.length; i++) {
			set(level, 6 - i, 5 + i % 2, SMALL[i]);
		}

		for (int i = 0; i < TALL.length; i++) {
			set(level, 4 - 2 * i, 8, TALL[i]);
		}

		set(level, -5, 8, "wildflowers[flower_amount=4]");
		set(level, 6, 8, "pink_petals[flower_amount=4]");
		set(level, -1, 4, "short_dry_grass");
		set(level, 2, 4, "short_grass");
		set(level, -4, 8, "tall_dry_grass");
	}

	private static void winterFlowers(final ServerLevel level) {
		ground(level);
		String[] ours = {"snowdrop", "winter_aconite", "christmas_rose"};
		for (int i = 0; i < 3; i++) {
			for (int n = 0; n < 5; n++) {
				set(level, 4 - 4 * i - n % 3, 6 + n / 3 * 2 + n % 2, "from-ashes:" + ours[i] + "[stage=ripe]");
			}
		}

		set(level, 5, 6, "lily_of_the_valley");
		set(level, 1, 8, "dandelion");
		set(level, -3, 9, "oxeye_daisy");
		set(level, 0, 6, "poppy");
		set(level, 3, 9, "short_grass");
		set(level, -5, 7, "from-ashes:christmas_rose[stage=green]");
		set(level, 5, 8, "from-ashes:snowdrop[stage=green]");
	}

	private static void snowdrops(final ServerLevel level) {
		ground(level);
		for (int[] place : new int[][]{{0, 6}, {1, 6}, {-1, 7}, {2, 8}, {0, 8}, {-3, 6}, {4, 7}, {-4, 9}}) {
			set(level, place[0], place[1], "from-ashes:snowdrop[stage=ripe]");
		}

		set(level, -2, 8, "short_grass");
		set(level, 3, 6, "oxeye_daisy");
		set(level, 2, 6, "short_grass");
	}

	private static BlockPos nearest(final ServerLevel level, final net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> biome, final BlockPos from) {
		return Objects.requireNonNull(level.findClosestBiome3d(holder -> holder.is(biome), from, 9000, 32, 64), "no " + biome).getFirst();
	}

	/** How many winter flowers there are, in how many patches, and how much of the land is right for each. */
	private static void count(final ServerLevel level, final String name, final BlockPos middle) {
		int reach = 9;
		for (var kind : List.of(Plants.SNOWDROP, Plants.WINTER_ACONITE, Plants.CHRISTMAS_ROSE)) {
			var land = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BIOME, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(kind));
			List<BlockPos> patches = new java.util.ArrayList<>();
			int plants = 0;
			int right = 0;
			for (int cx = -reach; cx <= reach; cx++) {
				for (int cz = -reach; cz <= reach; cz++) {
					var chunk = level.getChunk((middle.getX() >> 4) + cx, (middle.getZ() >> 4) + cz);
					BlockPos center = chunk.getPos().getMiddleBlockPosition(chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 8, 8) + 1);
					right += level.getBiome(center).is(land) ? 1 : 0;
					for (int i = 0; i < chunk.getSections().length; i++) {
						if (!chunk.getSections()[i].maybeHas(state -> state.is(kind))) {
							continue;
						}

						int bottom = level.getSectionYFromSectionIndex(i) * 16;
						for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), bottom, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), bottom + 15, chunk.getPos().getMaxBlockZ())) {
							if (chunk.getBlockState(pos).is(kind)) {
								plants++;
								if (patches.stream().noneMatch(patch -> patch.closerThan(pos, 12.0))) {
									patches.add(pos.immutable());
								}
							}
						}
					}
				}
			}

			Ashes.LOGGER.info("COUNT {} at {}: {} plants, {} patches of {}, {} of 361 chunks are its land", name, middle.toShortString(), plants, patches.size(), kind, right);
		}
	}

	private static void snow(final ServerLevel level, final int layers) {
		for (int x = -SIZE; x <= SIZE; x++) {
			for (int z = -4; z <= 28; z++) {
				BlockPos pos = new BlockPos(x, Y, z);
				var state = level.getBlockState(pos);
				if (SnowCover.holds(state)) {
					SnowCover.lay(level, pos, layers);
				} else if (state.isAir() || state.is(Blocks.SNOW)) {
					level.setBlockAndUpdate(pos, layers == 0 ? Blocks.AIR.defaultBlockState() : Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers));
				}
			}
		}
	}

	/** An open place with many flowers, and nothing between them and the camera. */
	private static BlockPos view(final ServerLevel level, final BlockPos forest) {
		BlockPos best = forest;
		int most = -1;
		for (int x = forest.getX() - 80; x <= forest.getX() + 80; x += 6) {
			for (int z = forest.getZ() - 80; z <= forest.getZ() + 80; z += 6) {
				int flowers = 0;
				int y = level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
				for (int i = -7; i <= 7; i++) {
					for (int k = -10; k <= 12; k++) {
						var chunk = level.getChunk(x + i >> 4, z + k >> 4);
						int crown = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x + i & 15, z + k & 15) + 1;
						flowers += crown > y + 3 ? -4 : chunk.getBlockState(new BlockPos(x + i, crown, z + k)).is(Flowers.WITHERS) ? 1 : 0;
					}
				}

				if (flowers > most) {
					most = flowers;
					best = new BlockPos(x, y, z);
				}
			}
		}

		return best;
	}

	private static void settle(final net.minecraft.server.MinecraftServer minecraft) {
		ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
		for (int x = -6; x <= 6; x++) {
			for (int z = -6; z <= 6; z++) {
				var chunk = player.level().getChunk((player.blockPosition().getX() >> 4) + x, (player.blockPosition().getZ() >> 4) + z);
				SnowAndIce.settle(player.level(), chunk);
				for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), 60, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), 140, chunk.getPos().getMaxBlockZ())) {
					var state = chunk.getBlockState(pos);
					if (state.getBlock() instanceof YearlyPlant plant) {
						plant.turn(state, player.level(), pos.immutable());
					}
				}
			}
		}
	}

	/** Goes to the nearest one that grew by itself, and says how many there are. */
	private static void visit(final ServerPlayer player, final Block kind) {
		BlockPos start = player.blockPosition();
		for (int step = 0; step < 6; step++) {
			if (visit(player, kind, start.offset(step % 3 * 304, 0, step / 3 * 304))) {
				return;
			}
		}
	}

	private static boolean visit(final ServerPlayer player, final Block kind, final BlockPos here) {
		ServerLevel level = player.level();
		BlockPos best = null;
		int count = 0;
		int chunks = 0;
		for (int cx = -9; cx <= 9; cx++) {
			for (int cz = -9; cz <= 9; cz++) {
				var chunk = level.getChunk((here.getX() >> 4) + cx, (here.getZ() >> 4) + cz);
				chunks++;
				for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), 60, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), 140, chunk.getPos().getMaxBlockZ())) {
					if (chunk.getBlockState(pos).is(kind)) {
						count++;
						if (best == null || best.distSqr(here) > pos.distSqr(here)) {
							best = pos.immutable();
						}
					}
				}
			}
		}

		Ashes.LOGGER.info("{} of {} in {} chunks, the nearest at {}", count, kind, chunks, best);
		if (best != null) {
			player.connection.teleport(best.getX() + 0.5, best.getY() + 1.5, best.getZ() - 3.5, 0.0F, 25.0F);
		}

		return best != null;
	}
}
