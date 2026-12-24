package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.core.CuttingTools;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BeehiveBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Honeycomb is cut out with anything sharp. The bees think of it what they thought of shears. */
@Mixin(BeehiveBlock.class)
public abstract class BeehiveBlockMixin {
	/** The first question is whether it is a pair of shears, the second whether it is a bottle. */
	@ModifyExpressionValue(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z", ordinal = 0))
	private boolean fromAshes$cutsComb(final boolean shears, @Local(argsOnly = true) final ItemStack tool) {
		return shears || tool.is(CuttingTools.TAG);
	}

	@WrapOperation(method = "useItemOn", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
	private void fromAshes$wear(final ItemStack tool, final int amount, final LivingEntity user, final EquipmentSlot slot, final Operation<Void> original) {
		if (tool.is(CuttingTools.TAG) && user instanceof Player player) {
			CuttingTools.wear(tool, player);
		} else {
			original.call(tool, amount, user, slot);
		}
	}
}
