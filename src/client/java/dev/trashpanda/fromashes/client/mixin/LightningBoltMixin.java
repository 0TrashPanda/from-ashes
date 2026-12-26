package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.client.weather.FarThunder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Thunder is as loud as the bolt is close, and comes later from further away. */
@Mixin(LightningBolt.class)
public abstract class LightningBoltMixin {
	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/Level;playLocalSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V"))
	private void fromAshes$thunder(final Level level, final double x, final double y, final double z, final SoundEvent sound, final SoundSource source, final float volume, final float pitch,
		final boolean later, final Operation<Void> original) {
		if (sound != SoundEvents.LIGHTNING_BOLT_THUNDER || !FarThunder.strike(x, z)) {
			original.call(level, x, y, z, sound, source, volume, pitch, later);
		}
	}
}
