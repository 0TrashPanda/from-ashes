package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.balance.Balance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wild sheep graze in the wild only. */
@Mixin(EatBlockGoal.class)
public abstract class EatBlockGoalMixin {
	@Shadow
	@Final
	private Mob mob;

	@Inject(method = "canUse", at = @At("RETURN"), cancellable = true)
	private void fromAshes$onlyInTheWild(final CallbackInfoReturnable<Boolean> result) {
		if (result.getReturnValue() && !Balance.mayGraze(this.mob)) {
			result.setReturnValue(false);
		}
	}
}
