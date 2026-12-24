package dev.trashpanda.fromashes.cooking;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class StewItem extends Item {
	StewItem(final Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(final ItemStack stack) {
		return Component.translatable("item.from-ashes.stew." + stack.getOrDefault(Cooking.KIND, Stew.HEARTY).getSerializedName());
	}
}
