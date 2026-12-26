package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.renderpearl.api.commands.GpuFence;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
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
	private static final int ROUNDS = 2;
	private static final int SECTIONS = 6;
	private static final int VIEW = 12;
	private static final int FRAMES = 20;
	private static final int BATCHES = 40;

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
			context.getInput().resizeWindow(1920, 1080);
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
					// Between the trunks, and over the crowns, where all of them are seen at once.
					for (int height : new int[]{0, 45}) {
						server.runCommand("execute as @a at @s run tp @s ~ ~" + height + " ~ ~ " + height / 3);
						context.waitTicks(20);
						for (int round = 0; round < ROUNDS; round++) {
							for (Look look : Look.values()) {
								context.runOnClient(client -> {
									AshesConfig.get().bushyLeaves = look.bushy;
									client.options.cutoutLeaves().set(look.cutout);
									client.levelExtractor.allChanged();
								});
								settle(context);
								String frames = context.computeOnClient(TreeSpeed::draw);
								String built = height > 0 ? "" : context.computeOnClient(TreeSpeed::build);
								Ashes.LOGGER.info("timing {} {} from {} {} {}: {}; {}", forest, season[0], height, look, round, frames, built);
								if (round == 0) {
									context.takeScreenshot(forest + "_" + season[0] + "_" + height + "_" + look);
								}
							}
						}

						server.runCommand("execute as @a at @s run tp @s ~ ~-" + height + " ~ ~ 0");
					}
				}
			}
		}
	}

	/** Until everything in view is built and no more comes into view. */
	private static void settle(final ClientGameTestContext context) {
		int before = -1;
		for (int calm = 0; calm < 5; ) {
			context.waitTicks(20);
			int now = context.computeOnClient(client -> client.levelRenderer.sectionRenderDispatcher().isQueueEmpty() ? client.levelRenderer.visibleSections().size() : -1);
			calm = now >= 0 && now == before ? calm + 1 : 0;
			before = now;
		}
	}

	/** Frames as fast as they go, without waiting for the screen, until the graphics card has finished them all. */
	private static String draw(final Minecraft client) {
		List<Long> whole = new ArrayList<>();
		List<Long> given = new ArrayList<>();
		var device = RenderSystem.getDevice();
		for (int batch = 0; batch <= BATCHES; batch++) {
			long start = System.nanoTime();
			for (int frame = 0; frame < FRAMES; frame++) {
				client.gameRenderer.update(client.getDeltaTracker());
				client.gameRenderer.extract(client.getDeltaTracker(), true);
				client.gameRenderer.render();
				device.createCommandEncoder().submit();
				RenderSystem.getDynamicUniforms().reset();
				client.levelRenderer.endFrame();
			}

			long sent = System.nanoTime();
			try (var fence = device.createCommandEncoder().createFence()) {
				device.createCommandEncoder().submit();
				fence.awaitCompletion(GpuFence.NO_TIMEOUT);
			}

			if (batch > 0) {
				given.add((sent - start) / FRAMES);
				whole.add((System.nanoTime() - start) / FRAMES);
			}
		}

		return String.format(Locale.ROOT, "%d sections in view, frame %.3f ms (best %.3f), sending %.3f ms", client.levelRenderer.visibleSections().size(), middle(whole), whole.getFirst() / 1e6, middle(given));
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
		BlockPos ground = new BlockPos(0, 250, 0);
		for (int x = -12; x <= 12; x++) {
			for (int z = -12; z <= 12; z++) {
				level.setBlock(ground.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
			}
		}

		for (int round = 0; round < 3; round++) {
			for (String tree : new String[]{"oak", "fancy_oak", "birch", "dark_oak", "spruce"}) {
				var feature = level.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(ResourceKey.create(Registries.FEATURE, Identifier.withDefaultNamespace(tree))).value();
				List<Long> spent = new ArrayList<>();
				int grown = 0;
				for (int i = 0; i < 300; i++) {
					long start = System.nanoTime();
					grown += feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(), ground) ? 1 : 0;
					spent.add(System.nanoTime() - start);
					for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-12, 0, -12), ground.offset(12, 25, 12))) {
						if (!level.getBlockState(pos).isAir()) {
							level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
						}
					}
				}

				Ashes.LOGGER.info("timing planting {} {}: {} grown, {} us each", round, tree, grown, Math.round(middle(spent) * 1000.0));
			}
		}
	}
}
