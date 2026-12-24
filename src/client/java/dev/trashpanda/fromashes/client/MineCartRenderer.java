package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.trashpanda.fromashes.carts.MineCart;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.AbstractMinecartRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.minecart.OldMinecartBehavior;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;

/** A box of planks on four wooden wheels, with the load showing over the rim. */
public final class MineCartRenderer extends EntityRenderer<MineCart, MineCartRenderer.State> {
	static final ModelLayerLocation LAYER = new ModelLayerLocation(Ashes.id("mine_cart"), "main");
	private static final Identifier TEXTURE = Ashes.id("textures/entity/mine_cart.png");
	private static final float LIFT = 0.375F;
	private static final double ROPE_HEIGHT = 0.4;

	private final Model model;
	private final BlockModelResolver blocks;

	public MineCartRenderer(final EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.6F;
		this.model = new Model(context.bakeLayer(LAYER));
		this.blocks = context.getBlockModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(final MineCart cart, final State state, final float partialTicks) {
		super.extractRenderState(cart, state, partialTicks);
		state.pitch = 0.0F;
		state.yaw = cart.getYRot(partialTicks);
		state.shift = Vec3.ZERO;
		if (cart.getBehavior() instanceof OldMinecartBehavior rails) {
			Vec3 here = rails.getPos(state.x, state.y, state.z);
			if (here != null) {
				Vec3 front = rails.getPosOffs(state.x, state.y, state.z, 0.3);
				Vec3 back = rails.getPosOffs(state.x, state.y, state.z, -0.3);
				front = front == null ? here : front;
				back = back == null ? here : back;
				state.shift = new Vec3(here.x - state.x, (front.y + back.y) / 2.0 - state.y, here.z - state.z);
				Vec3 along = back.subtract(front);
				if (along.lengthSqr() > 0.0) {
					along = along.normalize();
					state.yaw = (float) (Mth.atan2(along.z, along.x) * Mth.RAD_TO_DEG);
					state.pitch = (float) (Math.atan(along.y) * 73.0);
				}
			}
		}

		state.hurtTime = cart.getHurtTime() - partialTicks;
		state.hurtDir = cart.getHurtDir();
		state.damage = Math.max(cart.getDamage() - partialTicks, 0.0F);
		state.fill = cart.getDisplayOffset() / (float) MineCart.HEIGHTS;
		this.blocks.update(state.load, cart.getDisplayBlockState(), AbstractMinecartRenderer.BLOCK_DISPLAY_CONTEXT);
		this.extractRopes(cart, state, partialTicks);
	}

	private void extractRopes(final MineCart cart, final State state, final float partialTicks) {
		state.leashStates = null;
		for (int rope = 0; rope < 2; rope++) {
			int id = cart.ropeTo(rope);
			// Both carts know the rope, one draws it.
			if (id <= cart.getId() || !(cart.level().getEntity(id) instanceof MineCart other)) {
				continue;
			}

			Vec3 from = cart.getPosition(partialTicks);
			Vec3 to = other.getPosition(partialTicks);
			Vec3 toward = to.subtract(from).normalize().scale(0.62);
			EntityRenderState.LeashState leash = new EntityRenderState.LeashState();
			leash.offset = toward.add(0.0, ROPE_HEIGHT, 0.0);
			leash.start = from.add(leash.offset);
			leash.end = to.subtract(toward).add(0.0, ROPE_HEIGHT, 0.0);
			leash.slack = false;
			leash.startBlockLight = light(cart, LightLayer.BLOCK);
			leash.endBlockLight = light(other, LightLayer.BLOCK);
			leash.startSkyLight = light(cart, LightLayer.SKY);
			leash.endSkyLight = light(other, LightLayer.SKY);
			if (state.leashStates == null) {
				state.leashStates = new ArrayList<>(2);
			}

			state.leashStates.add(leash);
		}
	}

	private static int light(final Entity entity, final LightLayer layer) {
		return entity.level().getBrightness(layer, BlockPos.containing(entity.getEyePosition()));
	}

	@Override
	public void submit(final State state, final PoseStack pose, final SubmitNodeCollector nodes, final CameraRenderState camera) {
		super.submit(state, pose, nodes, camera);
		pose.pushPose();
		pose.translate(state.shift.x, state.shift.y + LIFT, state.shift.z);
		pose.rotateDegrees(Axis.YP, 180.0F - state.yaw);
		pose.rotateDegrees(Axis.ZP, -state.pitch);
		if (state.hurtTime > 0.0F) {
			pose.rotateDegrees(Axis.XP, Mth.sin(state.hurtTime) * state.hurtTime * state.damage / 10.0F * state.hurtDir);
		}

		if (!state.load.isEmpty() && state.fill > 0.0F) {
			// From the floor of the cart to a little over its rim.
			float height = Mth.lerp(state.fill, 0.08F, 0.6F);
			pose.pushPose();
			pose.translate(-0.5F, -0.125F, -0.375F);
			pose.scale(1.0F, height, 0.75F);
			state.load.submit(pose, nodes, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
			pose.popPose();
		}

		pose.scale(-1.0F, -1.0F, 1.0F);
		nodes.submitModel(this.model, state, pose, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
	}

	static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("floor", CubeListBuilder.create().texOffs(0, 12).addBox(-10.0F, -8.0F, -1.0F, 20.0F, 16.0F, 2.0F),
			PartPose.offsetAndRotation(0.0F, 3.0F, 0.0F, Mth.HALF_PI, 0.0F, 0.0F));
		CubeListBuilder end = CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, -9.0F, -1.0F, 12.0F, 9.0F, 2.0F);
		root.addOrReplaceChild("front", end, PartPose.offsetAndRotation(-9.0F, 2.0F, 0.0F, 0.0F, Mth.HALF_PI, 0.0F));
		root.addOrReplaceChild("back", end, PartPose.offsetAndRotation(9.0F, 2.0F, 0.0F, 0.0F, -Mth.HALF_PI, 0.0F));
		CubeListBuilder side = CubeListBuilder.create().texOffs(0, 32).addBox(-10.0F, -9.0F, -1.0F, 20.0F, 9.0F, 2.0F);
		root.addOrReplaceChild("left", side, PartPose.offset(0.0F, 2.0F, -7.0F));
		root.addOrReplaceChild("right", side, PartPose.offsetAndRotation(0.0F, 2.0F, 7.0F, 0.0F, Mth.PI, 0.0F));
		for (int wheel = 0; wheel < 4; wheel++) {
			boolean front = wheel % 2 == 0;
			boolean left = wheel < 2;
			root.addOrReplaceChild("wheel_" + wheel, CubeListBuilder.create().texOffs(46, 0).addBox(-2.5F, -2.5F, -0.5F, 5.0F, 5.0F, 1.0F),
				PartPose.offset(front ? -6.0F : 6.0F, 3.5F, left ? -8.5F : 8.5F));
		}

		return LayerDefinition.create(mesh, 64, 64);
	}

	private static final class Model extends EntityModel<State> {
		private Model(final ModelPart root) {
			super(root);
		}
	}

	public static final class State extends EntityRenderState {
		private final BlockModelRenderState load = new BlockModelRenderState();
		private Vec3 shift = Vec3.ZERO;
		private float yaw;
		private float pitch;
		private float hurtTime;
		private int hurtDir;
		private float damage;
		private float fill;
	}
}
