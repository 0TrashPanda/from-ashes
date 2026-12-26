package dev.trashpanda.fromashes.masonry;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** Building with stone: every {@link Rock} in every {@link Form}. Names, models, recipes, drops and tags all follow from the two lists. */
public final class Masonry implements AshesModule {
	/** What makes a wall white. */
	private static final TagKey<Item> WHITEWASH = Ashes.itemTag("whitewash");
	/** By name. */
	private static final Map<String, Block> BLOCKS = new LinkedHashMap<>();

	/** Mud bricks or packed mud, smooth and white. */
	public static final Block WHITEWASHED_MUD = Ashes.block("whitewashed_mud", Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.PACKED_MUD));
	/** From a bare wall to the white one. */
	private static final Map<Block, Block> WHITE = new HashMap<>();

	static {
		Ashes.item("whitewashed_mud", item -> new BlockItem(WHITEWASHED_MUD, item), new Item.Properties().useBlockDescriptionPrefix());
		WHITE.put(Blocks.PACKED_MUD, WHITEWASHED_MUD);
		WHITE.put(Blocks.MUD_BRICKS, WHITEWASHED_MUD);
		for (Rock rock : Rock.values()) {
			for (Form form : Form.values()) {
				Block whole = add(form.name(name(rock)), form == Form.PILLAR ? RotatedPillarBlock::new : Block::new, rock, form);
				if (form.bare() != null) {
					WHITE.put(block(rock, form.bare()), whole);
				}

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
		UseBlockCallback.EVENT.register(Masonry::whitewash);
	}

	/** Lime on a wall. */
	private static InteractionResult whitewash(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		ItemStack held = player.getItemInHand(hand);
		BlockPos pos = hit.getBlockPos();
		Block white = held.is(WHITEWASH) ? WHITE.get(level.getBlockState(pos).getBlock()) : null;
		if (white == null || player.isSpectator() || !player.mayBuild() || !level.mayInteract(player, pos)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			held.consume(1, player);
			server.setBlock(pos, white.defaultBlockState(), Block.UPDATE_ALL);
			server.playSound(null, pos, SoundEvents.BRUSH_GENERIC, SoundSource.BLOCKS, 0.9F, 0.8F);
			server.levelEvent(null, LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(white.defaultBlockState()));
		}

		return InteractionResult.SUCCESS;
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
