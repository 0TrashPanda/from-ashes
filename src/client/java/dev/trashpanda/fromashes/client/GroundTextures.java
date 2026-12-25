package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.MineralRockBlock;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import dev.trashpanda.fromashes.geology.StainedSoilBlock;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Rock and soil without visible blocks. Their textures are pictures of 8 by 8 blocks, and every face shows the part that belongs at its place, so
 * beds and veins run on from one block to the next.
 *
 * <p>Where two kinds of ground meet, the one with the higher {@link Edge#rank} also shows on the edge of the other, in a ragged strip. Its picture runs on there
 * as if the block was larger, so the line between two blocks is gone. Only the lower one draws anything, so every edge is drawn once.
 */
final class GroundTextures {
	/** As in art/ground_textures.py. */
	private static final int BLOCKS = 8;
	/** Moves the picture for each layer of depth, or the steps of a hillside would all look the same. */
	private static final int SHIFT = 3;
	private static final Direction[] FACES = Direction.values();

	/** Vanilla's ground. It has no pictures of ours, but ours can run over it. Sand and gravel are loose, and lie around everything else. */
	private static final Set<Block> BELOW_ALL = Set.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.MYCELIUM, Blocks.ROOTED_DIRT, Blocks.MUD,
		Blocks.CLAY, Blocks.GRAVEL, Blocks.SAND, Blocks.RED_SAND);
	/** For each state that can run over another. Filled when the models are baked, read by the threads that build chunks. */
	private static final Map<BlockState, Edge> EDGES = new ConcurrentHashMap<>();

	private GroundTextures() {
	}

	static void register() {
		// In the order in which one lies over the other.
		List<Block> ground = new ArrayList<>();
		for (RockVariety variety : RockVariety.values()) {
			ground.add(GeologyBlocks.rock(variety));
		}

		for (Rock rock : Rock.values()) {
			ground.add(GeologyBlocks.soil(rock));
		}

		ground.addAll(List.of(GeologyBlocks.IRON_STAINED_SOIL, GeologyBlocks.COPPER_STAINED_SOIL));

		BlockColorRegistry.register(List.of(BlockTintSources.grassBlock()), GeologyBlocks.IRON_STAINED_SOIL, GeologyBlocks.COPPER_STAINED_SOIL);
		ModelLoadingPlugin.register(context -> context.modifyBlockModelAfterBake()
			.register((model, baking) -> {
				BlockState state = baking.state();
				Block block = state.getBlock() instanceof MineralRockBlock ? GeologyBlocks.rock(GeologyBlocks.variety(state)) : state.getBlock();
				int rank = ground.indexOf(block);
				if (rank < 0) {
					return BELOW_ALL.contains(block) ? new Ground(model, rank, false) : model;
				}

				String name = "block/ground/edge/" + BuiltInRegistries.BLOCK.getKey(block).getPath() + "_";
				TextureAtlasSprite[] strips = Stream.of("top", "bottom", "left", "right")
					.map(side -> baking.baker().materials().get(new Material(Ashes.id(name + side)), () -> "the edges of " + block).sprite()).toArray(TextureAtlasSprite[]::new);
				EDGES.put(state, new Edge(rank, strips, state.getValueOrElse(StainedSoilBlock.GRASSY, false)));
				return new Ground(model, rank, true);
			}));
	}

	/** Where the picture on a face runs from left to right. */
	private static Direction right(final Direction face) {
		return switch (face) {
			case NORTH -> Direction.WEST;
			case SOUTH, UP, DOWN -> Direction.EAST;
			case WEST -> Direction.SOUTH;
			case EAST -> Direction.NORTH;
		};
	}

	private static Direction down(final Direction face) {
		return switch (face) {
			case UP -> Direction.SOUTH;
			case DOWN -> Direction.NORTH;
			default -> Direction.DOWN;
		};
	}

	/** In the order of {@link Edge#strips}. */
	private static Direction side(final Direction face, final int side) {
		return switch (side) {
			case 0 -> down(face).getOpposite();
			case 1 -> down(face);
			case 2 -> right(face).getOpposite();
			default -> right(face);
		};
	}

	/** From 0 to 1 in this direction through the block. */
	private static float along(final MutableQuadView quad, final int corner, final Direction way) {
		float place = quad.posByIndex(corner, way.getAxis().ordinal());
		return way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? place : 1.0F - place;
	}

	/** Turns a face of the block into the strip that lies on it. The corners stay exactly where they are, or the two would flicker. */
	private static void lay(final MutableQuadView quad, final Direction face, final BlockPos pos, final TextureAtlasSprite strip) {
		int column = column(face, pos);
		int row = row(face, pos);
		for (int corner = 0; corner < 4; corner++) {
			quad.uv(corner, strip.getU((column + along(quad, corner, right(face))) / BLOCKS), strip.getV((row + along(quad, corner, down(face))) / BLOCKS));
		}

		quad.chunkLayer(ChunkSectionLayer.CUTOUT).tintIndex(-1);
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

	/**
	 * How one kind of ground runs over another.
	 *
	 * @param rank the higher one lies over the lower
	 * @param strips its picture, but only along the top, bottom, left and right of each block
	 * @param grassy whether the top is grass and not the ground itself
	 */
	private record Edge(int rank, TextureAtlasSprite[] strips, boolean grassy) {
	}

	private static final class Ground extends WrapperBlockStateModel {
		private final int rank;
		/** Whether it has a picture of 8 by 8 blocks. */
		private final boolean ours;

		private Ground(final BlockStateModel whole, final int rank, final boolean ours) {
			super(whole);
			this.rank = rank;
			this.ours = ours;
		}

		@Override
		public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			if (this.ours) {
				emitter.pushTransform(quad -> narrow(quad, pos));
				this.wrapped.emitQuads(emitter, level, pos, state, random, cull);
				emitter.popTransform();
			} else {
				this.wrapped.emitQuads(emitter, level, pos, state, random, cull);
			}

			if (AshesConfig.get().blendedEdges) {
				this.blend(emitter, level, pos, state, random, cull);
			}
		}

		private void blend(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			// The edges of the blocks around it, looked up at most once.
			Edge[] around = null;
			var near = new BlockPos.MutableBlockPos();
			for (Direction face : FACES) {
				if (cull.test(face) || face == Direction.UP && state.getValueOrElse(BlockStateProperties.SNOWY, false)) {
					continue;
				}

				if (around == null) {
					around = new Edge[FACES.length];
					boolean any = false;
					for (Direction way : FACES) {
						Edge edge = EDGES.get(level.getBlockState(near.setWithOffset(pos, way)));
						if (edge != null && edge.rank > this.rank) {
							around[way.ordinal()] = edge;
							any = true;
						}
					}

					if (!any) {
						return;
					}
				}

				for (int side = 0; side < 4; side++) {
					Direction way = side(face, side);
					Edge edge = around[way.ordinal()];
					if (edge == null || edge.grassy && face == Direction.UP || level.getBlockState(near.setWithOffset(pos, way).move(face)).isSolidRender()) {
						continue;
					}

					TextureAtlasSprite strip = edge.strips[side];
					boolean[] done = new boolean[1];
					emitter.pushTransform(quad -> {
						if (done[0] || quad.lightFace() != face) {
							return false;
						}

						done[0] = true;
						lay(quad, face, pos, strip);
						return true;
					});
					this.wrapped.emitQuads(emitter, level, pos, state, random, other -> other != face);
					emitter.popTransform();
				}
			}
		}

		/** Depends on the place and on what is around it, so it cannot be kept for other blocks. */
		@Override
		public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
			return null;
		}
	}
}
