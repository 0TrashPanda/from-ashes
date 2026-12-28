package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.baskets.Baskets;
import dev.trashpanda.fromashes.whetstone.WhetstoneDialog;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import dev.trashpanda.fromashes.geology.WorldGeology;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.kiln.Kilns;
import dev.trashpanda.fromashes.knapping.Knapping;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.vanilla.VanillaChanges;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.whetstone.WhetstoneBlockEntity;
import dev.trashpanda.fromashes.whetstone.Whetstones;
import dev.trashpanda.fromashes.core.AshesCreativeTab;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Optional;

/** The first steps of the stone age, played in a real world. */
public class StoneAgeTests {
	/** In the creative menu every item has its place, among others of its sort. */
	@GameTest
	public void everyItemHasAPlaceInTheCreativeMenu(final GameTestHelper helper) {
		helper.assertTrue(AshesCreativeTab.unplaced().isEmpty(), "Without a place in CreativeOrder: " + AshesCreativeTab.unplaced());
		helper.assertTrue(AshesCreativeTab.unknown().isEmpty(), "No such item: " + AshesCreativeTab.unknown());
		helper.succeed();
	}

	private static final BlockPos POS = new BlockPos(3, 2, 3);

	@GameTest
	public void chunksKnowTheirMaterial(final GameTestHelper helper) {
		for (Rock rock : Rock.values()) {
			helper.assertTrue(new ItemStack(GeologyBlocks.chunk(rock)).has(Materials.MATERIAL), rock + " chunk has no material");
		}

		for (Mineral mineral : Mineral.values()) {
			Item chunk = GeologyBlocks.chunk(mineral);
			helper.assertTrue(chunk == null || new ItemStack(chunk).has(Materials.MATERIAL), mineral + " chunk has no material");
		}

		helper.succeed();
	}

	@GameTest
	public void toolsAreAssembledAndObsidianIsFragile(final GameTestHelper helper) {
		ItemStack obsidian = craft(helper, ToolItems.KNIFE_BLADE.of(material(helper, "obsidian"), 1), new ItemStack(Items.STICK), new ItemStack(Harvesting.CORD));
		ItemStack flint = craft(helper, new ItemStack(Harvesting.CORD), ToolItems.KNIFE_BLADE.of(material(helper, "flint"), 1), new ItemStack(Items.STICK));
		helper.assertTrue(obsidian.is(ToolItems.KNIFE) && flint.is(ToolItems.KNIFE), "no knife was crafted");
		helper.assertTrue(obsidian.getMaxDamage() * 2 < flint.getMaxDamage(), "obsidian should break much sooner than flint");

		ItemStack axe = craft(helper, ToolItems.CELT_HEAD.of(material(helper, "basalt"), 1), new ItemStack(Items.STICK), new ItemStack(Harvesting.CORD));
		helper.assertTrue(axe.is(ToolItems.AXE) && axe.isCorrectToolForDrops(Blocks.OAK_LOG.defaultBlockState()), "the axe does not cut wood");
		ItemStack hammer = craft(helper, ToolItems.HAMMER_HEAD.of(material(helper, "granite"), 1), new ItemStack(Items.STICK), new ItemStack(Harvesting.CORD));
		for (Rock rock : Rock.values()) {
			helper.assertTrue(hammer.isCorrectToolForDrops(GeologyBlocks.rock(rock).defaultBlockState()), "the hammer does not break " + rock);
		}

		helper.assertTrue(craft(helper, new ItemStack(Items.STICK), new ItemStack(Items.STICK), new ItemStack(Harvesting.CORD)).isEmpty(), "a tool without a head");
		helper.succeed();
	}

	@GameTest
	public void vanillaShortcutsAreGone(final GameTestHelper helper) {
		ItemStack planks = new ItemStack(Items.OAK_PLANKS);
		ItemStack stick = new ItemStack(Items.STICK);
		CraftingInput pickaxe = CraftingInput.of(3, 3, List.of(planks, planks, planks, ItemStack.EMPTY, stick, ItemStack.EMPTY, ItemStack.EMPTY, stick, ItemStack.EMPTY));
		helper.assertTrue(craft(helper, pickaxe).isEmpty(), "wooden pickaxes can still be crafted");
		helper.succeed();
	}

