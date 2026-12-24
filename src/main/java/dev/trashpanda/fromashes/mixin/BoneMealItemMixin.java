package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.growing.Growing;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Food does not wake a plant that is too cold, whoever or whatever gives it. */
@Mixin(BoneMealItem.class)
public abstract class BoneMealItemMixin {
	@Inject(method = "growCrop", at = @At("HEAD"), cancellable = true)
	private static void fromAshes$tooCold(final ItemStack stack, final Level level, final BlockPos pos, final CallbackInfoReturnable<Boolean> info) {
		if (level instanceof ServerLevel server && level.getBlockState(pos).is(Growing.SEASONAL) && Growing.isTooCold(server, pos)) {
			info.setReturnValue(false);
		}
	}
}
