package dev.trashpanda.fromashes.plants;

import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.TintedParticleLeavesBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import java.util.ArrayList;
import java.util.List;

/**
 * A tree of the forest that vanilla does not have. Its shape is the feature {@code <name>_tree}. Where it stands among the others is said by
 * the features of type {@code from-ashes:mixed_trees}, which take the place of vanilla's forests.
 *
 * @param summer the colour of its leaves
 * @param autumn and in autumn, or the same for a tree that stays green
 */
public record ForestTree(String name, LeavesBlock leaves, SaplingBlock sapling, int summer, int autumn) {
	private static final List<ForestTree> ALL = new ArrayList<>();
	private static final float FALLING_LEAVES = 0.01F;

	static ForestTree create(final String name, final int summer, final int autumn) {
		return create(name, summer, autumn, BlockTags.SUPPORTS_VEGETATION);
	}

	static ForestTree evergreen(final String name, final int color, final TagKey<Block> soil) {
		return create(name, color, color, soil);
	}

	private static ForestTree create(final String name, final int summer, final int autumn, final TagKey<Block> soil) {
		LeavesBlock leaves = Ashes.block(name + "_leaves", properties -> new TintedParticleLeavesBlock(FALLING_LEAVES, properties), BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES));
		item(name + "_leaves", leaves);
		FlammableBlockRegistry.getDefaultInstance().add(leaves, 30, 60);
		ResourceKey<Feature> tree = Ashes.key(Registries.FEATURE, name + "_tree");
		TreeGrower grower = new TreeGrower(WeightedList.of(tree), WeightedList.of(), WeightedList.of(), tree);
		SaplingBlock sapling = Ashes.block(name + "_sapling", properties -> new Sapling(grower, properties, soil), BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING));
		item(name + "_sapling", sapling);
		ForestTree forestTree = new ForestTree(name, leaves, sapling, summer, autumn);
		ALL.add(forestTree);
		return forestTree;
	}

	private static void item(final String name, final Block block) {
		Ashes.item(name, properties -> new BlockItem(block, properties), new Item.Properties().useBlockDescriptionPrefix().compostable(ContextIntProviders.COMPOSTABLE_LOW));
	}

	public boolean evergreen() {
		return this.summer == this.autumn;
	}

	public static List<ForestTree> all() {
		return List.copyOf(ALL);
	}

	/** Grows up like vanilla's, but not always in the same ground. */
	private static final class Sapling extends SaplingBlock {
		private final TagKey<Block> soil;

		private Sapling(final TreeGrower grower, final Properties properties, final TagKey<Block> soil) {
			super(grower, properties);
			this.soil = soil;
		}

		@Override
		protected boolean mayPlaceOn(final BlockState state, final BlockGetter level, final BlockPos pos) {
			return state.is(this.soil) || state.is(BlockTags.SUPPORTS_VEGETATION);
		}
	}
}
