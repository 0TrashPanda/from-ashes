package dev.trashpanda.fromashes.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.trashpanda.fromashes.client.HotRockRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.CampfireRenderer;
import net.minecraft.client.renderer.blockentity.state.CampfireRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A campfire also draws what it does to the rock around it. */
@Mixin(CampfireRenderer.class)
public abstract class CampfireRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/CampfireBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/CampfireRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("TAIL"))
	private void fromAshes$findHotRock(final CampfireBlockEntity campfire, final CampfireRenderState state, final float partialTicks, final Vec3 camera,
		final ModelFeatureRenderer.CrumblingOverlay breaking, final CallbackInfo info) {
		HotRockRenderer.extract(campfire, state);
	}

	@Inject(method = "submit(Lnet/minecraft/client/renderer/blockentity/state/CampfireRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At("TAIL"))
	private void fromAshes$drawHotRock(final CampfireRenderState state, final PoseStack poses, final SubmitNodeCollector collector, final CameraRenderState camera, final CallbackInfo info) {
		HotRockRenderer.submit(state, poses, collector);
	}
}