	@GameTest
	public void caneIsForWeavingAndNotForPaper(final GameTestHelper helper) {
		ItemStack cane = new ItemStack(Items.SUGAR_CANE);
		helper.assertTrue(craft(helper, cane, cane, cane).isEmpty(), "paper can still be crafted");
		helper.assertTrue(craft(helper, CraftingInput.of(1, 3, List.of(cane, cane, new ItemStack(Items.CLAY_BALL)))).is(Kilns.BLOWPIPE), "no blowpipe from cane");
		CraftingInput basket = CraftingInput.of(3, 3, List.of(cane, ItemStack.EMPTY, cane, cane, ItemStack.EMPTY, cane, cane, cane, cane));
		helper.assertTrue(craft(helper, basket).is(Baskets.BASKET_ITEM), "no basket from cane");
		// What was made before still has its uses.
		ItemStack paper = new ItemStack(Items.PAPER);
		helper.assertTrue(craft(helper, CraftingInput.of(2, 2, List.of(paper, paper, paper, new ItemStack(Items.LEATHER)))).is(Items.BOOK), "old paper is useless");
		helper.succeed();
	}

	@GameTest
	public void copperGivesNoLightThatNeverBurnsOut(final GameTestHelper helper) {
		ItemStack nugget = new ItemStack(Items.COPPER_NUGGET);
		CraftingInput torch = CraftingInput.of(1, 3, List.of(nugget, new ItemStack(Items.CHARCOAL), new ItemStack(Items.STICK)));
		CraftingInput lantern = CraftingInput.of(3, 3, List.of(nugget, nugget, nugget, nugget, new ItemStack(Items.COPPER_TORCH), nugget, nugget, nugget, nugget));
		helper.assertTrue(craft(helper, torch).isEmpty() && craft(helper, lantern).isEmpty(), "copper lights can be crafted");
		helper.assertTrue(new ItemStack(Items.COPPER_TORCH).is(VanillaChanges.REMOVED), "the copper torch is not hidden");
		Items.COPPER_LANTERN.asList().forEach(item -> {
			helper.assertTrue(new ItemStack(item).is(VanillaChanges.REMOVED), item + " is not hidden");
			helper.assertTrue(craft(helper, CraftingInput.of(2, 1, List.of(new ItemStack(item), new ItemStack(Items.HONEYCOMB)))).isEmpty(), item + " can be waxed");
		});
		helper.succeed();
	}

	@GameTest
	public void aSharpEdgeDoesTheWorkOfShears(final GameTestHelper helper) {
		ItemStack knife = new ItemStack(ToolItems.KNIFE);
		ServerPlayer player = TestPlayers.survival(helper, POS.west());
		hold(player, knife);
		helper.setBlock(POS, Blocks.PUMPKIN);
		helper.useBlock(POS, player);
		helper.assertBlockPresent(Blocks.CARVED_PUMPKIN, POS);
		helper.assertTrue(knife.getDamageValue() == 1 && count(helper, Items.PUMPKIN_SEEDS) == 4, "no seeds, or the knife does not wear");

		helper.setBlock(POS, Blocks.PUMPKIN);
		hold(player, ToolItems.SHARD.of(material(helper, "flint"), 1));
		helper.useBlock(POS, player);
		helper.assertBlockPresent(Blocks.CARVED_PUMPKIN, POS);

		helper.setBlock(POS.below(), Blocks.SAND);
		hold(player, knife);
		for (boolean sharp : new boolean[]{true, false}) {
			helper.setBlock(POS, Blocks.SHORT_DRY_GRASS);
			player.gameMode.destroyBlock(helper.absolutePos(POS));
			helper.assertTrue(count(helper, Blocks.SHORT_DRY_GRASS.asItem()) == 1, sharp ? "dry grass is not cut" : "dry grass is pulled out by hand");
			hold(player, ItemStack.EMPTY);
		}

		helper.succeed();
	}

