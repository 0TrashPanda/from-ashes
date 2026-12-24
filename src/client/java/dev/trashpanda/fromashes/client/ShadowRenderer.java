package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.trashpanda.fromashes.climate.Sun;
import dev.trashpanda.fromashes.climate.SunPath;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.shadows.ShadowPostBlockEntity;
import dev.trashpanda.fromashes.shadows.Shadows;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.DoubleStream;

/** Lays the shadow of a post on the ground. It follows the sun that the sky shows. */
public final class ShadowRenderer implements BlockEntityRenderer<ShadowPostBlockEntity, ShadowRenderer.State> {
	private static final Identifier SHADE = Ashes.id("textures/block/shade.png");
	private static final float HALF_WIDTH = 1.0F / 16.0F;
	private static final float DARKNESS = 0.45F;
	/** Just above the ground, or both flicker. */
	private static final float LIFT = 0.01F;
	/** Loose rocks and the like do not stop a shadow. */
	private static final double LOW = 0.25;

	@Override
	public State createRenderState() {
		return new State();
	}

	/** The end of the shadow can be in view while the post is not. */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public void extractRenderState(final ShadowPostBlockEntity post, final State state, final float partialTicks, final Vec3 camera, final ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(post, state, partialTicks, camera, breaking);
		state.pieces.clear();
		Level level = post.getLevel();
		Vec3 shadow = level == null ? null : Shadows.shadow(level, post.getBlockPos());
		if (shadow == null || shadow.horizontalDistance() < 1.0E-3) {
			return;
		}

		BlockPos foot = post.getBlockPos();
		float length = (float) shadow.horizontalDistance();
		state.x = (float) shadow.x / length;
		state.z = (float) shadow.z / length;
		// A sun that is about to set hardly throws a shadow.
		state.darkness = DARKNESS * Math.min(1.0F, 6.0F * SunPath.height(Sun.tilt(level), Sun.angle(level, foot)));

		// One piece for every block it crosses, because snow may lie on one and not on the next.
		float end = Math.min(length, Shadows.REACH);
		double[] cuts = DoubleStream.concat(DoubleStream.of(0.0, end), DoubleStream.concat(crossings(state.x, end), crossings(state.z, end))).sorted().toArray();
		for (int i = 1; i < cuts.length; i++) {
			float from = (float) cuts[i - 1];
			float to = (float) cuts[i];
			if (to - from < 1.0E-4F) {
				continue;
			}

			float middle = (from + to) / 2.0F;
			float height = ground(level, foot.offset(Mth.floor(0.5F + middle * state.x), 0, Mth.floor(0.5F + middle * state.z)));
			if (height < 0.0F) {
				break;
			}

			state.pieces.add(new Piece(from, to, height + LIFT));
		}
	}

	/** Distances at which a line from the middle of a block enters the next ones. */
	private static DoubleStream crossings(final float direction, final float end) {
		double each = Math.abs(direction);
		return each < 1.0E-3 ? DoubleStream.empty() : DoubleStream.iterate(0.5 / each, at -> at < end, at -> at + 1.0 / each);
	}

	/** How high the ground is in this block, or -1 where the shadow ends: at a wall or a drop. */
	private static float ground(final Level level, final BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) || !state.getFluidState().isEmpty()) {
			return -1.0F;
		}

		if (state.is(Blocks.SNOW)) {
			return state.getValue(SnowLayerBlock.LAYERS) / 8.0F;
		}

		VoxelShape shape = state.getCollisionShape(level, pos);
		return shape.isEmpty() || shape.max(Direction.Axis.Y) <= LOW ? 0.0F : -1.0F;
	}

	@Override
	public void submit(final State state, final PoseStack poses, final SubmitNodeCollector collector, final CameraRenderState camera) {
		if (state.pieces.isEmpty()) {
			return;
		}

		List<Piece> pieces = List.copyOf(state.pieces);
		float x = state.x;
		float z = state.z;
		float darkness = state.darkness;
		int light = state.lightCoords;
		collector.submitCustomGeometry(poses, RenderTypes.entityTranslucent(SHADE), (pose, vertices) -> {
			for (Piece piece : pieces) {
				vertex(pose, vertices, x, z, piece.from, -HALF_WIDTH, piece.height, darkness, light);
				vertex(pose, vertices, x, z, piece.from, HALF_WIDTH, piece.height, darkness, light);
				vertex(pose, vertices, x, z, piece.to, HALF_WIDTH, piece.height, darkness, light);
				vertex(pose, vertices, x, z, piece.to, -HALF_WIDTH, piece.height, darkness, light);
			}
		});
	}

	private static void vertex(final PoseStack.Pose pose, final VertexConsumer vertices, final float x, final float z, final float along, final float aside,
		final float height, final float darkness, final int light) {
		float fade = Math.clamp(Shadows.REACH - along, 0.0F, 1.0F);
		vertices.addVertex(pose, 0.5F + along * x - aside * z, height, 0.5F + along * z + aside * x)
			.setColor(0.0F, 0.0F, 0.0F, darkness * fade)
			.setUv(0.5F, 0.5F)
			.setOverlay(OverlayTexture.NO_OVERLAY)
			.setLight(light)
			.setNormal(pose, 0.0F, 1.0F, 0.0F);
	}

	private record Piece(float from, float to, float height) {
	}

	public static final class State extends BlockEntityRenderState {
		private final List<Piece> pieces = new ArrayList<>();
		private float x;
		private float z;
		private float darkness;
	}
}
