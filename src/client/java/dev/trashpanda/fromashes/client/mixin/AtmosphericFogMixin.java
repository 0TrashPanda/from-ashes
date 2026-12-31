package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.client.weather.WeatherClient;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Morning mist around the player, and the grey inside of a cloud. */
@Mixin(AtmosphericFogEnvironment.class)
public abstract class AtmosphericFogMixin {
	@Inject(method = "setupFog", at = @At("TAIL"))
	private void fromAshes$mist(final FogData fog, final Camera camera, final ClientLevel level, final float renderDistance, final DeltaTracker deltaTracker, final CallbackInfo info) {
		float mist = WeatherClient.mist(camera.position().y);
		if (mist > 0.0F) {
			float closer = (float) Math.sqrt(mist);
			fog.environmentalStart = Mth.lerp(closer, Math.min(fog.environmentalStart, renderDistance), -10.0F);
			fog.environmentalEnd = Mth.lerp(closer, Math.min(fog.environmentalEnd, renderDistance * 1.5F), 110.0F);
		}

		float inside = WeatherClient.inside();
		if (inside > 0.0F) {
			float closer = (float) Math.sqrt(inside);
			fog.environmentalStart = Mth.lerp(closer, Math.min(fog.environmentalStart, renderDistance), -6.0F);
			fog.environmentalEnd = Mth.lerp(closer, Math.min(fog.environmentalEnd, renderDistance * 1.5F), 45.0F);
		}
	}
}
