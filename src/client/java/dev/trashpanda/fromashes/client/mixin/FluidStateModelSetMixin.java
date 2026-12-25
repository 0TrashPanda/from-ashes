package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.client.SlowWater;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(FluidStateModelSet.class)
public abstract class FluidStateModelSetMixin {
	@Inject(method = "bake", at = @At("HEAD"))
	private static void fromAshes$slowWater(final MaterialBaker materials, final CallbackInfoReturnable<Map<Fluid, FluidModel>> info) {
		SlowWater.baked = materials.get(new Material(SlowWater.SPRITE), () -> "Slow water");
	}
}
