package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.fire.Fires;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Items that do nothing of their own on a block. Tinder among them can be laid on the ground. */
@Mixin(Item.class)
public abstract class ItemMixin {
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void fromAshes$layTinder(final UseOnContext context, final CallbackInfoReturnable<InteractionResult> info) {
		InteractionResult result = Fires.lay(context);
		if (result != InteractionResult.PASS) {
			info.setReturnValue(result);
		}
	}
}
