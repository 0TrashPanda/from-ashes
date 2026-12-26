package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.client.RiverWater;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Rivers have their own water, which reaches up to the step it falls from. The latter is adapted from Rivers and Streams (MIT, LegendarySpy), see THIRD_PARTY.md. */
@Mixin(FluidRenderer.class)
public abstract class FluidRendererMixin {
	@WrapOperation(method = "tesselate", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/renderer/block/FluidRenderer;addFace(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;Lnet/minecraft/client/renderer/block/FluidRenderer$Output;FFFLorg/joml/Vector3fc;FFLorg/joml/Vector3fc;FFLorg/joml/Vector3fc;FFLorg/joml/Vector3fc;FFIIILnet/minecraft/core/Direction;Z)V"))
	private void fromAshes$top(final FluidRenderer renderer, final ChunkSectionLayer layer, final FluidRenderer.Output output, final float x, final float y, final float z, final Vector3fc p0, final float u0, final float v0, final Vector3fc p1, final float u1, final float v1, final Vector3fc p2, final float u2, final float v2, final Vector3fc p3, final float u3, final float v3, final int color, final int brightness, final int light, final Direction side, final boolean back, final Operation<Void> original, @Local(argsOnly = true) final BlockAndTintGetter level, @Local(argsOnly = true) final BlockPos pos, @Local(argsOnly = true) final FluidState water) {
		RiverWater.Face face = (p, u, v, tint, both) -> original.call(renderer, layer, output, x, y, z, p[0], u[0], v[0], p[1], u[1], v[1], p[2], u[2], v[2], p[3], u[3], v[3], tint, brightness, light, side, both);
		if (!RiverWater.top(level, pos, water, new Vector3fc[]{p0, p1, p2, p3}, color, back, face)) {
			original.call(renderer, layer, output, x, y, z, p0, u0, v0, p1, u1, v1, p2, u2, v2, p3, u3, v3, color, brightness, light, side, back);
		}
	}

	@WrapOperation(method = "tesselate", at = @At(value = "INVOKE", ordinal = 2, target = "Lnet/minecraft/client/renderer/block/FluidRenderer;addFace(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;Lnet/minecraft/client/renderer/block/FluidRenderer$Output;FFFLorg/joml/Vector3fc;FFLorg/joml/Vector3fc;FFLorg/joml/Vector3fc;FFLorg/joml/Vector3fc;FFIIILnet/minecraft/core/Direction;Z)V"))
	private void fromAshes$side(final FluidRenderer renderer, final ChunkSectionLayer layer, final FluidRenderer.Output output, final float x, final float y, final float z, final Vector3fc p0, final float u0, final float v0, final Vector3fc p1, final float u1, final float v1, final Vector3fc p2, final float u2, final float v2, final Vector3fc p3, final float u3, final float v3, final int color, final int brightness, final int light, final Direction side, final boolean back, final Operation<Void> original, @Local(argsOnly = true) final BlockAndTintGetter level, @Local(argsOnly = true) final BlockPos pos, @Local(argsOnly = true) final FluidState water) {
		RiverWater.Face face = (p, u, v, tint, both) -> original.call(renderer, layer, output, x, y, z, p[0], u[0], v[0], p[1], u[1], v[1], p[2], u[2], v[2], p[3], u[3], v[3], tint, water.isFalling() ? Math.max(brightness, 235) : 255, light, side, both);
		if (!RiverWater.side(level, pos, water, new Vector3fc[]{p0, p1, p2, p3}, side, color, back, face)) {
			original.call(renderer, layer, output, x, y, z, p0, u0, v0, p1, u1, v1, p2, u2, v2, p3, u3, v3, color, brightness, light, side, back);
		}
	}

	@ModifyReturnValue(method = "getHeight(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/world/level/material/Fluid;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)F", at = @At("RETURN"))
	private float fromAshes$reachStep(final float height, final BlockAndTintGetter level, final Fluid fluid, final BlockPos pos, final BlockState state, final FluidState fluidState) {
		return height < 0.0F && fluid == Fluids.WATER && level.getFluidState(pos.above()).is(fluid) ? 1.0F : height;
	}
}
