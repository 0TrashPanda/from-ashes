package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.trashpanda.fromashes.vanilla.VanillaChanges;
import net.minecraft.stats.ServerRecipeBook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** New recipes go into the book without a word. */
@Mixin(ServerRecipeBook.class)
public abstract class ServerRecipeBookMixin {
	@ModifyExpressionValue(method = "lambda$addRecipes$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/Recipe;showNotification()Z"))
	private static boolean fromAshes$quietly(final boolean announced) {
		return VanillaChanges.announcesRecipe(announced);
	}
}