	/** With golems switched on the same blocks do wake, so the shapes are right. */
	@GameTest
	public void aCarvedPumpkinStaysAPumpkin(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(0, 1, 0));
		List<EntityType<?>> kinds = List.of(EntityTypes.SNOW_GOLEM, EntityTypes.COPPER_GOLEM, EntityTypes.IRON_GOLEM);
		for (boolean golems : new boolean[]{false, true}) {
			for (EntityType<?> kind : kinds) {
				BlockPos.betweenClosed(1, 1, 3, 5, 4, 3).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
				BlockPos head = new BlockPos(3, kind == EntityTypes.COPPER_GOLEM ? 2 : 3, 3);
				if (kind == EntityTypes.COPPER_GOLEM) {
					helper.setBlock(head.below(), Blocks.COPPER_BLOCK.weathering().unaffected());
				} else {
					Block body = kind == EntityTypes.SNOW_GOLEM ? Blocks.SNOW_BLOCK : Blocks.IRON_BLOCK;
					List.of(head.below(), head.below(2)).forEach(pos -> helper.setBlock(pos, body));
					if (kind == EntityTypes.IRON_GOLEM) {
						List.of(head.below().east(), head.below().west()).forEach(pos -> helper.setBlock(pos, body));
					}
				}

				AshesConfig.get().golems = golems;
				try {
					// Carving one that already lies there counts as placing it.
					helper.setBlock(head, Blocks.PUMPKIN);
					hold(player, ToolItems.SHARD.of(material(helper, "flint"), 1));
					helper.useBlock(head, player);
					if (!golems) {
						helper.assertBlockPresent(Blocks.CARVED_PUMPKIN, head);
						helper.setBlock(head, Blocks.AIR);
						helper.setBlock(head, Blocks.CARVED_PUMPKIN);
						helper.assertBlockPresent(Blocks.CARVED_PUMPKIN, head);
					}
				} finally {
					AshesConfig.get().golems = false;
				}

				if (golems) {
					helper.assertEntityPresent(kind);
				} else {
					helper.assertEntityNotPresent(kind);
				}
			}
		}

