package dev.trashpanda.fromashes;

import dev.trashpanda.fromashes.animals.Animals;
import dev.trashpanda.fromashes.balance.Balance;
import dev.trashpanda.fromashes.baskets.Baskets;
import dev.trashpanda.fromashes.biomes.BiomeChanges;
import dev.trashpanda.fromashes.boats.Boats;
import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.carts.Carts;
import dev.trashpanda.fromashes.charcoal.Charcoal;
import dev.trashpanda.fromashes.climate.Climate;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesCreativeTab;
import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.ServerSettings;
import dev.trashpanda.fromashes.corpse.Corpses;
import dev.trashpanda.fromashes.debug.AshesCommand;
import dev.trashpanda.fromashes.disease.Diseases;
import dev.trashpanda.fromashes.far.FarLand;
import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.flax.Flax;
import dev.trashpanda.fromashes.food.Foods;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.growing.Growing;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.hauling.Hauling;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.kiln.Kilns;
import dev.trashpanda.fromashes.knapping.Knapping;
import dev.trashpanda.fromashes.lamp.Lamps;
import dev.trashpanda.fromashes.land.LandGeneration;
import dev.trashpanda.fromashes.masonry.Masonry;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.plants.Plants;
import dev.trashpanda.fromashes.pottery.Pottery;
import dev.trashpanda.fromashes.preserving.Preserving;
import dev.trashpanda.fromashes.quarry.Quarry;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.rivers.Currents;
import dev.trashpanda.fromashes.regrowth.Regrowth;
import dev.trashpanda.fromashes.ruins.Ruins;
import dev.trashpanda.fromashes.shadows.Shadows;
import dev.trashpanda.fromashes.tally.TallyBones;
import dev.trashpanda.fromashes.thirst.Thirst;
import dev.trashpanda.fromashes.thoughts.Thoughts;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tracking.Tracking;
import dev.trashpanda.fromashes.traps.Traps;
import dev.trashpanda.fromashes.trunks.Trunks;
import dev.trashpanda.fromashes.vanilla.VanillaChanges;
import dev.trashpanda.fromashes.warmth.Warmth;
import dev.trashpanda.fromashes.weather.LocalWeather;
import dev.trashpanda.fromashes.whetstone.Whetstones;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import dev.trashpanda.fromashes.woods.Woods;
import dev.trashpanda.fromashes.wounds.Wounds;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.api.ModInitializer;

import java.util.List;

/** Puts the modules together. A new part of the mod is a new package and one line here. */
public class FromAshes implements ModInitializer {
	private static final List<AshesModule> MODULES = List.of(
		new ServerSettings(),
		new Materials(),
		new GeologyBlocks(),
		new Masonry(),
		new BiomeChanges(),
		new LandGeneration(),
		new ToolItems(),
		new Knapping(),
		new Whetstones(),
		new Harvesting(),
		new Climate(),
		new LocalWeather(),
		new FarLand(),
		new Warmth(),
		new Fires(),
		new Lamps(),
		new Thirst(),
		new Foods(),
		new Wounds(),
		new Diseases(),
		new Corpses(),
		new Wildlife(),
		new Butchering(),
		new TallyBones(),
		new Shadows(),
		new Animals(),
		new Balance(),
		new Tracking(),
		new Traps(),
		new Hides(),
		new Pottery(),
		new Cooking(),
		new Preserving(),
		new Baskets(),
		new Flax(),
		new Woods(),
		new Plants(),
		new YoungTrees(),
		new Trunks(),
		new Growing(),
		new Hauling(),
		new Regrowth(),
		new Carts(),
		new Refining(),
		new Boats(),
		new Kilns(),
		new Quarry(),
		// After the quarry, because water on hot rock comes before water on embers.
		new Charcoal(),
		new Ruins(),
		new Thoughts(),
		new Currents(),
		new VanillaChanges(),
		new AshesCommand()
	);

	@Override
	public void onInitialize() {
		AshesConfig.get();
		MODULES.forEach(AshesModule::initialize);
		AshesCreativeTab.register();
	}
}
