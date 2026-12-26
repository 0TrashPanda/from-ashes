package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.land.LandGeneration;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Without this the game warns about experimental settings each time a world is made or opened. */
@Mixin(WorldDimensions.class)
public abstract class WorldDimensionsMixin {
	@Inject(method = "isStableOverworld", at = @At("HEAD"), cancellable = true)
	private static void fromAshes$ourOwnIsStable(final LevelStem dimension, final CallbackInfoReturnable<Boolean> info) {
		if (dimension.type().is(LandGeneration.DIMENSION)) {
			info.setReturnValue(true);
		}
	}
}
