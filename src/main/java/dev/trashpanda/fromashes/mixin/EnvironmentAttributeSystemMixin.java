package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.climate.Sun;
import dev.trashpanda.fromashes.weather.LocalWeather;
import dev.trashpanda.fromashes.growing.Flowers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.clock.ClockManager;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The length of the day. Everything that depends on the light reads the time here, so it all moves together. */
@Mixin(EnvironmentAttributeSystem.class)
public abstract class EnvironmentAttributeSystemMixin {
	@WrapOperation(method = "addDynamicLayers", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;clockManager()Lnet/minecraft/world/clock/ClockManager;"))
	private static ClockManager fromAshes$dayLength(final Level level, final Operation<ClockManager> original) {
		return Sun.skyClock(level, original.call(level));
	}

	/** Bees ask here whether to stay in their hive. */
	@Inject(method = "addDynamicLayers", at = @At("TAIL"))
	private static void fromAshes$weatherKeepsBeesHome(final EnvironmentAttributeSystem.Builder builder, final Level level, final CallbackInfo info) {
		if (level.dimension() == Level.OVERWORLD) {
			builder.addPositionalLayer(EnvironmentAttributes.BEES_STAY_IN_HIVE, (stay, pos, biomes) -> stay || LocalWeather.isRaining(level, BlockPos.containing(pos))
				|| Flowers.isTooColdForBees(level, BlockPos.containing(pos)));
		}
	}
}
