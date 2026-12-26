package dev.trashpanda.fromashes.mixin.far;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGenerationStep;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import com.seibel.distanthorizons.api.objects.data.IDhApiFullDataSource;
import dev.trashpanda.fromashes.far.FarRivers;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Rivers in the first sketch of the far land. Distant Horizons has nothing for this in its interface, so with another version of it they may be missing there. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.common.wrappers.worldGeneration.DhRoughSurfaceGenerator", remap = false)
public abstract class DhRoughSurfaceGeneratorMixin {
	@Unique
	private @Nullable FarRivers fromAshes$rivers;

	@Inject(method = "<init>", at = @At("TAIL"), require = 0)
	private void fromAshes$findRivers(final @Coerce Object level, final @Coerce Object generator, final CallbackInfo info) {
		this.fromAshes$rivers = level instanceof IDhApiLevelWrapper wrapper ? FarRivers.of(wrapper) : null;
	}

	@WrapOperation(method = "generateSurface", at = @At(value = "INVOKE", target = "Lcom/seibel/distanthorizons/api/objects/data/IDhApiFullDataSource;setApiDataPointColumn(IILcom/seibel/distanthorizons/api/enums/worldGeneration/EDhApiWorldGenerationStep;Ljava/util/List;)Ljava/util/List;"), require = 0)
	private List<DhApiTerrainDataPoint> fromAshes$fillRivers(final IDhApiFullDataSource source, final int x, final int z, final EDhApiWorldGenerationStep step, final List<DhApiTerrainDataPoint> column, final Operation<List<DhApiTerrainDataPoint>> original,
		@Local(argsOnly = true, ordinal = 0) final int chunkX, @Local(argsOnly = true, ordinal = 1) final int chunkZ, @Local(argsOnly = true) final byte detail) {
		FarRivers rivers = this.fromAshes$rivers;
		return original.call(source, x, z, step, rivers == null ? column : rivers.fill(column, chunkX * 16 + (x << detail), chunkZ * 16 + (z << detail), 1 << detail));
	}
}
