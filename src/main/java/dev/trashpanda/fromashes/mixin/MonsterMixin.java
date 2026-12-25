package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Monsters come out by day under a thunderstorm, but only there. */
@Mixin(Monster.class)
public abstract class MonsterMixin {
	@WrapOperation(method = "isDarkEnoughToSpawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isThundering()Z"))
	private static boolean fromAshes$thundersHere(final ServerLevel level, final Operation<Boolean> original, @Local(argsOnly = true) final BlockPos pos) {
		return LocalWeather.isThundering(level, pos);
	}
}
