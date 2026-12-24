package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.trashpanda.fromashes.growing.Growing;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.ComposterBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Plants do not turn into bones. */
@Mixin(ComposterBlock.class)
public abstract class ComposterBlockMixin {
	@ModifyExpressionValue(method = {"extractProduce", "getContainer"}, at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/Items;BONE_MEAL:Lnet/minecraft/world/item/Item;"))
	private static Item fromAshes$compost(final Item boneMeal) {
		return Growing.COMPOST;
	}
}
