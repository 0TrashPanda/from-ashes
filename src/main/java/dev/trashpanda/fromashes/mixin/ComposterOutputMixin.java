package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.trashpanda.fromashes.growing.Growing;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** So that a hopper under a composter takes the compost. */
@Mixin(targets = "net.minecraft.world.level.block.ComposterBlock$OutputContainer")
public abstract class ComposterOutputMixin {
	@ModifyExpressionValue(method = "canTakeItemThroughFace", at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/Items;BONE_MEAL:Lnet/minecraft/world/item/Item;"))
	private Item fromAshes$compost(final Item boneMeal) {
		return Growing.COMPOST;
	}
}
