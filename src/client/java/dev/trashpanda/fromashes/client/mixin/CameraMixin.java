package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.trashpanda.fromashes.client.Squint;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
public abstract class CameraMixin {
	/** After the setting for view effects, so that squinting also works for who turned those off. */
	@ModifyExpressionValue(method = "tickFov", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;getFieldOfViewModifier(ZF)F"))
	private float fromAshes$squint(final float vanilla) {
		return vanilla * Squint.view();
	}
}
