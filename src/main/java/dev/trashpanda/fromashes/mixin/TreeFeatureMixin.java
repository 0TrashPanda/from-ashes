package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.trunks.Growth;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/** Every tree, also those of other mods, gets the trunk that fits its size. */
@Mixin(TreeFeature.class)
public abstract class TreeFeatureMixin {
	@Inject(method = "place", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/BoundingBox;encapsulatingPositions(Ljava/lang/Iterable;)Ljava/util/Optional;"))
	private void fromAshes$grown(final WorldGenLevel level, final ChunkGenerator generator, final RandomSource random, final BlockPos origin, final CallbackInfoReturnable<Boolean> info, @Local(ordinal = 1) final Set<BlockPos> trunks, @Local(ordinal = 2) final Set<BlockPos> foliage) {
		Growth.of(level, trunks, foliage, random);
	}
}
