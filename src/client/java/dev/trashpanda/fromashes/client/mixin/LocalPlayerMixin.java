package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.trashpanda.fromashes.client.HaulingClient;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
	@ModifyReturnValue(method = "isHandsBusy", at = @At("RETURN"))
	private boolean fromAshes$holdsALoad(final boolean busy) {
		return busy || HaulingClient.isBusy();
	}
}
