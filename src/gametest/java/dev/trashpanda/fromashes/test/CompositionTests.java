package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.geology.Composition;
import dev.trashpanda.fromashes.geology.Extraction;
import dev.trashpanda.fromashes.geology.Geology;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.MineralRockBlock;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.WorldGeology;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** A block is its composition, wherever it lies. */
public class CompositionTests {
	private static final int BREAKS = 2_000;
	/** What the geology of a world with seed 42 starts from. */
	private static final long SEED_42 = 8_919_086_391_000_981_166L;

	@GameTest
	public void theSameBlockGivesTheSameEverywhere(final GameTestHelper helper) {
		for (Mineral mineral : Mineral.values()) {
			BlockPos rich = place(helper, mineral, true);
			BlockPos empty = place(helper, mineral, false);
			for (int amount : MineralRockBlock.AMOUNT.getPossibleValues()) {
				BlockState state = GeologyBlocks.rock(mineral).defaultBlockState().setValue(MineralRockBlock.AMOUNT, amount);
				Composition composition = Composition.of(state);
				helper.assertTrue(composition != null && composition.equals(Composition.of(mineral, amount)), "no composition for " + state);
				for (BlockPos pos : new BlockPos[]{rich, empty}) {
					Map<Item, Integer> drops = drops(helper, state, pos);
					helper.assertTrue(Extraction.DIGGING.chunks(composition).keySet().containsAll(drops.keySet()), state + " gives " + drops);
					Extraction.DIGGING.chunks(composition).forEach((chunk, percent) -> {
						double share = 100.0 * drops.getOrDefault(chunk, 0) / (BREAKS * Extraction.DIGGING.pieces());
						helper.assertTrue(Math.abs(share - percent) < 4.0, state + " at " + pos + " gives " + share + "% " + chunk + " instead of " + percent);
					});
				}
			}
		}

		helper.succeed();
	}

	@GameTest
	public void plainRockHoldsNothingElse(final GameTestHelper helper) {
		for (Mineral mineral : Mineral.values()) {
			Map<Item, Integer> drops = drops(helper, GeologyBlocks.rock(mineral.host()).defaultBlockState(), place(helper, mineral, true));
			helper.assertTrue(drops.equals(Map.of(GeologyBlocks.chunk(mineral.host()), BREAKS * Extraction.DIGGING.pieces())), mineral.host() + " gives " + drops);
		}

		helper.succeed();
	}

	/** The blocks of a world hold about as much as the geology put there. */
	@GameTest
	public void bodiesGiveAsMuchAsTheGeologySays(final GameTestHelper helper) {
		Geology geology = new Geology(SEED_42);
		Map<Mineral, Double> meant = new EnumMap<>(Mineral.class);
		Map<Mineral, Double> unseen = new EnumMap<>(Mineral.class);
		Map<Mineral, Double> held = new EnumMap<>(Mineral.class);
		for (int x = -8_000; x < 8_000; x += 61) {
			for (int z = -8_000; z < 8_000; z += 61) {
				Geology.Column column = geology.column(x, z);
				for (int y = -60; y <= 80; y += 5) {
					Composition composition = Composition.of(GeologyBlocks.ground(column, y));
					for (Mineral mineral : Mineral.values()) {
						double concentration = column.concentration(mineral, y);
						meant.merge(mineral, concentration, Double::sum);
						unseen.merge(mineral, composition.percent().isEmpty() ? concentration : 0.0, Double::sum);
						held.merge(mineral, composition.percent().getOrDefault(mineral, 0) / 100.0, Double::sum);
					}
				}
			}
		}

		for (Mineral mineral : Mineral.values()) {
			double change = 100.0 * (held.get(mineral) / meant.get(mineral) - 1.0);
			Ashes.LOGGER.info(String.format(Locale.ROOT, "%s: %+.2f%% in all, %.2f%% was in rock that looks plain", mineral, change, 100.0 * unseen.get(mineral) / meant.get(mineral)));
			helper.assertTrue(Math.abs(change) < 2.0, mineral + " changed by " + change + "%");
		}

		helper.succeed();
	}

	/** Somewhere the ground is full of a mineral, or has none of it. */
	private static BlockPos place(final GameTestHelper helper, final Mineral mineral, final boolean rich) {
		Geology geology = WorldGeology.of(helper.getLevel());
		for (int x = 0; x < 200_000; x += 40) {
			for (int y = -40; y <= 80; y += 20) {
				float concentration = geology.column(x, 0).concentration(mineral, y);
				if (rich ? concentration > 0.55F : concentration == 0.0F) {
					return new BlockPos(x, y, 0);
				}
			}
		}

		throw helper.assertionException("nowhere to look for " + mineral);
	}

	/** What digging gives. */
	private static Map<Item, Integer> drops(final GameTestHelper helper, final BlockState state, final BlockPos pos) {
		Map<Item, Integer> drops = new HashMap<>();
		for (int i = 0; i < BREAKS; i++) {
			Block.getDrops(state, helper.getLevel(), pos, null, null, new ItemStack(Items.IRON_PICKAXE)).forEach(stack -> drops.merge(stack.getItem(), stack.getCount(), Integer::sum));
		}

		return drops;
	}
}
