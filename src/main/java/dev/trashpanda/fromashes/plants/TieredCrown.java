package dev.trashpanda.fromashes.plants;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;

/** The cone of a spruce: whorls of boughs, wide at the bottom and short at the top, with air between them. The lower ones hang a little. */
final class TieredCrown extends FoliagePlacer {
	static final MapCodec<TieredCrown> CODEC = RecordCodecBuilder.mapCodec(instance -> foliagePlacerParts(instance).and(instance.group(
		Codec.floatRange(0.0F, 1.0F).fieldOf("bare").forGetter(crown -> crown.bare),
		Codec.floatRange(0.0F, 1.0F).optionalFieldOf("hangs", 0.6F).forGetter(crown -> crown.hangs)
	)).apply(instance, TieredCrown::new));
	static final FoliagePlacerType<TieredCrown> TYPE = new FoliagePlacerType<>(CODEC);
	private static final int LONGEST = 5;
	/** The highest whorl. */
	private static final float NARROWEST = 1.1F;
	private static final float BETWEEN = 0.72F;

	private final float bare;
	private final float hangs;

	/**
	 * @param radius of the lowest whorl
	 * @param bare   the share of the trunk below it
	 * @param hangs  how many of its lower boughs have their ends a block lower
	 */
	private TieredCrown(final IntProvider radius, final IntProvider offset, final float bare, final float hangs) {
		super(radius, offset);
		this.bare = bare;
		this.hangs = hangs;
	}

	@Override
	protected FoliagePlacerType<?> type() {
		return TYPE;
	}

	@Override
	protected void createFoliage(final WorldGenLevel level, final FoliageSetter setter, final RandomSource random, final TreeFeature tree, final int treeHeight, final FoliageAttachment attachment, final int foliageHeight, final int leafRadius, final int offset) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		float middle = attachment.doubleTrunk() ? 0.5F : 0.0F;
		int layers = treeHeight - Math.max(1, Math.round(this.bare * treeHeight));
		for (int up = 0; up <= offset; up++) {
			for (int x = 0; x < attachment.sizeX(); x++) {
				for (int z = 0; z < attachment.sizeZ(); z++) {
					tryPlaceLeaf(level, setter, random, tree, pos.setWithOffset(attachment.pos(), x, up, z));
				}
			}
		}

		float widest = Math.min(LONGEST, leafRadius + 0.3F);
		int beat = random.nextInt(2);
		for (int down = 1; down <= layers; down++) {
			float share = down / (float) layers;
			boolean whorl = (down + beat) % 2 == 0;
			// Between two whorls only the wood is hidden.
			float radius = middle + Mth.lerp(share, NARROWEST, widest) * (whorl ? 1.0F : BETWEEN);
			float turn = random.nextFloat() * Mth.TWO_PI;
			int reach = Mth.ceil(radius);
			for (int x = -reach; x <= reach + attachment.sizeX() - 1; x++) {
				for (int z = -reach; z <= reach + attachment.sizeZ() - 1; z++) {
					float dx = x - middle;
					float dz = z - middle;
					float distance = Mth.sqrt(dx * dx + dz * dz);
					float edge = radius * (1.0F + 0.12F * Mth.cos(5.0F * ((float) Math.atan2(dz, dx) - turn)));
					int steps = Math.max(Math.max(-x, x - attachment.sizeX() + 1), 0) + Math.max(Math.max(-z, z - attachment.sizeZ() + 1), 0);
					if (distance > edge || steps >= LeavesBlock.DECAY_DISTANCE || !tryPlaceLeaf(level, setter, random, tree, pos.setWithOffset(attachment.pos(), x, -down, z))) {
						continue;
					}

					if (whorl && share > 0.35F && down < layers && distance > edge - 1.0F && steps < LeavesBlock.DECAY_DISTANCE - 1 && random.nextFloat() < this.hangs) {
						tryPlaceLeaf(level, setter, random, tree, pos.setWithOffset(attachment.pos(), x, -down - 1, z));
					}
				}
			}
		}
	}

	@Override
	public int foliageHeight(final RandomSource random, final int treeHeight, final TreeFeature tree) {
		return 0;
	}

	@Override
	protected boolean shouldSkipLocation(final RandomSource random, final int dx, final int y, final int dz, final int currentRadius, final boolean doubleTrunk) {
		return false;
	}
}
