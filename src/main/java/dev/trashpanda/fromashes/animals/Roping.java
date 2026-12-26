package dev.trashpanda.fromashes.animals;

import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Any rope will do to lead an animal. Once it is around a neck it is a lead. */
final class Roping {
	private static final TagKey<Item> TIES_ANIMALS = Ashes.itemTag("ties_animals");

	private Roping() {
	}

	static void initialize() {
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> use(player, hand, entity));
	}

	private static InteractionResult use(final Player player, final InteractionHand hand, final Entity entity) {
		ItemStack rope = player.getItemInHand(hand);
		if (player.isSpectator() || !rope.is(TIES_ANIMALS) || !(entity instanceof Animal animal) || !animal.isAlive() || animal.isLeashed() || !animal.canBeLeashed()) {
			return InteractionResult.PASS;
		}

		if (!player.level().isClientSide()) {
			animal.setLeashedTo(player, true);
			player.level().playSound(null, animal.blockPosition(), SoundEvents.LEAD_TIED, SoundSource.NEUTRAL, 1.0F, 1.0F);
			rope.consume(1, player);
		}

		return InteractionResult.SUCCESS;
	}
}
