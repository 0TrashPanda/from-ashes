package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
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
		}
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
