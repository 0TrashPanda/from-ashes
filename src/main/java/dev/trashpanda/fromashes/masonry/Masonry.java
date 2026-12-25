package dev.trashpanda.fromashes.masonry;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** Building with stone: every {@link Rock} in every {@link Form}. Names, models, recipes, drops and tags all follow from the two lists. */
public final class Masonry implements AshesModule {
	/** By name. */
	private static final Map<String, Block> BLOCKS = new LinkedHashMap<>();

	static {
		for (Rock rock : Rock.values()) {
			for (Form form : Form.values()) {
				Block whole = add(form.name(name(rock)), form == Form.PILLAR ? RotatedPillarBlock::new : Block::new, rock, form);
				for (Shape shape : form.shapes()) {
					add(form.name(name(rock), shape), switch (shape) {
						case SLAB -> SlabBlock::new;
						case STAIRS -> properties -> new StairBlock(whole.defaultBlockState(), properties);
						case WALL -> WallBlock::new;
					}, rock, form);
				}
			}
		}
	}

	@Override
	public void initialize() {
	}

	public static Block block(final Rock rock, final Form form) {
		return BLOCKS.get(form.name(name(rock)));
	}

	/** @param shape one of those the form has */
	public static Block block(final Rock rock, final Form form, final Shape shape) {
		return BLOCKS.get(form.name(name(rock), shape));
	}

	public static Collection<Block> blocks() {
		return Collections.unmodifiableCollection(BLOCKS.values());
	}

	private static Block add(final String name, final Function<BlockBehaviour.Properties, Block> factory, final Rock rock, final Form form) {
		BlockBehaviour.Properties properties = BlockBehaviour.Properties.ofFullCopy(GeologyBlocks.rock(rock));
		Block block = Ashes.block(name, factory, form.isStacked() ? properties.strength(2.0F, 6.0F) : properties);
		Ashes.item(name, item -> new BlockItem(block, item), new Item.Properties().useBlockDescriptionPrefix());
		BLOCKS.put(name, block);
		return block;
	}

	private static String name(final Rock rock) {
		return rock.name().toLowerCase(Locale.ROOT);
	}
}
