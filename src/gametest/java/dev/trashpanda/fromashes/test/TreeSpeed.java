package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.systems.TimerQuery;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * How fast a dense forest is drawn and built, with bushy leaves and with cubes in turn. Only runs when ASHES_SCREENSHOTS names it.
 * Building is measured in processor time, so other programs on the computer hardly matter.
 */
public class TreeSpeed implements FabricClientGameTest {
	private static final int ROUNDS = 4;
	private static final int SECTIONS = 6;
	private static final int VIEW = 12;
	private static final List<Long> GPU = new ArrayList<>();
	private static final List<Long> CPU = new ArrayList<>();
	private static boolean measuring;
	private TimerQuery query;
	private boolean started;

	private enum Look {
		BUSHY(true, true), CUBES(false, true), FAST(true, false);

		private final boolean bushy;
		private final boolean cutout;

		Look(final boolean bushy, final boolean cutout) {
			this.bushy = bushy;
			this.cutout = cutout;
		}
	}

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!getClass().getSimpleName().equals(System.getenv("ASHES_SCREENSHOTS"))) {
			return;
		}

		LevelRenderEvents.BEFORE_RENDER_PASS.register(_ -> this.begin());
		LevelRenderEvents.AFTER_RENDER_PASS.register(_ -> this.end());
		AshesConfig.get().blocksFromHotToCold = new AshesConfig().blocksFromHotToCold;
		context.runOnClient(client -> client.options.renderDistance().set(VIEW));
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule random_tick_speed 0");
			server.runCommand("gamemode spectator @a");
			context.runOnClient(client -> client.options.renderDistance().set(VIEW));
			server.runOnServer(minecraft -> grow(minecraft.overworld()));
			for (String forest : new String[]{"forest", "dark_forest"}) {
				server.runCommand("time set " + TreeScreenshots.SEASONS[1][1]);
				server.runOnServer(minecraft -> TreeScreenshots.stand(minecraft.getPlayerList().getPlayers().getFirst(), forest));
				context.waitTicks(400);
				for (String[] season : new String[][]{TreeScreenshots.SEASONS[1], TreeScreenshots.SEASONS[3]}) {
					server.runCommand("time set " + season[1]);
					server.runOnServer(minecraft -> {
						ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
						for (int x = -VIEW; x <= VIEW; x++) {
							for (int z = -VIEW; z <= VIEW; z++) {
								SnowAndIce.settle(player.level(), player.level().getChunk((player.blockPosition().getX() >> 4) + x, (player.blockPosition().getZ() >> 4) + z));
							}
						}
					});
					context.waitTicks(200);
					for (int round = 0; round < ROUNDS; round++) {
						for (Look look : Look.values()) {
							context.runOnClient(client -> {
								AshesConfig.get().bushyLeaves = look.bushy;
								client.options.cutoutLeaves().set(look.cutout);
								client.levelRenderer.invalidateCompiledGeometry(client.level, client.options, client.gameRenderer.mainCamera(), client.getBlockColors());
							});
							context.waitTicks(20);
							world.getConnection().waitForChunksRender();
							context.waitTicks(20);
							GPU.clear();
							CPU.clear();
							measuring = true;
							context.waitTicks(150);
							measuring = false;
							String frames = String.format(Locale.ROOT, "gpu %.2f ms, cpu %.2f ms", middle(GPU), middle(CPU));
							String built = context.computeOnClient(TreeSpeed::build);
							Ashes.LOGGER.info("timing {} {} {} {}: {}; {}", forest, season[0], look, round, frames, built);
						}
					}
				}
			}
		}
	}

	private void begin() {
		if (measuring) {
			CPU.add(Minecraft.getInstance().getFrameTimeNs());
			if (this.query == null) {
				this.query = new TimerQuery();
			}

			if (this.query.getStatus() == TimerQuery.Status.NOT_RECORDING) {
				this.query.beginProfile();
				this.started = true;
			}
		}
	}

	private void end() {
		if (this.started) {
			this.query.endProfile();
			this.started = false;
		} else if (this.query != null && this.query.getStatus() == TimerQuery.Status.AWAITING_VALUES) {
			long time = this.query.get();
			if (measuring && this.query.getStatus() == TimerQuery.Status.NOT_RECORDING) {
				GPU.add(time);
			}
		}
	}

	private static double middle(final List<Long> times) {
		Collections.sort(times);
		return times.isEmpty() ? 0.0 : times.get(times.size() / 2) / 1e6;
	}

	/** Every section with something in it around the player, as the game's own threads do it. */
	private static String build(final Minecraft client) {
		var models = client.getModelManager();
		SectionCompiler compiler = new SectionCompiler(true, client.options.cutoutLeaves().get(), models.getBlockStateModelSet(), models.getFluidStateModelSet(), client.getBlockColors());
		SectionPos middle = SectionPos.of(client.player.blockPosition());
		int sections = 0;
		long vertices = 0;
		long spent = 0;
		var threads = ManagementFactory.getThreadMXBean();
		try (SectionBufferBuilderPack buffers = new SectionBufferBuilderPack()) {
			RenderRegionCache cache = new RenderRegionCache();
			for (int x = -SECTIONS; x <= SECTIONS; x++) {
				for (int z = -SECTIONS; z <= SECTIONS; z++) {
					for (int y = -1; y <= 3; y++) {
						SectionPos pos = middle.offset(x, y, z);
						if (client.level.getChunk(pos.x(), pos.z()).getSection(client.level.getSectionIndexFromSectionY(pos.y())).hasOnlyAir()) {
							continue;
						}

						var region = cache.createRegion(client.level, pos.asLong());
						long start = threads.getCurrentThreadCpuTime();
						SectionCompiler.Results results = compiler.compile(pos, region, VertexSorting.DISTANCE_TO_ORIGIN, buffers);
						spent += threads.getCurrentThreadCpuTime() - start;
						for (MeshData mesh : results.renderedLayers.values()) {
							vertices += mesh.drawState().vertexCount();
						}

						results.release();
						buffers.clearAll();
						sections++;
					}
				}
			}
		}

		return String.format(Locale.ROOT, "%d sections, %.3f ms each, %d vertices each", sections, spent / 1e6 / sections, vertices / sections);
	}

	/** Planting costs world generation time. */
	private static void grow(final ServerLevel level) {
		var threads = ManagementFactory.getThreadMXBean();
		BlockPos ground = new BlockPos(0, 250, 0);
		for (int x = -12; x <= 12; x++) {
			for (int z = -12; z <= 12; z++) {
				level.setBlock(ground.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
			}
		}

		for (int round = 0; round < 3; round++) {
			for (String tree : new String[]{"oak", "fancy_oak", "birch", "dark_oak", "spruce"}) {
				var feature = level.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(ResourceKey.create(Registries.FEATURE, Identifier.withDefaultNamespace(tree))).value();
				long spent = 0;
				int grown = 0;
				for (int i = 0; i < 300; i++) {
					long start = threads.getCurrentThreadCpuTime();
					grown += feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(), ground) ? 1 : 0;
					spent += threads.getCurrentThreadCpuTime() - start;
					for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-12, 0, -12), ground.offset(12, 25, 12))) {
						if (!level.getBlockState(pos).isAir()) {
							level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
						}
					}
				}

				Ashes.LOGGER.info("timing planting {} {}: {} grown, {} us each", round, tree, grown, spent / 1000 / Math.max(1, grown));
			}
		}
	}
}
