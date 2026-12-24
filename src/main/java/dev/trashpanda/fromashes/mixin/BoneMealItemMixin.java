package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.growing.Soil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nothing jumps up, whoever or whatever gives the bone meal. It feeds the soil. */
@Mixin(BoneMealItem.class)
public abstract class BoneMealItemMixin {
	@Inject(method = "growCrop", at = @At("HEAD"), cancellable = true)
	private static void fromAshes$feedSoil(final ItemStack stack, final Level level, final BlockPos pos, final CallbackInfoReturnable<Boolean> info) {
		if (AshesConfig.get().seasonalGrowth) {
			info.setReturnValue(Soil.feed(level, pos, stack));
		}
	}

	@Inject(method = "growWaterPlant", at = @At("HEAD"), cancellable = true)
	private static void fromAshes$noWaterPlants(final ItemStack stack, final Level level, final BlockPos pos, final @Nullable Direction side, final CallbackInfoReturnable<Boolean> info) {
		if (AshesConfig.get().seasonalGrowth) {
			info.setReturnValue(false);
		}
	}
}
