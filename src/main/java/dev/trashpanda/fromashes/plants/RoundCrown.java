package dev.trashpanda.fromashes.plants;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;

/** The crown of an orchard tree or a bush: round, with a ragged edge. Vanilla's are square, and the same on every oak. */
final class RoundCrown extends FoliagePlacer {
	static final MapCodec<RoundCrown> CODEC = RecordCodecBuilder.mapCodec(instance -> foliagePlacerParts(instance).and(instance.group(
		Codec.intRange(1, 16).fieldOf("height").forGetter(crown -> crown.height),
		Codec.floatRange(0.0F, 1.0F).fieldOf("widest").forGetter(crown -> crown.widest)
	)).apply(instance, RoundCrown::new));
	static final FoliagePlacerType<RoundCrown> TYPE = new FoliagePlacerType<>(CODEC);
	private static final float GAPS = 0.2F;
	/** How much smaller the lowest and the highest layer are. */
	private static final float ROUNDING = 0.75F;

	private final int height;
	private final float widest;

	/**
	 * @param offset of the top layer above the trunk
	 * @param widest where the crown is widest, from 0 at the bottom to 1 at the top
	 */
	private RoundCrown(final IntProvider radius, final IntProvider offset, final int height, final float widest) {
		super(radius, offset);
		this.height = height;
		this.widest = widest;
	}

	@Override
	protected FoliagePlacerType<?> type() {
		return TYPE;
	}

	@Override
	protected void createFoliage(final WorldGenLevel level, final FoliageSetter setter, final RandomSource random, final TreeFeature tree, final int treeHeight, final FoliageAttachment attachment, final int foliageHeight, final int leafRadius, final int offset) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int layer = 0; layer < this.height; layer++) {
			float at = this.height == 1 ? this.widest : 1.0F - layer / (float) (this.height - 1);
			float away = at > this.widest ? (at - this.widest) / (1.0F - this.widest) : this.widest == 0.0F ? 0.0F : (this.widest - at) / this.widest;
			float radius = (leafRadius + 0.4F) * Mth.sqrt(1.0F - ROUNDING * away * away);
			int reach = Mth.floor(radius);
			boolean[][] placed = new boolean[2 * reach + 1][2 * reach + 1];
			// From the middle outwards, because a leaf needs one further in that holds it. Without that it would decay.
			for (int out = 0; out <= 2 * reach; out++) {
				for (int x = -reach; x <= reach; x++) {
					for (int z = -reach; z <= reach; z++) {
						float distance = Mth.sqrt(x * x + z * z);
						if (Math.abs(x) + Math.abs(z) != out || distance > radius || distance >= radius - 0.9F && random.nextFloat() < GAPS) {
							continue;
						}

						boolean held = out == 0 || x != 0 && placed[x - Integer.signum(x) + reach][z + reach] || z != 0 && placed[x + reach][z - Integer.signum(z) + reach];
						if (held) {
							placed[x + reach][z + reach] = true;
							tryPlaceLeaf(level, setter, random, tree, pos.setWithOffset(attachment.pos(), x, offset - layer, z));
						}
					}
				}
			}
		}
	}

	@Override
	public int foliageHeight(final RandomSource random, final int treeHeight, final TreeFeature tree) {
		return this.height;
	}

	@Override
	protected boolean shouldSkipLocation(final RandomSource random, final int dx, final int y, final int dz, final int currentRadius, final boolean doubleTrunk) {
		return false;
	}
}
