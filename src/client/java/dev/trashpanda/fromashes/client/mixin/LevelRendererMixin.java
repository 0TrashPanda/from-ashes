package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.trashpanda.fromashes.client.weather.CloudDrawing;
import dev.trashpanda.fromashes.client.weather.WeatherSheets;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The clouds of the weather take the place of vanilla's. With improved transparency they are drawn in a picture of their own first. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@Shadow
	@Final
	private LevelRenderState levelRenderState;
	@Shadow
	@Final
	private LevelTargetBundle targets;
	@Shadow
	@Final
	private WeatherEffectRenderer weatherEffectRenderer;

	@Shadow
	protected abstract boolean shouldRenderClouds();

	@WrapOperation(method = {"prepareTranslucents", "lambda$addCloudsPass$0"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/CloudRenderer;prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V"))
	private void fromAshes$prepareClouds(final CloudRenderer renderer, final int color, final CloudStatus status, final float bottomY, final int range, final Vec3 camera, final long gameTime,
		final float partialTicks, final Operation<Void> original) {
		if (CloudDrawing.isOurs()) {
			CloudDrawing.prepare(color, this.levelRenderState.cameraRenderState, partialTicks);
			WeatherSheets.prepare(this.levelRenderState.cameraRenderState);
		} else {
			original.call(renderer, color, status, bottomY, range, camera, gameTime, partialTicks);
		}
	}

	/**
	 * The clouds are drawn after everything else, because they have to know how deep the land is, which cannot be read while it is drawn. And
	 * Distant Horizons fades all that is farther than the chunks into its land, and would take the clouds for a part of the chunks. The rain that
	 * falls in front of them comes after them.
	 */
	@Unique
	private boolean fromAshes$cloudsComeLater() {
		return CloudDrawing.isOurs() && this.shouldRenderClouds();
	}

	@Inject(method = "lambda$addMainPass$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;executeOutline(Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;)V", shift = At.Shift.AFTER))
	private void fromAshes$cloudsAfterLand(final CallbackInfo info) {
		if (!this.fromAshes$cloudsComeLater()) {
			return;
		}

		if (Minecraft.getInstance().gameRenderer.useImprovedTransparency()) {
			CloudDrawing.drawOverFadedLand(this.targets.main.get(), this.levelRenderState.cameraRenderState.fogData);
		} else {
			CloudDrawing.drawLast(this.targets.main.get(), this.levelRenderState.cameraRenderState.fogData, pass -> this.weatherEffectRenderer.render(this.levelRenderState.weatherRenderState, pass, null));
		}
	}

	@WrapOperation(method = "executeClassicTransparency",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;render(Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;Lnet/minecraft/client/renderer/oit/OitStage;)V"))
	private void fromAshes$rainAfterClouds(final WeatherEffectRenderer renderer, final WeatherRenderState state, final RenderPass pass, final OitStage stage, final Operation<Void> original) {
		if (!this.fromAshes$cloudsComeLater()) {
			original.call(renderer, state, pass, stage);
		}
	}

	@WrapOperation(method = {"executeClassicTransparency", "lambda$addCloudsPass$0"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/CloudRenderer;render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void fromAshes$drawClouds(final CloudRenderer renderer, final CloudStatus status, final RenderPass pass, final Operation<Void> original) {
		if (CloudDrawing.isOurs()) {
			if (Minecraft.getInstance().gameRenderer.useImprovedTransparency()) {
				CloudDrawing.draw(pass);
			}
		} else {
			original.call(renderer, status, pass);
		}
	}
}
