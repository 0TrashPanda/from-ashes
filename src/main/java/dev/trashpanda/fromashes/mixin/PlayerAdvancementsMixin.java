package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.thoughts.Thoughts;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A thought is an advancement that waits for a quiet moment. */
@Mixin(PlayerAdvancements.class)
public abstract class PlayerAdvancementsMixin {
	@Shadow
	private ServerPlayer player;

	@Inject(method = "award", at = @At("HEAD"), cancellable = true)
	private void fromAshes$waitForQuiet(final AdvancementHolder advancement, final String criterion, final CallbackInfoReturnable<Boolean> cir) {
		if (Thoughts.waits(this.player, advancement, criterion)) {
			cir.setReturnValue(false);
		}
	}
}
