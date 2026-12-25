package dev.trashpanda.fromashes.plants;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.growing.Foliage;
import dev.trashpanda.fromashes.growing.YearlyPlant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.util.List;
import java.util.stream.Stream;

/**
 * One tree of a forest, out of several kinds. A kind stands in groups: here many beeches, further on hardly any. Where one cannot
 * grow, such as an alder far from water, another takes its place, so a forest is as dense as it was.
 *
 * @param rest what stands wherever none of the trees does
 */
record MixedTrees(List<Kind> trees, Holder<PlacedFeature> rest) implements Feature {
	static final MapCodec<MixedTrees> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		Kind.CODEC.listOf().fieldOf("trees").forGetter(MixedTrees::trees),
		PlacedFeature.CODEC.fieldOf("rest").forGetter(MixedTrees::rest)
	).apply(instance, MixedTrees::new));
	/** How many times as wide as a tree a group is. */
	private static final int GROUP = 4;
	/** Where one climate goes over into the next, both stand together. In degrees to each side. */
	private static final float BETWEEN = 1.0F;

	/**
	 * @param share   how many of all trees are of this kind, from 0 to 1. With 1 it stands everywhere and not in groups
	 * @param coldest and {@code hottest}: the average of the year where it still grows
	 */
	record Kind(Holder<PlacedFeature> tree, float share, float coldest, float hottest) {
		private static final Codec<Kind> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			PlacedFeature.CODEC.fieldOf("tree").forGetter(Kind::tree),
			Codec.floatRange(0.0F, 1.0F).fieldOf("share").forGetter(Kind::share),
			Codec.FLOAT.fieldOf("coldest").forGetter(Kind::coldest),
			Codec.FLOAT.fieldOf("hottest").forGetter(Kind::hottest)
		).apply(instance, Kind::new));

		private boolean isHere(final RandomSource random, final BlockPos pos, final float yearAverage) {
			float average = yearAverage + BETWEEN * (2.0F * random.nextFloat() - 1.0F);
			if (average < this.coldest || average > this.hottest) {
				return false;
			}

			if (this.share >= 1.0F) {
				return true;
			}

			// Each kind has its groups in other places, and the same ones in every forest.
			int elsewhere = this.tree.unwrapKey().map(key -> key.identifier().toString().hashCode() % 100_000).orElse(0);
			float group = Foliage.patch(Math.floorDiv(pos.getX(), GROUP) + elsewhere, Math.floorDiv(pos.getZ(), GROUP) - elsewhere);
			return random.nextFloat() < 2.0F * this.share * Math.clamp((group - 0.3F) / 0.4F, 0.0F, 1.0F);
		}
	}

	@Override
	public MapCodec<MixedTrees> codec() {
		return CODEC;
	}

	@Override
	public boolean place(final WorldGenLevel level, final ChunkGenerator generator, final RandomSource random, final BlockPos pos) {
		float yearAverage = YearlyPlant.yearAverage(pos);
		for (Kind kind : this.trees) {
			if (kind.isHere(random, pos, yearAverage) && kind.tree.value().place(level, generator, random, pos)) {
				return true;
			}
		}

		return this.rest.value().place(level, generator, random, pos);
	}

	@Override
	public Stream<Holder<Feature>> getSubFeatures() {
		return Stream.concat(this.trees.stream().map(Kind::tree), Stream.of(this.rest)).flatMap(tree -> tree.value().getFeatures());
	}
}
