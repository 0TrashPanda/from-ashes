package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.land.Land;
import dev.trashpanda.fromashes.land.LandGeneration;
import dev.trashpanda.fromashes.land.RiverMap;
import dev.trashpanda.fromashes.rivers.RiverBeds;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.RandomState;

/** Rivers are cut into new ground so that their water stays where it is. */
public class RiverTests {
	private static final long SEED = 42L;

	/** Even in ground that is far too low or too high, or has a hollow right under it. */
	@GameTest
	public void bedsHoldTheirWater(final GameTestHelper helper) {
		RegistryAccess registries = helper.getLevel().registryAccess();
		RandomState random = RandomState.createForTesting(registries.lookupOrThrow(Registries.NOISE), SEED, registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(LandGeneration.SETTINGS).value());
		Land land = LandGeneration.of(random);
		int chunks = 0;
		int columns = 0;
		for (int x = -4000; x < 4000 && chunks < 60; x += 64) {
			for (int z = -4000; z < 4000 && chunks < 60; z += 64) {
				RiverMap.Water water = land.water(x + 8, z + 8);
				if (water != null && water.depth > 0 && water.level > Land.SEA) {
					chunks++;
					columns += this.look(helper, registries, random, land, new ChunkPos(x >> 4, z >> 4), chunks % 3);
				}
			}
		}

		helper.assertTrue(columns > 1000, "only " + columns + " columns of rivers in " + chunks + " chunks");
		helper.succeed();
	}

	private int look(final GameTestHelper helper, final RegistryAccess registries, final RandomState random, final Land land, final ChunkPos at, final int kind) {
		ProtoChunk chunk = new ProtoChunk(at, UpgradeData.EMPTY, LevelHeightAccessor.create(-64, 576), PalettedContainerFactory.create(registries), null);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = at.getMinBlockX(); x <= at.getMaxBlockX(); x++) {
			for (int z = at.getMinBlockZ(); z <= at.getMaxBlockZ(); z++) {
				int top = (int) land.at(x, z).height - 1 + (kind == 1 ? -6 : kind == 0 ? 6 : 0);
				for (int y = 0; y <= top; y++) {
					// The third kind is full of holes.
					chunk.setBlockState(pos.set(x, y, z), (kind == 2 && y < top - 2 && y % 4 != 0 ? Blocks.CAVE_AIR : Blocks.STONE).defaultBlockState(), 0);
				}
			}
		}

		// As in the game, where nobody has measured the ground at this point.
		RiverBeds.cut(chunk, random);
		int columns = 0;
		for (int x = at.getMinBlockX(); x <= at.getMaxBlockX(); x++) {
			for (int z = at.getMinBlockZ(); z <= at.getMaxBlockZ(); z++) {
				RiverMap.Water water = land.water(x, z);
				if (water == null || water.depth == 0) {
					continue;
				}

				columns++;
				for (int y = water.level; y > water.level - water.depth; y--) {
					BlockState state = chunk.getBlockState(pos.set(x, y, z));
					helper.assertTrue(state.is(Blocks.WATER) && state.getFluidState().isSource(), "no water at " + pos + ": " + state);
				}

				helper.assertTrue(!chunk.getBlockState(pos.set(x, water.level + 1, z)).is(BlockTags.BLOCKS_MOTION), "the river is under a roof at " + pos);
				helper.assertTrue(chunk.getBlockState(pos.set(x, water.level - water.depth, z)).is(BlockTags.BLOCKS_MOTION), "no bed at " + pos);
				for (Direction side : Direction.Plane.HORIZONTAL) {
					pos.set(x, water.level, z).move(side);
					if (pos.getX() >> 4 != at.x() || pos.getZ() >> 4 != at.z()) {
						continue;
					}

					RiverMap.Water beside = land.water(pos.getX(), pos.getZ());
					if (beside == null || beside.depth == 0) {
						helper.assertTrue(chunk.getBlockState(pos).is(BlockTags.BLOCKS_MOTION), "the river runs out at " + pos);
					} else {
						helper.assertTrue(!chunk.getBlockState(pos).isAir(), "nothing between two levels at " + pos);
					}
				}
			}
		}

		return columns;
	}
}
