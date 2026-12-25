package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.rivers.Currents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Rivers have a current and keep their height. Adapted from Rivers and Streams (MIT, LegendarySpy), see THIRD_PARTY.md. */
@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMixin {
	@Inject(method = "getFlow", at = @At("HEAD"), cancellable = true)
	private void fromAshes$current(final BlockGetter level, final BlockPos pos, final FluidState state, final CallbackInfoReturnable<Vec3> info) {
		if (state.isFalling() || !state.is(FluidTags.WATER)) {
			return;
		}

		Vec3 flow = Currents.at(level, pos);
		if (flow != null) {
			info.setReturnValue(flow);
		}
	}

	@WrapOperation(method = "getNewLiquid", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FlowingFluid;canConvertToSource(Lnet/minecraft/server/level/ServerLevel;)Z"))
	private boolean fromAshes$keepsItsHeight(final FlowingFluid fluid, final ServerLevel level, final Operation<Boolean> original, @Local(argsOnly = true) final BlockPos pos) {
		return original.call(fluid, level) && !Currents.isOverRiver(level, pos);
	}
}
