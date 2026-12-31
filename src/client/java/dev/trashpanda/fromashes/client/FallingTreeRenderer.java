package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.trashpanda.fromashes.youngtrees.FallingTree;
import dev.trashpanda.fromashes.youngtrees.LeaningTree;
import dev.trashpanda.fromashes.youngtrees.LeaningTreeBlock;
import dev.trashpanda.fromashes.youngtrees.LeaningTreeBlockEntity;
import dev.trashpanda.fromashes.youngtrees.Pose;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The same trunk and the same leaves as a moment ago, tipping over on the stump and sliding off it. Once something stops it, it is drawn as it will lie, and its old leaves shrink away. */
public final class FallingTreeRenderer extends EntityRenderer<FallingTree, FallingTreeRenderer.State> {
	private static final double REACH = 6.0;

	public FallingTreeRenderer(final EntityRendererProvider.Context context) {
		super(context);
	}

	/** Every part sees the others, so that they are drawn as they were in the world. */
	static final class Falling extends MovingBlockRenderState {
		private final Map<BlockPos, BlockState> parts;
		private final LeaningTreeBlockEntity.@Nullable Shown lying;

		private Falling(final Map<BlockPos, BlockState> parts, final LeaningTreeBlockEntity.@Nullable Shown lying) {
			this.parts = parts;
			this.lying = lying;
		}

		@Override
		public @Nullable Object getBlockEntityRenderData(final BlockPos pos) {
			return this.lying;
		}

		@Override
		public BlockState getBlockState(final BlockPos pos) {
			return this.parts.getOrDefault(pos, Blocks.AIR.defaultBlockState());
		}
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(final FallingTree tree, final State state, final float partialTicks) {
		super.extractRenderState(tree, state, partialTicks);
		state.foot = tree.blockPosition();
		state.parts.clear();
		state.lying = null;
		if (!(tree.level() instanceof ClientLevel level)) {
			return;
		}

		LeaningTree lying = tree.tree();
		Map<BlockPos, BlockState> parts = new HashMap<>();
		tree.parts().forEach((at, part) -> parts.put(state.foot.offset(at), part));
		boolean struck = tree.struck(partialTicks) || parts.isEmpty();
		state.leaves = tree.leaves(partialTicks);
		state.turned = LeaningTreeModel.turned(lying.to(), tree.pose(Math.min(partialTicks, tree.untilStruck())), false).mul(LeaningTreeModel.turned(lying.to(), Pose.STANDS, false).invert());
		parts.forEach((at, part) -> {
			if (!struck || part.getBlock() instanceof LeavesBlock && state.leaves > 0.0F) {
				state.parts.add(falling(level, at, part, new Falling(parts, null)));
			}
		});
		if (struck && !tree.lies(partialTicks)) {
			LeaningTree now = lying.posed(tree.pose(partialTicks));
			state.lying = falling(level, state.foot, YoungTrees.LEANING.defaultBlockState().setValue(LeaningTreeBlock.KIND, lying.kind()),
				new Falling(Map.of(), new LeaningTreeBlockEntity.Shown(now, (1 << now.pieces().size()) - 1)));
		}
	}

	private static Falling falling(final ClientLevel level, final BlockPos at, final BlockState part, final Falling falling) {
		falling.randomSeedPos = at;
		falling.blockPos = at;
		falling.blockState = part;
		falling.biome = level.getBiome(at);
		falling.cardinalLighting = level.cardinalLighting();
		falling.lightEngine = level.getLightEngine();
		return falling;
	}

	@Override
	public void submit(final State state, final PoseStack poses, final SubmitNodeCollector collector, final CameraRenderState camera) {
		if (state.lying != null) {
			poses.pushPose();
			poses.translate(-0.5F, 0.0F, -0.5F);
			collector.submitMovingBlock(poses, state.lying, state.outlineColor);
			poses.popPose();
		}

		poses.pushPose();
		poses.mulPose(state.turned);
		for (Falling part : state.parts) {
			BlockPos at = part.blockPos.subtract(state.foot);
			poses.pushPose();
			poses.translate(at.getX(), at.getY() + 0.5F, at.getZ());
			poses.scale(state.leaves, state.leaves, state.leaves);
			poses.translate(-0.5F, -0.5F, -0.5F);
			collector.submitMovingBlock(poses, part, state.outlineColor);
			poses.popPose();
		}

		poses.popPose();
		super.submit(state, poses, collector, camera);
	}

	@Override
	protected AABB getBoundingBoxForCulling(final FallingTree tree, final float partialTicks) {
		return super.getBoundingBoxForCulling(tree, partialTicks).inflate(REACH);
	}

	public static final class State extends EntityRenderState {
		private final List<Falling> parts = new ArrayList<>();
		private BlockPos foot = BlockPos.ZERO;
		/** What still stands of it, from where it stood. */
		private Matrix4f turned = new Matrix4f();
		private float leaves = 1.0F;
		private @Nullable Falling lying;
	}
}
