package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.masonry.Form;
import dev.trashpanda.fromashes.masonry.Masonry;
import dev.trashpanda.fromashes.masonry.Shape;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.vanilla.VanillaChanges;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Building with every rock: the same for all of them, and never more stone than went in. */
public class MasonryTests {
	private static final BlockPos POS = new BlockPos(3, 2, 3);

	@GameTest
	public void chunksAreStackedAndTakenDownAgain(final GameTestHelper helper) {
		for (Rock rock : Rock.values()) {
			Item chunk = GeologyBlocks.chunk(rock);
			Block cobble = Masonry.block(rock, Form.COBBLE);
			ItemStack stacked = RecipeTests.craft(helper, Collections.nCopies(3, new ItemStack(chunk)));
			helper.assertTrue(stacked.is(cobble.asItem()) && stacked.getCount() == 1, "three chunks of " + rock + " give " + stacked);
			for (Rock other : Rock.values()) {
				if (other != rock) {
					helper.assertTrue(RecipeTests.craft(helper, List.of(new ItemStack(chunk), new ItemStack(chunk), new ItemStack(GeologyBlocks.chunk(other)))).isEmpty(), "mixed cobble");
				}
			}

			helper.assertTrue(Harvesting.canBreak(ItemStack.EMPTY, cobble.defaultBlockState()), "a stack of " + rock + " cannot be taken down by hand");
			helper.assertTrue(!Harvesting.canBreak(ItemStack.EMPTY, Masonry.block(rock, Form.BRICKS).defaultBlockState()), "bricks of " + rock + " break by hand");
			List<ItemStack> drops = drops(helper, cobble.defaultBlockState());
			helper.assertTrue(drops.size() == 1 && drops.getFirst().is(chunk) && drops.getFirst().getCount() == 3, rock + " cobble drops " + drops);
		}

		helper.succeed();
	}

	@GameTest
	public void everyRockIsCutIntoEverything(final GameTestHelper helper) {
		for (Rock rock : Rock.values()) {
			Item chunk = GeologyBlocks.chunk(rock);
			// How much stone is in a thing, in chunks.
			Map<Item, Double> worth = new HashMap<>(Map.of(chunk, 1.0, GeologyBlocks.rock(rock).asItem(), 3.0));
			Block plain = GeologyBlocks.rock(rock);
			this.makes(helper, worth, chunk, 3, false, Masonry.block(rock, Form.COBBLE), 1);
			this.makes(helper, worth, plain, 1, true, Masonry.block(rock, Form.POLISHED), 1);
			this.makes(helper, worth, plain, 2, true, Masonry.block(rock, Form.PILLAR), 2);
			this.makes(helper, worth, plain, 4, true, Masonry.block(rock, Form.BRICKS), 4);
			this.makes(helper, worth, Masonry.block(rock, Form.POLISHED).asItem(), 1, true, Masonry.block(rock, Form.CHISELED), 1);
			for (Form form : Form.values()) {
				if (form.bare() != null) {
					// Lime is no stone.
					worth.put(Masonry.block(rock, form).asItem(), worth.get(Masonry.block(rock, form.bare()).asItem()));
				}

				Item whole = Masonry.block(rock, form).asItem();
				for (Shape shape : form.shapes()) {
					Block part = Masonry.block(rock, form, shape);
					boolean hammer = !form.isStacked() && shape != Shape.WALL;
					if (hammer) {
						this.makes(helper, worth, whole, shape == Shape.SLAB ? 3 : 6, true, part, shape == Shape.SLAB ? 6 : 4);
					} else {
						ItemStack one = new ItemStack(whole);
						ItemStack none = ItemStack.EMPTY;
						ItemStack made = RecipeTests.craft(helper, switch (shape) {
							case SLAB -> List.of(one, one, one);
							case STAIRS -> List.of(one, none, none, one, one, none, one, one, one);
							case WALL -> List.of(one, one, one, one, one, one);
						});
						this.check(helper, worth, whole, shape == Shape.SLAB ? 3 : 6, made, part, shape == Shape.STAIRS ? 4 : 6);
					}
				}
			}

			// Breaking any of it never gives more than is in it.
			for (Form form : Form.values()) {
				List<Block> blocks = new ArrayList<>(List.of(Masonry.block(rock, form)));
				form.shapes().forEach(shape -> blocks.add(Masonry.block(rock, form, shape)));
				for (Block block : blocks) {
					double got = drops(helper, block.defaultBlockState()).stream().mapToDouble(stack -> stack.getCount() * worth.get(stack.getItem())).sum();
					helper.assertTrue(got == worth.get(block.asItem()), block + " holds " + worth.get(block.asItem()) + " chunks and drops " + got);
				}

				Set<Item> again = DyeTests.craftable(helper, Set.of(blocks.getFirst().asItem(), Items.STICK, ToolItems.HAMMER));
				helper.assertTrue(!again.contains(chunk) && !again.contains(plain.asItem()), form + " of " + rock + " becomes rock again");
			}
		}

		helper.succeed();
	}

	private void makes(final GameTestHelper helper, final Map<Item, Double> worth, final ItemLike from, final int count, final boolean hammer, final Block to, final int gives) {
		List<ItemStack> grid = new ArrayList<>(Collections.nCopies(count, new ItemStack(from)));
		if (hammer) {
			helper.assertTrue(!RecipeTests.craft(helper, grid).is(to.asItem()), to + " needs no hammer");
			grid.add(new ItemStack(ToolItems.HAMMER));
		}

		this.check(helper, worth, from.asItem(), count, RecipeTests.craft(helper, grid), to, gives);
	}

