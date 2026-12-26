package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.land.LandGeneration;
import dev.trashpanda.fromashes.rivers.RiverStructures;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Structure.class)
public abstract class StructureMixin {
	@ModifyReturnValue(method = "generate", at = @At("RETURN"))
	private StructureStart fromAshes$notInRivers(final StructureStart start, @Local(argsOnly = true) final ChunkGenerator generator, @Local(argsOnly = true) final RandomState random) {
		return generator instanceof NoiseBasedChunkGenerator noise && noise.generatorSettings().is(LandGeneration.SETTINGS) ? RiverStructures.keepDry(start, random) : start;
	}
}
