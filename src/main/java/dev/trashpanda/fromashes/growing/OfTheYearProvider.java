package dev.trashpanda.fromashes.growing;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/** For world generation: the plant as it is at this time of the year, so that new ground does not start in winter sleep. */
record OfTheYearProvider(BlockState state) implements BlockStateProvider {
	static final MapCodec<OfTheYearProvider> CODEC = BlockState.CODEC.fieldOf("state").xmap(OfTheYearProvider::new, OfTheYearProvider::state);

	@Override
	public MapCodec<OfTheYearProvider> codec() {
		return CODEC;
	}

	@Override
	public BlockState getState(final LevelAccessor accessor, final RandomSource random, final BlockPos pos) {
		Level level = accessor instanceof WorldGenLevel generating ? generating.getLevel() : null;
		// A tree that a player planted grows up in a level that is there already. That one has to wait for its first blossom.
		if (level == null || accessor instanceof Level || !(this.state.getBlock() instanceof YearlyPlant plant)) {
			return this.state;
		}

		// A biome can reach further than the climate of a plant. No herb grows wild where it would never bear.
		return plant instanceof YearlyPlantBlock && !plant.rhythm().suits(YearlyPlant.yearAverage(pos)) ? Blocks.AIR.defaultBlockState()
			: plant.turned(this.state, level, level.getOverworldClockTime(), pos);
	}
}
