package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The server's rain level is one for the whole world. Where the weather is local, the game works out its own. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@WrapOperation(method = "handleGameEvent", at = {
		@At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;setRainLevel(F)V"),
		@At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;setThunderLevel(F)V")
	})
	private void fromAshes$ownSky(final ClientLevel level, final float amount, final Operation<Void> original) {
		if (!LocalWeather.isLocal(level)) {
			original.call(level, amount);
		}
	}
}
