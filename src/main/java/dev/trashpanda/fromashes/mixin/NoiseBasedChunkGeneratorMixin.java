package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.trashpanda.fromashes.land.LandGeneration;
import dev.trashpanda.fromashes.rivers.RiverBeds;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseBasedChunkGeneratorMixin {
	@Shadow
	@Final
	private Holder<NoiseGeneratorSettings> settings;

	@Inject(method = "getOrigin", at = @At("HEAD"), cancellable = true)
	private void fromAshes$startByARiver(final RandomState random, final CallbackInfoReturnable<ChunkPos> info) {
		if (this.settings.is(LandGeneration.SETTINGS)) {
			info.setReturnValue(LandGeneration.start(random));
		}
	}

	/** Before anything grows on the new ground, and wherever ground is made, also for Distant Horizons. */
	@Inject(method = "buildTerrain(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/blending/Blender;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/server/level/WorldGenRegion;Ljava/util/Set;Lnet/minecraft/world/level/levelgen/NoiseSettings;)Lnet/minecraft/world/level/chunk/ChunkAccess;", at = @At("RETURN"))
	private void fromAshes$cutRivers(final ChunkAccess chunk, final Blender blender, final RandomState random, final StructureManager structures, final WorldGenRegion region, final Set<Holder<Biome>> biomes, final NoiseSettings noise, final CallbackInfoReturnable<ChunkAccess> info) {
		if (this.settings.is(LandGeneration.SETTINGS)) {
			RiverBeds.cut(chunk, random);
		}
	}

	@ModifyReturnValue(method = "generateCarvingMask", at = @At("RETURN"))
	private CarvingMask fromAshes$noCavesUnderRivers(final CarvingMask mask, final ChunkAccess chunk, final Blender blender, final RandomState random) {
		return this.settings.is(LandGeneration.SETTINGS) ? RiverBeds.spare(mask, chunk, random) : mask;
	}
}
