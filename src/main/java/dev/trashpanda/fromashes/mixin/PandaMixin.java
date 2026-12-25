package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Worried pandas are afraid of a thunderstorm above them. */
@Mixin(Panda.class)
public abstract class PandaMixin {
	@WrapOperation(method = {"tick", "isScared"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;isThundering()Z"))
	private boolean fromAshes$thundersHere(final Level level, final Operation<Boolean> original) {
		return LocalWeather.isThundering(level, ((Panda) (Object) this).blockPosition());
	}
}
