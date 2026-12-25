package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.land.LandGeneration;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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
}
