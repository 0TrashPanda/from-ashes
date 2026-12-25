package dev.trashpanda.fromashes.growing;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicateType;

/** For world generation: whether a plant can bear here. A biome can reach further than the climate of a tree. */
record ClimateSuitsPredicate(Block plant) implements BlockPredicate {
	static final MapCodec<ClimateSuitsPredicate> CODEC = BuiltInRegistries.BLOCK.byNameCodec().fieldOf("plant").xmap(ClimateSuitsPredicate::new, ClimateSuitsPredicate::plant);
	static final BlockPredicateType<ClimateSuitsPredicate> TYPE = () -> CODEC;

	@Override
	public BlockPredicateType<?> type() {
		return TYPE;
	}

	@Override
	public boolean test(final LevelAccessor level, final BlockPos pos) {
		return this.plant instanceof YearlyPlant yearly && yearly.rhythm().suits(YearlyPlant.yearAverage(pos));
	}
}
