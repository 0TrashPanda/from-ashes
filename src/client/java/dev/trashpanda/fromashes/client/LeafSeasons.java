package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.growing.Flowers;
import dev.trashpanda.fromashes.growing.Foliage;
import dev.trashpanda.fromashes.growing.Stage;
import dev.trashpanda.fromashes.growing.YearlyPlant;
import dev.trashpanda.fromashes.plants.ForestTree;
import dev.trashpanda.fromashes.plants.FruitTree;
import dev.trashpanda.fromashes.plants.Plants;
import dev.trashpanda.fromashes.regrowth.Regrowth;
import dev.trashpanda.fromashes.regrowth.StumpBlock;
import dev.trashpanda.fromashes.youngtrees.FelledTrunkBlock;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorResolverRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.properties.Property;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Autumn colours, bare trees and faded grass. All of it is looks: no block changes, so nothing has to be saved, sent or undone.
 * The date moves in steps of half a day, and with each step the world around the player is drawn again, a few chunks per tick.
 */
public final class LeafSeasons {
	private static final int STEP = Flowers.STEP;
	private static final int CHUNKS_PER_TICK = 6;

	private static final int GOLD = 0xFFE0B040;
	private static final int RUSSET = 0xFFD87E3C;
	private static final int BIRCH_SUMMER = 0xFF80A755;
	private static final int BIRCH_AUTUMN = 0xFFE2C452;
	private static final int DARK_OAK_AUTUMN = 0xFFC47A42;
	private static final int CHERRY_AUTUMN = 0xFFDCA36A;
	private static final int FADED_GRASS = 0xFFA3966A;
	private static final int WHITE = 0xFFFFFFFF;

	/** The leaf colour of a biome without the autumn. Vines are never bare, so on them the gold would stay until spring. */
	private static final ColorResolver EVERGREEN = (biome, x, z) -> biome.getFoliageColor();

	private static final Map<Block, String> WOOD = new HashMap<>();
	private static final Map<Block, ExtraModelKey<BlockStateModel>> BARE = new HashMap<>();
	private static final ExtraModelKey<BlockStateModel> GREEN_POPLAR = ExtraModelKey.create();
	private static final List<String> GREY_BARK = List.of("beech", "ash", "maple");
	private static final List<Block> POPLARS = List.of(Blocks.RED_POPLAR_LEAVES, Blocks.ORANGE_POPLAR_LEAVES, Blocks.YELLOW_POPLAR_LEAVES);

	private static final Set<BlockTintSource> OURS = new HashSet<>();
	private static final Map<ExtraModelKey<BlockStateModel>, Integer> FAR_COLORS = new ConcurrentHashMap<>();

	/** Read by the threads that build chunks. Null outside the overworld. */
	private static volatile @Nullable SeasonTime shown;
	private static volatile @Nullable ClientLevel level;
	private static long step;
	/** Chunks still to draw again, as a position in a square around the player. */
	private static int redraw = Integer.MAX_VALUE;
	/** What was shown before, when only flowers can have changed since. */
	private static @Nullable SeasonTime onlyFlowersSince;

