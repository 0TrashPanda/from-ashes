package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.hides.FrameBlock;
import dev.trashpanda.fromashes.hides.HangingBlock;
import dev.trashpanda.fromashes.hides.HideStage;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.hides.LargeFrameBlock;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.youngtrees.PoleBlock;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Hides in the large and the small frame, in every stage and from both sides, what they become, and somebody dressed for winter. */
public class HideScreenshots implements FabricClientGameTest {
	private static final int GROUND = -60;
	private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final HideStage[] STAGES = {HideStage.RAW, HideStage.FLESHED, HideStage.LOOSENED, HideStage.BARE, HideStage.DRYING_FUR, HideStage.DRYING_BARE, HideStage.PELT, HideStage.LEATHER};

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("time set 3000");
			for (int half = 0; half < 2; half++) {
				int first = 4 * half;
				for (Direction side : new Direction[]{Direction.NORTH, Direction.SOUTH}) {
					build(world, level -> {
						for (int i = 0; i < 4; i++) {
							// From left to right for who looks, on either side.
							large(level, new BlockPos(side == Direction.NORTH ? 8 - 3 * i : 7 - 3 * i, GROUND, 4), side, STAGES[first + i]);
						}
					});
					shot(context, world, "large_" + (half + 1) + (side == Direction.NORTH ? "_flesh_side" : "_hair_side"), 3.5, 1.1, -1.4, 0, 0, 30, 1800, 470);
				}
			}

			build(world, level -> {
				for (int i = 0; i < 8; i++) {
					small(level, new BlockPos(8 - i, GROUND, 4), Direction.NORTH, STAGES[i]);
					small(level, new BlockPos(8 - i, GROUND + 2, 4), Direction.SOUTH, STAGES[i]);
				}
			});
			shot(context, world, "small_all", 5.0, 1.5, -2.2, 0, 0, 34, 1800, 800);
			build(world, level -> {
				large(level, new BlockPos(6, GROUND, 4), Direction.NORTH, HideStage.PELT);
				small(level, new BlockPos(4, GROUND, 4), Direction.NORTH, HideStage.PELT);
				small(level, new BlockPos(3, GROUND, 4), Direction.SOUTH, HideStage.PELT);
				large(level, new BlockPos(1, GROUND, 4), Direction.SOUTH, HideStage.PELT);
			});
			shot(context, world, "large_and_small", 3.9, 1.2, -1.4, 0, 1, 32, 1600, 650);

			// Every quarter as far as it is, from four poles to a finished side.
			build(world, level -> {
				posts(level, new BlockPos(11, GROUND, 4));
				put(level, new BlockPos(8, GROUND, 4), Direction.NORTH, 0b1000, HideStage.EMPTY, HideStage.EMPTY, HideStage.EMPTY, HideStage.EMPTY);
				large(level, new BlockPos(5, GROUND, 4), Direction.NORTH, HideStage.EMPTY);
				put(level, new BlockPos(2, GROUND, 4), Direction.NORTH, 0b1111, HideStage.RAW, HideStage.RAW, HideStage.RAW, HideStage.RAW);
			});
			shot(context, world, "large_building", 6.5, 1.1, -1.4, 0, 0, 30, 1800, 470);
			build(world, level -> {
				put(level, new BlockPos(8, GROUND, 4), Direction.NORTH, 0b1111, HideStage.RAW, HideStage.RAW, HideStage.FLESHED, HideStage.RAW);
				put(level, new BlockPos(5, GROUND, 4), Direction.NORTH, 0b1111, HideStage.RAW, HideStage.FLESHED, HideStage.FLESHED, HideStage.FLESHED);
				put(level, new BlockPos(2, GROUND, 4), Direction.NORTH, 0b1111, HideStage.FLESHED, HideStage.DRYING_FUR, HideStage.FLESHED, HideStage.DRYING_FUR);
				put(level, new BlockPos(-1, GROUND, 4), Direction.NORTH, 0b1111, HideStage.BARE, HideStage.BARE, HideStage.DRYING_BARE, HideStage.BARE);
			});
			shot(context, world, "large_half_done_flesh_side", 3.5, 1.1, -1.4, 0, 0, 30, 1800, 470);
			build(world, level -> {
				put(level, new BlockPos(7, GROUND, 4), Direction.SOUTH, 0b1111, HideStage.FLESHED, HideStage.LOOSENED, HideStage.FLESHED, HideStage.LOOSENED);
				put(level, new BlockPos(4, GROUND, 4), Direction.SOUTH, 0b1111, HideStage.FLESHED, HideStage.FLESHED, HideStage.BARE, HideStage.FLESHED);
				put(level, new BlockPos(1, GROUND, 4), Direction.SOUTH, 0b1111, HideStage.LOOSENED, HideStage.BARE, HideStage.BARE, HideStage.BARE);
				put(level, new BlockPos(-2, GROUND, 4), Direction.SOUTH, 0b1111, HideStage.DRYING_FUR, HideStage.FLESHED, HideStage.FLESHED, HideStage.FLESHED);
			});
			shot(context, world, "large_half_done_hair_side", 3.5, 1.1, -1.4, 0, 0, 30, 1800, 470);
			for (HideStage stage : new HideStage[]{HideStage.RAW, HideStage.PELT, HideStage.LEATHER}) {
				for (Direction side : new Direction[]{Direction.NORTH, Direction.SOUTH}) {
					build(world, level -> large(level, new BlockPos(side == Direction.NORTH ? 4 : 3, GROUND, 4), side, stage));
					shot(context, world, "close_" + stage.getSerializedName() + (side == Direction.NORTH ? "_flesh_side" : "_hair_side"), 5.4, 1.6, 1.0, 22, 11, 48, 1400, 1000);
				}
			}

