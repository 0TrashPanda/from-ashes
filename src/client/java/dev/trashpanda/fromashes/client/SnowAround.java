package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.climate.SnowCover;
import dev.trashpanda.fromashes.climate.SnowCover.Layers;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/** Draws the snow that lies around things, together with the thing itself. */
final class SnowAround {
	/** The threads that build chunks see only blocks, so the snow of every chunk is kept here for them. */
	private static final Map<Long, Layers> CHUNKS = new ConcurrentHashMap<>();

	private SnowAround() {
	}

	static void register() {
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
			show(level, chunk, null, chunk.getAttached(SnowCover.COVERS));
			chunk.onAttachedSet(SnowCover.COVERS).register((before, now) -> show(level, chunk, before, now));
		});
		ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> CHUNKS.remove(chunk.getPos().pack()));
		ModelLoadingPlugin.register(context -> context.modifyBlockModelAfterBake().register((model, baking) -> mayLieIn(baking.state()) ? new InSnow(model) : model));
	}

	/** The tags are not known yet when models are made. Everything that could ever lie in the snow gets the model that asks. */
	private static boolean mayLieIn(final BlockState state) {
		return !state.isAir() && !state.isSolidRender() && state.getFluidState().isEmpty() && state.getRenderShape() == RenderShape.MODEL && !state.is(Blocks.SNOW);
	}

	private static void show(final ClientLevel level, final LevelChunk chunk, final @Nullable Layers before, final @Nullable Layers now) {
		if (now == null) {
			CHUNKS.remove(chunk.getPos().pack());
		} else {
			CHUNKS.put(chunk.getPos().pack(), now);
		}

		ChunkPos at = chunk.getPos();
		(now == null ? Layers.NONE : now).forEachUnlike(before == null ? Layers.NONE : before, (x, y, z) ->
			level.setBlocksDirty(at.getBlockAt(x, y, z), Blocks.AIR.defaultBlockState(), Blocks.SNOW.defaultBlockState()));
	}

	private static int around(final BlockPos pos, final BlockState state) {
		Layers layers = CHUNKS.get(ChunkPos.pack(pos));
		int here = layers == null ? 0 : layers.at(pos);
		return here > 0 && SnowCover.holds(state) ? here : 0;
	}

	private static int height(final BlockAndTintGetter level, final BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.is(Blocks.SNOW) ? state.getValue(SnowLayerBlock.LAYERS) : around(pos, state);
	}

	private record Key(Object thing, int layers, int hidden) {
	}

	private static final class InSnow extends WrapperBlockStateModel {
		private InSnow(final BlockStateModel thing) {
			super(thing);
		}

		private static BlockState snow(final int layers) {
			return Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers);
		}

		private static BlockStateModel model(final int layers) {
			return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(snow(layers));
		}

		/** Sides that touch snow of the same height, as bits. */
		private static int hidden(final BlockAndTintGetter level, final BlockPos pos, final int layers) {
			int hidden = 1 << Direction.DOWN.ordinal();
			for (Direction side : Direction.Plane.HORIZONTAL) {
				if (height(level, pos.relative(side)) >= layers) {
					hidden |= 1 << side.ordinal();
				}
			}

			return hidden;
		}

		@Override
		public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			super.emitQuads(emitter, level, pos, state, random, cull);
			int layers = around(pos, state);
			if (layers == 0) {
				return;
			}

			int hidden = hidden(level, pos, layers);
			// Plants stand a little beside the middle of their block. The snow does not.
			Vec3 aside = state.getOffset(pos);
			boolean moved = !aside.equals(Vec3.ZERO);
			if (moved) {
				emitter.pushTransform(quad -> {
					for (int i = 0; i < 4; i++) {
						quad.pos(i, quad.x(i) - (float) aside.x, quad.y(i) - (float) aside.y, quad.z(i) - (float) aside.z);
					}

					return true;
				});
			}

			model(layers).emitQuads(emitter, level, pos, snow(layers), random, side -> side != null && (hidden & 1 << side.ordinal()) != 0 || cull.test(side));
			if (moved) {
				emitter.popTransform();
			}
		}

		@Override
		public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
			Object thing = super.createGeometryKey(level, pos, state, random);
			int layers = around(pos, state);
			// The snow is moved back by as much as the plant is moved aside, which is different everywhere.
			return layers == 0 ? thing : thing == null || state.hasOffsetFunction() ? null : new Key(thing, layers, hidden(level, pos, layers));
		}

		@Override
		public int materialFlags(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
			int flags = super.materialFlags(level, pos, state, random);
			int layers = around(pos, state);
			return layers == 0 ? flags : flags | model(layers).materialFlags(level, pos, snow(layers), random);
		}

		@Override
		public boolean hasMaterialFlag(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final int flag) {
			int layers = around(pos, state);
			return super.hasMaterialFlag(level, pos, state, random, flag) || layers > 0 && model(layers).hasMaterialFlag(level, pos, snow(layers), random, flag);
		}
	}
}
