package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.trashpanda.fromashes.vanilla.VanillaChanges;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.ServerAdvancementManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla's advancements stay loaded, but nobody hears of them. */
@Mixin(ServerAdvancementManager.class)
public abstract class ServerAdvancementManagerMixin {
	@ModifyExpressionValue(method = "lambda$new$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/advancements/AdvancementHolder;wrap(Lnet/minecraft/core/Holder$Reference;)Lnet/minecraft/advancements/AdvancementHolder;"))
	private static AdvancementHolder fromAshes$unseen(final AdvancementHolder advancement) {
		return VanillaChanges.unseen(advancement);
	}
}