			hut(world);
			shot(context, world, "hut_with_hangings", 7.6, 1.9, -1.6, 32, 9, 60, 1600, 900);
			shot(context, world, "hut_from_inside", 3.6, 1.7, 8.7, 180, 16, 80, 1600, 900);
			inventory(context, world);
		}
	}

	/** Walls of poles, one side closed with four hangings and a door that is drawn aside. */
	private static void hut(final TestSingleplayerContext world) {
		build(world, level -> {
			BlockState wall = YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true);
			for (int y = 0; y < 2; y++) {
				for (int x = 1; x <= 6; x++) {
					level.setBlock(new BlockPos(x, GROUND + y, 9), wall, QUIETLY);
				}

				for (int z = 4; z <= 9; z++) {
					level.setBlock(new BlockPos(1, GROUND + y, z), wall.setValue(PoleBlock.EAST, false), QUIETLY);
					level.setBlock(new BlockPos(6, GROUND + y, z), wall.setValue(PoleBlock.EAST, false), QUIETLY);
				}
			}

			for (int x = 1; x <= 6; x++) {
				for (int z = 4; z <= 9; z++) {
					level.setBlock(new BlockPos(x, GROUND + 2, z), wall.setValue(PoleBlock.AXIS, Direction.Axis.X), QUIETLY);
				}
			}

			hanging(level, new BlockPos(5, GROUND, 4), Hides.LEATHER_HANGING, false);
			hanging(level, new BlockPos(4, GROUND, 4), Hides.LEATHER_HANGING, false);
			hanging(level, new BlockPos(3, GROUND, 4), Hides.FUR_HANGING, true);
			hanging(level, new BlockPos(2, GROUND, 4), Hides.FUR_HANGING, false);
			BlockState bed = Hides.PELT_BED.defaultBlockState().setValue(AbstractBedBlock.FACING, Direction.SOUTH);
			level.setBlock(new BlockPos(5, GROUND, 6), bed, QUIETLY);
			level.setBlock(new BlockPos(5, GROUND, 7), bed.setValue(AbstractBedBlock.PART, BedPart.HEAD), QUIETLY);
			large(level, new BlockPos(9, GROUND, 5), Direction.NORTH, HideStage.RAW);
			large(level, new BlockPos(0, GROUND, 5), Direction.SOUTH, HideStage.DRYING_FUR);
		});
	}

	private static void inventory(final ClientGameTestContext context, final TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("gamemode survival @a");
		server.runCommand("tp @a 4 -60 0 0 18");
		server.runOnServer(minecraft -> {
			var player = minecraft.getPlayerList().getPlayers().getFirst();
			Map.of(EquipmentSlot.HEAD, Hides.FUR_HAT, EquipmentSlot.CHEST, Hides.FUR_COAT, EquipmentSlot.LEGS, Hides.FUR_TROUSERS, EquipmentSlot.FEET, Hides.FUR_BOOTS)
				.forEach((slot, item) -> player.setItemSlot(slot, new ItemStack(item)));
			int slot = 9;
			for (Item item : List.of(Butchering.RAW_HIDE, Hides.PELT, Items.LEATHER, Butchering.LARGE_RAW_HIDE, Hides.LARGE_PELT, Hides.LARGE_LEATHER, Hides.LEATHER_HANGING_ITEM,
				Hides.FUR_HANGING_ITEM, Hides.PELT_BED_ITEM, Hides.FUR_HAT, Hides.FUR_COAT, Hides.FUR_TROUSERS, Hides.FUR_BOOTS, Hides.FRAME_ITEM, Drinking.WATERSKIN, YoungTrees.POLE)) {
				player.getInventory().setItem(slot++, new ItemStack(item));
			}
		});
		context.runOnClient(client -> client.options.fov().set(70));
		context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		context.waitTicks(20);
		context.takeScreenshot(TestScreenshotOptions.of("fur_inventory").disableCounterPrefix().withSize(1400, 900));
		context.setScreen(() -> null);
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 160 5");
		context.waitTicks(20);
		context.takeScreenshot(TestScreenshotOptions.of("fur_worn").disableCounterPrefix().withSize(1400, 900));
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
	}

	private static void build(final TestSingleplayerContext world, final Consumer<ServerLevel> what) {
		world.getServer().runOnServer(server -> {
			ServerLevel level = server.overworld();
			BlockPos.betweenClosed(-6, GROUND, 0, 14, GROUND + 4, 12).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIETLY | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS));
			what.accept(level);
		});
	}

	private static void small(final ServerLevel level, final BlockPos pos, final Direction facing, final HideStage stage) {
		level.setBlock(pos, Hides.FRAME.defaultBlockState().setValue(FrameBlock.FACING, facing).setValue(FrameBlock.STAGE, stage), QUIETLY);
	}

	private static void large(final ServerLevel level, final BlockPos lowerLeft, final Direction facing, final HideStage stage) {
		put(level, lowerLeft, facing, 0b1111, stage, stage, stage, stage);
	}

	/** Lower left, lower right, upper left, upper right. */
	private static void put(final ServerLevel level, final BlockPos lowerLeft, final Direction facing, final int lashed, final HideStage... stages) {
		for (int i = 0; i < 4; i++) {
			BlockPos pos = lowerLeft.relative(facing.getCounterClockWise(), i % 2).above(i / 2);
			level.setBlock(pos, Hides.LARGE_FRAME.defaultBlockState().setValue(LargeFrameBlock.FACING, facing).setValue(LargeFrameBlock.RIGHT, i % 2 == 1)
				.setValue(LargeFrameBlock.HALF, i > 1 ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER).setValue(LargeFrameBlock.LASHED, (lashed >> i & 1) == 1)
				.setValue(LargeFrameBlock.STAGE, stages[i]), QUIETLY);
		}
	}

	private static void posts(final ServerLevel level, final BlockPos lowerLeft) {
		for (BlockPos pos : List.of(lowerLeft, lowerLeft.west(), lowerLeft.above(), lowerLeft.west().above())) {
			level.setBlock(pos, YoungTrees.POLES.defaultBlockState(), QUIETLY);
		}
	}

	private static void hanging(final ServerLevel level, final BlockPos lower, final HangingBlock kind, final boolean open) {
		BlockState state = kind.defaultBlockState().setValue(HangingBlock.OPEN, open);
		level.setBlock(lower, state.setValue(HangingBlock.HALF, DoubleBlockHalf.LOWER), QUIETLY);
		level.setBlock(lower.above(), state, QUIETLY);
	}

	private static void shot(final ClientGameTestContext context, final TestSingleplayerContext world, final String name, final double x, final double eyes, final double z,
		final int yaw, final int pitch, final int fov, final int width, final int height) {
		world.getServer().runCommand("gamemode spectator @a");
		world.getServer().runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %d %d", x, GROUND + eyes - 1.62, z, yaw, pitch));
		context.runOnClient(client -> {
			client.options.fov().set(fov);
			client.options.vignette().set(false);
		});
		context.waitTicks(40);
		world.getConnection().waitForChunksRender();
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(width, height));
	}
}
