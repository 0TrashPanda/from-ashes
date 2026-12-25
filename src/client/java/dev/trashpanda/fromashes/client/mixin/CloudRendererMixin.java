package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.client.weather.FarSky;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clouds stand where the weather puts them and drift with the wind. Another mod may draw its own clouds, then nothing of this is needed. */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
	@Shadow
	private boolean needsRebuild;
	@Shadow
	private CloudRenderer.TextureData texture;
	/** What the resource pack has, while ours is in its place. */
	@Unique
	private CloudRenderer.TextureData fromAshes$ofThePack;

	/** Only for as long as vanilla builds its clouds, or another mod in its place. */
	@Inject(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V", at = @At("HEAD"), require = 0)
	private void fromAshes$cloudsOfTheWeather(final CallbackInfo info) {
		if (FarSky.takeCloudsChanged()) {
			this.needsRebuild = true;
		}

		this.fromAshes$ofThePack = this.texture;
		if (this.texture != null && FarSky.clouds() != null) {
			this.texture = FarSky.clouds();
		}
	}

	@Inject(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V", at = @At("RETURN"), require = 0)
	private void fromAshes$cloudsOfThePack(final CallbackInfo info) {
		this.texture = this.fromAshes$ofThePack;
	}

	/** Vanilla lets the clouds drift by moving the camera the other way, and adds a bit to z. */
	@ModifyVariable(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V", at = @At("HEAD"), argsOnly = true, require = 0)
	private Vec3 fromAshes$drift(final Vec3 camera, final @Local(argsOnly = true, ordinal = 1) float partialTicks) {
		return FarSky.clouds() == null ? camera : new Vec3(camera.x - FarSky.driftX(partialTicks), camera.y, camera.z - 3.96 - FarSky.driftZ(partialTicks));
	}

	@ModifyVariable(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V", at = @At("HEAD"), argsOnly = true, require = 0)
	private long fromAshes$ownDrift(final long gameTime) {
		return FarSky.clouds() == null ? gameTime : 0L;
	}
}
