package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.plants.Plants;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import dev.trashpanda.fromashes.youngtrees.FelledTrunkBlock;
import dev.trashpanda.fromashes.youngtrees.LeaningTreeBlockEntity;
import dev.trashpanda.fromashes.youngtrees.Part;
import dev.trashpanda.fromashes.youngtrees.PoleBlock;
import dev.trashpanda.fromashes.youngtrees.Strain;
import dev.trashpanda.fromashes.youngtrees.Trim;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import dev.trashpanda.fromashes.youngtrees.YoungTrunkBlock;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Felling a young tree, step by step. ASHES_SCREENSHOTS=YoungTreeScreenshots, and ASHES_SCENES names some, such as "notches,fall". */
public class YoungTreeScreenshots implements FabricClientGameTest {
	private static final List<String> WANTED = Arrays.stream(System.getenv().getOrDefault("ASHES_SCENES", "").split(",")).filter(name -> !name.isBlank()).toList();
	private static final int FLOOR = -60;
	private static final YoungTree[] WOODS = {YoungTree.OAK, YoungTree.BIRCH, YoungTree.SPRUCE, YoungTree.WILLOW, YoungTree.HAZEL, YoungTree.MAPLE, YoungTree.DATE};

	private ClientGameTestContext context;
	private TestSingleplayerContext world;

	private void scene(final String name, final Runnable scene) {
		if (WANTED.isEmpty() || WANTED.contains(name)) {
			this.world.getServer().runCommand("time set 438000");
			this.build(level -> {
				// Twice, because snow stays behind when something is taken out of it. The fill command does not tell the player's game about that.
				for (int time = 0; time < 2; time++) {
					for (BlockPos pos : BlockPos.betweenClosed(at(-14, -10), at(14, 16).above(12))) {
						level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
					}
				}
			});
			this.world.getServer().runCommand("fill -14 -61 -10 14 -61 16 grass_block");
			// A leaning tree that is taken apart falls again.
			this.world.getServer().runCommand("kill @e[type=from-ashes:falling_young_tree]");
			this.world.getServer().runCommand("kill @e[type=item]");
			scene.run();
		}
	}

	private void build(final Consumer<ServerLevel> work) {
		this.world.getServer().runOnServer(minecraft -> work.accept(minecraft.overworld()));
	}

	/** Where the eyes are, and where they look. */
	private void shot(final String name, final double x, final double y, final double z, final double yaw, final double pitch) {
		this.look(x, y, z, yaw, pitch);
		this.context.waitTicks(20);
		this.world.getConnection().waitForChunksRender();
		TreeScreenshots.shot(this.context, "young_" + name);
	}

	private void look(final double x, final double y, final double z, final double yaw, final double pitch) {
		this.world.getServer().runCommand("tp @a[name=!helper] %s %s %s %s %s".formatted(x, y - 1.62, z, yaw, pitch));
	}

	private static BlockPos at(final int x, final int z) {
		return new BlockPos(x, FLOOR, z);
	}

