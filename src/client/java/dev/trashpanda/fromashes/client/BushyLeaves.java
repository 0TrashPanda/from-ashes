package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.plants.Plants;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Foliage without cubes. A leaf block at the edge of a crown is a tuft: a few tilted sprays that reach into the air around it.
 * One that is closed in shows its sides to the tufts, as something dark and dense behind them, and nothing to its like.
 * In winter each block is a bough that comes from the one it grows on. Only looks: the blocks are those of vanilla.
 */
public final class BushyLeaves {
	private static final Direction[] SIDES = Direction.values();
	private static final int VARIANTS = 64;
	/** For each variant three sprays: how far right and how far up they reach from their middle. */
	private static final Vector3f[][] TUFTS = tufts();
	/** How far the middle of a tuft may lie from the middle of its block. */
	private static final float STRAYS = 0.17F;
	private static final float OUTWARD = 0.1F;
	/** Fruit hangs outside the leaves, where it is seen. */
	private static final float HANGS_OUT = 0.24F;

	/** What the models of leaves are made of, looked up once for each. */
	private static final Map<BlockStateModel, Look> LOOKS = new ConcurrentHashMap<>();

	/**
	 * @param sprays leaves, and what lies over them such as blossom
	 * @param hung   what has no spray, such as fruit
	 */
	private record Look(List<Layer> sprays, List<Layer> hung) {
	}

	private record Layer(TextureAtlasSprite sprite, int tint) {
	}

	private BushyLeaves() {
	}

	static void register() {
		Registry.register(BuiltInClientRegistries.SPRITE_SOURCE_TYPE, Ashes.id("leaf_sprays"), LeafSprays.CODEC);
		ModelLoadingPlugin.register(context -> {
			LOOKS.clear();
			context.modifyBlockModelAfterBake().register(ModelModifier.WRAP_LAST_PHASE, (model, baking) -> {
				if (baking.state().getBlock() instanceof LeavesBlock) {
					return new Leaves(model);
				}

				if (baking.state().is(YoungTrees.TRUNK)) {
					return new YoungTrunkModel(model, baking.state());
				}

				if (baking.state().getBlock() instanceof CampfireBlock) {
					return new CampfireModel(model, baking.state());
				}

				return baking.state().is(Blocks.SNOW) && baking.state().getValue(SnowLayerBlock.LAYERS) == 1 ? new SnowOnLeaves(model) : model;
			});
		});
	}

	/** Vanilla's setting for fast leaves asks for solid blocks, and that is what it gets. */
	private static boolean isOn() {
		return AshesConfig.get().bushyLeaves && Minecraft.getInstance().options.cutoutLeaves().get();
	}

	/** How light it is in the corners beside leaves, from 0 to 1. */
	public static float shade(final BlockState state, final BlockPos pos, final float cube) {
		return !isOn() ? cube : LeafSeasons.bareWood(state, pos) != null ? 0.95F : 0.55F;
	}

	static TextureAtlasSprite sprite(final Identifier id) {
		return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(id);
	}

	private static @Nullable TextureAtlasSprite spray(final Identifier texture) {
		Identifier id = LeafSprays.of(texture);
		TextureAtlasSprite sprite = sprite(id);
		return sprite.contents().name().equals(id) ? sprite : null;
	}

	private static Look look(final BlockStateModel model) {
		Look known = LOOKS.get(model);
		if (known != null) {
			return known;
		}

		List<BlockStateModelPart> parts = new ArrayList<>();
		model.collectParts(RandomSource.create(0L), parts);
		Look look = new Look(new ArrayList<>(), new ArrayList<>());
		for (BlockStateModelPart part : parts) {
			for (BakedQuad quad : part.getQuads(Direction.NORTH)) {
				TextureAtlasSprite plain = quad.materialInfo().sprite();
				TextureAtlasSprite spray = spray(plain.contents().name());
				(spray == null ? look.hung : look.sprays).add(new Layer(spray == null ? plain : spray, quad.materialInfo().tintIndex()));
			}
		}

		LOOKS.put(model, look);
		return look;
	}

	static int hash(final BlockPos pos) {
		return Mth.murmurHash3Mixer(pos.getX() * 73_428_767 ^ pos.getZ() * 91_227_153 ^ pos.getY() * 43_112_609);
	}

	/** Behind these there is nothing to see. */
	private static boolean closes(final BlockState neighbour) {
		return neighbour.getBlock() instanceof LeavesBlock || neighbour.isSolidRender();
	}

