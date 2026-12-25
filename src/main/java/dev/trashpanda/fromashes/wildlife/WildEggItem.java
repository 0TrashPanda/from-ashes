package dev.trashpanda.fromashes.wildlife;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Named after the bird that laid it. */
final class WildEggItem extends Item {
	WildEggItem(final Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(final ItemStack stack) {
		EntityType<?> bird = stack.get(Wildlife.LAID_BY);
		return bird == null ? super.getName(stack) : Component.translatable("item.from-ashes.wild_egg.of", bird.getDescription());
	}
}
