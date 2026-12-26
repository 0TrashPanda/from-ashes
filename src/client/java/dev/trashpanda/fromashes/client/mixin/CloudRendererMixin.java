package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.trashpanda.fromashes.client.weather.CloudCells;
import dev.trashpanda.fromashes.client.weather.CloudLayer;
import dev.trashpanda.fromashes.client.weather.FarClouds;
import dev.trashpanda.fromashes.client.weather.FarSky;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clouds stand where the weather puts them and drift with the wind. Another mod may draw its own clouds, then nothing of this is needed. */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin implements CloudLayer {
	@Unique
	private static final String PREPARE = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V";
	@Unique
	private static final String RENDER = "render(Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V";
	@Shadow
	private boolean needsRebuild;
	@Shadow
	private CloudRenderer.TextureData texture;
	/** What the resource pack has, while ours is in its place. */
	@Unique
	private CloudRenderer.TextureData fromAshes$ofThePack;
	/** One renderer has one colour and one height, so the darker, lower and higher clouds have their own. */
	@Unique
	private CloudRenderer[] fromAshes$layers;
	@Unique
	private boolean fromAshes$isLayer;

	@Override
	public void fromAshes$show(final CloudRenderer.TextureData clouds) {
		this.fromAshes$isLayer = true;
		if (this.texture != clouds) {
			this.texture = clouds;
			this.needsRebuild = true;
		}
	}

	/** Only for as long as vanilla builds its clouds, or another mod in its place. */
	@Inject(method = PREPARE, at = @At("HEAD"), require = 0)
	private void fromAshes$cloudsOfTheWeather(final CallbackInfo info) {
		if (this.fromAshes$isLayer) {
			return;
		}

		if (FarSky.takeCloudsChanged()) {
			this.needsRebuild = true;
		}

		this.fromAshes$ofThePack = this.texture;
		if (this.texture != null && FarSky.clouds() != null) {
			this.texture = FarSky.clouds()[0];
		}
	}

	@Inject(method = PREPARE, at = @At("RETURN"), require = 0)
	private void fromAshes$cloudsOfThePack(final int color, final CloudStatus status, final float bottomY, final int range, final Vec3 camera, final long gameTime,
		final float partialTicks, final CallbackInfo info) {
		if (this.fromAshes$isLayer) {
			return;
		}

		this.texture = this.fromAshes$ofThePack;
		CloudRenderer.TextureData[] clouds = FarSky.clouds();
		if (this.fromAshes$layers == null) {
			if (clouds == null) {
				return;
			}

			this.fromAshes$layers = new CloudRenderer[CloudCells.LAYERS - 1];
			for (int i = 0; i < this.fromAshes$layers.length; i++) {
				this.fromAshes$layers[i] = new CloudRenderer();
			}
		}

		for (int i = 0; i < this.fromAshes$layers.length; i++) {
			CloudRenderer layer = this.fromAshes$layers[i];
			((CloudLayer) layer).fromAshes$show(clouds == null ? null : clouds[i + 1]);
			layer.prepare(ARGB.scaleRGB(color, CloudCells.shade(i + 1)), status, bottomY + CloudCells.lift(i + 1), range, camera, gameTime, partialTicks);
		}
	}

	@Inject(method = "render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V", at = @At("RETURN"), require = 0)
	private void fromAshes$renderLayers(final CloudStatus status, final RenderPass pass, final CallbackInfo info) {
		if (this.fromAshes$layers != null) {
			for (CloudRenderer layer : this.fromAshes$layers) {
				layer.render(status, pass);
			}
		}
	}

	/** Another mod may draw land that the game knows nothing about. Then the clouds have to look for themselves whether it hides them. */
	@ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, require = 0)
	private RenderPipeline fromAshes$beforeFarLand(final RenderPipeline vanilla) {
		return FarClouds.pipeline(vanilla);
	}

	@WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/DynamicGpuData;writeTransform(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"), require = 0)
	private GpuBufferSlice fromAshes$farLandMatrix(final DynamicGpuData uniforms, final Matrix4f modelView, final Operation<GpuBufferSlice> original) {
		return FarClouds.isExact() ? uniforms.writeTransform(modelView, FarClouds.fromPicture()) : original.call(uniforms, modelView);
	}

	@Inject(method = RENDER, at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;drawIndexed(IIIII)V"), require = 0)
	private void fromAshes$bindFarLand(final RenderPass pass, final RenderPipeline pipeline, final CallbackInfo info) {
		FarClouds.bind(pass);
	}

	@Inject(method = "endFrame", at = @At("RETURN"))
	private void fromAshes$endLayers(final CallbackInfo info) {
		if (this.fromAshes$layers != null) {
			for (CloudRenderer layer : this.fromAshes$layers) {
				layer.endFrame();
			}
		}
	}

	@Inject(method = "close", at = @At("RETURN"))
	private void fromAshes$closeLayers(final CallbackInfo info) {
		if (this.fromAshes$layers != null) {
			for (CloudRenderer layer : this.fromAshes$layers) {
				layer.close();
			}
		}
	}

	/** Vanilla lets the clouds drift by moving the camera the other way, and adds a bit to z. */
	@ModifyVariable(method = PREPARE, at = @At("HEAD"), argsOnly = true, require = 0)
	private Vec3 fromAshes$drift(final Vec3 camera, final @Local(argsOnly = true, ordinal = 1) float partialTicks) {
		return this.fromAshes$isLayer || FarSky.clouds() == null ? camera
			: new Vec3(camera.x - FarSky.driftX(partialTicks), camera.y, camera.z - 3.96 - FarSky.driftZ(partialTicks));
	}

	@ModifyVariable(method = PREPARE, at = @At("HEAD"), argsOnly = true, require = 0)
	private long fromAshes$ownDrift(final long gameTime) {
		return this.fromAshes$isLayer || FarSky.clouds() == null ? gameTime : 0L;
	}
}