	/** One bit for each side that looks into the air. */
	private static int openSides(final BlockAndTintGetter level, final BlockPos pos, final BlockPos.MutableBlockPos next) {
		int open = 0;
		for (Direction side : SIDES) {
			if (!closes(level.getBlockState(next.setWithOffset(pos, side)))) {
				open |= 1 << side.ordinal();
			}
		}

		return open;
	}

	static float part(final int hash, final int shift) {
		return (hash >>> shift & 255) / 255.0F - 0.5F;
	}

	private static Vector3f[][] tufts() {
		Random random = new Random(26);
		Vector3f[][] tufts = new Vector3f[VARIANTS][6];
		for (Vector3f[] tuft : tufts) {
			float turn = random.nextFloat() * Mth.TWO_PI;
			// Two that stand, leaning, and one that lies askew. From no side they line up.
			for (int spray = 0; spray < 3; spray++) {
				float size = 0.94F + 0.14F * random.nextFloat();
				float lean = (random.nextFloat() - 0.5F) * 0.9F;
				float roll = (random.nextFloat() - 0.5F) * 0.8F;
				Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F);
				Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F);
				if (spray == 2) {
					up.set(0.0F, 0.0F, 1.0F);
				}

				float yaw = turn + spray * (Mth.HALF_PI + (random.nextFloat() - 0.5F) * 0.5F);
				for (Vector3f edge : new Vector3f[]{right, up}) {
					edge.rotateZ(roll).rotateX(lean).rotateY(yaw).mul(size);
				}

				tuft[spray * 2] = right;
				tuft[spray * 2 + 1] = up;
			}
		}

		return tufts;
	}

	/** Leaves show both sides, and the terrain is drawn from the front only. So each spray is two quads. */
	private static void emit(final QuadEmitter emitter, final Layer layer, final Vector3f middle, final Vector3f right, final Vector3f up, final int turn, final int lit, final int dim) {
		for (int side = 0; side < 2; side++) {
			for (int corner = 0; corner < 4; corner++) {
				int at = side == 0 ? corner : 3 - corner;
				float u = at == 2 || at == 3 ? 1.0F : -1.0F;
				float v = at == 0 || at == 3 ? 1.0F : -1.0F;
				float x = middle.x + right.x * u + up.x * v;
				float y = middle.y + right.y * u + up.y * v;
				float z = middle.z + right.z * u + up.z * v;
				emitter.pos(corner, x, y, z);
				// Turned and mirrored, one picture is eight.
				float across = (turn & 4) == 0 ? u : -u;
				float along = v;
				for (int quarter = 0; quarter < (turn & 3); quarter++) {
					float was = across;
					across = -along;
					along = was;
				}

				emitter.uv(corner, layer.sprite.getU((across + 1.0F) / 2.0F), layer.sprite.getV((1.0F - along) / 2.0F));
				emitter.color(corner, ARGB.srgbLerp(Math.clamp((y - middle.y) * 0.6F + 0.5F, 0.0F, 1.0F), dim, lit));
			}

			finish(emitter, layer);
			emitter.emit();
		}
	}

	private static void finish(final MutableQuadView quad, final Layer layer) {
		finish(quad, layer.tint);
	}

	static void finish(final MutableQuadView quad, final int tint) {
		quad.cullFace(null);
		quad.tintIndex(tint);
		quad.chunkLayer(ChunkSectionLayer.CUTOUT);
		// The shade is in the colours: round, for the whole tuft, and not a different one for every spray.
		quad.ambientOcclusion(TriState.FALSE);
		quad.shadeDirectionOverride(Direction.UP);
	}

	static int grey(final float light) {
		return ARGB.colorFromFloat(1.0F, Math.min(1.0F, light), Math.min(1.0F, light), Math.min(1.0F, light));
	}

	private static final class Leaves extends WrapperBlockStateModel {
		private Leaves(final BlockStateModel leaves) {
			super(leaves);
		}

		@Override
		public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			String wood = LeafSeasons.bareWood(state, pos);
			if (wood != null && AshesConfig.get().bushyLeaves) {
				bough(emitter, level, pos, state, wood);
				return;
			}

			BlockStateModel leaves = this.wrapped instanceof LeafSeasons.Leaves seasonal ? seasonal.now(state, pos) : this.wrapped;
			Look look = isOn() ? look(leaves) : null;
			if (look == null || look.sprays.isEmpty()) {
				this.wrapped.emitQuads(emitter, level, pos, state, random, cull);
				return;
			}

			BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
			int open = openSides(level, pos, next);
			if (state.is(Plants.DATE.leaves())) {
				if (PalmFronds.emit(emitter, level, pos)) {
					hang(emitter, look, open);
					return;
				}
			}

			if (open == 0) {
				inside(emitter, level, pos, state, random, leaves, cull);
			} else {
				tuft(emitter, pos, look, open);
			}
		}

		/** Depends on the place and on what is around it, so it cannot be kept for other blocks. */
		@Override
		public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
			return null;
		}
	}

	/** Only the sides towards the edge of the crown. */
	private static void inside(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final BlockStateModel leaves, final Predicate<@Nullable Direction> cull) {
		BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
		BlockPos.MutableBlockPos beyond = new BlockPos.MutableBlockPos();
		int seen = 0;
		for (Direction side : SIDES) {
			next.setWithOffset(pos, side);
			if (level.getBlockState(next).getBlock() instanceof LeavesBlock && openSides(level, next, beyond) != 0) {
				seen |= 1 << side.ordinal();
			}
		}

		if (seen == 0) {
			return;
		}

		int sides = seen;
		leaves.emitQuads(emitter, level, pos, state, random, side -> side != null && (sides & 1 << side.ordinal()) == 0 || cull.test(side));
	}

	private static void tuft(final QuadEmitter emitter, final BlockPos pos, final Look look, final int open) {
		int hash = hash(pos);
		Vector3f middle = new Vector3f(0.5F + part(hash, 0) * 2.0F * STRAYS, 0.5F + part(hash, 8) * 2.0F * STRAYS, 0.5F + part(hash, 16) * 2.0F * STRAYS);
		int closed = 6;
		for (Direction side : SIDES) {
			if ((open & 1 << side.ordinal()) != 0) {
				middle.add(side.getStepX() * OUTWARD, side.getStepY() * OUTWARD, side.getStepZ() * OUTWARD);
				closed--;
			}
		}

		boolean sky = (open & 1 << Direction.UP.ordinal()) != 0;
		float light = 1.05F - 0.045F * closed - (sky ? 0.0F : 0.1F);
		int lit = grey(light);
		int dim = grey(light * (sky ? 0.82F : 0.7F));
		Vector3f[] tuft = TUFTS[hash >>> 24 & VARIANTS - 1];
		for (int spray = 0; spray < 3; spray++) {
			for (Layer layer : look.sprays) {
				emit(emitter, layer, middle, tuft[spray * 2], tuft[spray * 2 + 1], hash >>> spray * 3, lit, dim);
			}
		}

		hang(emitter, look, open);
	}

	private static void hang(final QuadEmitter emitter, final Look look, final int open) {
		for (Layer layer : look.hung) {
			for (Direction side : SIDES) {
				if ((open & 1 << side.ordinal()) != 0) {
					emitter.square(side, 0.0F, 0.0F, 1.0F, 1.0F, -HANGS_OUT);
					emitter.materialBake(new Material.Baked(layer.sprite, false), MutableQuadView.BAKE_LOCK_UV);
					emitter.color(-1, -1, -1, -1);
					finish(emitter, layer);
					emitter.emit();
				}
			}
		}
	}

	/** Where the bough in this block has its middle. Wood stands still. */
	private static Vector3f knot(final BlockPos pos, final boolean wood) {
		int hash = hash(pos);
		return wood ? new Vector3f(0.5F) : new Vector3f(0.5F + part(hash, 0) * 0.5F, 0.5F + part(hash, 8) * 0.5F, 0.5F + part(hash, 16) * 0.5F);
	}

	private static void bough(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final String wood) {
		int hash = hash(pos);
		int distance = state.getValue(LeavesBlock.DISTANCE);
		// Leaves count their steps to the trunk. The next one down is what this grows on.
		Direction from = Direction.DOWN;
		boolean onWood = false;
		BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
		for (int i = 0; i < SIDES.length; i++) {
			Direction side = SIDES[(i + (hash >>> 24 & 3)) % SIDES.length];
			BlockState neighbour = level.getBlockState(next.setWithOffset(pos, side));
			if (neighbour.is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY)) {
				from = side;
				onWood = true;
				break;
			}

			if (neighbour.getBlock() instanceof LeavesBlock && neighbour.getValue(LeavesBlock.DISTANCE) < distance) {
				from = side;
			}
		}

		Vector3f here = knot(pos, false);
		Vector3f root = knot(pos.relative(from), onWood).add(from.getStepX(), from.getStepY(), from.getStepZ());
		Vector3f along = new Vector3f(here).sub(root);
		float length = along.length();
		along.div(length);
		// The picture begins at the root, has its knot in the middle and goes on for a block.
		Vector3f tip = new Vector3f(along).add(0.0F, 0.25F, 0.0F).normalize().add(here);
		Vector3f up = tip.sub(root, new Vector3f()).mul(0.5F);
		Vector3f middle = new Vector3f(root).add(up);
		Vector3f across = new Vector3f(up).cross(Math.abs(along.y) > 0.8F ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
		across.rotateAxis(part(hash, 4) * Mth.PI, along.x, along.y, along.z);
		Vector3f upright = new Vector3f(across).rotateAxis(Mth.HALF_PI, along.x, along.y, along.z);
		Layer twigs = new Layer(sprite(Ashes.id("block/twigs_" + wood)), -1);
		int lit = grey(1.0F);
		int dim = grey(0.85F);
		emit(emitter, twigs, middle, across, up, hash & 4, lit, dim);
		if (onWood) {
			BlockState trunk = level.getBlockState(next);
			boolean young = trunk.is(YoungTrees.TRUNK);
			root.add(new Vector3f(along).mul(young && from != Direction.DOWN ? 0.1F : 0.45F));
			taper(emitter, bark(trunk), root, here, young ? 0.09F : from == Direction.DOWN ? 0.4F : 0.17F);
		}

		if ((hash >>> 9 & 1) == 0) {
			emit(emitter, twigs, middle, upright, up, hash >>> 1 & 4, lit, dim);
		}
	}

	static TextureAtlasSprite bark(final BlockState wood) {
		return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(wood).particleMaterial().sprite();
	}

	/** Where a bough comes out of the wood it is as thick as an arm, and at its knot it is a twig. */
	private static void taper(final QuadEmitter emitter, final TextureAtlasSprite bark, final Vector3f root, final Vector3f knot, final float thick) {
		Vector3f along = new Vector3f(knot).sub(root);
		boolean stands = Math.abs(along.y) > Math.max(Math.abs(along.x), Math.abs(along.z));
		Vector3f right = stands ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(along.z, 0.0F, -along.x).normalize();
		Vector3f up = stands ? new Vector3f(0.0F, 0.0F, -1.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
		if (stands && along.y < 0.0F) {
			up.negate();
		}

		for (int side = 0; side < 4; side++) {
			for (int corner = 0; corner < 4; corner++) {
				boolean end = corner == 1 || corner == 2;
				float width = end ? 0.05F : thick;
				float across = corner < 2 ? -width : width;
				Vector3f end1 = end ? knot : root;
				emitter.pos(corner, end1.x + right.x * across + up.x * width, end1.y + right.y * across + up.y * width, end1.z + right.z * across + up.z * width);
				emitter.uv(corner, bark.getU(0.5F + across), bark.getV(end ? 0.0F : 1.0F));
				emitter.color(corner, grey(stands ? 0.8F : 0.7F + 0.3F * up.y));
			}

			finish(emitter, -1);
			emitter.emit();
			Vector3f turned = new Vector3f(right).negate();
			right = up;
			up = turned;
		}
	}

	/** Snow on a crown lies in patches that follow the leaves, not in slabs. */
	private static final class SnowOnLeaves extends WrapperBlockStateModel {
		private SnowOnLeaves(final BlockStateModel snow) {
			super(snow);
		}

		@Override
		public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			TextureAtlasSprite patch = isOn() && level.getBlockState(pos.below()).getBlock() instanceof LeavesBlock ? spray(this.particleMaterial().sprite().contents().name()) : null;
			if (patch == null) {
				this.wrapped.emitQuads(emitter, level, pos, state, random, cull);
				return;
			}

			int hash = hash(pos);
			Layer snow = new Layer(patch, -1);
			Vector3f[] tuft = TUFTS[hash >>> 24 & VARIANTS - 1];
			Vector3f middle = new Vector3f(0.5F + part(hash, 0) * STRAYS, 0.12F, 0.5F + part(hash, 8) * STRAYS);
			emit(emitter, snow, middle, tuft[4], tuft[5], hash, -1, grey(0.9F));
			middle.y = 0.02F;
			emit(emitter, snow, middle, new Vector3f(tuft[4].x, -0.4F * tuft[4].y, tuft[4].z), new Vector3f(tuft[5].x, -0.4F * tuft[5].y, tuft[5].z), hash >>> 3, -1, grey(0.9F));
		}

		@Override
		public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
			return null;
		}
	}
}