	private static void stand(final ServerLevel level, final BlockPos foot, final YoungTree kind, final int height, final Strain strain) {
		for (int tries = 0; tries < 100; tries++) {
			YoungTrees.place(level, foot, kind, level.getRandom(), false);
			if (level.getBlockState(foot.above(height - 1)).is(YoungTrees.TRUNK) && !level.getBlockState(foot.above(height)).is(YoungTrees.TRUNK)) {
				break;
			}

			for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-2, 0, -2), foot.offset(2, 7, 2))) {
				BlockState state = level.getBlockState(pos);
				if (state.is(kind.leaves()) || state.is(YoungTrees.TRUNK)) {
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				}
			}
		}

		level.setBlockAndUpdate(foot, level.getBlockState(foot).setValue(YoungTrunkBlock.STRAIN, strain));
	}

	private static void stump(final ServerLevel level, final BlockPos pos, final YoungTree kind) {
		level.setBlockAndUpdate(pos, YoungTrees.TRUNK.defaultBlockState().setValue(YoungTrunkBlock.KIND, kind).setValue(YoungTrunkBlock.PART, Part.STUMP).setValue(YoungTrunkBlock.STRAIN, Strain.THIN));
	}

	private static void lay(final ServerLevel level, final BlockPos stump, final YoungTree kind, final Direction to, final Trim... pieces) {
		stump(level, stump, kind);
		for (int i = 0; i < pieces.length; i++) {
			level.setBlock(stump.relative(to, i + 1), YoungTrees.FELLED.defaultBlockState().setValue(FelledTrunkBlock.KIND, kind).setValue(FelledTrunkBlock.FACING, to).setValue(FelledTrunkBlock.TRIM, pieces[i])
				.setValue(FelledTrunkBlock.PART, i == pieces.length - 1 ? Part.TOP : i == 0 ? Part.FOOT : Part.STEM), Block.UPDATE_ALL);
		}
	}

	private static Trim[] all(final Trim trim, final int length) {
		Trim[] pieces = new Trim[length];
		Arrays.fill(pieces, trim);
		return pieces;
	}

	/** Somebody pushes it who is not in the picture. */
	private void push(final BlockPos foot, final Direction to) {
		this.build(level -> {
			ServerPlayer player = helper(level);
			player.setYRot(to.toYRot());
			AttackBlockCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, foot, Direction.UP);
		});
	}

	/** One stroke on a tree that leans in this row, with an axe on its lowest branches or by hand on its foot. */
	private void work(final BlockPos stump, final boolean byHand) {
		this.build(level -> {
			ServerPlayer player = helper(level);
			for (BlockPos at : BlockPos.betweenClosed(stump, stump.offset(0, 4, 6))) {
				if (level.getBlockEntity(at) instanceof LeaningTreeBlockEntity block && block.getRenderData() instanceof LeaningTreeBlockEntity.Shown shown) {
					boolean branches = false;
					for (int i = 0; i < shown.tree().pieces().size(); i++) {
						branches |= (shown.pieces() & 1 << i) != 0 && shown.tree().pieces().get(i).trim() == Trim.BRANCHES;
					}

					if (byHand || branches) {
						player.setItemInHand(InteractionHand.MAIN_HAND, byHand ? ItemStack.EMPTY : ToolItems.AXE.assemble(axe(level)));
						AttackBlockCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, at.immutable(), Direction.UP);
						player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
						return;
					}
				}
			}
		});
		this.context.waitTicks(25);
	}

	private static ToolParts axe(final ServerLevel level) {
		var materials = level.registryAccess().lookupOrThrow(Materials.REGISTRY);
		return new ToolParts(materials.getOrThrow(Materials.key("basalt")), materials.getOrThrow(Materials.key("wood")), materials.getOrThrow(Materials.key("plant_fibre")));
	}

	/** Of poles, with a thatch roof, two blocks from a tree at 6, 1. */
	private static void hut(final ServerLevel level) {
		for (BlockPos pos : BlockPos.betweenClosed(at(4, 3), at(8, 6).above(2))) {
			boolean wall = pos.getX() == 4 || pos.getX() == 8 || pos.getZ() == 3 || pos.getZ() == 6;
			boolean door = pos.getX() == 4 && pos.getZ() == 5;
			if (pos.getY() == FLOOR + 2) {
				level.setBlockAndUpdate(pos, Plants.THATCH.defaultBlockState());
			} else if (wall && !door) {
				level.setBlockAndUpdate(pos, YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true));
			}
		}
	}

	private static ServerPlayer helper(final ServerLevel level) {
		return level.getServer().getPlayerList().getPlayers().getLast();
	}

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		this.context = context;
		context.getInput().resizeWindow(1280, 720);
		try (var world = context.worldBuilder().create()) {
			this.world = world;
			for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule random_tick_speed 0", "gamerule spawn_mobs false", "gamemode spectator @a", "weather clear")) {
				world.getServer().runCommand(command);
			}

			context.runOnClient(client -> client.options.chatVisibility().set(ChatVisiblity.HIDDEN));
			this.build(level -> {
				ServerPlayer helper = TestPlayers.join(level, "helper");
				helper.setNoGravity(true);
				helper.setPos(0.5, 20.0, 60.5);
			});

			this.scenes();
		}
	}

	private void scenes() {
		this.scene("notches", () -> {
			this.build(level -> {
				Strain[] cuts = {Strain.NONE, Strain.RINGED, Strain.NOTCHED, Strain.THIN};
				for (int i = 0; i < cuts.length; i++) {
					// Only the trunk, so that they can stand close together.
					for (int y = 0; y < 3; y++) {
						level.setBlock(at(3 - i, 0).above(y), YoungTrees.TRUNK.defaultBlockState().setValue(YoungTrunkBlock.PART, y == 0 ? Part.FOOT : Part.STEM)
							.setValue(YoungTrunkBlock.STRAIN, y == 0 ? cuts[i] : Strain.NONE), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
					}
				}

				stump(level, at(-1, 0), YoungTree.OAK);
				level.setBlockAndUpdate(at(4, 0), Blocks.OAK_LOG.defaultBlockState());
				level.setBlockAndUpdate(at(-2, 0), YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true));
				level.setBlockAndUpdate(at(-3, 0), Blocks.CAMPFIRE.defaultBlockState());
			});
			this.shot("notches", 1.0, FLOOR + 1.5, -2.6, 0, 20);
			this.shot("notches_near", 2.0, FLOOR + 0.9, -0.8, 0, 22);
			this.shot("notches_near_2", 0.3, FLOOR + 0.9, -0.8, 0, 22);
		});
		this.scene("notches_birch", () -> {
			this.build(level -> {
				YoungTree[] kinds = {YoungTree.BIRCH, YoungTree.SPRUCE, YoungTree.WILLOW, YoungTree.MAPLE};
				for (int i = 0; i < kinds.length; i++) {
					stand(level, at(6 - 4 * i, 0), kinds[i], kinds[i] == YoungTree.WILLOW ? 3 : 4, Strain.NOTCHED);
					stump(level, at(6 - 4 * i, -2), kinds[i]);
				}
			});
			this.shot("notches_woods", 0.5, FLOOR + 1.8, -5.5, 0, 12);
		});
		this.scene("fall", () -> {
			for (YoungTree kind : new YoungTree[]{YoungTree.OAK, YoungTree.SPRUCE}) {
				this.build(level -> {
					for (BlockPos pos : BlockPos.betweenClosed(at(-9, -4), at(9, 9).above(8))) {
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
					}

					stand(level, at(3, 0), kind, 4, Strain.THIN);
				});
				this.look(0.5, FLOOR + 2.2, -6.5, 0, 6);
				this.context.waitTicks(30);
				this.push(at(3, 0), Direction.WEST);
				for (int frame = 0; frame < 10; frame++) {
					TreeScreenshots.shot(this.context, "young_fall_" + kind.getSerializedName() + "_" + frame);
					this.context.waitTicks(3);
				}
			}
		});
		this.scene("bend", () -> {
			this.build(level -> stand(level, at(0, 0), YoungTree.OAK, 4, Strain.NONE));
			this.look(0.5, FLOOR + 2.2, -5.5, 0, 0);
			this.context.waitTicks(30);
			this.push(at(0, 0), Direction.WEST);
			for (int frame = 0; frame < 6; frame++) {
				TreeScreenshots.shot(this.context, "young_bend_" + frame);
				this.context.waitTicks(2);
			}
		});
		this.scene("steps", () -> {
			this.build(level -> {
				lay(level, at(4, 6), YoungTree.OAK, Direction.WEST, all(Trim.BRANCHES, 4));
				lay(level, at(4, 4), YoungTree.OAK, Direction.WEST, Trim.BARE, Trim.BARE, Trim.BRANCHES, Trim.BRANCHES);
				lay(level, at(4, 2), YoungTree.OAK, Direction.WEST, all(Trim.BARE, 4));
				lay(level, at(4, 1), YoungTree.OAK, Direction.WEST, Trim.PEELED, Trim.PEELED, Trim.PEELED, Trim.BARE);
				lay(level, at(4, 0), YoungTree.OAK, Direction.WEST, Trim.BARE_CUT, Trim.BARE, Trim.PEELED_CUT, Trim.BARE);
				level.setBlockAndUpdate(at(-3, 1), Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
				level.setBlockAndUpdate(at(-3, 3), Blocks.CAMPFIRE.defaultBlockState());
				level.setBlockAndUpdate(at(-2, 0), YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true));
				stand(level, at(-4, 6), YoungTree.OAK, 4, Strain.NONE);
			});
			this.shot("steps", 1.0, FLOOR + 3.4, -3.6, 0, 32);
			this.shot("steps_near", 2.2, FLOOR + 1.5, -1.2, 0, 36);
			this.shot("steps_eyes", 0.5, FLOOR + 1.62, 3.0, 0, 18);
		});
		this.scene("woods", () -> {
			Consumer<ServerLevel> lie = level -> {
				for (int i = 0; i < WOODS.length; i++) {
					int length = WOODS[i] == YoungTree.HAZEL ? 2 : WOODS[i] == YoungTree.OAK || WOODS[i] == YoungTree.SPRUCE ? 4 : 3;
					lay(level, at(8 - 3 * i, 0), WOODS[i], Direction.SOUTH, all(Trim.BRANCHES, length));
					lay(level, at(8 - 3 * i, 7), WOODS[i], Direction.SOUTH, Trim.BARE, Trim.PEELED, Trim.BARE);
				}
			};
			this.build(lie);
			this.shot("woods", -0.5, FLOOR + 4.0, -5.0, 0, 28);
			this.shot("woods_left", 5.5, FLOOR + 1.9, -2.2, 0, 22);
			this.shot("woods_right", -3.5, FLOOR + 1.9, -2.2, 0, 22);
			for (String[] season : new String[][]{{"autumn", "726000"}, {"winter", "1014000"}}) {
				this.world.getServer().runCommand("time set " + season[1]);
				this.context.waitTicks(60);
				this.shot("woods_" + season[0], -0.5, FLOOR + 4.0, -5.0, 0, 28);
			}

			this.shot("woods_winter_near", 5.5, FLOOR + 1.9, -2.2, 0, 22);
			this.build(level -> {
				for (BlockPos pos : BlockPos.betweenClosed(at(-14, -8), at(14, 16))) {
					level.setBlock(pos, Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				}

				lie.accept(level);
			});
			this.shot("woods_snow", 5.5, FLOOR + 1.9, -2.2, 0, 22);
		});
		this.scene("places", () -> {
			this.build(level -> {
				// Up a step, against a wall, and into the water.
				for (BlockPos pos : BlockPos.betweenClosed(at(6, 2), at(10, 8))) {
					level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
				}

				for (BlockPos pos : BlockPos.betweenClosed(at(-2, 3), at(2, 3).above(2))) {
					level.setBlockAndUpdate(pos, Blocks.COBBLESTONE.defaultBlockState());
				}

				level.setBlockAndUpdate(at(2, 1), Blocks.TORCH.defaultBlockState());
				for (BlockPos pos : BlockPos.betweenClosed(at(-11, 2).below(), at(-6, 8).below())) {
					level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
				}

				stand(level, at(8, 1), YoungTree.OAK, 4, Strain.THIN);
				stand(level, at(0, 1), YoungTree.OAK, 4, Strain.THIN);
				stand(level, at(-8, 1), YoungTree.OAK, 4, Strain.THIN);
			});
			for (int x : new int[]{8, 0, -8}) {
				this.push(at(x, 1), Direction.SOUTH);
				// The arm needs a moment.
				this.context.waitTicks(13);
			}

			this.context.waitTicks(40);
			this.shot("slope", 12.5, FLOOR + 3.6, -1.5, 45, 22);
			this.shot("wall", 0.5, FLOOR + 3.2, -3.5, 0, 24);
			this.shot("water", -12.0, FLOOR + 3.6, -1.0, -40, 24);
		});
		this.scene("roof", () -> {
			this.build(level -> {
				// A small hut of poles with a thatch roof, and a wall of poles that is too high.
				for (BlockPos pos : BlockPos.betweenClosed(at(4, 3), at(8, 6).above(2))) {
					boolean wall = pos.getX() == 4 || pos.getX() == 8 || pos.getZ() == 3 || pos.getZ() == 6;
					boolean door = pos.getX() == 4 && pos.getZ() == 5;
					if (pos.getY() == FLOOR + 2) {
						level.setBlockAndUpdate(pos, Plants.THATCH.defaultBlockState());
					} else if (wall && !door) {
						level.setBlockAndUpdate(pos, YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true));
					}
				}

				for (BlockPos pos : BlockPos.betweenClosed(at(-7, 3), at(-3, 3).above(3))) {
					level.setBlockAndUpdate(pos, YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true));
				}

				stand(level, at(6, 0), YoungTree.OAK, 4, Strain.THIN);
				stand(level, at(-5, 0), YoungTree.OAK, 4, Strain.THIN);
			});
			this.shot("roof_before", 11.5, FLOOR + 4.2, -2.5, 45, 22);
			this.push(at(6, 0), Direction.SOUTH);
			for (int frame = 0; frame < 6; frame++) {
				TreeScreenshots.shot(this.context, "young_roof_fall_" + frame);
				this.context.waitTicks(4);
			}

			this.push(at(-5, 0), Direction.SOUTH);
			this.context.waitTicks(40);
			this.shot("roof", 11.5, FLOOR + 4.2, -2.5, 45, 22);
			this.shot("roof_above", 6.5, FLOOR + 5.5, -1.0, 0, 42);
			this.shot("wall_strong", -1.5, FLOOR + 3.0, -2.5, 45, 22);
		});
		this.scene("leaning", () -> {
			this.build(level -> {
				// A wall of poles that is too high, a low wall of stone, a rail of poles, and an edge.
				for (BlockPos pos : BlockPos.betweenClosed(at(8, 3), at(12, 3).above(3))) {
					level.setBlockAndUpdate(pos, YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true));
				}

				for (int x = 2; x <= 6; x++) {
					level.setBlockAndUpdate(at(x, 2), Blocks.COBBLESTONE.defaultBlockState());
				}

				for (int x = -4; x <= 0; x++) {
					level.setBlockAndUpdate(at(x, 2), YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true));
				}

				for (BlockPos pos : BlockPos.betweenClosed(at(-13, -4), at(-7, 2).above(2))) {
					level.setBlockAndUpdate(pos, (pos.getY() == FLOOR + 2 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState());
				}

				stand(level, at(10, 0), YoungTree.OAK, 4, Strain.THIN);
				stand(level, at(4, 0), YoungTree.OAK, 4, Strain.THIN);
				stand(level, at(-2, 0), YoungTree.BIRCH, 4, Strain.THIN);
				stand(level, at(-10, 0).above(3), YoungTree.OAK, 4, Strain.THIN);
			});
			for (int x : new int[]{10, 4, -2, -10}) {
				this.push(x == -10 ? at(x, 0).above(3) : at(x, 0), Direction.SOUTH);
				this.context.waitTicks(13);
			}

			this.context.waitTicks(40);
			this.shot("lean_wall", 14.0, FLOOR + 1.62, 1.0, 80, 0);
			this.shot("lean_wall_front", 7.0, FLOOR + 1.62, -2.5, -45, 2);
			this.shot("crack_wall", 8.0, FLOOR + 1.62, 2.0, 88, 6);
			this.shot("crack_wall_front", 1.5, FLOOR + 1.62, -1.5, -40, 12);
			this.shot("crack_near", 5.5, FLOOR + 1.9, 0.9, 52, 24);
			this.shot("crack_rail", 2.0, FLOOR + 1.62, 2.0, 88, 6);
			this.shot("crack_rail_near", -0.6, FLOOR + 2.4, 2.2, 88, 20);
			this.shot("crack_ledge", -4.5, FLOOR + 3.0, 4.5, 105, 8);
		});
		this.scene("thin", () -> {
			this.build(level -> {
				for (int high = 1; high <= 3; high++) {
					int middle = 15 - 6 * high;
					for (BlockPos pos : BlockPos.betweenClosed(at(middle - 1, 2), at(middle + 1, 2).above(high - 1))) {
						level.setBlockAndUpdate(pos, YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true));
					}

					stand(level, at(middle, 0), YoungTree.OAK, 4, Strain.THIN);
				}
			});
			for (int high = 1; high <= 3; high++) {
				this.push(at(15 - 6 * high, 0), Direction.SOUTH);
				this.context.waitTicks(13);
			}

			this.context.waitTicks(40);
			for (int high = 1; high <= 3; high++) {
				int middle = 15 - 6 * high;
				this.shot("thin_side_" + high, middle + 4.6, FLOOR + 1.62, 2.5, 90, 4);
				this.shot("thin_eyes_" + high, middle + 2.8, FLOOR + 1.62, -1.2, 40, 2);
			}

			for (int stroke = 0; stroke < 8; stroke++) {
				this.work(at(9, 0), false);
			}

			for (int stroke = 0; stroke < 8; stroke++) {
				this.work(at(3, 0), false);
			}

			this.world.getServer().runCommand("kill @e[type=item]");
			this.shot("thin_bare_1", 12.0, FLOOR + 1.3, 2.5, 90, 6);
			this.shot("thin_bare_2", 6.5, FLOOR + 1.8, 2.5, 90, 2);
		});
		this.scene("shapes", () -> {
			BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
			BlockState dirt = Blocks.DIRT.defaultBlockState();
			// Every strip is raised land of its own, with a tree that falls to the south.
			int[][] lands = {
				{5, 5, 5, 0, 0, 0, 0, 0, 0},
				{5, 4, 3, 2, 1, 0, 0, 0, 0},
				{1, 1, 2, 3, 4, 5, 5, 5, 5},
				{1, 1, 2, 3, 2, 1, 0, 0, 0},
				{3, 3, 1, 1, 3, 3, 3, 3, 3},
				{3, 0, 0, 0, 0, 0, 0, 0, 0}
			};
			this.build(level -> {
				for (int i = 0; i < lands.length; i++) {
					for (int side = -1; side <= 1; side++) {
						for (int z = -3; z < lands[i].length; z++) {
							int high = lands[i][Math.max(0, z)];
							for (int y = 0; y < high; y++) {
								level.setBlock(at(12 - 5 * i + side, z).above(y), y == high - 1 ? grass : dirt, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
							}
						}
					}

					stand(level, at(12 - 5 * i, 0).above(lands[i][0]), i % 2 == 0 ? YoungTree.OAK : YoungTree.BIRCH, 4, Strain.THIN);
				}
			});
			for (int i = 0; i < lands.length; i++) {
				this.push(at(12 - 5 * i, 0).above(lands[i][0]), Direction.SOUTH);
				this.context.waitTicks(13);
			}

			this.context.waitTicks(40);
			String[] names = {"cliff", "downhill", "uphill", "hilltop", "ditch", "edge"};
			for (int i = 0; i < lands.length; i++) {
				int x = 12 - 5 * i;
				// The others would stand in the way.
				int others = i;
				this.build(level -> {
					for (int j = 0; j < others; j++) {
						for (BlockPos pos : BlockPos.betweenClosed(at(10 - 5 * j, -4), at(14 - 5 * j, 10).above(9))) {
							level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
						}
					}
				});
				this.world.getServer().runCommand("kill @e[type=from-ashes:falling_young_tree]");
				double middle = FLOOR + Math.max(1.0, (lands[i][0] + lands[i][4]) / 2.0) + 0.5;
				this.shot("shape_" + names[i] + "_side", x + 6.5, middle + 0.5, 2.8, 90, 4);
				this.shot("shape_" + names[i] + "_eyes", x + 3.6, FLOOR + 1.62 + lands[i][0], -2.2, 38, 12);
				this.shot("shape_" + names[i] + "_front", x + 4.6, middle + 0.9, 7.2, 138, 6);
			}
		});
		this.scene("chips", () -> {
			this.build(level -> {
				stump(level, at(0, 2), YoungTree.OAK);
				ServerPlayer player = helper(level);
				ItemStack chips = new ItemStack(YoungTrees.WOOD_CHIPS, 3);
				player.setPos(2.5, FLOOR, 0.5);
				player.setItemInHand(InteractionHand.MAIN_HAND, chips);
				player.gameMode.useItemOn(player, level, chips, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(at(2, 2)), Direction.UP, at(2, 2).below(), false));
				player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				player.setPos(0.5, 20.0, 60.5);
				ServerPlayer viewer = level.getServer().getPlayerList().getPlayers().getFirst();
				viewer.getInventory().clearContent();
				int slot = 9;
				for (ItemStack stack : List.of(new ItemStack(YoungTrees.WOOD_CHIPS, 2), new ItemStack(YoungTree.OAK.bark(), 3), new ItemStack(YoungTree.BIRCH.bark()), new ItemStack(Items.STICK, 11), new ItemStack(YoungTrees.POLE, 4))) {
					viewer.getInventory().setItem(slot++, stack);
				}
			});
			this.shot("chips_ground", 1.4, FLOOR + 1.62, 0.9, 6, 44);
			this.world.getServer().runCommand("gamemode survival @a[gamemode=spectator]");
			this.context.waitTicks(10);
			this.context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			this.context.waitTicks(10);
			TreeScreenshots.shot(this.context, "young_chips_inventory");
			this.context.setScreen(() -> null);
			this.world.getServer().runCommand("gamemode spectator @a[gamemode=survival,name=!helper]");
		});
		this.scene("worked", () -> {
			this.build(level -> {
				for (BlockPos pos : BlockPos.betweenClosed(at(4, 3), at(8, 3).above(3))) {
					level.setBlockAndUpdate(pos, YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true));
				}

				for (int x = -6; x <= -2; x++) {
					level.setBlockAndUpdate(at(x, 2), Blocks.COBBLESTONE.defaultBlockState());
				}

				stand(level, at(6, 0), YoungTree.OAK, 4, Strain.THIN);
				stand(level, at(-4, 0), YoungTree.OAK, 4, Strain.THIN);
			});
			for (int x : new int[]{6, -4}) {
				this.push(at(x, 0), Direction.SOUTH);
				this.context.waitTicks(13);
			}

			this.context.waitTicks(40);
			// The one on the wall is half done and its foot is peeled. The one over the stones has no branches any more.
			for (int stroke = 0; stroke < 7; stroke++) {
				this.work(at(6, 0), stroke > 3);
			}

			for (int stroke = 0; stroke < 8; stroke++) {
				this.work(at(-4, 0), false);
			}

			this.world.getServer().runCommand("kill @e[type=item]");
			this.shot("worked_wall", 10.0, FLOOR + 1.62, 1.0, 80, 0);
			this.shot("worked_wall_near", 8.2, FLOOR + 1.62, 0.8, 70, 8);
			this.shot("worked_crack", 0.0, FLOOR + 1.62, 2.0, 88, 6);
			this.shot("worked_crack_near", -2.3, FLOOR + 2.1, 1.7, 80, 22);
			this.shot("worked_crack_low", -2.2, FLOOR + 0.9, 1.6, 78, -4);
		});
		this.scene("lean_fall", () -> {
			this.build(level -> {
				hut(level);
				stand(level, at(6, 1), YoungTree.OAK, 4, Strain.THIN);
			});
			this.look(11.5, FLOOR + 4.2, -1.0, 48, 14);
			this.context.waitTicks(30);
			this.push(at(6, 1), Direction.SOUTH);
			for (int frame = 0; frame < 12; frame++) {
				TreeScreenshots.shot(this.context, "young_lean_fall_" + String.format("%02d", frame));
				this.context.waitTicks(3);
			}

			this.context.waitTicks(20);
			this.shot("crack_roof", 11.5, FLOOR + 4.2, -1.0, 48, 14);
			this.shot("crack_roof_eyes", 9.0, FLOOR + 1.62, -1.0, 38, -8);
			this.shot("crack_roof_near", 7.9, FLOOR + 3.9, 1.6, 38, 38);
		});
		this.scene("worn", () -> {
			this.build(level -> {
				stand(level, at(0, 2), YoungTree.OAK, 4, Strain.NOTCHED);
				ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
				ItemStack shard = ToolItems.SHARD.of(level.registryAccess().lookupOrThrow(Materials.REGISTRY).getOrThrow(Materials.key("flint")), 3);
				for (int i = 0; i < 40; i++) {
					CuttingTools.stroke(shard, helper(level), false);
				}

				player.getInventory().setItem(0, shard);
			});
			this.world.getServer().runCommand("gamemode adventure @a[gamemode=spectator]");
			Screenshots.showHud(this.context, true);
			this.shot("worn", 0.5, FLOOR + 1.62, -0.5, 0, 25);
			Screenshots.showHud(this.context, false);
			this.world.getServer().runCommand("gamemode spectator @a[gamemode=adventure]");
		});
	}
}
