package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.butchering.Butchering;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@Shadow
	public int deathTime;

	@Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V", at = @At("HEAD"), cancellable = true)
	private void fromAshes$leaveCarcass(final ServerLevel level, final DamageSource source, final boolean byPlayer, final CallbackInfo info) {
		if (Butchering.leaveCarcass((LivingEntity) (Object) this)) {
			info.cancel();
		}
	}

	/** Vanilla makes the dead vanish after a second. */
	@Inject(method = "tickDeath", at = @At("HEAD"), cancellable = true)
	private void fromAshes$stayDead(final CallbackInfo info) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (Butchering.isCarcass(self) && (this.deathTime >= 19 || self.tickCount < 5)) {
			this.deathTime = 19;
			info.cancel();
		}
	}
}
