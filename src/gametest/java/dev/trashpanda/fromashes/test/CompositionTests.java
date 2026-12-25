package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.geology.Geology;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.MineralRockBlock;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import dev.trashpanda.fromashes.geology.WorldGeology;
import dev.trashpanda.fromashes.refining.Extraction;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.refining.Strike;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** A block is its composition, wherever it lies. */
public class CompositionTests {
	private static final int BREAKS = 2_000;

	@GameTest
	public void theSameBlockGivesTheSameEverywhere(final GameTestHelper helper) {
		for (RockVariety variety : RockVariety.values()) {
			BlockState state = GeologyBlocks.rock(variety).defaultBlockState();
			helper.assertTrue(GeologyBlocks.variety(state) == variety, "no composition for " + state);
			for (Mineral mineral : Mineral.WITH_BODIES) {
				if (mineral.host() == variety.rock()) {
					gives(helper, state, variety, place(helper, mineral, true));
					gives(helper, state, variety, place(helper, mineral, false));
				}
			}
		}

		helper.succeed();
	}

	/** Blocks from before every rock had its own give what the rock gives that took their place. */
	@GameTest
	public void oldRocksAreMinedLikeNewOnes(final GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(BlockPos.ZERO);
		for (MineralRockBlock old : GeologyBlocks.oldRocks()) {
			for (int amount : MineralRockBlock.AMOUNT.getPossibleValues()) {
				BlockState state = old.defaultBlockState().setValue(MineralRockBlock.AMOUNT, amount);
				gives(helper, state, GeologyBlocks.variety(state), pos);
			}
		}

		helper.succeed();
	}

	private static void gives(final GameTestHelper helper, final BlockState state, final RockVariety variety, final BlockPos pos) {
		Map<Item, Integer> drops = drops(helper, state, pos);
		Map<Item, Float> expected = Extraction.DIGGING.of(variety).stream().collect(Collectors.toMap(Extraction.Piece::item, piece -> piece.chance() * piece.count()));
		double all = Extraction.DIGGING.of(variety).stream().mapToDouble(Extraction.Piece::chance).sum();
		helper.assertTrue(expected.keySet().containsAll(drops.keySet()), state + " gives " + drops);
		expected.forEach((item, chance) -> {
			double share = 100.0 * drops.getOrDefault(item, 0) / (BREAKS * Extraction.DIGGING.pieces());
			double wanted = 100.0 * chance / all;
			helper.assertTrue(Math.abs(share - wanted) < 4.0, state + " at " + pos + " gives " + share + "% " + item + " instead of " + wanted);
		});
	}

	/** What is taken out of a block is what is in it, counting the traces that its chunks of rock keep. */
	@GameTest
	public void everythingInTheBlockComesOut(final GameTestHelper helper) {
		for (RockVariety variety : RockVariety.values()) {
			helper.assertTrue(Extraction.DIGGING.of(variety).stream().noneMatch(piece -> piece.item() == Refining.bits(Mineral.MICA)), variety + " gives mica, which has no use yet");
			Map<Item, Mineral> kinds = new HashMap<>();
			Map<Item, Rock> rocks = new HashMap<>();
			for (Rock rock : Rock.values()) {
				rocks.put(GeologyBlocks.chunk(rock), rock);
				rocks.put(Refining.dust(rock), rock);
			}

			for (Mineral mineral : Mineral.values()) {
				kinds.put(Refining.bits(mineral), mineral);
				if (GeologyBlocks.chunk(mineral) != null) {
					kinds.put(GeologyBlocks.chunk(mineral), mineral);
				}
			}

			double all = Extraction.DIGGING.of(variety).stream().mapToDouble(Extraction.Piece::chance).sum();
			for (Mineral mineral : Mineral.values()) {
				double out = 0.0;
				for (Extraction.Piece piece : Extraction.DIGGING.of(variety)) {
					out += piece.chance() / all * (rocks.containsKey(piece.item())
						? RockVariety.plain(rocks.get(piece.item())).percent(mineral) : kinds.get(piece.item()) == mineral ? 100.0 : 0.0);
				}

				helper.assertTrue(Math.abs(out - variety.percent(mineral)) < 2.1, variety + " holds " + variety.percent(mineral) + "% " + mineral + " and gives " + out);
			}
		}

		helper.succeed();
	}

