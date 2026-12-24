package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.wounds.Wounds;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(FoodData.class)
public abstract class FoodDataMixin {
	/** Vanilla heals the whole body in half a minute after a good meal. */
	@ModifyVariable(method = "tick", at = @At("STORE"))
	private boolean fromAshes$healSlowly(final boolean naturalRegeneration) {
		return naturalRegeneration && !Wounds.replacesHealing();
	}
}
