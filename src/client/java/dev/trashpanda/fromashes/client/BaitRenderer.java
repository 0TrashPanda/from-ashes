package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.trashpanda.fromashes.traps.TrapBlockEntity;
import dev.trashpanda.fromashes.traps.Traps;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Shows the food lying on a trap. */
public final class BaitRenderer implements BlockEntityRenderer<TrapBlockEntity, BaitRenderer.State> {
	private static final float SIZE = 0.35F;
	private final ItemModelResolver items;

	public BaitRenderer(final BlockEntityRendererProvider.Context context) {
		this.items = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(final TrapBlockEntity trap, final State state, final float partialTicks, final Vec3 camera, final ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(trap, state, partialTicks, camera, breaking);
		int seed = (int) trap.getBlockPos().asLong();
		// Just above the ground, or on top of the brushwood.
		state.height = trap.getBlockState().is(Traps.SNARE) ? 0.02F : 1.02F;
		state.turn = Math.floorMod(seed * 37, 360);
		this.items.updateForTopItem(state.item, trap.bait(), ItemDisplayContext.FIXED, trap.getLevel(), null, seed);
	}

	@Override
	public void submit(final State state, final PoseStack poses, final SubmitNodeCollector collector, final CameraRenderState camera) {
		if (state.item.isEmpty()) {
			return;
		}

		poses.pushPose();
		poses.translate(0.5F, state.height, 0.5F);
		poses.rotateDegrees(Axis.YP, state.turn);
		poses.rotateDegrees(Axis.XP, 90.0F);
		poses.scale(SIZE, SIZE, SIZE);
		state.item.submit(poses, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		poses.popPose();
	}

	public static final class State extends BlockEntityRenderState {
		private final ItemStackRenderState item = new ItemStackRenderState();
		private float height;
		private float turn;
	}
}
