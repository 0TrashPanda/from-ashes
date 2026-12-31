package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.trashpanda.fromashes.client.weather.CloudDrawing;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Distant Horizons turns the clouds off. The setting stays as it is, it is only read in another way. */
@Mixin(Options.class)
public abstract class OptionsMixin {
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;getCloudStatus()Lnet/minecraft/client/CloudStatus;"), require = 0)
	private CloudStatus fromAshes$cloudsBeforeFarLand(final CloudStatus vanilla) {
		return CloudDrawing.wanted(vanilla);
	}
}
