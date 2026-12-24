package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.climate.SnowAndIce;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.SnowAndFreezeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SnowAndFreezeFeature.class)
public abstract class SnowAndFreezeFeatureMixin {
	@Inject(method = "place", at = @At("RETURN"))
	private void fromAshes$snowUnderTrees(final WorldGenLevel level, final ChunkGenerator generator, final RandomSource random, final BlockPos origin, final CallbackInfoReturnable<Boolean> info) {
		SnowAndIce.snowUnderTrees(level, origin);
	}
}