	private void check(final GameTestHelper helper, final Map<Item, Double> worth, final Item from, final int count, final ItemStack made, final Block to, final int gives) {
		helper.assertTrue(made.is(to.asItem()) && made.getCount() == gives, count + " " + from + " give " + made + " and not " + gives + " " + to);
		// A stair is as much as a whole block, so a few stones are lost.
		double each = Math.min(count * worth.get(from) / gives, 3.0);
		worth.put(to.asItem(), each);
		helper.assertTrue(each * gives <= count * worth.get(from), to + " is made from nothing");
	}

	/** Stone from the ground is no way into later ages. */
	@GameTest
	public void cobbleOpensNoLaterAge(final GameTestHelper helper) {
		Set<Item> made = DyeTests.craftable(helper, Set.of(GeologyBlocks.chunk(Rock.LIMESTONE), GeologyBlocks.chunk(Rock.SANDSTONE), GeologyBlocks.chunk(Rock.GRANITE),
			GeologyBlocks.chunk(Rock.BASALT), Items.STICK, Items.OAK_LOG, Items.STRING, Items.BOW, ToolItems.HAMMER));
		for (String name : List.of("furnace", "blast_furnace", "smoker", "stone_axe", "stone_pickaxe", "stone_shovel", "stone_hoe", "stone_sword", "stone_spear", "lever", "dispenser", "dropper",
			"piston", "observer", "repeater", "comparator", "stonecutter", "grindstone", "brewing_stand", "cobblestone", "stone", "andesite", "diorite")) {
			helper.assertTrue(!made.contains(vanilla(name)), name + " can be made");
		}

		for (String name : List.of("armor_stand", "stone_button", "stone_pressure_plate")) {
			helper.assertTrue(made.contains(vanilla(name)), name + " cannot be made");
		}

		helper.succeed();
	}

	@GameTest
	public void vanillaStoneIsGoneButStillWorks(final GameTestHelper helper) {
		Set<Item> made = DyeTests.craftable(helper, BuiltInRegistries.ITEM.stream().filter(item -> !new ItemStack(item).is(VanillaChanges.REMOVED)).collect(Collectors.toSet()));
		for (String name : List.of("stone", "stone_slab", "smooth_stone", "cobblestone", "cobblestone_wall", "mossy_cobblestone", "stone_bricks", "chiseled_stone_bricks", "cracked_stone_bricks",
			"granite", "polished_granite_stairs", "basalt", "polished_basalt")) {
			helper.assertTrue(new ItemStack(vanilla(name)).is(VanillaChanges.REMOVED), name + " is not hidden");
			helper.assertTrue(!made.contains(vanilla(name)), name + " can still be made");
			helper.setBlock(POS, Block.byItem(vanilla(name)));
			helper.assertBlockPresent(Block.byItem(vanilla(name)), POS);
		}

		helper.succeed();
	}

	@GameTest
	public void limeMakesAWallWhite(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		Map<Block, Block> walls = new HashMap<>(Map.of(Blocks.MUD_BRICKS, Masonry.WHITEWASHED_MUD, Blocks.PACKED_MUD, Masonry.WHITEWASHED_MUD));
		for (Rock rock : Rock.values()) {
			walls.put(Masonry.block(rock, Form.COBBLE), Masonry.block(rock, Form.WHITEWASHED_COBBLE));
			walls.put(Masonry.block(rock, Form.BRICKS), Masonry.block(rock, Form.WHITEWASHED_BRICKS));
		}

		walls.forEach((bare, white) -> {
			helper.setBlock(POS, bare);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Refining.LIME, 2));
			PotteryTests.click(helper, player, POS);
			PotteryTests.click(helper, player, POS);
			helper.assertBlockPresent(white, POS);
			helper.assertTrue(player.getMainHandItem().getCount() == 1, bare + " leaves " + player.getMainHandItem());
		});
		helper.succeed();
	}

	@GameTest
	public void cutStoneHasItsTags(final GameTestHelper helper) {
		for (Block block : Masonry.blocks()) {
			BlockState state = block.defaultBlockState();
			String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
			ItemStack stack = new ItemStack(block);
			helper.assertTrue(state.is(BlockTags.MINEABLE_WITH_PICKAXE), name + " is not mined");
			helper.assertTrue(state.is(BlockTags.SLABS) == name.endsWith("_slab") && stack.is(BlockItemTags.SLABS.item()) == name.endsWith("_slab"), name + " slab");
			helper.assertTrue(state.is(BlockTags.STAIRS) == name.endsWith("_stairs") && stack.is(BlockItemTags.STAIRS.item()) == name.endsWith("_stairs"), name + " stairs");
			helper.assertTrue(state.is(BlockTags.WALLS) == name.endsWith("_wall") && stack.is(BlockItemTags.WALLS.item()) == name.endsWith("_wall"), name + " wall");
		}

		helper.succeed();
	}

	private static List<ItemStack> drops(final GameTestHelper helper, final BlockState state) {
		return Block.getDrops(state, helper.getLevel(), helper.absolutePos(POS), null, null, new ItemStack(ToolItems.HAMMER));
	}

	private static Item vanilla(final String name) {
		return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(name));
	}
}
