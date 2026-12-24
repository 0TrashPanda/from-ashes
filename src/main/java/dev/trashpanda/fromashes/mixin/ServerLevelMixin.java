package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.climate.Sun;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.ClockTimeMarker;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla's own slow look at the ground, where it lays snow and freezes water, is where the seasons work too. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@Inject(method = "tickPrecipitation", at = @At("HEAD"))
	private void fromAshes$visit(final BlockPos pos, final CallbackInfo info) {
		SnowAndIce.visit((ServerLevel) (Object) this, pos);
	}

	@WrapOperation(method = "tickPrecipitation", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation fromAshes$rainOrSnow(final Biome biome, final BlockPos pos, final int seaLevel, final Operation<Biome.Precipitation> original) {
		return SnowAndIce.precipitation((ServerLevel) (Object) this, pos, original.call(biome, pos, seaLevel));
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
