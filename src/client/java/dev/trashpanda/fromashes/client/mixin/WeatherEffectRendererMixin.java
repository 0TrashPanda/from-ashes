package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.trashpanda.fromashes.client.weather.WeatherClient;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Rain comes from where the wind comes from. */
@Mixin(WeatherEffectRenderer.class)
public abstract class WeatherEffectRendererMixin {
	/** Leans around the height of the eyes, so every column stays close to where it belongs. */
	@WrapOperation(method = "prepareInstances", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;addVertex(FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"), require = 0)
	private VertexConsumer fromAshes$slant(final VertexConsumer builder, final float x, final float y, final float z, final Operation<VertexConsumer> original) {
		return original.call(builder, x - WeatherClient.leanX() * y, y, z - WeatherClient.leanZ() * y);
	}
}
