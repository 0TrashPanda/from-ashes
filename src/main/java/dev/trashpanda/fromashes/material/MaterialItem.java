package dev.trashpanda.fromashes.material;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Predicate;

/** An item that comes in every material, such as a shard or a knife blade. */
public class MaterialItem extends Item {
	public MaterialItem(final Properties properties) {
		super(properties);
	}

	public ItemStack of(final Holder<Material> material, final int count) {
		ItemStack stack = new ItemStack(this, count);
		stack.set(Materials.MATERIAL, material);
		return stack;
	}

	public List<ItemStack> variants(final HolderLookup.Provider registries, final Predicate<Material> filter) {
		return registries.lookupOrThrow(Materials.REGISTRY).listElements()
			.filter(material -> filter.test(material.value()))
			.map(material -> this.of(material, 1))
			.toList();
	}

	@Override
	public Component getName(final ItemStack stack) {
		Holder<Material> material = stack.get(Materials.MATERIAL);
		return material == null ? super.getName(stack) : Component.translatable("item.from-ashes.of_material", Material.name(material), super.getName(stack));
	}
}
