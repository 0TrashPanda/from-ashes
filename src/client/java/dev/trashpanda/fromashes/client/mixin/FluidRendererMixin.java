package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.client.SlowWater;
import dev.trashpanda.fromashes.rivers.Currents;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Slow rivers look slow, and water reaches up to the step it falls from. Adapted from Rivers and Streams (MIT, LegendarySpy), see THIRD_PARTY.md. */
@Mixin(FluidRenderer.class)
public abstract class FluidRendererMixin {
	@ModifyExpressionValue(method = "tesselate", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/renderer/block/FluidModel;flowingMaterial()Lnet/minecraft/client/resources/model/sprite/Material$Baked;"))
	private Material.Baked fromAshes$slow(final Material.Baked flowing, @Local final Vec3 flow) {
		Material.Baked slow = SlowWater.baked;
		return slow != null && flow.lengthSqr() < Currents.SLOW * Currents.SLOW ? slow : flowing;
	}

	@ModifyReturnValue(method = "getHeight(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/world/level/material/Fluid;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)F", at = @At("RETURN"))
	private float fromAshes$reachStep(final float height, final BlockAndTintGetter level, final Fluid fluid, final BlockPos pos, final BlockState state, final FluidState fluidState) {
		return height < 0.0F && fluid == Fluids.WATER && level.getFluidState(pos.above()).is(fluid) ? 1.0F : height;
	}
}
