package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.trashpanda.fromashes.butchering.Butchering;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The round shadow is made for standing. Under somebody who lies down it sticks out at the feet. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@ModifyReturnValue(method = "getShadowRadius(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)F", at = @At("RETURN"))
	private float fromAshes$noShadowLyingDown(final float radius, final LivingEntityRenderState state) {
		return state.hasPose(Pose.SLEEPING) || state.deathTime >= 19.0F ? 0.0F : radius;
	}

	/** A carcass lies there for days, and would be bright red all that time. */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
	private void fromAshes$notRed(final LivingEntity entity, final LivingEntityRenderState state, final float partialTicks, final CallbackInfo info) {
		if (Butchering.isCarcass(entity)) {
			state.hasRedOverlay = false;
		}
	}
}
