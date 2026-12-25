package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.client.HaulingClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	/** Vanilla acts when the button goes down. A grip starts only when it stays down. */
	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void fromAshes$takeHold(final CallbackInfo info) {
		if (HaulingClient.use((Minecraft) (Object) this)) {
			info.cancel();
		}
	}
}
