package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.client.HaulingClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerTravelMixin {
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void fromAshes$walkWithTheLoad(final Vec3 input, final CallbackInfo info) {
		if ((Object) this instanceof LocalPlayer player && HaulingClient.follow(player)) {
			info.cancel();
		}
	}
}
