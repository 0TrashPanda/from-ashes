package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.animals.Animals;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Hunters only hunt when they are hungry. */
@Mixin(Mob.class)
public abstract class MobMixin {
	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private @Nullable LivingEntity fromAshes$hungry(final @Nullable LivingEntity target) {
		return target != null && Animals.leavesAlone((Mob) (Object) this, target) ? null : target;
	}
}
