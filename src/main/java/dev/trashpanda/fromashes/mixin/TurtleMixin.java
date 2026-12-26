package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.wildlife.Wildlife;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Beaches can be wide, and turtles only come out of the water. */
@Mixin(Turtle.class)
public abstract class TurtleMixin {
	@Inject(method = "checkTurtleSpawnRules", at = @At("RETURN"), cancellable = true)
	private static void fromAshes$besideWater(final EntityType<Turtle> type, final LevelAccessor level, final EntitySpawnReason reason, final BlockPos pos, final RandomSource random,
		final CallbackInfoReturnable<Boolean> result) {
		if (result.getReturnValue() && !Wildlife.isNearWater(level, pos)) {
			result.setReturnValue(false);
		}
	}
}
