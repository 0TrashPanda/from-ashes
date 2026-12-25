package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.climate.Sun;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.ClockTimeMarker;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla's own slow look at the ground, where it lays snow and freezes water, is where the seasons work too. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@ModifyVariable(method = "tickPrecipitation", at = @At("HEAD"), argsOnly = true)
	private BlockPos fromAshes$visit(final BlockPos pos) {
		return SnowAndIce.visit((ServerLevel) (Object) this, pos);
	}

	@WrapOperation(method = "tickPrecipitation", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation fromAshes$rainOrSnow(final Biome biome, final BlockPos pos, final int seaLevel, final Operation<Biome.Precipitation> original) {
		return LocalWeather.precipitation((ServerLevel) (Object) this, pos, original.call(biome, pos, seaLevel));
	}

	@WrapOperation(method = "tickPrecipitation", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
	private boolean fromAshes$fallsHere(final ServerLevel level, final Operation<Boolean> original, @Local(argsOnly = true) final BlockPos pos) {
		return LocalWeather.isRaining(level, pos);
	}

	@Inject(method = "advanceWeatherCycle", at = @At("HEAD"))
	private void fromAshes$advanceWeather(final CallbackInfo info) {
		LocalWeather.advance((ServerLevel) (Object) this);
	}

	/** Vanilla only lets its rain level follow what was ordered. When it rains by itself is not its business. */
	@WrapOperation(method = "advanceWeatherCycle", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
	private Object fromAshes$noDice(final GameRules rules, final GameRule<?> rule, final Operation<Object> original) {
		return AshesConfig.get().localWeather ? Boolean.FALSE : original.call(rules, rule);
	}

	@WrapOperation(method = "advanceWeatherCycle", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
	private boolean fromAshes$ordered(final ServerLevel level, final Operation<Boolean> original) {
		return LocalWeather.isLocal(level) ? level.getRainLevel(1.0F) > 0.2F : original.call(level);
	}

	@WrapOperation(method = "tickThunder", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRainingAt(Lnet/minecraft/core/BlockPos;)Z"))
	private boolean fromAshes$strikesHere(final ServerLevel level, final BlockPos pos, final Operation<Boolean> original) {
		return LocalWeather.isThundering(level, pos) && original.call(level, pos);
	}

	/** It can thunder close to somebody on whom it does not rain yet. */
	@WrapOperation(method = "tickThunder", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
	private boolean fromAshes$stormNear(final ServerLevel level, final Operation<Boolean> original) {
		return original.call(level) || LocalWeather.thundersSomewhere(level);
	}

	/** Players wake when it gets light. At the usual moment a winter night is not over, and they could sleep right through the next day. */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/clock/ServerClockManager;moveToTimeMarker(Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/world/clock/ServerClockManager$MoveResult;"))
	private ServerClockManager.MoveResult fromAshes$wakeInTheLight(final ServerClockManager clocks, final Holder<WorldClock> clock, final ResourceKey<ClockTimeMarker> morning, final Operation<ServerClockManager.MoveResult> original) {
		ServerLevel level = (ServerLevel) (Object) this;
		if (level.dimension() != Level.OVERWORLD || !AshesConfig.get().seasonalDayLength) {
			return original.call(clocks, clock, morning);
		}

		clocks.setTotalTicks(clock, Sun.wakeTime(level, clocks.getInstance(clock).totalTicks()));
		return ServerClockManager.MoveResult.MOVED;
	}
}
