package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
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
		return SnowAndIce.precipitation((Level) (Object) this, pos, original.call(biome, pos, seaLevel));
	}

	@ModifyVariable(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), argsOnly = true)
	private BlockState fromAshes$leaveSnow(final BlockState next, final BlockPos pos, final BlockState same, final int flags) {
		return SnowCover.replacing((Level) (Object) this, pos, next, flags);
	}
}
