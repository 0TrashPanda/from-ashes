package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Foxes wake up from a thunderstorm above them, not from one behind the mountains. */
@Mixin(Fox.class)
public abstract class FoxMixin {
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;isThundering()Z"))
	private boolean fromAshes$thundersHere(final Level level, final Operation<Boolean> original) {
		return LocalWeather.isThundering(level, ((Fox) (Object) this).blockPosition());
	}
}
