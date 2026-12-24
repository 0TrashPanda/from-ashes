package dev.trashpanda.fromashes.core;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** The mod's creative tab. Items show up plainly unless a module supplies its own list of variants. */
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

	public static void register(final ItemLike icon) {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Ashes.key(Registries.CREATIVE_MODE_TAB, "creative_tab"), FabricCreativeModeTab.builder()
			.icon(() -> new ItemStack(icon))
			.title(Component.translatable("creativeTab.fromashes"))
			.displayItems((parameters, output) -> {
				List<ItemStack> stacks = new ArrayList<>();
				ENTRIES.values().forEach(entry -> stacks.addAll(entry.apply(parameters.holders())));
				stacks.forEach(output::accept);
			})
			.build());
	}
}
