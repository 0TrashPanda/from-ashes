package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.climate.SnowCover;
import dev.trashpanda.fromashes.trunks.BoughBlock;
import dev.trashpanda.fromashes.trunks.From;
import dev.trashpanda.fromashes.trunks.LivingWood;
import dev.trashpanda.fromashes.trunks.LyingTrunkBlock;
import dev.trashpanda.fromashes.trunks.Quarter;
import dev.trashpanda.fromashes.trunks.TrunkBlock;
import dev.trashpanda.fromashes.trunks.Trunks;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Draws round wood that gets thinner: trunks, boughs, and the twigs inside leaves. Each piece fits on the one that it grows from. */
final class Limbs {
	/** A trunk has eight sides, a bough five. */
	static final int ROUND = 8;
	private static final int BOUGH = 5;
	/** Wider at the ground. */
	static final float FLARE = 1.27F;
	/** Less for a great trunk, which is wide enough. */
	private static final float GREAT_FLARE = 1.15F;
	private static final float GREATEST = 1.12F;
	static final float TIP = 0.035F;
	/** The bark of a great trunk has so many sides in each of its quarters. */
	private static final int QUARTER = 3;

	private Limbs() {
	}

	/** Lighter from above, as every block. */
	static int shade(final float x, final float y, final float z) {
		return BushyLeaves.grey(0.6F * x * x + 0.8F * z * z + (y > 0.0F ? 1.0F : 0.5F) * y * y);
	}

	static void corner(final QuadEmitter emitter, final int corner, final float x, final float y, final float z, final TextureAtlasSprite sprite, final float u, final float v, final int color) {
		emitter.pos(corner, x, y, z);
		emitter.uv(corner, sprite.getU(Math.clamp(u, 0.0F, 1.0F)), sprite.getV(Math.clamp(v, 0.0F, 1.0F)));
		emitter.color(corner, color);
	}

	static void done(final QuadEmitter emitter) {
		BushyLeaves.finish(emitter, -1);
		emitter.emit();
	}

