package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.core.CuttingTools;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.PumpkinBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Anything sharp carves a pumpkin. */
@Mixin(PumpkinBlock.class)
public abstract class PumpkinBlockMixin {
	@WrapOperation(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z"))
	private boolean fromAshes$carves(final ItemStack tool, final Object shears, final Operation<Boolean> is) {
		return is.call(tool, shears) || tool.is(CuttingTools.TAG);
	}

	@WrapOperation(method = "useItemOn", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
	private void fromAshes$wear(final ItemStack tool, final int amount, final LivingEntity carver, final EquipmentSlot slot, final Operation<Void> hurt) {
		if (tool.is(CuttingTools.TAG) && carver instanceof Player player) {
			CuttingTools.wear(tool, player);
		} else {
			hurt.call(tool, amount, carver, slot);
		}
	}
}
