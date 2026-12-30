package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.Climate;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.tracking.MarkBlock;
import dev.trashpanda.fromashes.tracking.Tracking;
import dev.trashpanda.fromashes.wildlife.NestBlock;
import dev.trashpanda.fromashes.wildlife.Posture;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;

import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.TreeMap;

/** Red deer and wild boar in a real forest, at eye level. The log says which animals the land came with. */
public class WildlifeNatureScreenshots implements FabricClientGameTest {
	/** Twelve days to a season: the middle of spring and of autumn, at noon. */
	private static final int SPRING = 6 * 24000 + 6000;
	private static final int AUTUMN = 30 * 24000 + 6000;
	private static final int WINTER = 42 * 24000 + 6000;
	private static final int LATE_AUTUMN = 35 * 24000 + 6000;
	private static final int NEXT_SPRING = 53 * 24000 + 6000;
	private static final int DEEP = 13;

	/** An open place with trees behind it. */
	private record Glade(BlockPos pos, Direction way) {
	}

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamemode creative @a");
			Screenshots.showHud(context, false);
			server.runCommand("time set " + SPRING);
			this.census(context, world);

			Glade glade = this.glade(context, world);
			this.mow(world, glade);
			this.put(world, glade, "red_deer", "Male:0b", 5, -2, 105, Posture.GRAZE);
			this.put(world, glade, "red_deer", "Age:-20000", 4, 1, 110, Posture.CALM);
			this.put(world, glade, "red_deer", "Male:0b", 8, 3, 250, Posture.ALERT);
			this.shot(context, world, "nature_spring_fawn");
			this.put(world, glade, "red_deer", "Male:0b", 9, 2, 105, Posture.GRAZE);
			this.droppings(world, glade, true);
			this.shot(context, world, "nature_droppings");
			this.droppings(world, glade, false);
			this.put(world, glade, "wild_boar", "Male:0b", 4, -1, 105, Posture.GRAZE);
			this.put(world, glade, "wild_boar", "Male:1b", 6, 2, 120, Posture.CALM);
			this.put(world, glade, "wild_boar", "Age:-20000", 3, 1, 100, Posture.CALM);
			this.put(world, glade, "wild_boar", "Age:-20000", 4, 2, 60, Posture.GRAZE);
			this.put(world, glade, "wild_boar", "Age:-20000", 4, -3, 130, Posture.CALM);
			this.shot(context, world, "nature_boar_family");

			this.put(world, glade, "wild_boar", "Male:1b", 5, -4, 115, Posture.ALERT);
			this.put(world, glade, "wild_boar", "Male:0b,Tameness:1", 5, -1, 115, Posture.CALM);
			this.put(world, glade, "wild_boar", "Male:0b,Tameness:2", 5, 2, 115, Posture.CALM);
			this.put(world, glade, "wild_boar", "Age:-20000,Tameness:1", 3, -1, 100, Posture.CALM);
			this.put(world, glade, "wild_boar", "Age:-20000,Tameness:2", 3, 1, 80, Posture.CALM);
			this.putAny(world, glade, "minecraft:pig", "Age:0", 6, 4, 120, Posture.CALM);
			this.shot(context, world, "nature_boar_to_pig");