	/** A round piece of wood, open at both ends. Thick and thin are from its middle to its sides. */
	static void limb(final QuadEmitter emitter, final TextureAtlasSprite bark, final Vector3f from, final Vector3f to, final float thick, final float thin, final int sides) {
		Vector3f along = new Vector3f(to).sub(from);
		float length = along.length();
		if (length < 0.01F) {
			return;
		}

		along.div(length);
		// The first side of a trunk looks to the south.
		Vector3f front = Math.abs(along.y) > 0.9F ? new Vector3f(0.0F, 0.0F, 1.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
		Vector3f right = new Vector3f(along).cross(front).normalize();
		front.set(right).cross(along).normalize();
		float half = Mth.PI / sides;
		float edge = 1.0F / Mth.cos(half);
		// Bark is not stretched, and no side looks like the next.
		float wide = Math.min(0.5F, 2.0F * thick * Mth.sin(half) * edge);
		float high = Math.max(0.0F, 1.0F - length);
		for (int side = 0; side < sides; side++) {
			float middle = 2.0F * half * side;
			float ax = Mth.sin(middle - half) * edge;
			float ay = Mth.cos(middle - half) * edge;
			float bx = Mth.sin(middle + half) * edge;
			float by = Mth.cos(middle + half) * edge;
			float x = Mth.sin(middle);
			float y = Mth.cos(middle);
			int color = shade(right.x * x + front.x * y, right.y * x + front.y * y, right.z * x + front.z * y);
			float u = barkFrom(side, wide);
			at(emitter, 0, to, right, front, ax * thin, ay * thin, bark, u, high, color);
			at(emitter, 1, from, right, front, ax * thick, ay * thick, bark, u, 1.0F, color);
			at(emitter, 2, from, right, front, bx * thick, by * thick, bark, u + wide, 1.0F, color);
			at(emitter, 3, to, right, front, bx * thin, by * thin, bark, u + wide, high, color);
			done(emitter);
		}
	}

	/** Where in the picture one side of round wood begins, so that no side looks like the next. */
	static float barkFrom(final int side, final float wide) {
		return side * 0.3125F % (1.0F - wide);
	}

	private static void at(final QuadEmitter emitter, final int corner, final Vector3f middle, final Vector3f right, final Vector3f front, final float x, final float y, final TextureAtlasSprite sprite, final float u, final float v, final int color) {
		corner(emitter, corner, middle.x + right.x * x + front.x * y, middle.y + right.y * x + front.y * y, middle.z + right.z * x + front.z * y, sprite, u, v, color);
	}

	/** Where it was cut. */
	static void cut(final QuadEmitter emitter, final TextureAtlasSprite rings, final float y, final float radius, final int sides, final boolean up) {
		int color = BushyLeaves.grey(up ? 1.0F : 0.5F);
		float edge = radius / Mth.cos(Mth.PI / sides);
		// Strips of four corners, all from the first one.
		for (int second = 1; second < sides - 1; second += 2) {
			int[] quad = {0, second, second + 1, second + 2};
			for (int i = 0; i < 4; i++) {
				float angle = Mth.TWO_PI * (quad[up ? i : 3 - i] + 0.5F) / sides;
				float x = Mth.sin(angle);
				float z = Mth.cos(angle);
				// All the rings, however thin it is.
				corner(emitter, i, 0.5F + x * edge, y, 0.5F + z * edge, rings, 0.5F + 0.45F * x, 0.5F + 0.45F * z, color);
			}

			done(emitter);
		}
	}

	/** The end of a trunk that lies on the ground. */
	private static void face(final QuadEmitter emitter, final TextureAtlasSprite rings, final Direction side, final float high, final float radius) {
		int color = BushyLeaves.grey(side.getAxis() == Direction.Axis.X ? 0.6F : 0.8F);
		float edge = radius / Mth.cos(Mth.PI / ROUND);
		boolean alongX = side.getAxis() == Direction.Axis.X;
		boolean ahead = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
		for (int second = 1; second < ROUND - 1; second += 2) {
			int[] quad = {0, second, second + 1, second + 2};
			for (int i = 0; i < 4; i++) {
				float angle = Mth.TWO_PI * (quad[ahead == alongX ? i : 3 - i] + 0.5F) / ROUND;
				float across = Mth.sin(angle);
				float up = Mth.cos(angle);
				float x = alongX ? ahead ? 1.0F : 0.0F : 0.5F + across * edge;
				float z = alongX ? 0.5F + across * edge : ahead ? 1.0F : 0.0F;
				corner(emitter, i, x, high + up * edge, z, rings, 0.5F + 0.45F * across, 0.5F - 0.45F * up, color);
			}

			done(emitter);
		}
	}

	/** Snow around it lies up to the bark, where the ground would show as a square hole. */
	static void snow(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos) {
		// Around a thin one the snow is really there, and drawn with it.
		if (SnowCover.holds(level.getBlockState(pos))) {
			return;
		}

		int snowy = 0;
		int layers = SnowLayerBlock.MAX_HEIGHT;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockState beside = level.getBlockState(pos.relative(side));
			if (beside.is(Blocks.SNOW)) {
				snowy++;
				layers = Math.min(layers, beside.getValue(SnowLayerBlock.LAYERS));
			}
		}

		if (snowy < 2) {
			return;
		}

		float height = layers / 8.0F;
		Material.Baked snow = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(Blocks.SNOW.defaultBlockState()).particleMaterial();
		for (Direction side : Direction.values()) {
			if (side == Direction.DOWN || side != Direction.UP && level.getBlockState(pos.relative(side)).is(Blocks.SNOW)) {
				continue;
			}

			emitter.square(side, 0.0F, 0.0F, 1.0F, side == Direction.UP ? 1.0F : height, side == Direction.UP ? 1.0F - height : 0.0F);
			emitter.materialBake(snow, MutableQuadView.BAKE_LOCK_UV);
			emitter.color(-1, -1, -1, -1);
			emitter.cullFace(side == Direction.UP ? null : side);
			emitter.emit();
		}
	}

