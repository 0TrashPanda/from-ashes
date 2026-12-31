package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.growing.Flowers;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerBedBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Flowers fade in autumn, and dry stalks stand in place of those that the cold has taken. */
final class FlowerSeasons {
	/** Withered, from far away. */
	private static final int STALKS = 0xFF7A6445;
	/** What the colours of a flower are multiplied with before it withers. Leaves turn olive and petals dull. */
	private static final int FADED = 0xFFD9BE8C;
	/** Petals on the ground have no stalks. They stay where they are and turn brown. */
	private static final int BROWN = 0xFF8C764F;
	/** Pink has to lose its red as well. */
	private static final int BROWN_FROM_PINK = 0xFF8A9A58;

	/** The forms that several flowers share. A flower that is not named here gets the most common one. */
	private static final Map<Block, String> FORMS = Map.ofEntries(
		Map.entry(Blocks.POPPY, "poppy"), Map.entry(Blocks.ALLIUM, "allium"),
		Map.entry(Blocks.RED_TULIP, "tulip"), Map.entry(Blocks.ORANGE_TULIP, "tulip"), Map.entry(Blocks.WHITE_TULIP, "tulip"), Map.entry(Blocks.PINK_TULIP, "tulip"),
		Map.entry(Blocks.AZURE_BLUET, "sprigs"), Map.entry(Blocks.LILY_OF_THE_VALLEY, "sprigs"), Map.entry(Blocks.BLUE_ORCHID, "sprigs"),
		Map.entry(Blocks.SUNFLOWER, "sunflower")
	);
	private static final String[] MODELS = {"poppy", "daisy", "tulip", "allium", "sprigs", "sunflower_top", "sunflower_bottom", "bush_top", "bush_bottom"};
	private static final Map<String, ExtraModelKey<BlockStateModel>> KEYS = new HashMap<>();

	private FlowerSeasons() {
	}

	/** Comes before {@link SnowAround}, which lays its snow around whatever is shown here. */
	static void register() {
		for (String name : MODELS) {
			KEYS.put(name, ExtraModelKey.create(() -> "withered " + name));
		}

		ModelLoadingPlugin.register(context -> {
			KEYS.forEach((name, key) -> context.addModel(key, SimpleUnbakedExtraModel.blockStateModel(Ashes.id("block/withered_" + name))));
			// The tags are not known yet when models are made, so every plant gets the model that asks.
			context.modifyBlockModelAfterBake().register((model, baking) -> baking.state().getBlock() instanceof VegetationBlock ? new Flower(model, withered(baking.state())) : model);
		});
	}

	/** Null for what only turns brown. */
	private static @Nullable ExtraModelKey<BlockStateModel> withered(final BlockState state) {
		if (state.getBlock() instanceof FlowerBedBlock) {
			return null;
		}

		if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
			boolean upper = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
			return KEYS.get(FORMS.getOrDefault(state.getBlock(), "bush") + (upper ? "_top" : "_bottom"));
		}

		return KEYS.get(FORMS.getOrDefault(state.getBlock(), "daisy"));
	}

	/** The same change for the far land, which has one colour for a flower. */
	static int far(final int color, final Flowers.Bloom bloom) {
		return switch (bloom) {
			case FULL -> color;
			case FADING -> ARGB.multiply(color, FADED);
			case WITHERED -> ARGB.color(ARGB.alpha(color), STALKS);
		};
	}

	private record Tinted(Object flower, int color) {
	}

	private static final class Flower extends SeasonalModel {
		private final @Nullable ExtraModelKey<BlockStateModel> withered;

		private Flower(final BlockStateModel flower, final @Nullable ExtraModelKey<BlockStateModel> withered) {
			super(flower);
			this.withered = withered;
		}

		private static Flowers.Bloom bloom(final BlockState state, final BlockPos pos) {
			SeasonTime time = LeafSeasons.shown();
			return time != null && state.is(Flowers.WITHERS) ? Flowers.at(time, state, pos) : Flowers.Bloom.FULL;
		}

		private int tint(final Flowers.Bloom bloom, final BlockState state) {
			return bloom == Flowers.Bloom.FADING ? FADED : bloom != Flowers.Bloom.WITHERED || this.withered != null ? -1 : state.is(Blocks.PINK_PETALS) ? BROWN_FROM_PINK : BROWN;
		}

		@Override
		BlockStateModel now(final BlockState state, final BlockPos pos) {
			BlockStateModel stalks = this.withered != null && bloom(state, pos) == Flowers.Bloom.WITHERED ? Minecraft.getInstance().getModelManager().getModel(this.withered) : null;
			return stalks == null ? this.wrapped : stalks;
		}

		@Override
		public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			int tint = this.tint(bloom(state, pos), state);
			if (tint == -1) {
				super.emitQuads(emitter, level, pos, state, random, cull);
				return;
			}

			emitter.pushTransform(quad -> {
				for (int i = 0; i < 4; i++) {
					quad.color(i, ARGB.multiply(quad.color(i), tint));
				}

				return true;
			});
			super.emitQuads(emitter, level, pos, state, random, cull);
			emitter.popTransform();
		}

		@Override
		public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
			Object flower = super.createGeometryKey(level, pos, state, random);
			int tint = this.tint(bloom(state, pos), state);
			return tint == -1 || flower == null ? flower : new Tinted(flower, tint);
		}
	}
}
