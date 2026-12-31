package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.youngtrees.LeaningTree;
import dev.trashpanda.fromashes.youngtrees.LeaningTreeBlockEntity;
import dev.trashpanda.fromashes.youngtrees.Pose;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrunkBlock;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/** The same pieces as on flat ground, turned to where the tree leans. Where it cracked, one piece is in two halves. */
final class LeaningTreeModel extends WrapperBlockStateModel {
	private final YoungTree kind;

	LeaningTreeModel(final BlockStateModel model, final BlockState state) {
		super(model);
		this.kind = state.getValue(YoungTrunkBlock.KIND);
	}

	/** The tree as if it lay flat, so that each piece finds the ones beside it. */
	static final class Row extends MovingBlockRenderState {
		private final Map<BlockPos, BlockState> pieces = new HashMap<>();
		/** Where the crack is in the piece that is drawn now, from 0 to 1. Below zero: it has none. */
		private float crack = Pose.WHOLE;
		private @Nullable QuadTransform before;
		private @Nullable QuadTransform behind;
		private boolean flat;
		private float droop;
		private float droopBehind;

		@Override
		public BlockState getBlockState(final BlockPos pos) {
			return this.pieces.getOrDefault(pos, Blocks.AIR.defaultBlockState());
		}

		float crack() {
			return this.crack;
		}

		/** How the half before the crack is turned, or the one behind it. */
		@Nullable QuadTransform half(final boolean isBehind) {
			return isBehind ? this.behind : this.before;
		}

		/** How far its branches hang along the trunk, from 0 to 1, because its top points down. */
		float droop(final boolean isBehind) {
			return isBehind ? this.droopBehind : this.droop;
		}

		/** Whether its branches keep it off the ground. */
		boolean flat() {
			return this.flat;
		}
	}

	@Override
	public Material.Baked particleMaterial() {
		return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(this.kind.log().defaultBlockState()).particleMaterial();
	}

	/** From a tree that lies flat on the ground beside its stump to one that lies like this. Both are measured from the middle of the ground under the stump. */
	static Matrix4f turned(final Direction to, final Pose pose, final boolean behindCrack) {
		float along = behindCrack ? pose.crack() : 0.0F;
		float angle = behindCrack ? pose.angle() + pose.bent() : pose.angle();
		float out = (float) pose.x(along, 0.0) - 0.5F;
		return new Matrix4f().translate(out * to.getStepX(), (float) pose.y(along, 0.0), out * to.getStepZ())
			.rotate((float) Math.toRadians(angle), -to.getStepZ(), 0.0F, to.getStepX())
			.translate(-(0.5F + along) * to.getStepX(), 0.0F, -(0.5F + along) * to.getStepZ());
	}

	private static QuadTransform transform(final Matrix4f turn) {
		return quad -> {
			for (int corner = 0; corner < 4; corner++) {
				quad.pos(corner, turn.transformPosition(quad.copyPos(corner, new Vector3f())));
				if (quad.hasNormal(corner)) {
					quad.normal(corner, turn.transformDirection(quad.copyNormal(corner, new Vector3f())));
				}
			}

			return true;
		};
	}

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
		if (!(level.getBlockEntityRenderData(pos) instanceof LeaningTreeBlockEntity.Shown(LeaningTree tree, int pieces))) {
			return;
		}

		Row row = new Row();
		for (int i = 0; i < tree.pieces().size(); i++) {
			row.pieces.put(tree.row(i), tree.flat(i));
		}

		Pose pose = tree.pose();
		row.flat = pose.angle() == 0.0F && !pose.isCracked();
		BlockPos from = tree.foot().subtract(pos);
		for (int i = 0; i < tree.pieces().size(); i++) {
			if ((pieces & 1 << i) == 0) {
				continue;
			}

			QuadTransform whole = transform(this.placed(tree, pose, i, from, false));
			QuadTransform behind = pose.isCracked() ? transform(this.placed(tree, pose, i, from, true)) : whole;
			boolean cracked = pose.isCracked() && pose.crack() > i && pose.crack() < i + 1;
			row.crack = cracked ? pose.crack() - i : Pose.WHOLE;
			row.behind = behind;
			boolean isBehind = pose.isCracked() && pose.crack() <= i;
			row.droop = droop(pose.angle(i));
			row.droopBehind = droop(pose.angle(i + 1.0));
			BlockState flat = tree.flat(i);
			if (cracked) {
				row.before = whole;
				new FelledTrunkModel(this.wrapped, flat).emitQuads(emitter, row, tree.row(i), flat, random, cull);
				continue;
			}

			emitter.pushTransform(isBehind ? behind : whole);
			new FelledTrunkModel(this.wrapped, flat).emitQuads(emitter, row, tree.row(i), flat, random, cull);
			emitter.popTransform();
		}
	}

	private static float droop(final float angle) {
		return Math.clamp((-angle - 25.0F) / 45.0F, 0.0F, 1.0F);
	}

	/** From the block that a piece would fill on flat ground to where it is seen from the block that draws it. */
	private Matrix4f placed(final LeaningTree tree, final Pose pose, final int piece, final BlockPos from, final boolean behindCrack) {
		Direction to = tree.to();
		return new Matrix4f().translate(from.getX() + 0.5F, from.getY(), from.getZ() + 0.5F)
			.mul(turned(to, pose, behindCrack))
			.translate((piece + 1.0F) * to.getStepX() - 0.5F, 0.0F, (piece + 1.0F) * to.getStepZ() - 0.5F);
	}

	/** Depends on the tree that it belongs to. */
	@Override
	public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		return null;
	}
}
