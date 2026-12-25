package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.animals.Animals;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Animal.class)
public abstract class AnimalMixin {
	@Inject(method = "mobInteract", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/animal/Animal;usePlayerItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"))
	private void fromAshes$fed(final Player player, final InteractionHand hand, final CallbackInfoReturnable<InteractionResult> result) {
		if (!player.level().isClientSide()) {
			Animals.befriend((Animal) (Object) this);
		}
	}

	@Inject(method = "finalizeSpawnChildFromBreeding", at = @At("HEAD"))
	private void fromAshes$bornTame(final ServerLevel level, final Animal partner, final AgeableMob offspring, final CallbackInfo info) {
		if (offspring instanceof Animal child && Animals.trusts((Animal) (Object) this)) {
			Animals.befriend(child);
		}
	}
}
