package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.trunks.LivingWood;
import dev.trashpanda.fromashes.trunks.Trunks;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** Vines on a tree hang out of its leaves or lie on its round trunk. On a wall, which is flat, they are as they were. */
final class VineModel extends WrapperBlockStateModel {
	/** From the side of the block to the twigs that they hang on. */
	private static final float IN_LEAVES = 0.3F;
	/** So far up into the leaves they begin. */
	private static final float BEGINS = 0.4F;
	private static final float HALF = 0.42F;
	private static final int LONGEST = 24;

	VineModel(final BlockStateModel model) {
		super(model);
	}

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
		boolean onTree = false;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			onTree |= state.getValue(VineBlock.getPropertyForFace(side)) && isTree(level.getBlockState(anchor(level, pos, side)));
		}

		if (!onTree) {
			this.wrapped.emitQuads(emitter, level, pos, state, random, cull);
			return;
		}

		TextureAtlasSprite sprite = this.particleMaterial().sprite();
		int column = BushyLeaves.hash(pos.atY(0));
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (!state.getValue(VineBlock.getPropertyForFace(side))) {
				continue;
			}

			BlockPos anchor = anchor(level, pos, side);
			BlockState held = level.getBlockState(anchor);
			boolean first = anchor.getY() == pos.getY();
			float along = (float) Mth.atan2(side.getStepX(), side.getStepZ()) + Mth.HALF_PI;
			if (held.getBlock() instanceof LivingWood wood) {
				// Flat on the bark.
				float in = Math.max(0.0F, 0.5F - wood.pixels(held) / 32.0F) - 0.03F;
				hang(emitter, sprite, middle(side, in, 0.0F), along, Math.min(HALF, 0.6F * wood.pixels(held) / 16.0F), 0.0F);
			} else {
				Vector3f middle = middle(side, isTree(held) ? IN_LEAVES + 0.2F * BushyLeaves.part(column, 3) : -0.05F, 0.3F * BushyLeaves.part(column, 11));
				float askew = isTree(held) ? 0.9F * BushyLeaves.part(column, 7) : 0.0F;
				float up = first && isTree(held) ? BEGINS : 0.0F;
				hang(emitter, sprite, middle, along + askew, HALF, up);
				if (isTree(held)) {
					hang(emitter, sprite, middle, along + askew + 1.35F, 0.7F * HALF, up);
				}
			}
		}
	}

	/** What the vine on this side holds on to: beside it, or beside the vine that it hangs from. */
	private static BlockPos anchor(final BlockAndTintGetter level, final BlockPos pos, final Direction side) {
		BlockPos.MutableBlockPos at = pos.mutable();
		for (int up = 0; up < LONGEST; up++) {
			BlockPos beside = at.relative(side);
			BlockState there = level.getBlockState(beside);
			if (isTree(there) || there.isSolidRender()) {
				return beside;
			}

			BlockState above = level.getBlockState(at.move(Direction.UP));
			if (!above.is(Blocks.VINE) || !above.getValue(VineBlock.getPropertyForFace(side))) {
				return isTree(above) ? at.immutable() : beside;
			}
		}

		return pos.relative(side);
	}

	private static boolean isTree(final BlockState state) {
		return state.getBlock() instanceof LeavesBlock || Trunks.is(state) || state.is(YoungTrees.TRUNK);
	}

	/** @param in how far behind the side of the block */
	private static Vector3f middle(final Direction side, final float in, final float aside) {
		return new Vector3f(0.5F + side.getStepX() * (0.5F + in) + side.getStepZ() * aside, 0.0F, 0.5F + side.getStepZ() * (0.5F + in) + side.getStepX() * aside);
	}

	private static void hang(final QuadEmitter emitter, final TextureAtlasSprite sprite, final Vector3f middle, final float turn, final float half, final float up) {
		strip(emitter, sprite, middle, turn, half, 0.0F, 1.0F, 0.0F);
		if (up > 0.0F) {
			strip(emitter, sprite, middle, turn, half, 1.0F, 1.0F + up, 1.0F - up);
		}
	}

	private static void strip(final QuadEmitter emitter, final TextureAtlasSprite sprite, final Vector3f middle, final float turn, final float half, final float low, final float high, final float v) {
		float x = Mth.sin(turn) * half;
		float z = Mth.cos(turn) * half;
		for (int side = 0; side < 2; side++) {
			for (int corner = 0; corner < 4; corner++) {
				int at = side == 0 ? corner : 3 - corner;
				float across = at > 1 ? 1.0F : -1.0F;
				boolean top = at == 0 || at == 3;
				emitter.pos(corner, middle.x + x * across, top ? high : low, middle.z + z * across);
				emitter.uv(corner, sprite.getU(0.5F + across * Math.min(0.5F, half)), sprite.getV(top ? v : v + high - low));
				emitter.color(corner, BushyLeaves.grey(0.9F));
			}

			BushyLeaves.finish(emitter, 0);
			emitter.emit();
		}
	}

	/** Depends on what is around it. */
	@Override
	public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		return null;
	}
}
