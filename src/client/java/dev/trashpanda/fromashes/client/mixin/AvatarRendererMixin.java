package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.client.FireClient;
import dev.trashpanda.fromashes.client.HaulingClient;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void fromAshes$holds(final Avatar avatar, final AvatarRenderState state, final float partialTicks, final CallbackInfo info) {
		if (avatar instanceof Player player) {
			HaulingClient.extract(player, state, partialTicks);
			FireClient.extract(player, state, partialTicks);
		}
	}
}
