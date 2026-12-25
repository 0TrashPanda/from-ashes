package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.growing.Foliage;
import dev.trashpanda.fromashes.thoughts.Thoughts;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.function.Predicate;

/** Lets a player think in a normal world, as they would see it while playing. */
public class ThoughtScreenshots implements FabricClientGameTest {
	/** From the start to autumn colours, and to noon. */
	private static final int AUTUMN_NOON = 31 * 24_000 + 6_000;
	private static final int LOOKS = 300;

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
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("gamemode survival @a");
			server.runCommand("time set 5000");
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();

			this.goTo(world, state -> state.is(Foliage.SHEDS), 3, -12.0F);
			this.think(context, world, "start", "");
			this.think(context, world, "fibre", "give @a from-ashes:plant_fibre 3");
			// The nearest real stain is too far to walk to in a test.
			this.goTo(world, state -> state.is(Blocks.GRASS_BLOCK), 3, 30.0F);
			world.getServer().runOnServer(minecraft -> {
				ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
				BlockPos middle = player.blockPosition().relative(player.getDirection(), 3);
				for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-1, -1, -1), middle.offset(1, 1, 1))) {
					player.level().setBlockAndUpdate(pos, (pos.getY() < middle.getY() ? GeologyBlocks.COPPER_STAINED_SOIL : Blocks.AIR).defaultBlockState());
				}
			});
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			this.think(context, world, "green_soil", "");
			server.runCommand("time set " + AUTUMN_NOON);
			this.goTo(world, state -> state.is(Foliage.SHEDS), 5, Float.NaN);
			context.waitTicks(200);
			this.think(context, world, "leaves_turn", "");
			server.runCommand("time set " + (AUTUMN_NOON + 9_000));
			this.think(context, world, "dark", "");

			context.getInput().pressKey(InputConstants.KEY_J);
			context.waitTicks(5);
			context.takeScreenshot(TestScreenshotOptions.of("thoughts_page").disableCounterPrefix());
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(2);
		}

		Screenshots.showHud(context, false);
	}

	/** Waits until this thought stands on the screen. Others may come first. */
	private void think(final ClientGameTestContext context, final TestSingleplayerContext world, final String name, final String command) {
		var id = Ashes.id("thought/" + name);
		if (!command.isEmpty()) {
			world.getServer().runCommand(command);
		}

		for (int i = 0; i < 4000; i += 5) {
			context.waitTicks(5);
			if (world.getServer().computeOnServer(minecraft -> Thoughts.isSettled(minecraft.getPlayerList().getPlayers().getFirst(), id))) {
				context.waitTicks(30);
				context.takeScreenshot(TestScreenshotOptions.of("thought_" + name).disableCounterPrefix());
				return;
			}
		}

		context.takeScreenshot(TestScreenshotOptions.of("missing_" + name).disableCounterPrefix());
		throw new AssertionError("no thought about " + name);
	}

	/** Stands in the open a few steps from the nearest block of this kind. Without a tilt it looks straight at it. */
	private void goTo(final TestSingleplayerContext world, final Predicate<BlockState> wanted, final int away, final float tilt) {
		world.getServer().runOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			ServerLevel level = player.level();
			BlockPos from = player.blockPosition();
			for (int radius = 0; radius < LOOKS; radius += 2) {
				for (int side = -radius; side <= radius; side += 2) {
					for (BlockPos column : new BlockPos[]{from.offset(side, 0, radius), from.offset(side, 0, -radius), from.offset(radius, 0, side), from.offset(-radius, 0, side)}) {
						level.getChunk(column);
						BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column).below();
						if (!wanted.test(level.getBlockState(top))) {
							continue;
						}

						for (Direction direction : Direction.Plane.HORIZONTAL) {
							BlockPos stand = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, top.relative(direction, away));
							BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, top.relative(direction, away));
							if (stand.equals(ground) && level.getFluidState(stand.below()).isEmpty() && (wanted.test(Blocks.GRASS_BLOCK.defaultBlockState()) ? stand.getY() == top.getY() + 1 : Math.abs(stand.getY() - top.getY()) < 8)
								&& Block.isShapeFullBlock(level.getBlockState(stand.below()).getCollisionShape(level, stand.below()))) {
								float look = Float.isNaN(tilt) ? (float) -Math.toDegrees(Math.atan2(top.getY() - stand.getY() - 1.1, away)) : tilt;
								player.connection.teleport(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, direction.getOpposite().toYRot(), look);
								return;
							}
						}
					}
				}
			}

			throw new AssertionError("nothing to look at");
		});
	}
}
