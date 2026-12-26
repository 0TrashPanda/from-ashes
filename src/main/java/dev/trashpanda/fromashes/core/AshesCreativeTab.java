package dev.trashpanda.fromashes.core;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** The mod's creative tabs. Items show up plainly unless a module supplies its own list of variants. */
public final class AshesCreativeTab {
	private static final Map<Item, Function<HolderLookup.Provider, List<ItemStack>>> ENTRIES = new LinkedHashMap<>();

	private AshesCreativeTab() {
	}

	static void add(final Item item) {
		ENTRIES.put(item, registries -> List.of(new ItemStack(item)));
	}

	/** Shows these variants instead of the plain item. */
	public static void variants(final Item item, final Function<HolderLookup.Provider, List<ItemStack>> variants) {
		ENTRIES.put(item, variants);
	}

	/** Items that nobody gave a place. They are still shown, at the end of the last tab. */
	public static Set<String> unplaced() {
		Set<String> names = new LinkedHashSet<>();
		ENTRIES.keySet().forEach(item -> names.add(name(item)));
		for (CreativeOrder tab : CreativeOrder.values()) {
			tab.names().forEach(names::remove);
		}

		return names;
	}

	/** Names in the order that no item has. */
	public static Set<String> unknown() {
		Set<String> names = new LinkedHashSet<>();
		for (CreativeOrder tab : CreativeOrder.values()) {
			names.addAll(tab.names());
		}

		ENTRIES.keySet().forEach(item -> names.remove(name(item)));
		return names;
	}

	private static String name(final Item item) {
		return BuiltInRegistries.ITEM.getKey(item).getPath();
	}

	public static void register() {
		// The game shows them in the order of their ids.
		for (CreativeOrder tab : CreativeOrder.values()) {
			Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Ashes.key(Registries.CREATIVE_MODE_TAB, "tab_" + tab.ordinal() + "_" + tab.id()), FabricCreativeModeTab.builder()
				.icon(() -> new ItemStack(BuiltInRegistries.ITEM.getValue(Ashes.id(tab.icon()))))
				.title(Component.translatable("creativeTab.fromashes." + tab.id()))
				.displayItems((parameters, output) -> items(tab).forEach(item -> ENTRIES.get(item).apply(parameters.holders()).forEach(output::accept)))
				.build());
		}
	}

	private static List<Item> items(final CreativeOrder tab) {
		Map<String, Item> byName = new LinkedHashMap<>();
		ENTRIES.keySet().forEach(item -> byName.put(name(item), item));
		List<String> names = new ArrayList<>(tab.names());
		if (tab.ordinal() == CreativeOrder.values().length - 1) {
			names.addAll(unplaced());
		}

		return names.stream().filter(byName::containsKey).map(byName::get).toList();
	}
}