		helper.succeed();
	}

	@GameTest
	public void handsCannotFellTrees(final GameTestHelper helper) {
		ItemStack hand = ItemStack.EMPTY;
		helper.assertTrue(!Harvesting.canBreak(hand, Blocks.OAK_LOG.defaultBlockState()), "a log breaks by hand");
		helper.assertTrue(!Harvesting.canBreak(hand, GeologyBlocks.rock(Rock.GRANITE).defaultBlockState()), "granite breaks by hand");
		helper.assertTrue(!Harvesting.canBreak(hand, GeologyBlocks.soil(Rock.LIMESTONE).defaultBlockState()), "clay soil breaks by hand");
		helper.assertTrue(Harvesting.canBreak(hand, Blocks.OAK_LEAVES.defaultBlockState()), "leaves do not break by hand");
		helper.assertTrue(Harvesting.canBreak(hand, GeologyBlocks.loose(Rock.GRANITE).defaultBlockState()), "a loose rock cannot be picked up");
		helper.assertTrue(Harvesting.canBreak(new ItemStack(ToolItems.DIGGING_STICK), GeologyBlocks.soil(Rock.LIMESTONE).defaultBlockState()), "a digging stick does not dig");
		helper.succeed();
	}

	@GameTest
	public void strikingFlintGivesShards(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = player(helper, new ItemStack(GeologyBlocks.chunk(Rock.GRANITE), 8));
		BlockState flint = GeologyBlocks.loose(Mineral.FLINT).defaultBlockState();
		helper.setBlock(POS.below(), Blocks.GRASS_BLOCK);
		for (int i = 0; i < 20; i++) {
			helper.setBlock(POS, flint);
			if (player.getMainHandItem().isEmpty()) {
				hold(player, new ItemStack(GeologyBlocks.chunk(Rock.GRANITE), 8));
			}

			Knapping.strike(level, player, helper.absolutePos(POS), flint);
		}

		int shards = count(helper, ToolItems.SHARD);
		helper.assertTrue(shards >= 10, "only " + shards + " shards from 20 blows");
		helper.succeed();
	}

	@GameTest
	public void richRockGivesMoreMineral(final GameTestHelper helper) {
		int poor = drops(helper, GeologyBlocks.rock(RockVariety.RUSTY_SANDSTONE).defaultBlockState());
		int rich = drops(helper, GeologyBlocks.rock(RockVariety.BANDED_IRONSTONE).defaultBlockState());
		// 300 pieces, of which three in ten should be a chunk of mineral in the richest rock.
		helper.assertTrue(poor < 50 && rich > 55, "rich " + rich + ", poor " + poor);
		helper.succeed();
	}

	@GameTest(maxTicks = 400)
	public void grindingTakesTimeAndKeepsTheMaterial(final GameTestHelper helper) {
		Holder<Material> copper = material(helper, "copper");
		ServerPlayer player = player(helper, new ItemStack(Refining.HAMMERED_COPPER));
		helper.setBlock(POS.below(), Blocks.CLAY);
		helper.setBlock(POS.below().east(), Blocks.WATER);
		helper.setBlock(POS, Whetstones.FLAT_BOULDER);
		for (BlockPos side : List.of(POS.below().east(2), POS.below().east().north(), POS.below().east().south(), POS.below(2).east())) {
			helper.setBlock(side, Blocks.CLAY);
		}

		ItemStack sheet = player.getMainHandItem().copy();
		hold(player, ItemStack.EMPTY);
		helper.useBlock(POS, player);
		helper.assertBlockPresent(Whetstones.WHETSTONE, POS);
		hold(player, sheet);
		helper.useBlock(POS, player);
		WhetstoneBlockEntity whetstone = helper.getBlockEntity(POS, WhetstoneBlockEntity.class);
		helper.assertTrue(!whetstone.isWorking(), "a sheet can become a blade or a spear head, so it should ask");
		player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(POS.west())));
		CompoundTag choice = new CompoundTag();
		choice.putLong("pos", helper.absolutePos(POS).asLong());
		choice.putString("recipe", "from-ashes:whetstone/knife_blade");
		WhetstoneDialog.handle(player, Ashes.id("whetstone_select"), Optional.of(choice));
		helper.assertTrue(whetstone.isWorking() && player.getMainHandItem().isEmpty(), "the sheet was not laid on the stone");
		helper.useBlock(POS, player);
		helper.useBlock(POS, player);
		helper.assertTrue(whetstone.isWorking(), "clicking fast finished the blade at once");

		helper.onEachTick(() -> {
			if (whetstone.isWorking()) {
				helper.useBlock(POS, player);
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(!whetstone.isWorking(), "still grinding");
			ItemStack blade = player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(ToolItems.KNIFE_BLADE)).findFirst().orElse(ItemStack.EMPTY);
			helper.assertTrue(!blade.isEmpty() && copper.equals(blade.get(Materials.MATERIAL)), "no copper blade in the inventory");
		});
	}

	@GameTest
	public void bucketsDoNotMoveSources(final GameTestHelper helper) {
		ServerPlayer player = player(helper, new ItemStack(Items.BUCKET));
		ServerLevel level = helper.getLevel();
		helper.setBlock(POS, Blocks.WATER);
		BlockPos water = helper.absolutePos(POS);
		BlockState state = level.getBlockState(water);
		ItemStack filled = ((net.minecraft.world.level.block.BucketPickup) state.getBlock()).pickupBlock(player, level, water, state);
		helper.assertTrue(filled.is(Items.WATER_BUCKET), "the bucket stays empty");
		helper.assertBlockPresent(Blocks.WATER, POS);
		BlockPos dry = POS.above(3);
		((net.minecraft.world.item.BucketItem) Items.WATER_BUCKET).emptyContents(player, level, helper.absolutePos(dry), null);
		helper.assertBlockPresent(Blocks.AIR, dry);
		helper.succeed();
	}

	private static int drops(final GameTestHelper helper, final BlockState state) {
		// A block never gives less than the ore that really lies there, so look at a place without any.
		BlockPos place = helper.absolutePos(POS);
		while (WorldGeology.of(helper.getLevel()).column(place.getX(), place.getZ()).concentration(Mineral.HEMATITE, place.getY()) > 0.0F) {
			place = place.east(64);
		}

		int found = 0;
		for (int i = 0; i < 100; i++) {
			for (ItemStack stack : Block.getDrops(state, helper.getLevel(), place, null, null, ItemStack.EMPTY)) {
				found += stack.is(GeologyBlocks.chunk(Mineral.HEMATITE)) ? stack.getCount() : 0;
			}
		}

		return found;
	}

	private static int count(final GameTestHelper helper, final Item item) {
		return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(POS)).inflate(3.0)).stream()
			.filter(entity -> entity.getItem().is(item))
			.mapToInt(entity -> entity.getItem().getCount())
			.sum();
	}

	private static ServerPlayer player(final GameTestHelper helper, final ItemStack held) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		hold(player, held);
		return player;
	}

	private static void hold(final ServerPlayer player, final ItemStack stack) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
	}

	private static Holder<Material> material(final GameTestHelper helper, final String name) {
		return helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY).getOrThrow(Materials.key(name));
	}

	private static ItemStack craft(final GameTestHelper helper, final ItemStack... parts) {
		return craft(helper, CraftingInput.of(3, 1, List.of(parts)));
	}

	private static ItemStack craft(final GameTestHelper helper, final CraftingInput input) {
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
			.map(recipe -> recipe.value().assemble(input))
			.orElse(ItemStack.EMPTY);
	}
}
