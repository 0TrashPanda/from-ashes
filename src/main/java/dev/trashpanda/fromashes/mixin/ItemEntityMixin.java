package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.baskets.GatheringBasketItem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** What you pick up goes into the basket in your hand first. */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
	@WrapOperation(method = "playerTouch", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"))
	private boolean fromAshes$gather(final Inventory inventory, final ItemStack found, final Operation<Boolean> add) {
		int count = found.getCount();
		GatheringBasketItem.collect(inventory.player, found);
		return found.isEmpty() || add.call(inventory, found) || found.getCount() < count;
	}
}
