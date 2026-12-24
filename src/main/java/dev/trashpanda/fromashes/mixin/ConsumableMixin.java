package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.core.ConsumeEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Consumable.class)
public abstract class ConsumableMixin {
	@Inject(method = "onConsume", at = @At("HEAD"))
	private void fromAshes$consumed(final Level level, final LivingEntity user, final ItemStack stack, final CallbackInfoReturnable<ItemStack> result) {
		if (user instanceof ServerPlayer player) {
			ConsumeEvents.CONSUMED.invoker().onConsumed(player, stack);
		}
	}
}