	private LeafSeasons() {
	}

	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(LeafSeasons::tick);
		registerColors();
		registerModels();
	}

	/** What the biome gives, changed by the season. For everything that is coloured like the leaves or the grass of its biome. */
	public static int tint(final ColorResolver resolver, final int color, final BlockPos pos) {
		SeasonTime time = shown;
		if (time == null) {
			return color;
		}

		if (resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER) {
			int autumn = ARGB.srgbLerp(Foliage.patch(pos.getX() + 4_000, pos.getZ() - 4_000), GOLD, RUSSET);
			return ARGB.srgbLerp(Foliage.at(time, pos).turned(), ARGB.opaque(color), autumn);
		}

		return resolver == BiomeColors.GRASS_COLOR_RESOLVER ? ARGB.srgbLerp(0.75F * Foliage.withered(time, pos.getZ()), ARGB.opaque(color), FADED_GRASS) : color;
	}

	private static void tick(final Minecraft client) {
		ClientLevel now = client.level;
		if (now == null || client.player == null) {
			level = null;
			return;
		}

		long nowStep = now.getOverworldClockTime() / STEP;
		if (now != level || nowStep != step) {
			SeasonTime before = shown;
			boolean arrived = now != level;
			level = now;
			step = nowStep;
			shown = now.dimension() == Level.OVERWORLD ? Seasons.at(now, nowStep * STEP) : null;
			// Half the year nothing changes, and then there is nothing to draw.
			if (shown != null && (arrived || before == null || changes(before) || changes(shown) || before.season() != shown.season())) {
				now.clearTintCaches();
				redraw = 0;
				onlyFlowersSince = null;
			} else if (shown != null && redraw == Integer.MAX_VALUE) {
				// On cold mountains the flowers come back later than the leaves.
				redraw = 0;
				onlyFlowersSince = before;
			}
		}

		int radius = client.options.getEffectiveRenderDistance();
		int width = 2 * radius + 1;
		for (int i = 0; i < CHUNKS_PER_TICK && redraw < width * width; i++, redraw++) {
			int x = SectionPos.blockToSectionCoord(client.player.getBlockX()) + redraw % width - radius;
			int z = SectionPos.blockToSectionCoord(client.player.getBlockZ()) + redraw / width - radius;
			if (onlyFlowersSince != null && shown != null) {
				redrawFlowers(now, x, z, onlyFlowersSince, shown);
			} else {
				now.setSectionRangeDirty(x, now.getMinSectionY(), z, x, now.getMaxSectionY(), z);
			}
		}

		if (redraw >= width * width) {
			redraw = Integer.MAX_VALUE;
		}
	}

	/** Looks at the temperature and the kinds of blocks of each section, which is much less work than drawing it. */
	private static void redrawFlowers(final ClientLevel now, final int x, final int z, final SeasonTime before, final SeasonTime after) {
		LevelChunk chunk = now.getChunkSource().getChunk(x, z, false);
		if (chunk == null) {
			return;
		}

		for (int i = 0; i < chunk.getSections().length; i++) {
			int y = now.getSectionYFromSectionIndex(i);
			BlockPos corner = SectionPos.of(x, y, z).origin();
			if (Flowers.mayChange(before, after, corner, SectionPos.SECTION_SIZE) && chunk.getSections()[i].maybeHas(state -> state.is(Flowers.WITHERS))) {
				now.setSectionRangeDirty(x, y, z, x, y, z);
			}
		}
	}

	static @Nullable SeasonTime shown() {
		return shown;
	}

	static @Nullable ClientLevel level() {
		return level;
	}

	static boolean changes(final SeasonTime time) {
		return AshesConfig.get().seasonalLeaves && (time.season().ordinal() >= 2 || time.season().ordinal() == 0 && time.progress() < 0.45F);
	}

	private static void registerColors() {
		ColorResolverRegistry.register(EVERGREEN);
		color(new BlockTintSource() {
			@Override
			public int color(final BlockState state) {
				return 0xFF48B518;
			}

			@Override
			public int colorInWorld(final BlockState state, final BlockAndTintGetter level, final BlockPos pos) {
				SeasonTime time = shown;
				int color = ARGB.opaque(level.getBlockTint(pos, EVERGREEN));
				return time == null ? color : ARGB.srgbLerp(0.75F * Foliage.withered(time, pos.getZ()), color, FADED_GRASS);
			}
		}, Blocks.VINE);
		color(leaves(BIRCH_SUMMER, BIRCH_AUTUMN), Blocks.BIRCH_LEAVES);
		color(leaves(WHITE, CHERRY_AUTUMN), Blocks.CHERRY_LEAVES);
		color(new BlockTintSource() {
			@Override
			public int color(final BlockState state) {
				return 0xFF48B518;
			}

			@Override
			public int colorInWorld(final BlockState state, final BlockAndTintGetter level, final BlockPos pos) {
				SeasonTime time = shown;
				// The leaves of a dark oak turn brown, not gold.
				int color = BiomeColors.getAverageFoliageColor(level, pos);
				return time == null ? color : ARGB.srgbLerp(0.8F * Foliage.at(time, pos).turned(), color, DARK_OAK_AUTUMN);
			}
		}, Blocks.DARK_OAK_LEAVES);
		color(new BlockTintSource() {
			@Override
			public int color(final BlockState state) {
				return 0xFF48B518;
			}

			@Override
			public int colorInWorld(final BlockState state, final BlockAndTintGetter level, final BlockPos pos) {
				return BiomeColors.getAverageFoliageColor(level, pos);
			}
		}, FruitTree.all().stream().filter(tree -> !tree.evergreen()).map(FruitTree::leaves).toArray(Block[]::new));
		ForestTree.all().forEach(tree -> color(leaves(tree.summer(), tree.autumn()), tree.leaves()));
		color(leaves(Plants.WILLOW.summer(), Plants.WILLOW.autumn()), Plants.WEEPING_TWIGS);
		BlockColorRegistry.register(List.of(likeItsLeaves(StumpBlock.KIND)), Regrowth.STUMP);
		BlockColorRegistry.register(List.of(likeItsLeaves(FelledTrunkBlock.KIND)), YoungTrees.FELLED, YoungTrees.LEANING);
		// Vanilla's poplars wear their autumn colours all year. Here they are green until it is autumn.
		color(new BlockTintSource() {
			@Override
			public int color(final BlockState state) {
				return WHITE;
			}

			@Override
			public int colorInWorld(final BlockState state, final BlockAndTintGetter level, final BlockPos pos) {
				return isGreen(pos) ? BIRCH_SUMMER : WHITE;
			}
		}, POPLARS.toArray(Block[]::new));
	}

	/** For what has the leaves of some tree and is no leaf block. */
	private static BlockTintSource likeItsLeaves(final Property<YoungTree> kind) {
		return new BlockTintSource() {
			private @Nullable BlockTintSource leaves(final BlockState state) {
				return Minecraft.getInstance().getBlockColors().getTintSource(state.getValue(kind).leaves().defaultBlockState(), 0);
			}

			@Override
			public int color(final BlockState state) {
				BlockTintSource leaves = this.leaves(state);
				return leaves == null ? WHITE : leaves.color(state.getValue(kind).leaves().defaultBlockState());
			}

			@Override
			public int colorInWorld(final BlockState state, final BlockAndTintGetter level, final BlockPos pos) {
				BlockTintSource leaves = this.leaves(state);
				return leaves == null ? WHITE : leaves.colorInWorld(state.getValue(kind).leaves().defaultBlockState(), level, pos);
			}

			@Override
			public Set<Property<?>> relevantProperties() {
				return Set.of(kind);
			}
		};
	}

	private static void color(final BlockTintSource source, final Block... blocks) {
		OURS.add(source);
		BlockColorRegistry.register(List.of(source), blocks);
	}

	private static BlockTintSource leaves(final int summer, final int autumn) {
		return new BlockTintSource() {
			@Override
			public int color(final BlockState state) {
				return summer;
			}

			@Override
			public int colorInWorld(final BlockState state, final BlockAndTintGetter level, final BlockPos pos) {
				SeasonTime time = shown;
				return time == null ? summer : ARGB.srgbLerp(Foliage.at(time, pos).turned(), summer, autumn);
			}
		};
	}

	static boolean isPoplar(final Block block) {
		return POPLARS.contains(block);
	}

	/** Whether a colour is made here, and not by the biome alone. */
	static boolean isOurs(final @Nullable BlockTintSource source) {
		return source != null && OURS.contains(source);
	}

	/** The colour of a bare crown from far away. */
	static int twigs(final Block leaves) {
		ExtraModelKey<BlockStateModel> key = BARE.get(leaves);
		return key == null ? 0 : FAR_COLORS.computeIfAbsent(key, LeafSeasons::average);
	}

	/** And of a poplar that is still green. */
	static int greenPoplar() {
		return ARGB.multiply(FAR_COLORS.computeIfAbsent(GREEN_POPLAR, LeafSeasons::average), BIRCH_SUMMER);
	}

	/** The average of what can be seen of a texture. */
	private static int average(final ExtraModelKey<BlockStateModel> key) {
		var client = Minecraft.getInstance();
		BlockStateModel model = client.getModelManager().getModel(key);
		if (model != null) {
			var file = model.particleMaterial().sprite().contents().name().withPath(path -> "textures/" + path + ".png");
			try (var stream = client.getResourceManager().open(file); var image = NativeImage.read(stream)) {
				long red = 0;
				long green = 0;
				long blue = 0;
				int seen = 0;
				for (int x = 0; x < image.getWidth(); x++) {
					for (int y = 0; y < image.getHeight(); y++) {
						int pixel = image.getPixel(x, y);
						if (ARGB.alpha(pixel) > 0) {
							red += ARGB.red(pixel);
							green += ARGB.green(pixel);
							blue += ARGB.blue(pixel);
							seen++;
						}
					}
				}

				if (seen > 0) {
					return ARGB.color((int) (red / seen), (int) (green / seen), (int) (blue / seen));
				}
			} catch (IOException e) {
				Ashes.LOGGER.warn("No colour for far trees in {}", file, e);
			}
		}

		return 0xFF5A4C3C;
	}

	static boolean isGreen(final BlockPos pos) {
		SeasonTime time = shown;
		return time != null && AshesConfig.get().seasonalLeaves && Foliage.at(time, pos).turned() < 0.5F;
	}

	/** Fruit has to be seen, so it keeps the leaves around it until it falls. */
	private static boolean isLaden(final BlockState state) {
		return state.getValueOrElse(YearlyPlant.STAGE, Stage.RESTING) == Stage.RIPE;
	}

	/** The name of the twigs that are left of these leaves, or null while they are in leaf. */
	static @Nullable String bareWood(final BlockState state, final BlockPos pos) {
		SeasonTime time = shown;
		String wood = WOOD.get(state.getBlock());
		return wood != null && time != null && Foliage.at(time, pos).bare() && !isLaden(state) ? wood : null;
	}

	/** Whether trees that shed their leaves have none here now. */
	static boolean isBare(final BlockPos pos) {
		SeasonTime time = shown;
		return time != null && Foliage.at(time, pos).bare();
	}

	private static void registerModels() {
		WOOD.putAll(Map.of(
			Blocks.OAK_LEAVES, "oak", Blocks.DARK_OAK_LEAVES, "dark_oak", Blocks.CHERRY_LEAVES, "dark_oak", Blocks.BIRCH_LEAVES, "birch",
			Blocks.PALE_OAK_LEAVES, "pale", POPLARS.get(0), "pale", POPLARS.get(1), "pale", POPLARS.get(2), "pale"
		));
		FruitTree.all().stream().filter(tree -> !tree.evergreen()).forEach(tree -> WOOD.put(tree.leaves(), "oak"));
		ForestTree.all().stream().filter(tree -> !tree.evergreen()).forEach(tree -> WOOD.put(tree.leaves(), GREY_BARK.contains(tree.name()) ? "pale" : "oak"));
		Map<String, ExtraModelKey<BlockStateModel>> models = new HashMap<>();
		WOOD.forEach((leaves, name) -> BARE.put(leaves, models.computeIfAbsent(name, key -> ExtraModelKey.create(() -> "bare " + key))));
		ModelLoadingPlugin.register(context -> {
			models.forEach((name, key) -> context.addModel(key, SimpleUnbakedExtraModel.blockStateModel(Ashes.id("block/bare_" + name))));
			context.addModel(GREEN_POPLAR, SimpleUnbakedExtraModel.blockStateModel(Ashes.id("block/green_poplar_leaves")));
			context.modifyBlockModelAfterBake().register((model, baking) -> BARE.containsKey(baking.state().getBlock()) ? new Leaves(model) : model);
		});
	}

	/** Leaves that know the date. */
	static final class Leaves extends SeasonalModel {
		private Leaves(final BlockStateModel leaves) {
			super(leaves);
		}

		@Override
		BlockStateModel now(final BlockState state, final BlockPos pos) {
			SeasonTime time = shown;
			var models = Minecraft.getInstance().getModelManager();
			BlockStateModel other = null;
			if (time != null && Foliage.at(time, pos).bare() && !isLaden(state)) {
				other = models.getModel(BARE.get(state.getBlock()));
			} else if (POPLARS.contains(state.getBlock()) && isGreen(pos)) {
				other = models.getModel(GREEN_POPLAR);
			}

			return other == null ? this.wrapped : other;
		}
	}
}
