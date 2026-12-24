package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Rock and soil without visible blocks. Their textures are pictures of 8 by 8 blocks, and every face shows the part that belongs at its place, so
 * beds and veins run on from one block to the next.
 */
final class GroundTextures {
	/** As in art/ground_textures.py. */
	private static final int BLOCKS = 8;
	/** Moves the picture for each layer of depth, or the steps of a hillside would all look the same. */
	private static final int SHIFT = 3;

	private GroundTextures() {
	}

	static void register() {
		Set<Block> ground = new HashSet<>(Set.of(GeologyBlocks.IRON_STAINED_SOIL, GeologyBlocks.COPPER_STAINED_SOIL));
		for (RockVariety variety : RockVariety.values()) {
			ground.add(GeologyBlocks.rock(variety));
		}

		for (Rock rock : Rock.values()) {
			ground.add(GeologyBlocks.soil(rock));
		}

		ground.addAll(GeologyBlocks.oldRocks());

		BlockColorRegistry.register(List.of(BlockTintSources.grassBlock()), GeologyBlocks.IRON_STAINED_SOIL, GeologyBlocks.COPPER_STAINED_SOIL);
		ModelLoadingPlugin.register(context -> context.modifyBlockModelAfterBake()
			.register((model, baking) -> ground.contains(baking.state().getBlock()) ? new Ground(model) : model));
	}

	/** Which column of the picture a face shows. The picture is never mirrored, so it runs against the axis on two of the sides. */
	private static int column(final Direction face, final BlockPos pos) {
		return Math.floorMod(switch (face) {
			case NORTH -> -1 - pos.getX() + SHIFT * pos.getZ();
			case SOUTH -> pos.getX() + SHIFT * pos.getZ();
			case WEST -> pos.getZ() + SHIFT * pos.getX();
			case EAST -> -1 - pos.getZ() + SHIFT * pos.getX();
			case UP, DOWN -> pos.getX() + SHIFT * pos.getY();
		}, BLOCKS);
	}

	/** Beds are level: on every side the row only depends on the height. */
	private static int row(final Direction face, final BlockPos pos) {
		return Math.floorMod(switch (face) {
			case UP -> pos.getZ();
			case DOWN -> -1 - pos.getZ();
			default -> -1 - pos.getY();
		}, BLOCKS);
	}

	/** The model puts the whole picture on each face. This narrows it to one block of it. */
	private static boolean narrow(final MutableQuadView quad, final BlockPos pos) {
		float left = Float.MAX_VALUE;
		float right = -Float.MAX_VALUE;
		float top = Float.MAX_VALUE;
		float bottom = -Float.MAX_VALUE;
		for (int corner = 0; corner < 4; corner++) {
			left = Math.min(left, quad.u(corner));
			right = Math.max(right, quad.u(corner));
			top = Math.min(top, quad.v(corner));
			bottom = Math.max(bottom, quad.v(corner));
		}

		float wide = (right - left) / BLOCKS;
		float high = (bottom - top) / BLOCKS;
		int column = column(quad.lightFace(), pos);
		int row = row(quad.lightFace(), pos);
		for (int corner = 0; corner < 4; corner++) {
			float u = quad.u(corner) > (left + right) / 2.0F ? column + 1 : column;
			float v = quad.v(corner) > (top + bottom) / 2.0F ? row + 1 : row;
			quad.uv(corner, left + u * wide, top + v * high);
		}

		return true;
	}

	private static final class Ground extends WrapperBlockStateModel {
		private Ground(final BlockStateModel whole) {
			super(whole);
		}

		@Override
		public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			emitter.pushTransform(quad -> narrow(quad, pos));
			this.wrapped.emitQuads(emitter, level, pos, state, random, cull);
			emitter.popTransform();
		}

		/** Depends on the place, so it cannot be kept for other blocks. */
		@Override
		public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
			return null;
		}
	}
}
