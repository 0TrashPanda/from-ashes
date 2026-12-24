package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Snow and ice by the season, also on ground that is still being made. */
@Mixin(Biome.class)
public abstract class BiomeMixin {
	@Inject(method = "shouldSnow", at = @At("HEAD"), cancellable = true)
	private void fromAshes$notOnBareTrees(final LevelReader level, final BlockPos pos, final CallbackInfoReturnable<Boolean> info) {
		if (!SnowAndIce.staysOn(level, pos.below())) {
			info.setReturnValue(false);
		}
	}

	@WrapOperation(method = "shouldSnow", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation fromAshes$snowsNow(final Biome biome, final BlockPos pos, final int seaLevel, final Operation<Biome.Precipitation> original, @Local(argsOnly = true) final LevelReader level) {
		return SnowAndIce.precipitation(level, pos, original.call(biome, pos, seaLevel));
	}

	@WrapOperation(method = "shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Z)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;warmEnoughToRain(Lnet/minecraft/core/BlockPos;I)Z"))
	private boolean fromAshes$freezesNow(final Biome biome, final BlockPos pos, final int seaLevel, final Operation<Boolean> original, @Local(argsOnly = true) final LevelReader level) {
		return SnowAndIce.tooWarmForIce(level, pos, original.call(biome, pos, seaLevel));
	}
}
