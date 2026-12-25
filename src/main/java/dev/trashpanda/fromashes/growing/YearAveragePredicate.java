package dev.trashpanda.fromashes.growing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicateType;

/**
 * For world generation: how warm a year is on average. For plants that do not know their own climate, such as those of vanilla.
 *
 * @param coldest in degrees Celsius, as is {@code hottest}
 */
record YearAveragePredicate(float coldest, float hottest) implements BlockPredicate {
	static final MapCodec<YearAveragePredicate> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		Codec.FLOAT.optionalFieldOf("coldest", -100.0F).forGetter(YearAveragePredicate::coldest),
		Codec.FLOAT.optionalFieldOf("hottest", 100.0F).forGetter(YearAveragePredicate::hottest)
	).apply(instance, YearAveragePredicate::new));
	static final BlockPredicateType<YearAveragePredicate> TYPE = () -> CODEC;

	@Override
	public BlockPredicateType<?> type() {
		return TYPE;
	}

	@Override
	public boolean test(final LevelAccessor level, final BlockPos pos) {
		float average = YearlyPlant.yearAverage(pos);
		return average >= this.coldest && average <= this.hottest;
	}
}
