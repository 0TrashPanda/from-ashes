package dev.trashpanda.fromashes.plants;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.growing.Rhythm;
import dev.trashpanda.fromashes.growing.Stage;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import java.util.ArrayList;
import java.util.List;

import static dev.trashpanda.fromashes.growing.Rhythm.from;

/**
 * A tree that blossoms in spring and bears once a year. Its wood is that of a vanilla tree, its shape is the feature {@code <name>_tree},
 * and where it grows wild is the placed feature {@code <name>_trees}.
 */
public record FruitTree(String name, FruitLeavesBlock leaves, FruitSaplingBlock sapling) {
	private static final List<FruitTree> ALL = new ArrayList<>();

	/** @param bearsOneIn how many of its leaf blocks there are for each that bears */
	static FruitTree create(final String name, final int bearsOneIn, final Rhythm rhythm) {
		FruitLeavesBlock leaves = Ashes.block(name + "_leaves", properties -> new FruitLeavesBlock(properties, rhythm, bearsOneIn), BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES));
		Ashes.item(name + "_leaves", item -> new BlockItem(leaves, item), new Item.Properties().useBlockDescriptionPrefix().compostable(ContextIntProviders.COMPOSTABLE_LOW));
		FlammableBlockRegistry.getDefaultInstance().add(leaves, 30, 60);
		ResourceKey<Feature> tree = Ashes.key(Registries.FEATURE, name + "_tree");
		TreeGrower grower = new TreeGrower(WeightedList.of(tree), WeightedList.of(), WeightedList.of(), tree);
		FruitSaplingBlock sapling = Ashes.block(name + "_sapling", properties -> new FruitSaplingBlock(properties, grower), BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING));
		Plants.growsWild(name + "_trees");
		FruitTree fruitTree = new FruitTree(name, leaves, sapling);
		ALL.add(fruitTree);
		return fruitTree;
	}

	/** The usual year: blossom, small green fruit, ripe fruit. What nobody picked falls at the end. */
	static Rhythm year(final double blossoms, final double fades, final double ripe, final double falls) {
		return Rhythm.of(from(blossoms, Stage.BLOOM), from(fades, Stage.GREEN), from(ripe, Stage.RIPE), from(falls, Stage.RESTING));
	}

	public static List<FruitTree> all() {
		return List.copyOf(ALL);
	}
}