	/** Three chunks make a plain block, so it may not give anything else or anything more, or you could go round and round. */
	@GameTest
	public void plainRockIsNothingButItsChunks(final GameTestHelper helper) {
		for (Rock rock : Rock.values()) {
			Item chunk = GeologyBlocks.chunk(rock);
			Item dust = Refining.dust(rock);
			Map<Item, Integer> drops = drops(helper, GeologyBlocks.rock(rock).defaultBlockState(), helper.absolutePos(BlockPos.ZERO));
			helper.assertTrue(drops.keySet().equals(Set.of(chunk, dust)), rock + " gives " + drops);
			helper.assertTrue(drops.get(chunk) * Refining.PIECES + drops.get(dust) == BREAKS * Extraction.DIGGING.pieces() * Refining.PIECES, rock + " gives " + drops);
			helper.assertTrue(drops.get(chunk) > 2 * drops.get(dust), "mostly dust: " + drops);
		}

		helper.succeed();
	}

	/** Where two rocks meet, there are pieces of both and of nothing else, so there is nothing new to learn or to carry. */
	@GameTest
	public void rockInBetweenGivesPiecesOfBoth(final GameTestHelper helper) {
		for (RockVariety variety : RockVariety.values()) {
			if (variety.isMixed() || variety.isCrumbly()) {
				Set<Item> wanted = variety.rocks().keySet().stream().flatMap(rock -> Stream.of(GeologyBlocks.chunk(rock), Refining.dust(rock))).collect(Collectors.toSet());
				Set<Item> given = Extraction.DIGGING.of(variety).stream().map(Extraction.Piece::item).collect(Collectors.toSet());
				helper.assertTrue(given.equals(wanted), variety + " gives " + given);
			}
		}

		helper.succeed();
	}

	/** A piece that breaks small in the ground is as much as a hammer makes of a chunk, so neither way is better. */
	@GameTest
	public void diggingAndCrushingGiveTheSameSizes(final GameTestHelper helper) {
		for (RockVariety variety : RockVariety.values()) {
			for (Extraction.Piece piece : Extraction.DIGGING.of(variety)) {
				Strike strike = Refining.strike(new ItemStack(piece.item()));
				if (piece.count() > 1 || piece.item() == GeologyBlocks.chunk(Mineral.FLINT)) {
					helper.assertTrue(strike == null, piece + " is small already");
				} else {
					helper.assertTrue(strike != null && strike.uses() == 1 && strike.count() == Refining.PIECES, piece + " becomes " + strike);
					helper.assertTrue(Extraction.DIGGING.of(variety).stream().anyMatch(other -> other.item() == strike.result() && other.count() == strike.count()),
						variety + " never gives " + strike.result());
				}
			}
		}

		helper.succeed();
	}

	/** Worlds from before still have these, so their names may not disappear. */
	@GameTest
	public void oldRocksStillLoad(final GameTestHelper helper) {
		for (String name : new String[]{"flint_limestone", "hematite_sandstone", "native_copper_basalt", "malachite_basalt", "pyrite_granite"}) {
			for (int amount = 1; amount <= 4; amount++) {
				var saved = new CompoundTag();
				saved.putString("id", "from-ashes:" + name);
				var properties = new CompoundTag();
				properties.putString("amount", Integer.toString(amount));
				saved.put("properties", properties);
				BlockState state = BlockState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
				helper.assertTrue(!state.is(Blocks.AIR) && state.getValue(MineralRockBlock.AMOUNT) == amount, name + " " + amount + " became " + state);
			}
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
