package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.youngtrees.LeaningTree;
import dev.trashpanda.fromashes.youngtrees.Pose;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Fells young trees all over natural hills and cliffs, checks how each of them lies, and shows some. */
public class YoungTreeNatureScreenshots implements FabricClientGameTest {
	private static final List<String> BIOMES = List.of("windswept_forest", "windswept_hills", "forest", "taiga", "birch_forest", "river", "meadow", "old_growth_pine_taiga");
	private static final int CHUNKS = 3;
	private static final int TRIES = 1500;
	private static final int APART = 16;
	private static final int PICTURES = 9;

	private record Felled(BlockPos foot, Direction to, LeaningTree tree, String wrong, String around) {
		/** The more it hangs and bends, the more there is to see. */
		private double special() {
			return this.wrong != null ? 1000.0 : Math.abs(this.tree.pose().bent()) + Math.abs(this.tree.pose().angle());
		}
	}

	private record Shot(Vec3 eyes, double yaw, double pitch, String name) {
	}

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		FellingCheck.deep = 64;
		context.getInput().resizeWindow(1280, 720);
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "gamemode spectator @a", "time set noon", "weather clear")) {
				world.getServer().runCommand(command);
			}

			List<Shot> shots = new ArrayList<>();
			world.getServer().runOnServer(server -> {
				List<Felled> all = new ArrayList<>();
				for (String biome : BIOMES) {
					this.fell(server.overworld(), biome, all);
				}

				List<Felled> odd = all.stream().filter(felled -> felled.wrong() != null).toList();
				Ashes.LOGGER.info("NATURE {} trees felled, {} lean, {} of those cracked, {} hang, {} odd", this.felled, all.stream().filter(felled -> felled.tree() != null).count(),
					all.stream().filter(felled -> felled.tree() != null && felled.tree().pose().isCracked()).count(), all.stream().filter(felled -> felled.tree() != null && felled.tree().pose().angle(9.0) < -60.0F).count(), odd.size());
				odd.forEach(felled -> Ashes.LOGGER.info("NATURE odd at {} to {}: {} beside {}", felled.foot().toShortString(), felled.to(), felled.wrong(), felled.around()));
				List<Felled> shown = new ArrayList<>(all.stream().filter(felled -> felled.tree() != null).sorted(Comparator.comparingDouble(Felled::special).reversed()).toList());
				// Not only the wildest ones.
				for (int i = 0; i < shown.size() && shots.size() < PICTURES; i += shots.size() < PICTURES / 2 ? 1 : 7) {
					Shot shot = this.see(server.overworld(), shown.get(i), "nature_" + shots.size());
					if (shot != null) {
						Ashes.LOGGER.info("NATURE {} is at {}, {}", shot.name(), shown.get(i).foot().toShortString(), shown.get(i).tree().pose());
						shots.add(shot);
					}
				}
			});
			world.getServer().runCommand("kill @e[type=item]");
			for (Shot shot : shots) {
				world.getServer().runCommand("tp @a %s %s %s %s %s".formatted(shot.eyes().x, shot.eyes().y - 1.62, shot.eyes().z, shot.yaw(), shot.pitch()));
				context.waitTicks(40);
				world.getConnection().waitForChunksRender();
				TreeScreenshots.shot(context, "young_" + shot.name());
			}
		}
	}

	private int felled;

	/** What the land is like that way, for the log. */
	private static String profile(final ServerLevel level, final BlockPos foot, final Direction to) {
		StringBuilder profile = new StringBuilder();
		for (int up = 4; up >= -4; up--) {
			profile.append(" / ");
			for (int out = 0; out <= 6; out++) {
				BlockState state = level.getBlockState(foot.relative(to, out).above(up));
				profile.append(state.isAir() ? "." : BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath()).append(' ');
			}
		}

		return profile.toString();
	}

	private void fell(final ServerLevel level, final String name, final List<Felled> all) {
		ResourceKey<Biome> biome = ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(name));
		NoiseBiomeResolver biomes = level.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(level.getChunkSource().randomState());
		BlockPos middle = null;
		for (int ring = 0; ring < 6000 && middle == null; ring += 96) {
			for (int along = -ring; along <= ring && middle == null; along += 96) {
				for (int[] at : new int[][]{{along, -ring}, {along, ring}, {-ring, along}, {ring, along}}) {
					if (biomes.getNoiseBiome(at[0] >> 2, 20, at[1] >> 2).is(biome)) {
						middle = new BlockPos(at[0], 0, at[1]);
					}
				}
			}
		}

		if (middle == null) {
			Ashes.LOGGER.info("NATURE no {}", name);
			return;
		}

		RandomSource random = RandomSource.create(name.hashCode());
		List<BlockPos> done = new ArrayList<>();
		int before = this.felled;
		for (int i = 0; i < TRIES; i++) {
			BlockPos column = middle.offset(random.nextInt(32 * CHUNKS) - 16 * CHUNKS, 0, random.nextInt(32 * CHUNKS) - 16 * CHUNKS);
			level.getChunk(column);
			BlockPos foot = level.getHeightmapPos(Heightmap.Types.OCEAN_FLOOR, column);
			Direction to = Direction.from2DDataValue(random.nextInt(4));
			int height = 3 + random.nextInt(3);
			while (level.getBlockState(foot.below()).is(BlockTags.LEAVES) || level.getBlockState(foot.below()).isAir()) {
				foot = foot.below();
			}

			BlockPos here = foot;
			boolean free = level.getBlockState(foot.below()).isFaceSturdy(level, foot.below(), Direction.UP) && !level.getBlockState(foot.below()).is(BlockTags.LOGS)
				&& done.stream().allMatch(other -> other.distManhattan(here) > APART);
			for (int y = 0; y < height && free; y++) {
				free = level.getBlockState(foot.above(y)).canBeReplaced() && level.getBlockState(foot.above(y)).getFluidState().isEmpty();
			}

			// Flat land has been looked at enough.
			int uneven = 0;
			for (int out = 1; out <= height && free; out++) {
				BlockPos ahead = foot.relative(to, out);
				level.getChunk(ahead);
				uneven += level.getBlockState(ahead).canBeReplaced() && !level.getBlockState(ahead.below()).canBeReplaced() ? 0 : 1;
			}

			if (!free || uneven == 0) {
				continue;
			}

			// Whatever falls has to be in loaded land.
			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					level.getChunk((foot.getX() >> 4) + x, (foot.getZ() >> 4) + z);
				}
			}

			done.add(foot);
			this.felled++;
			FellingCheck.stand(level, foot, YoungTree.values()[random.nextInt(4)], height);
			String wrong = FellingCheck.fell(level, foot, to);
			all.add(new Felled(foot, to, FellingCheck.leaning(level, foot), wrong, wrong == null ? "" : profile(level, foot, to)));
		}

		Ashes.LOGGER.info("NATURE {} at {}: {} trees", name, middle.toShortString(), this.felled - before);
	}

	/** From where all of it can be seen, at the height of the eyes of somebody who stands there if that goes. */
	private Shot see(final ServerLevel level, final Felled felled, final String name) {
		Pose pose = felled.tree().pose();
		int length = felled.tree().pieces().size();
		Vec3 middle = point(felled, pose, length * 0.55);
		for (double far = 5.0; far <= 7.0; far += 1.0) {
			for (int turn : new int[]{90, -90, 70, -70, 110, -110, 130, -130, 50, -50}) {
				double yaw = Math.toRadians(felled.tree().to().toYRot() + turn);
				double x = middle.x - Math.sin(yaw) * far;
				double z = middle.z + Math.cos(yaw) * far;
				int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
				for (double y : new double[]{ground + 1.62, middle.y + 1.5, middle.y + 0.3}) {
					Vec3 eyes = new Vec3(x, y, z);
					if (BlockPos.betweenClosedStream(BlockPos.containing(eyes).offset(-1, -1, -1), BlockPos.containing(eyes).offset(1, 1, 1)).anyMatch(pos -> level.getBlockState(pos).is(BlockTags.LEAVES)) || y < ground + 0.5 || Math.abs(y - middle.y) > 3.5) {
						continue;
					}

					int seen = 0;
					for (int i = 0; i <= 8; i++) {
						Vec3 point = point(felled, pose, length * (0.05 + i * 0.115));
						HitResult hit = level.clip(new ClipContext(eyes, point, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, CollisionContext.empty()));
						seen += hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceTo(point) < 0.5 || level.getBlockState(BlockPos.containing(hit.getLocation())).is(YoungTrees.LEANING) ? 1 : 0;
					}

					if (seen >= 8) {
						Vec3 look = middle.subtract(eyes);
						return new Shot(eyes, Math.toDegrees(Math.atan2(-look.x, look.z)), -Math.toDegrees(Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z))), name);
					}
				}
			}
		}

		return null;
	}

	private static Vec3 point(final Felled felled, final Pose pose, final double along) {
		double out = pose.x(along, 0.15) - 0.5;
		return Vec3.atBottomCenterOf(felled.tree().foot()).add(out * felled.tree().to().getStepX(), pose.y(along, 0.15), out * felled.tree().to().getStepZ());
	}
}
