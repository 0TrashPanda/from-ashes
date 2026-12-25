package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lying down by day works in a thunderstorm, see {@link SleepInStormMixin}. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
	@WrapOperation(method = "startSleepInBed", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/attribute/BedRule;canSleep(Lnet/minecraft/world/level/Level;)Z"))
	private boolean fromAshes$sleepsInStorm(final BedRule rule, final Level level, final Operation<Boolean> original, @Local(argsOnly = true) final BlockPos bed) {
		return original.call(rule, level) || rule.canSleep() == BedRule.Rule.WHEN_DARK && LocalWeather.isThundering(level, bed);
	}
}
