package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.thirst.Thirst;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import dev.trashpanda.fromashes.thoughts.Thoughts;
import dev.trashpanda.fromashes.warmth.Warmth;
import dev.trashpanda.fromashes.whetstone.Whetstones;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The first day of a new player in a normal world, step by step, to see that every thought comes when it should: not before its moment, and soon after.
 * What came when is written to the log, and anything missing fails the test at the end.
 */
public class FirstDayScreenshots implements FabricClientGameTest {
	private static final int LOOKS = 400;
	/** Two thoughts have 12 seconds between them, and more than one can come first. */
	private static final int PATIENCE = 1_750;

	private final List<String> problems = new ArrayList<>();
	private ClientGameTestContext context;
	private TestSingleplayerContext world;

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		this.context = context;
		context.getInput().resizeWindow(1280, 720);
		Screenshots.showHud(context, true);
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			this.world = world;
			for (String rule : List.of("send_command_feedback false", "advance_time false", "advance_weather false", "spawn_mobs false")) {
				world.getServer().runCommand("gamerule " + rule);
			}

			world.getServer().runCommand("gamemode survival @a");
			world.getServer().runCommand("time set 3000");
			this.morning();
			this.boulder();
			this.fire();
			this.animals();
			this.body();
			this.night();
			this.death();
		}

		Screenshots.showHud(context, false);
		if (!this.problems.isEmpty()) {
			throw new AssertionError(String.join("; ", this.problems));
		}
	}

	private void morning() {
		this.expect("start", () -> { });
		this.expect("tree", () -> this.goTo(state -> state.is(BlockTags.LOGS), 4, 0.5));
		this.expect("twigs", () -> this.goTo(state -> state.is(BlockTags.LEAVES), 4, 0.5));
		this.expect("grass", () -> this.goTo(state -> state.is(Blocks.SHORT_GRASS), 2, 0.4));
		this.pick("tough_stone", Rock.GRANITE, Rock.BASALT);
		this.expect("soft_stone", () -> this.give("from-ashes:limestone_chunk"));
		this.expect("flint", () -> this.give("from-ashes:flint_chunk"));
		this.expect("shard", () -> this.give("from-ashes:rock_shard"));
		this.expect("fibre", () -> this.give("from-ashes:plant_fibre 6"));
		this.expect("cord", () -> this.give("from-ashes:cord 2"));
	}

	private void pick(final String thought, final Rock... rocks) {
		this.expect(thought, () -> {
			try {
				this.goTo(state -> state.is(GeologyBlocks.loose(rocks[0])) || state.is(GeologyBlocks.loose(rocks[1])), 2, 0.1);
				this.use();
			} catch (AssertionError none) {
				this.log("no loose " + rocks[0] + " near, given instead");
				this.give("from-ashes:granite_chunk");
			}
		});
	}

	private void boulder() {
		this.expect("boulder", () -> this.goTo(state -> state.is(Whetstones.FLAT_BOULDER), 2, 0.3));
		this.shot("boulder_dry");
		this.empty();
		// The lake would keep it wet, so on dry land beside a dry one.
		this.goTo(state -> state.is(Blocks.GRASS_BLOCK), 3, 0.9);
		this.server(player -> {
			BlockPos middle = player.blockPosition().relative(player.getDirection(), 2);
			Direction side = player.getDirection().getClockWise();
			for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-3, 0, -3), middle.offset(3, 2, 3))) {
				if (!pos.equals(player.blockPosition()) && !pos.equals(player.blockPosition().above())) {
					player.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
				}
			}

			for (BlockPos pos : List.of(middle, middle.relative(side))) {
				player.level().setBlockAndUpdate(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState());
				player.level().setBlockAndUpdate(pos, Whetstones.FLAT_BOULDER.defaultBlockState());
			}

			this.face(player, Vec3.atCenterOf(middle).add(0.0, -0.1, 0.0));
		});
		this.context.waitTicks(20);
		this.empty();
		this.use();
		this.shot("boulder_says_dry");
		this.server(player -> player.setItemInHand(InteractionHand.MAIN_HAND, Drinking.bowlOf(WaterQuality.FRESH)));
		this.context.waitTicks(5);
		this.use();
		this.context.waitTicks(20);
		this.server(player -> this.check(player.level().getBlockState(player.blockPosition().relative(player.getDirection(), 2)).is(Whetstones.WHETSTONE), "pouring did not wet it"));
		this.shot("boulder_wet_beside_dry");
		this.empty();
		this.expect("tool_head", () -> this.give("from-ashes:celt_head"));
		this.expect("running_water", () -> this.goTo(state -> state.is(Blocks.WATER), 3, 0.8, WaterQuality.FRESH));
	}

	private void fire() {
		this.expect("axe", () -> this.give("from-ashes:axe"));
		this.expect("planks", () -> this.give("oak_planks 4"));
		this.goTo(state -> state.is(Blocks.GRASS_BLOCK), 3, 0.9);
		this.empty();
		this.expect("campfire", () -> {
			this.give("campfire");
			this.context.waitTicks(5);
			this.use();
		});
		this.expect("hand_drill", () -> this.give("from-ashes:hand_drill"));
		this.empty();
		this.expect("fire", () -> this.server(player -> {
			BlockPos fire = near(player, Blocks.CAMPFIRE).orElseThrow();
			this.face(player, Vec3.atCenterOf(fire).add(0.0, -0.2, 0.0));
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Fires.LIT_TORCH));
			// As the drill does it, without waiting for luck.
			player.level().setBlockAndUpdate(fire, player.level().getBlockState(fire).setValue(CampfireBlock.LIT, true));
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		}));
		this.use();
		this.shot("words_fire_first");
		this.expect("dying_fire", () -> { });
		this.shot("dying_fire");
		for (String logs : List.of("1", "2")) {
			this.give("oak_log " + logs);
			this.context.waitTicks(5);
			for (int i = 0; i < Integer.parseInt(logs); i++) {
				this.use();
			}

			this.empty();
			this.use();
			this.shot("words_fire_" + logs + "_more_logs");
		}
	}

	private void animals() {
		this.goTo(state -> state.is(Blocks.GRASS_BLOCK), 3, 1.0);
		this.empty();
		this.expect("prey", () -> {
			this.server(player -> {
				BlockPos at = player.blockPosition().relative(player.getDirection(), 2);
				Mob cow = EntityTypes.COW.spawn(player.level(), at, EntitySpawnReason.COMMAND);
				cow.setNoAi(true);
				cow.setHealth(1.0F);
				this.face(player, cow.position().add(0.0, 0.8, 0.0));
			});
		});
		this.shot("prey");
		this.expect("kill", () -> this.context.getInput().pressKey(options -> options.keyAttack));
		this.expect("raw_meat", () -> this.give("beef 3"));
		this.give("from-ashes:dried_meat 2");
		this.give("apple 2");
		this.context.waitTicks(30);
		this.context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		this.context.waitTicks(5);
		for (int slot = 0; slot < 3; slot++) {
			int column = slot;
			var scale = this.context.computeOnClient(client -> new double[]{client.getWindow().getGuiScale(), client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight()});
			this.context.getInput().setCursorPos(((scale[1] - 176) / 2 + 16 + 18 * column) * scale[0], ((scale[2] - 166) / 2 + 150) * scale[0]);
			this.context.waitTicks(5);
			this.shot("words_food_" + slot);
		}

		this.context.setScreen(() -> null);
	}

	private void body() {
		this.expect("thirsty", () -> this.server(player -> Thirst.set(player, 9.0F)));
		this.expect("hungry", () -> this.server(player -> player.getFoodData().setFoodLevel(7)));
		this.server(player -> {
			player.getFoodData().setFoodLevel(18);
			Thirst.set(player, 18.0F);
		});
		this.expect("chilly", () -> {
			this.world.getServer().runCommand("time set 15000");
			this.server(player -> Warmth.set(player, -0.35F, 0.6F));
		});
	}

	private void night() {
		// Both came up when it got dark. Only one of them is new.
		this.expect("dark", () -> { });
		this.expect("first_bed", () -> { });
		this.goTo(state -> state.is(Blocks.GRASS_BLOCK), 3, 0.9);
		this.empty();
		this.expect("leaf_bed", () -> this.give("from-ashes:leaf_bed"));
		this.world.getServer().runCommand("time set 5000");
		this.context.waitTicks(20);
		this.server(player -> {
			for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-4, 0, -4), player.blockPosition().offset(4, 2, 4))) {
				player.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			}

			for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-4, -1, -4), player.blockPosition().offset(4, -1, 4))) {
				player.level().setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
			}

			// The cow from before may lie where the bed goes.
			player.level().getEntities(player, player.getBoundingBox().inflate(6.0)).forEach(Entity::discard);
			this.face(player, Vec3.atBottomCenterOf(player.blockPosition().relative(player.getDirection(), 2)));
		});
		this.context.waitTicks(10);
		this.use();
		this.context.waitTicks(20);
		this.shot("leaf_bed");
		this.server(player -> {
			BlockPos bed = player.blockPosition().relative(player.getDirection(), 2);
			this.check(player.level().getBlockState(bed).is(Hides.LEAF_BED), "the bed was not laid");
			player.setHealth(10.0F);
		});
		this.world.getServer().runCommand("gamerule advance_time true");
		this.world.getServer().runCommand("time set 15000");
		this.context.waitTicks(20);
		this.expect("slept", () -> {
			this.use();
			this.context.waitTicks(15);
			this.server(player -> this.check(player.isSleeping(), "not asleep"));
			this.shot("leaf_bed_asleep");
			this.context.waitTicks(150);
		});
		this.server(player -> {
			this.check(!player.isSleeping() && !player.level().isDarkOutside(), "it is not morning");
			this.check(near(player, Hides.LEAF_BED).isEmpty(), "the bed is still there");
			this.log("after a night on leaves: warmth " + Warmth.of(player));
		});
		this.shot("leaf_bed_morning");
	}

	private void death() {
		// Without anything on you there is no reason to go back.
		this.give("from-ashes:rock_shard");
		this.context.waitTicks(5);
		this.server(player -> {
			ServerLevel level = player.level();
			BlockPos far = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition().offset(-90, 0, -60));
			player.connection.teleport(far.getX() + 0.5, far.getY(), far.getZ() + 0.5, 0.0F, 0.0F);
		});
		this.context.waitTicks(20);
		this.world.getServer().runCommand("gamerule immediate_respawn true");
		this.world.getServer().runCommand("kill @a");
		this.context.waitTicks(40);
		this.shot("words_body");
	}

	/** Nothing about it before, then it happens, and soon after that comes the thought. */
	private void expect(final String name, final Runnable moment) {
		Identifier id = Ashes.id("thought/" + name);
		boolean early = this.settled(id) || this.world.getServer().computeOnServer(minecraft -> Thoughts.waiting(player(minecraft.getPlayerList().getPlayers())).contains(id));
		moment.run();
		int noticed = -1;
		for (int waited = 0; waited < PATIENCE; waited += 5) {
			boolean settled = this.settled(id);
			boolean waiting = this.world.getServer().computeOnServer(minecraft -> Thoughts.waiting(player(minecraft.getPlayerList().getPlayers())).contains(id));
			if (noticed < 0 && (waiting || settled)) {
				noticed = waited;
			}

			if (settled) {
				boolean thought = this.world.getServer().computeOnServer(minecraft -> Thoughts.memories(player(minecraft.getPlayerList().getPlayers())).contains(id));
				this.log(name + (early ? ": already on their mind" : ": noticed after " + noticed) + ", " + (thought ? "thought after " + waited : "never thought, known already"));
				if (!thought) {
					this.problems.add(name + " was settled in silence");
				}

				return;
			}

			this.context.waitTicks(5);
		}

		this.server(player -> this.log("so far " + Thoughts.memories(player) + ", waiting " + Thoughts.waiting(player) + ", feels " + Warmth.feeling(player)
			+ ", last hurt by " + player.getLastDamageSource() + ", effects " + player.getActiveEffects()));
		this.log(name + ": " + (noticed < 0 ? "never noticed" : "noticed after " + noticed + ", but not thought"));
		this.shot("missing_" + name);
		this.problems.add("no thought about " + name);
	}

	private boolean settled(final Identifier id) {
		return this.world.getServer().computeOnServer(minecraft -> Thoughts.isSettled(player(minecraft.getPlayerList().getPlayers()), id));
	}

	private static ServerPlayer player(final List<ServerPlayer> players) {
		return players.getFirst();
	}

	private static Optional<BlockPos> near(final ServerPlayer player, final Block block) {
		return BlockPos.betweenClosedStream(player.blockPosition().offset(-5, -2, -5), player.blockPosition().offset(5, 2, 5))
			.filter(pos -> player.level().getBlockState(pos).is(block)).map(BlockPos::immutable).findFirst();
	}

	private void server(final Consumer<ServerPlayer> action) {
		this.world.getServer().runOnServer(minecraft -> action.accept(player(minecraft.getPlayerList().getPlayers())));
	}

	private void give(final String item) {
		this.world.getServer().runCommand("give @a " + item);
	}

	private void empty() {
		this.server(player -> player.getInventory().clearContent());
		this.context.waitTicks(5);
	}

	private void use() {
		this.context.getInput().pressKey(options -> options.keyUse);
		this.context.waitTicks(8);
	}

	private void shot(final String name) {
		this.context.takeScreenshot(TestScreenshotOptions.of("day_" + name).disableCounterPrefix());
	}

	private void log(final String line) {
		Ashes.LOGGER.info("[first day] {}", line);
	}

	private void check(final boolean fine, final String problem) {
		if (!fine) {
			this.log(problem);
			this.problems.add(problem);
		}
	}

	private void face(final ServerPlayer player, final Vec3 at) {
		Vec3 way = at.subtract(player.getEyePosition());
		player.connection.teleport(player.getX(), player.getY(), player.getZ(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)),
			(float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
	}

	private void goTo(final Predicate<BlockState> wanted, final int away, final double height) {
		this.goTo(wanted, away, height, null);
	}

	/** Stands a few steps from the nearest block of this kind that can be seen from there, and looks at it. */
	private void goTo(final Predicate<BlockState> wanted, final int away, final double height, final WaterQuality water) {
		boolean found = this.world.getServer().computeOnServer(minecraft -> {
			ServerPlayer player = player(minecraft.getPlayerList().getPlayers());
			ServerLevel level = player.level();
			BlockPos from = player.blockPosition();
			for (int radius = 0; radius < LOOKS; radius++) {
				for (int side = -radius; side <= radius; side++) {
					for (BlockPos column : new BlockPos[]{from.offset(side, 0, radius), from.offset(side, 0, -radius), from.offset(radius, 0, side), from.offset(-radius, 0, side)}) {
						level.getChunk(column);
						BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
						for (int down = 0; down < 6; down++) {
							BlockPos target = top.below(down);
							if (wanted.test(level.getBlockState(target)) && (water == null || WaterQuality.at(level, target, level.getFluidState(target)) == water)
								&& this.stand(player, target, away, height)) {
								return true;
							}
						}
					}
				}
			}

			return false;
		});
		if (!found) {
			throw new AssertionError("nothing to look at");
		}

		this.context.waitTicks(10);
		this.world.getConnection().waitForChunksRender();
	}

	private boolean stand(final ServerPlayer player, final BlockPos target, final int away, final double height) {
		ServerLevel level = player.level();
		Vec3 at = Vec3.atBottomCenterOf(target).add(0.0, height, 0.0);
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			BlockPos stand = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, target.relative(direction, away));
			Vec3 eyes = Vec3.atBottomCenterOf(stand).add(0.0, Player.DEFAULT_EYE_HEIGHT, 0.0);
			if (Math.abs(stand.getY() - target.getY()) > 5 || !level.getFluidState(stand.below()).isEmpty() || !level.getFluidState(stand).isEmpty()
				|| !level.getBlockState(stand).getCollisionShape(level, stand).isEmpty() || !level.getBlockState(stand.above()).getCollisionShape(level, stand.above()).isEmpty()) {
				continue;
			}

			// Two steps away is for things to use, and a ledge above them is out of reach.
			if (away <= 2 && eyes.distanceTo(at) > 4.0) {
				continue;
			}

			// To lay things on: level, within reach and with no water near.
			if (level.getBlockState(target).is(Blocks.GRASS_BLOCK) && (stand.getY() != target.getY() + 1 || !level.getBlockState(target.above()).isAir()
				|| BlockPos.betweenClosedStream(target.offset(-7, -2, -7), target.offset(7, 1, 7)).anyMatch(pos -> !level.getFluidState(pos).isEmpty()))) {
				continue;
			}

			// A little further, so that the ray ends inside the block and not in front of it.
			Vec3 beyond = at.add(at.subtract(eyes).normalize().scale(0.3));
			var hit = level.clip(new ClipContext(eyes, beyond, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
			if (hit.getBlockPos().equals(target)) {
				player.connection.teleport(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0.0F, 0.0F);
				this.face(player, at);
				return true;
			}
		}

		return false;
	}
}
