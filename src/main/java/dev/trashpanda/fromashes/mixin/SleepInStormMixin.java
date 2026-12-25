package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** As in vanilla, a thunderstorm is dark enough to sleep through by day. It has to be above the bed. */
@Mixin(Player.class)
public abstract class SleepInStormMixin {
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/attribute/BedRule;canSleep(Lnet/minecraft/world/level/Level;)Z"))
	private boolean fromAshes$staysAsleep(final BedRule rule, final Level level, final Operation<Boolean> original) {
		return original.call(rule, level) || rule.canSleep() == BedRule.Rule.WHEN_DARK && LocalWeather.isThundering(level, ((Entity) (Object) this).blockPosition());
	}
}
