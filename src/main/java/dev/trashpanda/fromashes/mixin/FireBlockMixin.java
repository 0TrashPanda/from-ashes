package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Rain puts out a fire where it falls. */
@Mixin(FireBlock.class)
public abstract class FireBlockMixin {
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
	private boolean fromAshes$rainsHere(final ServerLevel level, final Operation<Boolean> original, @Local(argsOnly = true) final BlockPos pos) {
		return LocalWeather.isRaining(level, pos);
	}
}
