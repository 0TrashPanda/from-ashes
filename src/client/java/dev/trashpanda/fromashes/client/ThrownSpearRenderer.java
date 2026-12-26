package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.trashpanda.fromashes.tools.ThrownSpear;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

/** The spear as it looks in the hand, with its point where the entity is. */
public final class ThrownSpearRenderer extends EntityRenderer<ThrownSpear, ThrownSpearRenderer.State> {
	/** Two blocks from corner to corner of the picture. */
	private static final float SCALE = 1.4F;
	/** From the middle of the picture to the point, less the part that sits in whatever it hit. */
	private static final float BACK = 0.65F;

	private final ItemModelResolver items;

	public ThrownSpearRenderer(final EntityRendererProvider.Context context) {
		super(context);
		this.items = context.getItemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(final ThrownSpear spear, final State state, final float partialTicks) {
		super.extractRenderState(spear, state, partialTicks);
		this.items.updateForNonLiving(state.item, spear.spear(), ItemDisplayContext.NONE, spear);
		state.yRot = spear.getYRot(partialTicks);
		state.xRot = spear.getXRot(partialTicks);
		state.shake = Math.max(0.0F, spear.shakeTime - partialTicks);
	}

	@Override
	public void submit(final State state, final PoseStack poses, final SubmitNodeCollector collector, final CameraRenderState camera) {
		poses.pushPose();
		poses.rotateDegrees(Axis.YP, state.yRot - 90.0F);
		poses.rotateDegrees(Axis.ZP, state.xRot - Mth.sin(state.shake * 3.0F) * state.shake);
		poses.translate(-BACK, 0.0F, 0.0F);
		// Lying flat on its side it would be a line from above, and standing on its edge a line from beside it.
		poses.rotateDegrees(Axis.XP, 45.0F);
		// The point of the picture is up left.
		poses.rotateDegrees(Axis.ZP, -135.0F);
		poses.scale(SCALE, SCALE, SCALE);
		state.item.submit(poses, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}

	@Override
	protected AABB getBoundingBoxForCulling(final ThrownSpear spear, final float partialTicks) {
		return super.getBoundingBoxForCulling(spear, partialTicks).inflate(2.0);
	}

	public static final class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float yRot;
		float xRot;
		float shake;
	}
}
