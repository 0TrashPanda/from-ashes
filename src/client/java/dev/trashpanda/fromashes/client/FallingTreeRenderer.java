package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.trashpanda.fromashes.youngtrees.Chopping;
import dev.trashpanda.fromashes.youngtrees.FallingTree;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The same trunk and the same leaves as a moment ago, tipping over on the stump and sliding off it. */
public final class FallingTreeRenderer extends EntityRenderer<FallingTree, FallingTreeRenderer.State> {
	/** From the middle of the stump to where the broken end comes to lie, and how high that is. */
	private static final float SLIDES = 0.6F;
	private static final float LIES = 0.17F;
	private static final double REACH = 6.0;

	public FallingTreeRenderer(final EntityRendererProvider.Context context) {
		super(context);
	}

	/** Every part sees the others, so that they are drawn as they were in the world. */
	static final class Falling extends MovingBlockRenderState {
		private final Map<BlockPos, BlockState> parts;

		private Falling(final Map<BlockPos, BlockState> parts) {
			this.parts = parts;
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
		state.fallen = tree.fallen(partialTicks);
		state.to = tree.to();
		state.up = tree.up();
		state.foot = tree.blockPosition();
		state.parts.clear();
		if (!(tree.level() instanceof ClientLevel level)) {
			return;
		}

		Map<BlockPos, BlockState> parts = new HashMap<>();
		tree.parts().forEach((at, part) -> parts.put(state.foot.offset(at), part));
		parts.forEach((at, part) -> {
			Falling falling = new Falling(parts);
			falling.randomSeedPos = at;
			falling.blockPos = at;
			falling.blockState = part;
			falling.biome = level.getBiome(at);
			falling.cardinalLighting = level.cardinalLighting();
			falling.lightEngine = level.getLightEngine();
			state.parts.add(falling);
		});
	}

	@Override
	public void submit(final State state, final PoseStack poses, final SubmitNodeCollector collector, final CameraRenderState camera) {
		float slide = state.fallen * state.fallen;
		poses.pushPose();
		poses.translate(SLIDES * slide * state.to.getStepX(), slide * (state.up + LIES - Chopping.NOTCH), SLIDES * slide * state.to.getStepZ());
		poses.translate(0.0F, Chopping.NOTCH, 0.0F);
		poses.mulPose(new Matrix4f().rotation(state.fallen * Mth.HALF_PI, state.to.getStepZ(), 0.0F, -state.to.getStepX()));
		poses.translate(0.0F, -Chopping.NOTCH, 0.0F);
		for (Falling part : state.parts) {
			BlockPos at = part.blockPos.subtract(state.foot);
			poses.pushPose();
			poses.translate(at.getX() - 0.5F, at.getY(), at.getZ() - 0.5F);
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
		private Direction to = Direction.NORTH;
		private float fallen;
		private int up;
	}
}
