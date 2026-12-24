package dev.trashpanda.fromashes.mixin;

import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SweetBerryBushBlock.class)
public abstract class SweetBerryBushBlockMixin {
	/** A full bush has to notice winter too. */
	@Inject(method = "isRandomlyTicking", at = @At("HEAD"), cancellable = true)
	private void fromAshes$always(final BlockState state, final CallbackInfoReturnable<Boolean> info) {
		info.setReturnValue(true);
	}
}
