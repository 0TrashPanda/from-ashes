package dev.trashpanda.fromashes.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla pushes everything but players equally hard, however fast the water is. Here slow rivers push boats and items gently and mountain
 * streams hard. Other water has a flow of length 1 and is not changed. Adapted from Rivers and Streams (MIT, LegendarySpy), see THIRD_PARTY.md.
 */
@Mixin(targets = "net.minecraft.world.entity.EntityFluidInteraction$CurrentAccumulator")
public abstract class CurrentAccumulatorMixin {
	@Unique
	private double fromAshes$lengths;
	@Unique
	private int fromAshes$moving;

	@Inject(method = "reset", at = @At("HEAD"))
	private void fromAshes$reset(final CallbackInfo info) {
		this.fromAshes$lengths = 0.0;
		this.fromAshes$moving = 0;
	}

	@Inject(method = "accumulate", at = @At("HEAD"))
	private void fromAshes$measure(final Vec3 flow, final CallbackInfo info) {
		double length = flow.length();
		if (length > 0.0) {
			this.fromAshes$lengths += length;
			this.fromAshes$moving++;
		}
	}

	@Inject(method = "getImpulse", at = @At("RETURN"), cancellable = true)
	private void fromAshes$pushBySpeed(final Entity entity, final double scale, final CallbackInfoReturnable<Vec3> info) {
		if (entity instanceof Player || this.fromAshes$moving == 0) {
			return;
		}

		double mean = this.fromAshes$lengths / this.fromAshes$moving;
		if (Math.abs(mean - 1.0) > 1.0E-3) {
			// Boats lose their speed quickly, so a slow river would hardly move them. Even the fastest carries them slower than one can row.
			info.setReturnValue(info.getReturnValue().scale(entity instanceof AbstractBoat ? 0.4 + 1.1 * mean : mean));
		}
	}
}
