package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.client.FireClient;
import dev.trashpanda.fromashes.client.HaulingClient;
import dev.trashpanda.fromashes.client.Joints;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void fromAshes$cutJoints(final ModelPart root, final boolean slim, final CallbackInfo info) {
		Joints.cut((PlayerModel) (Object) this);
	}

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void fromAshes$reachOut(final AvatarRenderState state, final CallbackInfo info) {
		HaulingClient.pose((PlayerModel) (Object) this, state);
		FireClient.pose((PlayerModel) (Object) this, state);
	}
}