	/** The same log without its bark. */
	static Block stripped(final Block log) {
		Identifier id = BuiltInRegistries.BLOCK.getKey(log);
		return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(id.getNamespace(), "stripped_" + id.getPath()));
	}

	static TextureAtlasSprite rings(final BlockState log) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(log);
		model.collectParts(RandomSource.create(0L), parts);
		for (BlockStateModelPart part : parts) {
			for (Direction side : new Direction[]{Direction.UP, null}) {
				for (BakedQuad quad : part.getQuads(side)) {
					if (quad.direction() == Direction.UP) {
						return quad.materialInfo().sprite();
					}
				}
			}
		}

		return model.particleMaterial().sprite();
	}

	static void quarter(final QuadEmitter emitter, final TextureAtlasSprite bark, final Quarter quarter, final float foot, final float top, final float height, final @Nullable TextureAtlasSprite end, final @Nullable TextureAtlasSprite under) {
		// Round from the south to the east, the north and the west.
		int first = switch (quarter) {
			case WHOLE, SOUTH_EAST -> 0;
			case NORTH_EAST -> 1;
			case NORTH_WEST -> 2;
			case SOUTH_WEST -> 3;
		};
		float[] sin = new float[QUARTER + 1];
		float[] cos = new float[QUARTER + 1];
		for (int i = 0; i <= QUARTER; i++) {
			float angle = Mth.HALF_PI * (first + (float) i / QUARTER);
			sin[i] = Mth.sin(angle);
			cos[i] = Mth.cos(angle);
		}

		float x = quarter.cornerX();
		float z = quarter.cornerZ();
		// A quarter of a great trunk is up to twice as wide as the picture of its bark.
		float wide = 2.0F * Math.max(foot, top) * Mth.sin(Mth.HALF_PI / QUARTER / 2.0F);
		for (int i = 0; i < QUARTER; i++) {
			int color = shade((sin[i] + sin[i + 1]) / 2.0F, 0.0F, (cos[i] + cos[i + 1]) / 2.0F);
			float u = barkFrom(QUARTER * first + i, wide);
			float v = u + wide;
			corner(emitter, 0, x + sin[i] * top, height, z + cos[i] * top, bark, u, 1.0F - height, color);
			corner(emitter, 1, x + sin[i] * foot, 0.0F, z + cos[i] * foot, bark, u, 1.0F, color);
			corner(emitter, 2, x + sin[i + 1] * foot, 0.0F, z + cos[i + 1] * foot, bark, v, 1.0F, color);
			corner(emitter, 3, x + sin[i + 1] * top, height, z + cos[i + 1] * top, bark, v, 1.0F - height, color);
			done(emitter);
		}

		if (end != null) {
			end(emitter, end, x, height, z, sin, cos, top, true);
		}

		if (under != null) {
			end(emitter, under, x, 0.0F, z, sin, cos, foot, false);
		}
	}

	/** The corner that the four share is the middle of the rings. */
	private static void end(final QuadEmitter emitter, final TextureAtlasSprite rings, final float x, final float y, final float z, final float[] sin, final float[] cos, final float radius, final boolean up) {
		int color = BushyLeaves.grey(up ? 1.0F : 0.5F);
		for (int[] quad : new int[][]{{-1, 0, 1, 2}, {-1, 2, 3, 3}}) {
			for (int i = 0; i < 4; i++) {
				int at = quad[up ? i : 3 - i];
				float east = at < 0 ? 0.0F : sin[at];
				float south = at < 0 ? 0.0F : cos[at];
				corner(emitter, i, x + east * radius, y, z + south * radius, rings, 0.5F + 0.45F * east, 0.5F + 0.45F * south, color);
			}

			done(emitter);
		}
	}

	private static boolean isGreat(final BlockState wood) {
		return wood.getBlock() instanceof TrunkBlock && wood.getValue(TrunkBlock.QUARTER) != Quarter.WHOLE;
	}

	/** How wide a great trunk is at the bottom of this block. Its four quarters have to agree, also where only some of them stand on the ground, or there would be gaps between them. */
	private static float greatFoot(final BlockAndTintGetter level, final BlockPos pos, final Quarter quarter) {
		float widest = 0.0F;
		boolean onGround = false;
		for (Quarter other : Quarter.values()) {
			if (other == Quarter.WHOLE) {
				continue;
			}

			BlockPos beside = pos.offset(quarter.cornerX() - other.cornerX(), 0, quarter.cornerZ() - other.cornerZ());
			BlockState wood = level.getBlockState(beside);
			if (wood.getBlock() instanceof TrunkBlock && wood.getValue(TrunkBlock.QUARTER) == other) {
				BlockState below = level.getBlockState(beside.below());
				widest = Math.max(widest, radius(wood));
				onGround |= !Trunks.is(below) && below.isSolidRender();
			}
		}

		return onGround ? Math.min(GREATEST, widest * GREAT_FLARE) : widest;
	}

	/** From its middle to its bark, in blocks. */
	private static float radius(final BlockState wood) {
		return ((LivingWood) wood.getBlock()).pixels(wood) / (isGreat(wood) ? 16.0F : 32.0F);
	}

	static WrapperBlockStateModel model(final BlockStateModel model, final BlockState wood) {
		return switch (wood.getBlock()) {
			case BoughBlock _ -> new Bough(model, wood);
			case LyingTrunkBlock _ -> new Lying(model, wood);
			default -> new Trunk(model, wood);
		};
	}

	/** In the bark of its log, so no kind of tree needs a model of its own. */
	private abstract static class Wood extends WrapperBlockStateModel {
		final BlockState log;

		private Wood(final BlockStateModel model, final BlockState wood) {
			super(model);
			Block kind = wood.getValue(LivingWood.KIND).log();
			this.log = (wood.is(Trunks.STRIPPED) ? stripped(kind) : kind).defaultBlockState();
		}

		@Override
		public Material.Baked particleMaterial() {
			return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(this.log).particleMaterial();
		}

		/** Depends on its neighbours. */
		@Override
		public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
			return null;
		}
	}

	private static final class Trunk extends Wood {
		private Trunk(final BlockStateModel model, final BlockState trunk) {
			super(model, trunk);
		}

		@Override
		public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			BlockState above = level.getBlockState(pos.above());
			BlockState below = level.getBlockState(pos.below());
			Quarter quarter = state.getValue(TrunkBlock.QUARTER);
			boolean goesOn = above.getBlock() instanceof TrunkBlock && above.getValue(TrunkBlock.QUARTER) == quarter;
			boolean onWood = Trunks.is(below);
			boolean onGround = !onWood && below.isSolidRender();
			float radius = radius(state);
			float foot = onGround ? radius * FLARE : radius;
			// Its last piece ends in the leaves, unless somebody cut it there.
			boolean inLeaves = above.getBlock() instanceof LeavesBlock;
			float top = goesOn ? radius(above) : !inLeaves ? radius : TIP;
			TextureAtlasSprite bark = this.particleMaterial().sprite();
			TextureAtlasSprite end = goesOn || inLeaves && quarter == Quarter.WHOLE ? null : rings(this.log);
			TextureAtlasSprite under = onWood || onGround ? null : rings(this.log);
			if (onGround) {
				snow(emitter, level, pos);
			}

			if (quarter != Quarter.WHOLE) {
				float wide = greatFoot(level, pos, quarter);
				float next = greatFoot(level, pos.above(), quarter);
				Limbs.quarter(emitter, bark, quarter, wide, goesOn ? next : !inLeaves ? wide : 0.4F * wide, 1.0F, end, under);
				return;
			}

			float bottom = below.getBlock() instanceof BoughBlock ? -0.5F : 0.0F;
			limb(emitter, bark, new Vector3f(0.5F, bottom, 0.5F), new Vector3f(0.5F, 1.0F, 0.5F), foot, top, ROUND);
			for (Direction side : Direction.Plane.HORIZONTAL) {
				BlockState beside = level.getBlockState(pos.relative(side));
				if (beside.is(BlockTags.BEEHIVES) || beside.is(Blocks.COCOA)) {
					// Hangs on a stump of a bough.
					limb(emitter, bark, new Vector3f(0.5F), new Vector3f(0.5F + 0.55F * side.getStepX(), 0.6F, 0.5F + 0.55F * side.getStepZ()), 0.1F, 0.08F, BOUGH);
				}
			}

			if (end != null) {
				cut(emitter, end, 1.0F, top, ROUND, true);
			}

			if (under != null) {
				cut(emitter, under, 0.0F, foot, ROUND, false);
			}
		}
	}

	private static final class Lying extends Wood {
		private Lying(final BlockStateModel model, final BlockState trunk) {
			super(model, trunk);
		}

		@Override
		public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			Direction ahead = Direction.fromAxisAndDirection(state.getValue(LyingTrunkBlock.AXIS), Direction.AxisDirection.POSITIVE);
			float back = this.end(emitter, level, pos, state, ahead.getOpposite());
			float front = this.end(emitter, level, pos, state, ahead);
			Vector3f from = new Vector3f(0.5F - 0.5F * ahead.getStepX(), back, 0.5F - 0.5F * ahead.getStepZ());
			Vector3f to = new Vector3f(0.5F + 0.5F * ahead.getStepX(), front, 0.5F + 0.5F * ahead.getStepZ());
			limb(emitter, this.particleMaterial().sprite(), from, to, back, front, ROUND);
		}

		/** Returns how thick it is there. As it lies on the ground, that is also how high its middle is. */
		private float end(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final Direction side) {
			BlockState next = level.getBlockState(pos.relative(side));
			if (next.is(state.getBlock()) && next.getValue(LyingTrunkBlock.AXIS) == side.getAxis()) {
				return (radius(state) + radius(next)) / 2.0F;
			}

			face(emitter, rings(this.log), side, radius(state), radius(state));
			return radius(state);
		}
	}

	private static final class Bough extends Wood {
		private Bough(final BlockStateModel model, final BlockState bough) {
			super(model, bough);
		}

		@Override
		public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
			From from = state.getValue(BoughBlock.FROM);
			BlockState root = level.getBlockState(from.of(pos));
			// Without the wood that it grew on it ends at the side of its block.
			boolean held = Trunks.is(root);
			float out = held ? 1.0F : 0.5F;
			Vector3f middle = new Vector3f(0.5F);
			Vector3f begin = new Vector3f(from.x(), from.y(), from.z()).mul(out).add(middle);
			if (held && isGreat(root)) {
				Quarter quarter = root.getValue(TrunkBlock.QUARTER);
				begin.add(0.5F * (quarter.cornerX() - 0.5F), 0.0F, 0.5F * (quarter.cornerZ() - 0.5F));
			}

			TextureAtlasSprite bark = this.particleMaterial().sprite();
			float radius = radius(state);
			limb(emitter, bark, begin, middle, held ? Math.min(radius(root), 1.3F * radius) : radius, radius, BOUGH);
			// It ends in a point that the leaves hide. Where another one goes on, that is inside it.
			Vector3f tip = new Vector3f(middle).sub(begin).normalize(0.45F).add(middle);
			limb(emitter, bark, middle, tip, radius, 0.02F, BOUGH);
		}
	}
}
