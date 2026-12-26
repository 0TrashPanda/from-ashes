package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.WeatherCheck;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Loot tables and advancements ask about the weather of the place they are about. */
@Mixin(WeatherCheck.class)
public abstract class WeatherCheckMixin {
	@WrapOperation(method = "test(Lnet/minecraft/world/level/storage/loot/LootContext;)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
	private boolean fromAshes$rainsHere(final ServerLevel level, final Operation<Boolean> original, @Local(argsOnly = true) final LootContext context) {
		Vec3 place = context.getOptional(LootContextParams.ORIGIN);
		return place == null ? original.call(level) : LocalWeather.isRaining(level, BlockPos.containing(place));
	}

	@WrapOperation(method = "test(Lnet/minecraft/world/level/storage/loot/LootContext;)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isThundering()Z"))
	private boolean fromAshes$thundersHere(final ServerLevel level, final Operation<Boolean> original, @Local(argsOnly = true) final LootContext context) {
		Vec3 place = context.getOptional(LootContextParams.ORIGIN);
		return place == null ? original.call(level) : LocalWeather.isThundering(level, BlockPos.containing(place));
	}
}