			server.runCommand("time set " + AUTUMN);
			context.waitTicks(100);
			this.put(world, glade, "red_deer", "Male:1b,Antlers:3", 4, 0, 118, Posture.CALL);
			this.put(world, glade, "red_deer", "Male:0b", 9, -3, 100, Posture.GRAZE);
			this.put(world, glade, "red_deer", "Male:0b", 10, 3, 240, Posture.CALM);
			this.shot(context, world, "nature_autumn_stag");
			this.put(world, glade, "red_deer", "Male:1b,Antlers:3", 7, 0, 115, Posture.ALERT);
			this.put(world, glade, "red_deer", "Male:0b", 6, -3, 100, Posture.GRAZE);
			this.put(world, glade, "red_deer", "Male:0b", 6, 2, 250, Posture.GRAZE);
			this.put(world, glade, "red_deer", "Male:0b", 11, 3, 200, Posture.ALERT);
			this.put(world, glade, "red_deer", "Male:0b", 11, -4, 60, Posture.CALM);
			this.shot(context, world, "nature_autumn_herd");
			this.put(world, glade, "wild_boar", "Male:1b", 3, 0, 150, Posture.CHARGE);
			this.shot(context, world, "nature_boar_charge");
			this.put(world, glade, "red_deer", "Male:1b,Antlers:3", 4, 0, 90, Posture.CALM);
			context.waitTicks(10);
			server.runCommand("kill @e[type=from-ashes:red_deer]");
			this.shot(context, world, "nature_carcass");
			this.clear(world);
			server.runOnServer(minecraft -> {
				ServerLevel level = minecraft.overworld();
				level.setBlockAndUpdate(at(level, glade, 2, 0), Wildlife.ANTLER_BLOCK.defaultBlockState());
				level.setBlockAndUpdate(at(level, glade, 3, 1), Wildlife.ANTLER_BLOCK.defaultBlockState());
			});
			this.shot(context, world, "nature_antlers");
			this.smallGame(context, world, glade);
			this.predators(context, world, glade);
			this.water(context, world);
			this.load(context, world);
		}
	}

	private void droppings(final TestSingleplayerContext world, final Glade glade, final boolean lie) {
		world.getServer().runOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			MarkBlock.Kind[] kinds = {MarkBlock.Kind.SCAT, MarkBlock.Kind.PELLETS, MarkBlock.Kind.DUNG, MarkBlock.Kind.PELLETS};
			for (int each = 0; each < kinds.length; each++) {
				level.setBlockAndUpdate(at(level, glade, each == 3 ? 5 : 3, each - 1), lie ? Tracking.MARK.defaultBlockState().setValue(MarkBlock.KIND, kinds[each]) : Blocks.AIR.defaultBlockState());
			}
		});
	}

	private void smallGame(final ClientGameTestContext context, final TestSingleplayerContext world, final Glade glade) {
		var server = world.getServer();
		server.runCommand("time set " + SPRING);
		context.waitTicks(60);
		server.runOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			level.removeBlock(at(level, glade, 2, 0), false);
			level.removeBlock(at(level, glade, 3, 1), false);
			level.setBlockAndUpdate(at(level, glade, 2, 0), Wildlife.NEST.defaultBlockState().setValue(NestBlock.EGGS, 4));
		});
		this.put(world, glade, "partridge", "Male:0b", 3, -1, 110, Posture.ALERT);
		this.put(world, glade, "partridge", "Male:1b", 4, 1, 60, Posture.GRAZE);
		this.put(world, glade, "partridge", "Age:-20000", 2, 1, 120, Posture.CALM);
		this.shot(context, world, "nature_partridge_nest");
		server.runOnServer(minecraft -> minecraft.overworld().removeBlock(at(minecraft.overworld(), glade, 2, 0), false));

		this.put(world, glade, "hare", "Age:0", 3, -1, 105, Posture.ALERT);
		this.put(world, glade, "hare", "Age:0", 4, 1, 70, Posture.GRAZE);
		this.shot(context, world, "nature_hare");

		// A covey that lets you come close.
		for (int i = 0; i < 6; i++) {
			BlockPos pos = at(world, glade, 7 + i % 3, i - 3);
			server.runCommand("summon from-ashes:partridge %d.5 %d %d.5".formatted(pos.getX(), pos.getY(), pos.getZ()));
		}

		context.waitTicks(20);
		server.runCommand("gamemode survival @a");
		context.getInput().holdKey(options -> options.keyUp);
		for (int moment = 1; moment < 6; moment++) {
			context.waitTicks(9);
			context.takeScreenshot(TestScreenshotOptions.of("nature_covey_" + moment).disableCounterPrefix().withSize(1920, 1080));
		}

		context.getInput().releaseKey(options -> options.keyUp);
		server.runCommand("gamemode creative @a");
		this.clear(world);
		this.squirrel(context, world);
		this.home(world, glade);
		server.runCommand("time set " + WINTER);
		server.runOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			for (int far = -2; far < 40; far++) {
				for (int side = -30; side <= 30; side++) {
					BlockPos pos = at(level, glade, far, side);
					if (level.getBlockState(pos).canBeReplaced() && level.getFluidState(pos.below()).isEmpty() && level.getFluidState(pos).isEmpty()) {
						level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 2);
						level.setBlock(pos, Blocks.SNOW.defaultBlockState(), 2);
					}
				}
			}
		});
		context.waitTicks(40);
		this.put(world, glade, "hare", "WinterCoat:1b", 3, 0, 105, Posture.ALERT);
		this.put(world, glade, "hare", "WinterCoat:1b", 5, 2, 60, Posture.CALM);
		this.shot(context, world, "nature_winter_hare");
	}

	/** After the winter pictures, so the snow comes first. */
	private void predators(final ClientGameTestContext context, final TestSingleplayerContext world, final Glade glade) {
		var server = world.getServer();
		this.put(world, glade, "lynx", "WinterCoat:1b", 4, 0, 115, Posture.CALM);
		this.shot(context, world, "nature_winter_lynx");
		this.put(world, glade, "brown_bear", "Male:0b", 5, 0, 100, Posture.REST);
		this.put(world, glade, "brown_bear", "Age:-20000", 3, 1, 120, Posture.REST);
		this.shot(context, world, "nature_winter_sleep");
		server.runOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			for (BlockPos pos : BlockPos.betweenClosed(glade.pos.offset(-50, -6, -50), glade.pos.offset(50, 30, 50))) {
				if (level.getBlockState(pos).is(Blocks.SNOW) || level.getBlockState(pos).is(Wildlife.NEST)) {
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
				}
			}
		});
		server.runCommand("time set " + SPRING);
		context.waitTicks(100);
		this.put(world, glade, "brown_bear", "Male:0b", 6, 0, 115, Posture.CALM);
		this.put(world, glade, "brown_bear", "Age:-20000", 4, 2, 130, Posture.CALM);
		this.put(world, glade, "brown_bear", "Age:-20000", 5, -3, 80, Posture.GRAZE);
		this.shot(context, world, "nature_bear_family");
		this.put(world, glade, "brown_bear", "Male:0b", 5, 0, 160, Posture.ALERT);
		this.shot(context, world, "nature_bear_alert");
		this.put(world, glade, "brown_bear", "Male:0b", 4, 0, 165, Posture.CHARGE);
		this.shot(context, world, "nature_bear_threat");
		this.put(world, glade, "lynx", "Age:0", 4, -1, 100, Posture.CHARGE);
		this.put(world, glade, "hare", "Age:0", 6, 3, 60, Posture.GRAZE);
		this.shot(context, world, "nature_lynx_hunt");
		this.put(world, glade, "red_deer", "Male:0b", 4, 1, 90, Posture.CALM);
		context.waitTicks(10);
		server.runCommand("kill @e[type=from-ashes:red_deer]");
		this.put(world, glade, "wolverine", "Age:0", 3, -1, 130, Posture.CHARGE);
		this.shot(context, world, "nature_wolverine");
	}

	private void home(final TestSingleplayerContext world, final Glade glade) {
		world.getServer().runOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().connection
			.teleport(glade.pos.getX() + 0.5, glade.pos.getY(), glade.pos.getZ() + 0.5, glade.way.toYRot(), 6.0F));
	}

	/** On the nearest trunk that can be seen from the side. */
	private void squirrel(final ClientGameTestContext context, final TestSingleplayerContext world) {
		boolean found = world.getServer().computeOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			ServerLevel level = player.level();
			for (BlockPos trunk : BlockPos.withinManhattan(player.blockPosition(), 40)) {
				if (!level.getBlockState(trunk).is(BlockTags.LOGS) || !level.getBlockState(trunk.above(4)).is(BlockTags.LOGS) || level.getBlockState(trunk.below()).is(BlockTags.LOGS)) {
					continue;
				}

				for (Direction way : Direction.Plane.HORIZONTAL) {
					Direction side = way.getClockWise();
					boolean open = true;
					for (int far = 0; far < 5 && open; far++) {
						for (int up = 1; up < 4; up++) {
							open &= level.getBlockState(trunk.relative(way, far + 1).above(up)).isAir() && level.getBlockState(trunk.relative(way, far).relative(side).above(up)).isAir();
						}
					}

					BlockPos stand = trunk.relative(way, 4);
					if (open && level.getBlockState(stand).canBeReplaced() && level.getFluidState(stand).isEmpty()) {
						player.connection.teleport(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, way.getOpposite().toYRot(), -10.0F);
						minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack(), String.format(java.util.Locale.ROOT,
							"summon from-ashes:squirrel %.2f %.2f %.2f {NoAI:1b,NoGravity:1b,Tags:[\"p%d\"],Rotation:[%.1ff,0f]}", trunk.getX() + 0.5 + 0.72 * side.getStepX(), trunk.getY() + 2.2,
							trunk.getZ() + 0.5 + 0.72 * side.getStepZ(), Posture.CLIMB.ordinal(), side.getOpposite().toYRot()));
						return true;
					}
				}
			}

			return false;
		});
		if (found) {
			context.waitTicks(20);
			this.shot(context, world, "nature_squirrel");
		}
	}

	/** Ducks on a river. Then autumn comes, geese leave in a wedge, and are back in spring. */
	private void water(final ClientGameTestContext context, final TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set " + SPRING);
		server.runOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			BlockPos pos = player.level().findClosestBiome3d(biome -> biome.is(BiomeTags.IS_RIVER), new BlockPos(0, 64, 0), 6400, 32, 64).getFirst();
			player.level().getChunk(pos);
			player.connection.teleport(pos.getX(), 80, pos.getZ(), 0.0F, 20.0F);
		});
		context.waitTicks(200);
		Glade shore = server.computeOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			ServerLevel level = player.level();
			for (BlockPos near : BlockPos.withinManhattan(new BlockPos(player.getBlockX(), 0, player.getBlockZ()), 90)) {
				if (near.getY() != 0) {
					continue;
				}

				BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, near);
				for (Direction way : Direction.Plane.HORIZONTAL) {
					boolean fits = level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON);
					for (int far = 2; far < 9 && fits; far++) {
						for (int side = -2; side <= 2; side++) {
							BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos.relative(way, far).relative(way.getClockWise(), side)).below();
							fits &= level.getFluidState(top).is(FluidTags.WATER) && Math.abs(top.getY() - pos.getY()) < 3;
						}
					}

					if (fits) {
						return new Glade(pos.immutable(), way);
					}
				}
			}

			return null;
		});
		if (shore == null) {
			Ashes.LOGGER.info("No shore for the ducks");
			return;
		}

		this.home(world, shore);
		context.waitTicks(20);
		for (int i = 0; i < 5; i++) {
			BlockPos pos = at(world, shore, 4 + i % 2 * 2, i - 2);
			server.runCommand("summon from-ashes:duck %d.5 %d %d.5 {Settled:1b,Male:%db,Age:%d}".formatted(pos.getX(), pos.getY(), pos.getZ(), i % 2, i > 2 ? -20000 : 0));
		}

		context.waitTicks(60);
		context.takeScreenshot(TestScreenshotOptions.of("nature_ducks").disableCounterPrefix().withSize(1920, 1080));
		this.clear(world);
		for (int i = 0; i < 7; i++) {
			BlockPos pos = at(world, shore, 3 + i % 3, i - 3);
			server.runCommand("summon from-ashes:goose %d.5 %d %d.5 {Male:%db}".formatted(pos.getX(), pos.getY(), pos.getZ(), i % 2));
		}

		context.waitTicks(40);
		context.takeScreenshot(TestScreenshotOptions.of("nature_geese").disableCounterPrefix().withSize(1920, 1080));
		server.runCommand("time set " + LATE_AUTUMN);
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 -25");
		for (int moment = 1; moment < 16; moment++) {
			context.waitTicks(25);
			if (moment == 4) {
				// Up in the air next to them.
				server.runCommand("gamemode spectator @a");
				server.runCommand("execute as @p at @s run tp @s ~22 ~14 ~34 100 -10");
			}

			if (moment > 3 && moment < 12) {
				context.takeScreenshot(TestScreenshotOptions.of("nature_geese_leave_" + moment).disableCounterPrefix().withSize(1920, 1080));
			}

			this.geese(world, "leaving");
		}

		server.runCommand("gamemode creative @a");
		this.home(world, shore);
		server.runCommand("time set " + NEXT_SPRING);
		for (int moment = 1; moment < 14; moment++) {
			context.waitTicks(25);
			if (moment > 3 && moment < 8) {
				context.takeScreenshot(TestScreenshotOptions.of("nature_geese_return_" + moment).disableCounterPrefix().withSize(1920, 1080));
			}

			this.geese(world, "coming back");
		}

		this.clear(world);
	}

	private void geese(final TestSingleplayerContext world, final String what) {
		world.getServer().runOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			StringBuilder all = new StringBuilder();
			minecraft.overworld().getEntities(Wildlife.GOOSE, goose -> true).forEach(goose -> all.append(" (").append(goose.getBlockX() - player.getBlockX()).append(", ")
				.append(goose.getBlockY() - player.getBlockY()).append(", ").append(goose.getBlockZ() - player.getBlockZ()).append(")"));
			Ashes.LOGGER.info("Geese {} at {} degrees:{}", what, Climate.outsideAllDay(minecraft.overworld(), player.blockPosition(), minecraft.overworld().getOverworldClockTime()), all);
		});
	}

	/** How long the server needs per tick, without and with many animals around. */
	private void load(final ClientGameTestContext context, final TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set " + SPRING);
		context.waitTicks(200);
		this.tickTime(world, "with what lives here");
		String[] names = {"red_deer", "wild_boar", "hare", "squirrel", "partridge", "wood_pigeon", "duck", "goose", "brown_bear", "lynx", "wolverine", "moose"};
		for (int i = 0; i < 240; i++) {
			String name = names[i % names.length];
			server.runCommand("execute at @p positioned ~%d ~ ~%d positioned over motion_blocking_no_leaves run summon from-ashes:%s ~ ~ ~ {Settled:1b}".formatted(i % 16 * 6 - 45, i / 16 * 6 - 42, name));
		}

		context.waitTicks(200);
		this.tickTime(world, "with 240 more");
		server.runCommand("gamemode survival @a");
		context.waitTicks(200);
		this.tickTime(world, "with 240 more that flee");
		server.runCommand("gamemode creative @a");
		this.clear(world);
		context.waitTicks(200);
		this.tickTime(world, "with none");
	}

	private void tickTime(final TestSingleplayerContext world, final String what) {
		world.getServer().runOnServer(minecraft -> Ashes.LOGGER.info("Tick time {}: {} ms", what, minecraft.getAverageTickTimeNanos() / 1.0E6));
	}

	/** Walks through a few woods and counts what lives there. */
	private void census(final ClientGameTestContext context, final TestSingleplayerContext world) {
		var server = world.getServer();
		for (int[] around : new int[][] {{0, 0}, {1500, 0}, {0, 1500}, {-1500, 0}, {0, -1500}}) {
			this.toWoods(world, new BlockPos(around[0], 64, around[1]));
			context.waitTicks(200);
			world.getConnection().waitForChunksRender();
			server.runOnServer(minecraft -> {
				ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
				Map<String, Integer> found = new TreeMap<>();
				player.level().getEntities(EntityTypeTest.forClass(Animal.class), animal -> true)
					.forEach(animal -> found.merge(animal.getType().toShortString() + (animal.isBaby() ? " (young)" : ""), 1, Integer::sum));
				Ashes.LOGGER.info("Census at {}: {}", player.blockPosition().toShortString(), found);
				if (!player.level().getEntities(EntityTypes.PIG, pig -> true).isEmpty()) {
					throw new AssertionError("pigs in new land");
				}
			});
		}
	}

	private void toWoods(final TestSingleplayerContext world, final BlockPos around) {
		world.getServer().runOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			var tag = TagKey.create(Registries.BIOME, Ashes.id("wild_boar"));
			var found = player.level().findClosestBiome3d(biome -> biome.is(tag), around, 6400, 32, 64);
			if (found == null) {
				throw new AssertionError("no woods");
			}

			BlockPos pos = found.getFirst();
			player.level().getChunk(pos);
			int y = player.level().getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
			player.connection.teleport(pos.getX(), y + 1, pos.getZ(), 0.0F, 10.0F);
		});
	}

	private Glade glade(final ClientGameTestContext context, final TestSingleplayerContext world) {
		for (int far = 0; far < 5000; far += 700) {
			Glade glade = this.glade(context, world, new BlockPos(far, 64, far / 2));
			if (glade != null) {
				return glade;
			}
		}

		throw new AssertionError("no open place");
	}

	private @Nullable Glade glade(final ClientGameTestContext context, final TestSingleplayerContext world, final BlockPos around) {
		this.toWoods(world, around);
		context.waitTicks(100);
		Glade glade = world.getServer().computeOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			ServerLevel level = player.level();
			Glade best = null;
			int most = 25;
			for (int x = -112; x <= 112; x += 2) {
				for (int z = -112; z <= 112; z += 2) {
					BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.blockPosition().offset(x, 0, z));
					for (Direction way : Direction.Plane.HORIZONTAL) {
						int trees = trees(level, pos, way);
						if (trees > most) {
							most = trees;
							best = new Glade(pos, way);
						}
					}
				}
			}

			if (best == null) {
				return null;
			}

			Ashes.LOGGER.info("Pictures at {} looking {}", best.pos.toShortString(), best.way);
			player.connection.teleport(best.pos.getX() + 0.5, best.pos.getY(), best.pos.getZ() + 0.5, best.way.toYRot(), 6.0F);
			return best;
		});
		context.waitTicks(60);
		return glade;
	}

	/** Tall grass right in front of the camera would hide the animals. */
	private void mow(final TestSingleplayerContext world, final Glade glade) {
		world.getServer().runOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			for (int far = 0; far < 6; far++) {
				for (int side = -3; side <= 3; side++) {
					BlockPos pos = at(level, glade, far, side);
					level.removeBlock(pos.above(), false);
					level.removeBlock(pos, false);
				}
			}

			level.getEntities(EntityTypes.ITEM, item -> true).forEach(Entity::discard);
		});
	}

	/** How many columns behind the open place have leaves, or -1 if it is not open. */
	private static int trees(final ServerLevel level, final BlockPos pos, final Direction way) {
		int trees = 0;
		for (int far = -1; far < DEEP * 2; far++) {
			for (int side = -6; side <= 6; side++) {
				BlockPos column = pos.relative(way, far).relative(way.getClockWise(), side);
				BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
				boolean leaves = level.getBlockState(top.below()).is(BlockTags.LEAVES);
				if (far >= DEEP) {
					trees += leaves ? 1 : 0;
				} else if (Math.abs(side) <= 3 && (Math.abs(top.getY() - pos.getY()) > (far < 8 ? 0 : 1) || !level.getBlockState(top.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON))) {
					return -1;
				}
			}
		}

		return trees;
	}

	private static BlockPos at(final ServerLevel level, final Glade glade, final int far, final int side) {
		return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, glade.pos.relative(glade.way, far).relative(glade.way.getClockWise(), side));
	}

	private static BlockPos at(final TestSingleplayerContext world, final Glade glade, final int far, final int side) {
		return world.getServer().computeOnServer(minecraft -> at(minecraft.overworld(), glade, far, side));
	}

	private void put(final TestSingleplayerContext world, final Glade glade, final String name, final String data, final int far, final int side, final int turn, final Posture posture) {
		this.putAny(world, glade, "from-ashes:" + name, data, far, side, turn, posture);
	}

	private void putAny(final TestSingleplayerContext world, final Glade glade, final String name, final String data, final int far, final int side, final int turn, final Posture posture) {
		var server = world.getServer();
		BlockPos pos = server.computeOnServer(minecraft -> at(minecraft.overworld(), glade, far, side));
		server.runCommand("summon %s %d.5 %d %d.5 {NoAI:1b,Tags:[\"p%d\"],Rotation:[%df,0f],%s}".formatted(name, pos.getX(), pos.getY(), pos.getZ(), posture.ordinal(),
			(int) glade.way.toYRot() + turn, data));
	}

	private void clear(final TestSingleplayerContext world) {
		world.getServer().runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(Animal.class), animal -> true).forEach(Entity::discard));
	}

	/** Takes the picture, and then clears the stage. */
	private void shot(final ClientGameTestContext context, final TestSingleplayerContext world, final String name) {
		context.waitTicks(10);
		world.getServer().runOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypeTest.forClass(WildAnimal.class), animal -> true).forEach(animal -> {
			for (Posture posture : Posture.values()) {
				if (animal.entityTags().contains("p" + posture.ordinal())) {
					animal.setPosture(posture);
				}
			}
		}));
		context.waitTicks(40);
		world.getConnection().waitForChunksRender();
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1920, 1080));
		this.clear(world);
	}
}
