package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.carts.Carts;
import dev.trashpanda.fromashes.carts.MineCart;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.kiln.Kilns;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.ruins.Ruins;
import dev.trashpanda.fromashes.tools.AssembledToolItem;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class RuinsTests {
	private static final List<TagKey<Item>> LATER = List.of(ItemTags.SWORDS, ItemTags.PICKAXES, ItemTags.SHOVELS, ItemTags.HOES, ItemTags.TRIMMABLE_ARMOR);
	private static final Set<String> MARKS = Set.of("iron", "gold", "golden", "diamond", "emerald", "netherite", "redstone", "lapis", "potion", "bucket", "rail");

	/** Every chest table of the game, many times. */
	@GameTest(maxTicks = 200)
	public void noChestHoldsAnythingFromLaterAges(final GameTestHelper helper) {
		var registries = helper.getLevel().getServer().reloadableRegistries();
		LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
		int tables = 0;
		int tools = 0;
		int empty = 0;
		for (ResourceKey<LootTable> key : BuiltInLootTables.all()) {
			if (!key.identifier().getPath().startsWith("chests/")) {
				continue;
			}

			tables++;
			LootTable table = registries.getLootTable(key);
			for (int i = 0; i < 30; i++) {
				List<ItemStack> found = table.getRandomItems(params);
				empty += found.isEmpty() ? 1 : 0;
				for (ItemStack stack : found) {
					tools += stack.getItem() instanceof AssembledToolItem ? 1 : 0;
					Identifier name = BuiltInRegistries.ITEM.getKey(stack.getItem());
					boolean later = name.getNamespace().equals("minecraft")
						&& (LATER.stream().anyMatch(stack::is) || Set.of(name.getPath().split("_")).stream().anyMatch(MARKS::contains));
					helper.assertTrue(!later, key.identifier() + " holds " + stack);
					helper.assertTrue(!stack.isEnchanted(), key.identifier() + " holds magic");
				}
			}
		}

		helper.assertTrue(tables > 30 && tools > 50, tables + " tables, " + tools + " tools");
		helper.assertTrue(empty < tables * 30 / 5, empty + " empty chests");
		helper.succeed();
	}

	@GameTest
	public void ruinsHaveNoMetal(final GameTestHelper helper) {
		var rail = Ruins.aged(Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.SOUTH_EAST));
		helper.assertTrue(rail.is(Carts.WOODEN_RAIL) && rail.getValue(RailBlock.SHAPE) == RailShape.SOUTH_EAST, "got " + rail);
		helper.assertTrue(Ruins.aged(Blocks.POWERED_RAIL.defaultBlockState()).is(Carts.WOODEN_RAIL), "a powered rail");
		helper.assertTrue(Ruins.aged(Blocks.FURNACE.defaultBlockState()).is(Kilns.KILN), "a furnace");
		helper.assertTrue(Ruins.aged(Blocks.SMITHING_TABLE.defaultBlockState()).is(Refining.CRUSHING_STONE), "a smithing table");
		helper.assertTrue(Ruins.aged(Blocks.GOLD_BLOCK.defaultBlockState()).isAir() && Ruins.aged(Blocks.IRON_BARS.defaultBlockState()).isAir(), "metal");
		helper.assertTrue(Ruins.aged(Blocks.OAK_PLANKS.defaultBlockState()).is(Blocks.OAK_PLANKS), "planks changed");
		helper.succeed();
	}

	@GameTest
	public void theCartOfAnOldMineKeepsItsLoot(final GameTestHelper helper) {
		MinecartChest chest = helper.spawn(EntityTypes.CHEST_MINECART, new BlockPos(2, 1, 2));
		chest.setLootTable(BuiltInLootTables.ABANDONED_MINESHAFT, 7L);
		helper.assertTrue(Ruins.aged(chest) instanceof MineCart cart && cart.position().equals(chest.position()) && IntStream.range(0, cart.getContainerSize()).anyMatch(slot -> !cart.getItem(slot).isEmpty()), "no loot in a wooden cart");
		chest.discard();
		helper.succeed();
	}

	@GameTest
	public void nobodyLivesHere(final GameTestHelper helper) {
		helper.assertTrue(standing(helper).isEmpty(), "standing: " + standing(helper));
		helper.assertTrue(!helper.getLevel().getGameRules().get(GameRules.SPAWN_WANDERING_TRADERS), "traders come by");
		helper.succeed();
	}

	/** Dungeons and desert wells are features of a biome. The lichen shows that other features are still there. */
	@GameTest
	public void noBiomeHasDungeonsOrWells(final GameTestHelper helper) {
		Set<String> features = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).listElements()
			.flatMap(biome -> biome.value().getGenerationSettings().features().stream())
			.flatMap(HolderSet::stream)
			.flatMap(feature -> feature.unwrapKey().stream())
			.map(key -> key.identifier().getPath())
			.collect(Collectors.toSet());
		helper.assertTrue(features.contains("glow_lichen"), "too much is gone");
		for (String gone : List.of("monster_room", "monster_room_deep", "desert_well")) {
			helper.assertTrue(!features.contains(gone), gone + " is still built");
		}

		helper.succeed();
	}

	@GameTest
	public void aStructureCanBeBroughtBack(final GameTestHelper helper) {
		AshesConfig config = AshesConfig.get();
		List<String> before = config.structuresLeftOut;
		try {
			config.structuresLeftOut = before.stream().filter(name -> !name.equals("minecraft:mineshafts")).toList();
			helper.assertTrue(standing(helper).equals(List.of("minecraft:mineshafts")), "standing: " + standing(helper));
		} finally {
			config.structuresLeftOut = before;
		}

		helper.succeed();
	}

	private static List<String> standing(final GameTestHelper helper) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).listElements()
			.filter(Ruins::stands).map(set -> set.key().identifier().toString()).toList();
	}

	/** No cobblestone from lava, and no way into the Nether from obsidian blocks. */
	@GameTest(maxTicks = 100)
	public void coolingLavaIsBasalt(final GameTestHelper helper) {
		BlockPos lava = new BlockPos(2, 1, 2);
		BlockPos.betweenClosed(0, 0, 0, 4, 1, 4).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
		helper.setBlock(lava, Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 2));
		helper.setBlock(lava.east(), Blocks.WATER);
		BlockPos obsidian = new BlockPos(2, 3, 2);
		helper.setBlock(obsidian, Blocks.OBSIDIAN);
		helper.getLevel().destroyBlock(helper.absolutePos(obsidian), true);
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(GeologyBlocks.rock(Rock.BASALT), lava);
			helper.assertItemEntityPresent(BuiltInRegistries.ITEM.getValue(Ashes.id("obsidian_chunk")), obsidian, 4.0);
			helper.assertItemEntityNotPresent(Items.OBSIDIAN, obsidian, 4.0);
		});
	}
}
