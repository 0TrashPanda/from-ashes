package dev.trashpanda.fromashes.plants;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.material.PushReaction;

import java.util.List;

/** The wild forms of crops, which give a farmer the first ones to plant. */
public final class Plants implements AshesModule {
	public static final WildPlantBlock WILD_CARROTS = wild("wild_carrots");
	public static final WildPlantBlock WILD_POTATOES = wild("wild_potatoes");
	public static final WildPlantBlock WILD_BEETROOT = wild("wild_beetroot");
	private static final List<Block> WILD = List.of(WILD_CARROTS, WILD_POTATOES, WILD_BEETROOT);

	@Override
	public void initialize() {
		// Each has a biome tag and a placed feature with its own name.
		for (Block plant : WILD) {
			String name = plant.builtInRegistryHolder().key().identifier().getPath();
			BiomeModifications.addFeature(BiomeSelectors.tag(TagKey.create(Registries.BIOME, Ashes.id(name))), GenerationStep.Decoration.VEGETAL_DECORATION,
				Ashes.key(Registries.PLACED_FEATURE, name));
		}
	}

	private static WildPlantBlock wild(final String name) {
		WildPlantBlock block = Ashes.block(name, WildPlantBlock::new,
			BlockBehaviour.Properties.of().noCollision().instabreak().sound(BlockSoundSets.GRASS).pushReaction(PushReaction.POPPED));
		Ashes.item(name, properties -> new BlockItem(block, properties), new Item.Properties().useBlockDescriptionPrefix());
		return block;
	}
}
