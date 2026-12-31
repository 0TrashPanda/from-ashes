package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.plants.Plants;
import dev.trashpanda.fromashes.trunks.LivingWood;
import dev.trashpanda.fromashes.trunks.Quarter;
import dev.trashpanda.fromashes.trunks.TrunkBlock;
import dev.trashpanda.fromashes.trunks.Trunks;
import dev.trashpanda.fromashes.trunks.Twigs;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.regrowth.Regrowth;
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
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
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

	/** Boughs show between the leaves up to so many steps from the trunk. */
	private static final int SEEN = 2;
	/** With so many sides in the air a block of leaves is on its own. */
	private static final int LOOSE = 4;
	private static final float SMALLER = 0.62F;
	/** Twigs that hang are drawn a little longer than their block, so that they go on in the next one. */
	private static final float STRAND = 1.12F;
	private static final float SWAYS = 0.16F;

	/** What the models of leaves are made of, looked up once for each. */
	private static final Map<BlockStateModel, Look> LOOKS = new ConcurrentHashMap<>();
	private static final Map<Block, TextureAtlasSprite> BARK = new ConcurrentHashMap<>();

	/**
	 * @param sprays  leaves, and what lies over them such as blossom
	 * @param hung    what has no spray, such as fruit
	 * @param strands leaves on long twigs, for the trees that have them
	 */
	private record Look(List<Layer> sprays, List<Layer> hung, List<Layer> strands, List<Layer> snowed) {
	}

	private record Layer(TextureAtlasSprite sprite, int tint) {
	}

	private BushyLeaves() {
	}

	static void register() {
		Registry.register(BuiltInClientRegistries.SPRITE_SOURCE_TYPE, Ashes.id("leaf_sprays"), LeafSprays.CODEC);
		ModelLoadingPlugin.register(context -> {
			LOOKS.clear();
			BARK.clear();
			context.modifyBlockModelAfterBake().register(ModelModifier.WRAP_LAST_PHASE, (model, baking) -> {
				if (baking.state().getBlock() instanceof LeavesBlock) {
					return new Leaves(model);
				}

				if (baking.state().is(Plants.WEEPING_TWIGS)) {
					return new WillowTwigs(model);
				}

				if (baking.state().is(Blocks.VINE)) {
					return new VineModel(model);
				}

				if (baking.state().is(Blocks.BEE_NEST)) {
					return new NestModel(model, baking.state());
				}

				if (baking.state().getBlock() instanceof LivingWood) {
					return Limbs.model(model, baking.state());
				}

				if (baking.state().is(YoungTrees.TRUNK)) {
					return new YoungTrunkModel(model, baking.state());
				}

				if (baking.state().is(YoungTrees.FELLED)) {
					return new FelledTrunkModel(model, baking.state());
				}

				if (baking.state().is(YoungTrees.LEANING)) {
					return new LeaningTreeModel(model, baking.state());
				}

				if (baking.state().is(Regrowth.STUMP)) {
					return new StumpModel(model, baking.state());
				}

				if (baking.state().getBlock() instanceof CampfireBlock) {
					return new CampfireModel(model, baking.state());
				}

				return baking.state().is(Blocks.SNOW) && baking.state().getValue(SnowLayerBlock.LAYERS) < SnowLayerBlock.MAX_HEIGHT ? new SnowOnLeaves(model) : model;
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
		return spray(texture, "spray");
	}

	private static @Nullable TextureAtlasSprite spray(final Identifier texture, final String kind) {
		Identifier id = LeafSprays.of(texture, kind);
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
		Look look = new Look(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
		for (BlockStateModelPart part : parts) {
			for (BakedQuad quad : part.getQuads(Direction.NORTH)) {
				TextureAtlasSprite plain = quad.materialInfo().sprite();
				TextureAtlasSprite spray = spray(plain.contents().name());
				TextureAtlasSprite strand = spray(plain.contents().name(), "strand");
				if (strand != null) {
					look.strands.add(new Layer(strand, quad.materialInfo().tintIndex()));
				}

				TextureAtlasSprite snowed = spray(plain.contents().name(), LeafSprays.SNOWED);
				if (snowed != null) {
					look.snowed.add(new Layer(snowed, -1));
				}

				(spray == null ? look.hung : look.sprays).add(new Layer(spray == null ? plain : spray, quad.materialInfo().tintIndex()));
			}
		}

		LOOKS.put(model, look);
		return look;
	}

	static int hash(final BlockPos pos) {
		return Twigs.hash(pos);
	}

	/** Behind these there is nothing to see. */
	private static boolean closes(final BlockState neighbour) {
		return neighbour.getBlock() instanceof LeavesBlock || neighbour.isSolidRender() || Trunks.is(neighbour);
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
		emit(emitter, layer, middle, right, up, turn, lit, dim, -1.0F, 1.0F, -1.0F, 0.0F);
	}

	/** @param left   and {@code end}, {@code low}: only this part of it, from -1 to 1
	 * @param before how far in front of itself each side is */
	private static void emit(final QuadEmitter emitter, final Layer layer, final Vector3f middle, final Vector3f right, final Vector3f up, final int turn, final int lit, final int dim,
		final float left, final float end, final float low, final float before) {
		Vector3f front = new Vector3f(right).cross(up).normalize(before);
		for (int side = 0; side < 2; side++) {
			for (int corner = 0; corner < 4; corner++) {
				int at = side == 0 ? corner : 3 - corner;
				float u = at == 2 || at == 3 ? end : left;
				float v = at == 0 || at == 3 ? 1.0F : low;
				float out = side == 0 ? 1.0F : -1.0F;
				float x = middle.x + right.x * u + up.x * v + front.x * out;
				float y = middle.y + right.y * u + up.y * v + front.y * out;
				float z = middle.z + right.z * u + up.z * v + front.z * out;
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

		private BlockStateModel now(final BlockState state, final BlockPos pos) {
			return this.wrapped instanceof LeafSeasons.Leaves seasonal ? seasonal.now(state, pos) : this.wrapped;
		}

		@Override
		public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			Vector3f sway = YoungTrunkModel.sway(level, pos, state);
			if (sway == null) {
				this.emit(emitter, level, pos, state, random, cull);
				return;
			}

			emitter.pushTransform(quad -> {
				for (int corner = 0; corner < 4; corner++) {
					quad.pos(corner, quad.x(corner) + sway.x, quad.y(corner) + sway.y, quad.z(corner) + sway.z);
				}

				return true;
			});
			this.emit(emitter, level, pos, state, random, cull);
			emitter.popTransform();
		}

		private void emit(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			String wood = LeafSeasons.bareWood(state, pos);
			if (state.is(Plants.WILLOW.leaves()) && AshesConfig.get().bushyLeaves && (wood != null || isOn())) {
				int open = openSides(level, pos, new BlockPos.MutableBlockPos());
				if (open != 0) {
					WillowTwigs.crown(emitter, pos, knot(pos), open, wood != null);
				}

				branch(emitter, level, pos, state, Twigs.from(level, pos, state), 2);
				return;
			}

			if (wood != null && AshesConfig.get().bushyLeaves) {
				bough(emitter, level, pos, state, wood);
				return;
			}

			BlockStateModel leaves = this.now(state, pos);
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

			boolean hangs = !look.strands.isEmpty() && (open & 1 << Direction.DOWN.ordinal()) != 0;
			if (!look.strands.isEmpty() && state.getValue(LeavesBlock.DISTANCE) > 1 && Twigs.from(level, pos, state) == Direction.UP) {
				strands(emitter, pos, look, 0.5F);
			} else if (open == 0) {
				inside(emitter, level, pos, state, random, leaves, cull);
			} else {
				tuft(emitter, pos, look, open);
				if (hangs) {
					strands(emitter, pos, look, 0.1F);
				}

				if (state.getValue(LeavesBlock.DISTANCE) <= SEEN) {
					Direction from = Twigs.from(level, pos, state);
					branch(emitter, level, pos, state, from);
					if (state.getValue(LeavesBlock.DISTANCE) == 1 && Integer.bitCount(open) >= LOOSE) {
						clothe(emitter, pos, look, new Vector3f(root(level, pos, from)).lerp(knot(pos), 0.55F));
					}
				}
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

	/** Of the leaves in a block: a little to the open sides. */
	private static Vector3f middle(final int hash, final int open) {
		Vector3f middle = new Vector3f(0.5F + part(hash, 0) * 2.0F * STRAYS, 0.5F + part(hash, 8) * 2.0F * STRAYS, 0.5F + part(hash, 16) * 2.0F * STRAYS);
		for (Direction side : SIDES) {
			if ((open & 1 << side.ordinal()) != 0) {
				middle.add(side.getStepX() * OUTWARD, side.getStepY() * OUTWARD, side.getStepZ() * OUTWARD);
			}
		}

		return middle;
	}

	private static void tuft(final QuadEmitter emitter, final BlockPos pos, final Look look, final int open) {
		int hash = hash(pos);
		Vector3f middle = middle(hash, open);
		int closed = 6 - Integer.bitCount(open);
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

	/** Leaves along the twig, so that a bunch with little around it does not float beside its tree. */
	private static void clothe(final QuadEmitter emitter, final BlockPos pos, final Look look, final Vector3f middle) {
		int hash = hash(pos);
		Vector3f[] tuft = TUFTS[(hash >>> 24) + 1 & VARIANTS - 1];
		for (int spray = 0; spray < 2; spray++) {
			for (Layer layer : look.sprays) {
				emit(emitter, layer, middle, new Vector3f(tuft[spray * 2]).mul(SMALLER), new Vector3f(tuft[spray * 2 + 1]).mul(SMALLER), hash >>> 5 + spray * 3, grey(0.95F), grey(0.72F));
			}
		}
	}

	/** Small tufts of the leaves of some tree, for what has leaves and is no leaf block. */
	static void sprigs(final QuadEmitter emitter, final BlockPos pos, final BlockState leaves, final List<Vector3f> middles, final float size) {
		if (LeafSeasons.bareWood(leaves, pos) != null || !(Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(leaves) instanceof Leaves model)) {
			return;
		}

		Look look = look(model.now(leaves, pos));
		int hash = hash(pos);
		for (int i = 0; i < middles.size(); i++) {
			Vector3f[] tuft = TUFTS[hash + i * 17 & VARIANTS - 1];
			for (int spray = 0; spray < 2; spray++) {
				for (Layer layer : look.sprays) {
					emit(emitter, layer, middles.get(i), new Vector3f(tuft[spray * 2]).mul(size), new Vector3f(tuft[spray * 2 + 1]).mul(size), hash >>> i, grey(1.0F), grey(0.8F));
				}
			}
		}
	}

	/** A bare twig with its side twigs, from its root to its tip. Drawn as two pictures through each other. */
	static void twig(final QuadEmitter emitter, final Vector3f root, final Vector3f tip, final String wood, final int hash) {
		Vector3f up = new Vector3f(tip).sub(root).mul(0.5F);
		Vector3f along = new Vector3f(up).normalize();
		Vector3f across = new Vector3f(up).cross(Math.abs(along.y) > 0.8F ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F)).normalize(up.length());
		across.rotateAxis(part(hash, 4) * Mth.PI, along.x, along.y, along.z);
		Layer twigs = new Layer(sprite(Ashes.id("block/twigs_" + wood)), -1);
		for (int side = 0; side < 2; side++) {
			emit(emitter, twigs, new Vector3f(root).add(up), across, up, hash >>> side & 4, grey(1.0F), grey(0.85F));
			across = new Vector3f(across).rotateAxis(Mth.HALF_PI, along.x, along.y, along.z);
		}
	}

	/** Twigs that hang straight down, with their leaves along them. */
	private static void strands(final QuadEmitter emitter, final BlockPos pos, final Look look, final float height) {
		// The same all the way down, so that they are long twigs and not a pile of short ones.
		int column = hash(pos.atY(0));
		int hash = hash(pos);
		for (int strand = 0; strand < 2; strand++) {
			float turn = Mth.PI * (part(column, strand * 8) + 0.5F + 0.5F * strand);
			Vector3f middle = new Vector3f(0.5F + part(column, 4 + strand * 6) * 2.0F * SWAYS, height, 0.5F + part(column, 10 + strand * 6) * 2.0F * SWAYS);
			Vector3f right = new Vector3f(Mth.cos(turn), 0.0F, Mth.sin(turn));
			Vector3f up = new Vector3f(part(hash, strand * 5) * 0.12F, STRAND * 0.5F, part(hash, 7 + strand * 5) * 0.12F);
			for (Layer layer : look.strands) {
				emit(emitter, layer, middle, right, up, hash >>> strand & 4, grey(1.0F), grey(0.88F));
			}
		}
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

	private static Vector3f knot(final BlockPos pos) {
		return new Vector3f(Twigs.knot(pos, Direction.Axis.X), Twigs.knot(pos, Direction.Axis.Y), Twigs.knot(pos, Direction.Axis.Z));
	}

	/** Where a bough comes from, seen from this block. */
	private static Vector3f root(final BlockAndTintGetter level, final BlockPos pos, final Direction from) {
		BlockPos next = pos.relative(from);
		BlockState there = level.getBlockState(next);
		Vector3f root = new Vector3f(from.getStepX(), from.getStepY(), from.getStepZ());
		if (there.getBlock() instanceof LeavesBlock) {
			return root.add(knot(next));
		}

		// Out of the wood it goes up a little.
		Quarter quarter = there.getValueOrElse(TrunkBlock.QUARTER, Quarter.WHOLE);
		return quarter == Quarter.WHOLE ? root.add(0.5F, 0.35F, 0.5F) : root.add(0.25F + 0.5F * quarter.cornerX(), 0.35F, 0.25F + 0.5F * quarter.cornerZ());
	}

	private static void branch(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState leaves, final Direction from) {
		branch(emitter, level, pos, leaves, from, 0);
	}

	/** @param thinner by so many steps from the trunk */
	private static void branch(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState leaves, final Direction from, final int thinner) {
		int steps = leaves.getValue(LeavesBlock.DISTANCE);
		if (steps >= LeavesBlock.DECAY_DISTANCE) {
			return;
		}

		TextureAtlasSprite bark = BARK.computeIfAbsent(leaves.getBlock(), block -> {
			YoungTree kind = YoungTree.of(block.defaultBlockState());
			return bark((kind == null ? Blocks.OAK_LOG : kind.log()).defaultBlockState());
		});
		Limbs.limb(emitter, bark, root(level, pos, from), knot(pos), Twigs.thick(steps - 1 + thinner), Twigs.thick(steps + thinner), steps == 1 ? 4 : 3);
	}

	private static void bough(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final String wood) {
		int hash = hash(pos);
		Direction from = Twigs.from(level, pos, state);
		Vector3f here = knot(pos);
		Vector3f root = root(level, pos, from);
		Vector3f along = new Vector3f(here).sub(root).normalize();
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
		branch(emitter, level, pos, state, from);
		if ((hash >>> 9 & 1) == 0) {
			emit(emitter, twigs, middle, upright, up, hash >>> 1 & 4, lit, dim);
		}
	}

	static TextureAtlasSprite bark(final BlockState wood) {
		return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(wood).particleMaterial().sprite();
	}

	/** Snow on a crown lies on the leaves themselves: on the upper part of every spray, down to a ragged edge, and thickest in the middle. */
	private static final class SnowOnLeaves extends WrapperBlockStateModel {
		private static final int STRIPS = 5;
		private static final float LIES_ON = 0.015F;

		private SnowOnLeaves(final BlockStateModel snow) {
			super(snow);
		}

		@Override
		public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			BlockPos under = pos.below();
			BlockState leaves = level.getBlockState(under);
			TextureAtlasSprite patch = isOn() && leaves.getBlock() instanceof LeavesBlock ? spray(this.particleMaterial().sprite().contents().name()) : null;
			if (patch == null) {
				this.wrapped.emitQuads(emitter, level, pos, state, random, cull);
				return;
			}

			int hash = hash(under);
			int layers = state.getValue(SnowLayerBlock.LAYERS);
			Vector3f middle = middle(hash, openSides(level, under, new BlockPos.MutableBlockPos())).sub(0.0F, 1.0F, 0.0F);
			Vector3f[] tuft = TUFTS[hash >>> 24 & VARIANTS - 1];
			int lit = -1;
			int dim = grey(0.86F);
			if (Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(leaves) instanceof Leaves model) {
				for (Layer snow : look(model.now(leaves, under)).snowed) {
					emit(emitter, snow, middle, tuft[4], tuft[5], hash >>> 6, lit, dim, -1.0F, 1.0F, -1.0F, 2.0F * LIES_ON);
					for (int spray = 0; spray < 2; spray++) {
						Vector3f right = tuft[spray * 2];
						Vector3f up = tuft[spray * 2 + 1];
						for (int strip = 0; strip < STRIPS; strip++) {
							// Lower where the spray leans down, because there it is as far from the top.
							float left = 2.0F * strip / STRIPS - 1.0F;
							float low = 0.15F + 0.7F * part(hash * 31 + strip * 7919 + spray * 104_729, 9) - (left + 1.0F / STRIPS) * right.y / Math.max(0.4F, up.y) - 0.08F * layers;
							if (low < 0.95F) {
								emit(emitter, snow, middle, right, up, hash >>> spray * 3, lit, dim, left, left + 2.0F / STRIPS, Math.max(-1.0F, low), LIES_ON);
							}
						}
					}
				}
			}

			// What fell between the leaves.
			float size = 0.5F + 0.06F * layers;
			emit(emitter, new Layer(patch, -1), new Vector3f(middle).add(0.0F, 0.18F + 0.05F * layers, 0.0F), new Vector3f(tuft[4]).mul(size), new Vector3f(tuft[5]).mul(size), hash, lit, dim);
		}

		@Override
		public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
			return null;
		}
	}
}
