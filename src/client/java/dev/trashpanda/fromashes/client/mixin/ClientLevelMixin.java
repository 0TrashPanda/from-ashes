package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.client.LeafSeasons;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The weather and the colours of the season. */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	@WrapOperation(method = "getPrecipitationAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation fromAshes$rainOrSnow(final Biome biome, final BlockPos pos, final int seaLevel, final Operation<Biome.Precipitation> original) {
		return LocalWeather.precipitation((ClientLevel) (Object) this, pos, original.call(biome, pos, seaLevel));
	}

	@ModifyReturnValue(method = "calculateBlockTint", at = @At("RETURN"))
	private int fromAshes$season(final int color, final BlockPos pos, final ColorResolver resolver) {
		return LeafSeasons.tint(resolver, color, pos);
	}
}
