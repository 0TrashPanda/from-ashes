package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Foxes look for shelter when it thunders where they are. */
@Mixin(targets = "net.minecraft.world.entity.animal.fox.Fox$SeekShelterGoal")
public abstract class FoxSeekShelterGoalMixin {
	@Shadow
	@Final
	Fox this$0;

	@WrapOperation(method = "canUse", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;isThundering()Z"))
	private boolean fromAshes$thundersHere(final Level level, final Operation<Boolean> original) {
		return LocalWeather.isThundering(level, this.this$0.blockPosition());
	}
}
