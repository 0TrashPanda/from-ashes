package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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
}
