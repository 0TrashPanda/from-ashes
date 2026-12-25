package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.geology.LooseRocksFeature;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.kiln.Kilns;
import dev.trashpanda.fromashes.lamp.Lamps;
import dev.trashpanda.fromashes.whetstone.Whetstones;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Boulders far from water, how many there are, and the words of a lamp and a kiln. */
public class BoulderScreenshots implements FabricClientGameTest {
	/** Chunks to each side of every place. */
	private static final int AROUND = 9;
	private static final List<BlockPos> PLACES = List.of(new BlockPos(0, 0, 0), new BlockPos(3000, 0, 0), new BlockPos(0, 0, 3000), new BlockPos(-3000, 0, -3000), new BlockPos(-3000, 0, 3000));

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		context.getInput().resizeWindow(1280, 720);
		Screenshots.showHud(context, true);
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "time set 5000", "gamemode creative @a")) {
				world.getServer().runCommand(command);
			}

			context.waitTicks(60);
			context.setScreen(() -> new AdvancementsScreen(Minecraft.getInstance().getConnection().getAdvancements()));
			context.waitTicks(10);
			this.shot(context, "advancements");
			context.setScreen(() -> null);
			this.words(context, world);
			this.boulders(context, world);
		}

		Screenshots.showHud(context, false);
	}

	private void words(final ClientGameTestContext context, final TestSingleplayerContext world) {
		for (Block block : List.of(Lamps.LAMP, Kilns.KILN)) {
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				BlockPos feet = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.blockPosition());
				for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-3, 0, -3), feet.offset(3, 3, 3))) {
					level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
				}

				for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-3, -1, -3), feet.offset(3, -1, 3))) {
					level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
				}

				BlockPos at = feet.north(2);
				level.setBlockAndUpdate(at, block.defaultBlockState());
				player.connection.teleport(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, 180.0F, 40.0F);
			});
			world.getServer().runCommand("gamemode survival @a");
			String name = block == Lamps.LAMP ? "lamp" : "kiln";
			context.waitTicks(30);
			this.use(context, name + "_empty");
			for (String amount : List.of("1", "4")) {
				world.getServer().runCommand("item replace entity @a weapon.mainhand with " + (block == Lamps.LAMP ? "from-ashes:fat " : "oak_log ") + amount);
				context.waitTicks(5);
				for (int i = 0; i < Integer.parseInt(amount); i++) {
					context.getInput().pressKey(options -> options.keyUse);
					context.waitTicks(6);
				}

				this.shot(context, name + "_fed_" + amount);
			}

			world.getServer().runCommand("clear @a");
			world.getServer().runCommand("item replace entity @a weapon.mainhand with from-ashes:lit_torch");
			context.waitTicks(5);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			world.getServer().runCommand("clear @a");
			context.waitTicks(10);
			this.use(context, name + "_lit");
		}

		world.getServer().runCommand("gamemode creative @a");
	}

	private void use(final ClientGameTestContext context, final String name) {
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(6);
		this.shot(context, name);
	}

	private void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of("boulder_" + name).disableCounterPrefix());
	}

	private void boulders(final ClientGameTestContext context, final TestSingleplayerContext world) {
		List<BlockPos> found = new ArrayList<>();
		Map<Rock, Integer> shown = new EnumMap<>(Rock.class);
		for (BlockPos place : PLACES) {
			world.getServer().runOnServer(server -> found.addAll(count(server.overworld(), place)));
		}

		int pictures = 0;
		for (BlockPos boulder : found) {
			Rock rock = world.getServer().computeOnServer(server -> server.overworld().getBlockState(boulder).getValue(LooseRocksFeature.ROCK));
			if (shown.getOrDefault(rock, 0) < 3 && world.getServer().computeOnServer(server -> stand(server.getPlayerList().getPlayers().getFirst(), boulder))) {
				shown.merge(rock, 1, Integer::sum);
				context.waitTicks(20);
				world.getConnection().waitForChunksRender();
				this.shot(context, "inland_" + rock.getSerializedName() + "_" + pictures++);
				world.getServer().runOnServer(server -> Whetstones.FLAT_BOULDER.handlePrecipitation(server.overworld().getBlockState(boulder), server.overworld(), boulder, Biome.Precipitation.RAIN));
				context.waitTicks(10);
				this.shot(context, "inland_" + rock.getSerializedName() + "_" + (pictures - 1) + "_wet");
			}
		}

		if (pictures == 0) {
			throw new AssertionError("no boulders away from water");
		}
	}

	private static List<BlockPos> count(final ServerLevel level, final BlockPos place) {
		List<BlockPos> inland = new ArrayList<>();
		int land = 0;
		int byWater = 0;
		for (int cx = -AROUND; cx <= AROUND; cx++) {
			for (int cz = -AROUND; cz <= AROUND; cz++) {
				BlockPos corner = place.offset(cx * 16, 0, cz * 16);
				level.getChunk(corner);
				land += level.getFluidState(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, corner.offset(8, 0, 8)).below()).isEmpty() ? 1 : 0;
				for (int x = 0; x < 16; x++) {
					for (int z = 0; z < 16; z++) {
						BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, corner.offset(x, 0, z));
						// Depends on whether the heightmap counts boulders.
						if (level.getBlockState(top).isAir()) {
							top = top.below();
						}

						if (!level.getBlockState(top).is(Whetstones.FLAT_BOULDER) && !level.getBlockState(top).is(Whetstones.WHETSTONE)) {
							continue;
						}

						if (BlockPos.betweenClosedStream(top.offset(-4, -3, -4), top.offset(4, 0, 4)).anyMatch(near -> level.getFluidState(near).is(FluidTags.WATER))) {
							byWater++;
						} else {
							inland.add(top.immutable());
						}
					}
				}
			}
		}

		Ashes.LOGGER.info("[boulders] at {}: {} land chunks, {} by water, {} inland: {}", place.toShortString(), land, byWater, inland.size(),
			inland.stream().map(pos -> level.getBlockState(pos).getValue(LooseRocksFeature.ROCK) + " " + level.getBiome(pos).unwrapKey().orElseThrow().identifier().getPath() + " " + pos.toShortString()).toList());
		return inland;
	}

	private static boolean stand(final ServerPlayer player, final BlockPos boulder) {
		ServerLevel level = player.level();
		Vec3 at = Vec3.atCenterOf(boulder);
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			BlockPos feet = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, boulder.relative(direction, 4));
			Vec3 eyes = Vec3.atBottomCenterOf(feet).add(0.0, 1.62, 0.0);
			if (Math.abs(feet.getY() - boulder.getY()) > 3 || !level.clip(new ClipContext(eyes, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getBlockPos().equals(boulder)) {
				continue;
			}

			Vec3 way = at.subtract(eyes);
			player.connection.teleport(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())) - 8.0F);
			return true;
		}

		return false;
	}
}
