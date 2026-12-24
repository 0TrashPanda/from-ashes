package dev.trashpanda.fromashes.ruins;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.AssembledToolItem;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

import java.util.ArrayList;
import java.util.List;

/** Swaps what is found in ruins, and what is fished up, for something its makers could have had in the stone age. */
final class OldThings {
	private static final List<String> FOUND_IN = List.of("chests/", "archaeology/", "pots/", "spawners/", "dispensers/", "gameplay/fishing");
	private static final TagKey<Item> TOOLS = Ashes.itemTag("ruins/tools");
	private static final TagKey<Item> CLOTHES = Ashes.itemTag("ruins/clothes");
	private static final TagKey<Item> MATERIALS = Ashes.itemTag("ruins/materials");
	private static final TagKey<Item> TORCHES = Ashes.itemTag("ruins/torches");
	/** Not replaced at all. */
	private static final TagKey<Item> GONE = Ashes.itemTag("ruins/gone");
	/** Finds that become one pile of something else, so a chest full of ingots does not turn into a chest full of rope. */
	private static final int MOST_REPLACED = 4;

	private OldThings() {
	}

	static void replace(final Holder<LootTable> table, final LootContext context, final List<ItemStack> drops) {
		if (!AshesConfig.get().emptyRuins || !table.unwrapKey().map(key -> isFound(key.identifier())).orElse(false)) {
			return;
		}

		List<ItemStack> kept = new ArrayList<>();
		int replaced = 0;
		for (ItemStack stack : drops) {
			// Nobody can read or write magic yet.
			stack.remove(DataComponents.ENCHANTMENTS);
			if (stack.is(GONE)) {
				continue;
			}

			if (stack.is(TORCHES)) {
				kept.add(new ItemStack(Fires.TORCH, stack.getCount()));
			} else if (!stack.is(TOOLS) && !stack.is(CLOTHES) && !stack.is(MATERIALS)) {
				kept.add(stack);
			} else if (replaced++ < MOST_REPLACED) {
				if (stack.is(TOOLS)) {
					kept.add(tool(context.getLevel(), context.getRandom()));
				} else {
					kept.addAll(roll(context.getLevel(), context.getRandom(), stack.is(CLOTHES) ? "ruins/clothes" : "ruins/materials"));
				}
			}
		}

		drops.clear();
		drops.addAll(kept);
	}

	private static boolean isFound(final Identifier table) {
		return table.getNamespace().equals("minecraft") && FOUND_IN.stream().anyMatch(table.getPath()::startsWith);
	}

	private static List<ItemStack> roll(final ServerLevel level, final RandomSource random, final String name) {
		ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, Ashes.id(name));
		LootParams params = new LootParams.Builder(level).create(LootContextParamSets.EMPTY);
		return level.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params, random);
	}

	/** Well used, but it still works. */
	private static ItemStack tool(final ServerLevel level, final RandomSource random) {
		var materials = level.registryAccess().lookupOrThrow(Materials.REGISTRY);
		AssembledToolItem kind = List.of(ToolItems.KNIFE, ToolItems.AXE, ToolItems.SPEAR, ToolItems.HAMMER).get(random.nextInt(4));
		String head = kind == ToolItems.HAMMER ? random.nextBoolean() ? "granite" : "basalt" : random.nextInt(4) == 0 ? "obsidian" : "flint";
		ItemStack tool = kind.assemble(new ToolParts(materials.getOrThrow(Materials.key(head)), materials.getOrThrow(Materials.key("wood")),
			materials.getOrThrow(Materials.key(random.nextBoolean() ? "tendon" : "plant_fibre"))));
		tool.setDamageValue((int) (tool.getMaxDamage() * (0.2F + 0.6F * random.nextFloat())));
		return tool;
	}
}
