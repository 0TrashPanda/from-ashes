package dev.trashpanda.fromashes.core;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Function;

/** Names and registration shared by every module. */
public final class Ashes {
	public static final String MOD_ID = "from-ashes";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private Ashes() {
	}

	public static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	public static <T> ResourceKey<T> key(final ResourceKey<? extends Registry<T>> registry, final String path) {
		return ResourceKey.create(registry, id(path));
	}

	public static TagKey<Block> blockTag(final String path) {
		return TagKey.create(Registries.BLOCK, id(path));
	}

	public static TagKey<Item> itemTag(final String path) {
		return TagKey.create(Registries.ITEM, id(path));
	}

	public static <B extends Block> B block(final String name, final Function<BlockBehaviour.Properties, B> factory, final BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = key(Registries.BLOCK, name);
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	/** Registers an item and lists it in the creative tab, in registration order. */
	public static <I extends Item> I item(final String name, final Function<Item.Properties, I> factory, final Item.Properties properties) {
		ResourceKey<Item> key = key(Registries.ITEM, name);
		I item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
		AshesCreativeTab.add(item);
		return item;
	}
}
