package dev.trashpanda.fromashes.vanilla;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.util.List;
import java.util.Optional;

/** Vanilla things that would make survival too easy. Buckets are handled by the mixins, recipes by data. */
public final class VanillaChanges implements AshesModule {
	/** Vanilla items without a place in the mod, such as ores. A mod cannot delete them, so they are hidden and never obtainable. */
	public static final TagKey<Item> REMOVED = Ashes.itemTag("removed");

	private static final List<GameRule<Boolean>> MONSTER_RULES = List.of(
		GameRules.SPAWN_MONSTERS, GameRules.SPAWN_PATROLS, GameRules.SPAWN_PHANTOMS, GameRules.SPAWN_WARDENS, GameRules.SPAWNER_BLOCKS_WORK
	);

	@Override
	public void initialize() {
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Ashes.id("removed"), RemovedRecipe.SERIALIZER);
		// Otherwise a bucket of milk mends a broken leg.
		DefaultItemComponentEvents.MODIFY.register(context -> context.modify(Items.MILK_BUCKET,
			components -> components.set(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK)));
		CreativeModeTabEvents.MODIFY_OUTPUT_ALL.register((tab, output) -> {
			output.getDisplayStacks().removeIf(stack -> stack.is(REMOVED));
			output.getSearchTabStacks().removeIf(stack -> stack.is(REMOVED));
		});
		BiomeModifications.create(Ashes.id("no_ores")).add(ModificationPhase.REMOVALS, BiomeSelectors.foundInOverworld(), (biome, context) ->
			biome.getBiome().getGenerationSettings().features().stream()
				.flatMap(HolderSet::stream)
				.flatMap(feature -> feature.unwrapKey().stream())
				.filter(VanillaChanges::isOre)
				.toList()
				.forEach(context.getGenerationSettings()::removeFeature));
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			if (!AshesConfig.get().monsters) {
				MONSTER_RULES.forEach(rule -> server.getGameRules().set(rule, false, server));
			}
		});
	}

	/**
	 * What is shown of an advancement is its display: without one there is no pop-up, no message and no place on the screen. It still counts,
	 * so recipes and data packs that ask for one keep working. Advancements of other mods are left alone.
	 */
	public static AdvancementHolder unseen(final AdvancementHolder holder) {
		Advancement advancement = holder.value();
		boolean hidden = switch (holder.id().getNamespace()) {
			case Identifier.DEFAULT_NAMESPACE -> !AshesConfig.get().vanillaAdvancements;
			case Ashes.MOD_ID -> !AshesConfig.get().guide;
			default -> false;
		};
		if (!hidden || advancement.display().isEmpty()) {
			return holder;
		}

		return new AdvancementHolder(holder.id(), new Advancement(advancement.parent(), Optional.empty(), advancement.rewards(), advancement.criteria(),
			advancement.requirements(), advancement.sendsTelemetryEvent(), advancement.name()));
	}

	/** Whether a new recipe makes a pop-up. */
	public static boolean announcesRecipe(final boolean vanilla) {
		return vanilla && AshesConfig.get().recipePopups;
	}

	/** Vanilla scatters blobs of other stones the same way as ores, and fossils hold coal and diamonds. Clay is worth keeping. */
	private static boolean isOre(final ResourceKey<PlacedFeature> feature) {
		String path = feature.identifier().getPath();
		return feature.identifier().getNamespace().equals("minecraft")
			&& (path.startsWith("ore_") || path.startsWith("fossil_") || path.startsWith("ice_cave_ore_"))
			&& !path.endsWith("ore_clay");
	}
}
