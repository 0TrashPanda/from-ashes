package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.weather.LocalWeather;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.climate.SnowCover;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Whether it rains or snows on something, and what happens to the snow around a thing that goes. */
@Mixin(Level.class)
public abstract class LevelMixin {
	/** Snow does not make you wet or put out a fire. */
	@WrapOperation(method = "precipitationAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation fromAshes$rainOrSnow(final Biome biome, final BlockPos pos, final int seaLevel, final Operation<Biome.Precipitation> original) {
		return LocalWeather.precipitation((Level) (Object) this, pos, original.call(biome, pos, seaLevel));
	}

	@WrapOperation(method = "precipitationAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;isRaining()Z"))
	private boolean fromAshes$rainsHere(final Level level, final Operation<Boolean> original, @Local(argsOnly = true) final BlockPos pos) {
		return LocalWeather.isRaining(level, pos);
	}

	/** Without a place, the answer is whether it rains on anybody. */
	@ModifyReturnValue(method = "isRaining", at = @At("RETURN"))
	private boolean fromAshes$rainsSomewhere(final boolean everywhere) {
		return everywhere || LocalWeather.rainsSomewhere((Level) (Object) this);
	}

	@ModifyReturnValue(method = "isThundering", at = @At("RETURN"))
	private boolean fromAshes$thundersSomewhere(final boolean everywhere) {
		return everywhere || LocalWeather.thundersSomewhere((Level) (Object) this);
	}

	@ModifyVariable(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), argsOnly = true)
	private BlockState fromAshes$leaveSnow(final BlockState next, final BlockPos pos, final BlockState same, final int flags) {
		return SnowCover.replacing((Level) (Object) this, pos, next, flags);
	}
}
