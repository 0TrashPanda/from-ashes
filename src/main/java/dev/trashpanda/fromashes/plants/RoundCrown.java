package dev.trashpanda.fromashes.plants;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;

import java.util.Optional;

/**
 * A crown that is round and a little lopsided, with hollows at its edge, and not the same on any two trees. Vanilla's are boxes.
 * Leaves are placed from the wood outwards, each next to one that is there already, so none hangs loose and none decays.
 */
final class RoundCrown extends FoliagePlacer {
	static final MapCodec<RoundCrown> CODEC = RecordCodecBuilder.mapCodec(instance -> foliagePlacerParts(instance).and(instance.group(
		Codec.intRange(1, 16).fieldOf("height").forGetter(crown -> crown.height),
		Codec.floatRange(0.0F, 1.0F).fieldOf("widest").forGetter(crown -> crown.widest),
		Codec.floatRange(0.0F, 1.0F).optionalFieldOf("uneven", 0.2F).forGetter(crown -> crown.uneven),
		Codec.intRange(0, 16).optionalFieldOf("hollows", 3).forGetter(crown -> crown.hollows),
		Codec.intRange(0, 16).optionalFieldOf("side_radius").forGetter(crown -> crown.sideRadius)
	)).apply(instance, RoundCrown::new));
	static final FoliagePlacerType<RoundCrown> TYPE = new FoliagePlacerType<>(CODEC);
	private static final Direction[] SIDES = Direction.values();
	/** How much smaller the lowest and the highest layer are. */
	private static final float ROUNDING = 0.85F;
	private static final float HOLLOW = 1.3F;
	private static final float STRAY_TWIGS = 0.12F;

	private final int height;
	private final float widest;
	private final float uneven;
	private final int hollows;
	private final Optional<Integer> sideRadius;

	/**
	 * @param offset     of the top layer above the trunk
	 * @param widest     where the crown is widest, from 0 at the bottom to 1 at the top
	 * @param uneven     how much further it reaches to one side than to another
	 * @param hollows    how many bites are missing from its edge, at most
	 * @param sideRadius of the crowns on the boughs of a tree with a trunk of two by two
	 */
	private RoundCrown(final IntProvider radius, final IntProvider offset, final int height, final float widest, final float uneven, final int hollows, final Optional<Integer> sideRadius) {
		super(radius, offset);
		this.height = height;
		this.widest = widest;
		this.uneven = uneven;
		this.hollows = hollows;
		this.sideRadius = sideRadius;
	}

	@Override
	protected FoliagePlacerType<?> type() {
		return TYPE;
	}

	@Override
	protected void createFoliage(final WorldGenLevel level, final FoliageSetter setter, final RandomSource random, final TreeFeature tree, final int treeHeight, final FoliageAttachment attachment, final int foliageHeight, final int leafRadius, final int offset) {
		boolean thick = attachment.doubleTrunk();
		float radius = Math.max(1, (thick ? leafRadius : this.sideRadius.orElse(leafRadius)) + attachment.radiusOffsetXZ()) + 0.4F;
		int layers = Math.max(1, this.height + attachment.foliageHeightOffset());
		Shape shape = new Shape(random, radius, layers, thick ? 0.5F : 0.0F);
		this.grow(level, setter, random, tree, attachment, shape, offset);
	}

	/** Which places belong to the crown, counted from its lowest layer. */
	private final class Shape {
		private final int reach;
		private final int width;
		private final int layers;
		private final boolean[] leaves;

		private Shape(final RandomSource random, final float radius, final int layers, final float middle) {
			float uneven = RoundCrown.this.uneven;
			this.reach = Mth.ceil(radius * (1.0F + uneven)) + 1;
			this.width = 2 * this.reach + 2;
			this.layers = layers;
			this.leaves = new boolean[this.width * this.width * layers];
			float leans = random.nextFloat() * Mth.TWO_PI;
			float bulges = random.nextFloat() * Mth.TWO_PI;
			float twists = random.nextFloat() * Mth.TWO_PI;
			for (int layer = 0; layer < layers; layer++) {
				float at = layers == 1 ? RoundCrown.this.widest : layer / (float) (layers - 1);
				float away = at > RoundCrown.this.widest ? (at - RoundCrown.this.widest) / (1.0F - RoundCrown.this.widest) : RoundCrown.this.widest == 0.0F ? 0.0F : (RoundCrown.this.widest - at) / RoundCrown.this.widest;
				float round = radius * Mth.sqrt(1.0F - ROUNDING * away * away);
				for (int x = -this.reach; x <= this.reach + 1; x++) {
					for (int z = -this.reach; z <= this.reach + 1; z++) {
						float dx = x - middle;
						float dz = z - middle;
						float distance = Mth.sqrt(dx * dx + dz * dz);
						if (distance > radius * (1.0F + uneven) + 1.0F) {
							continue;
						}

						float angle = (float) Math.atan2(dz, dx);
						float edge = round * (1.0F + uneven * (0.6F * Mth.cos(angle - leans) + 0.4F * Mth.cos(3.0F * angle - bulges + 0.9F * layer) * Mth.cos(layer * 0.8F + twists))) + middle;
						this.leaves[this.index(x, layer, z)] = distance <= edge || distance <= edge + 0.8F && random.nextFloat() < STRAY_TWIGS;
					}
				}
			}

			for (int hollow = random.nextInt(RoundCrown.this.hollows + 1); hollow > 0; hollow--) {
				float angle = random.nextFloat() * Mth.TWO_PI;
				float out = radius * (0.85F + 0.3F * random.nextFloat());
				this.bite(middle + Mth.cos(angle) * out, random.nextFloat() * layers, middle + Mth.sin(angle) * out);
			}
		}

		private int index(final int x, final int layer, final int z) {
			return (layer * this.width + x + this.reach) * this.width + z + this.reach;
		}

		private boolean has(final int x, final int layer, final int z) {
			return layer >= 0 && layer < this.layers && x >= -this.reach && x <= this.reach + 1 && z >= -this.reach && z <= this.reach + 1 && this.leaves[this.index(x, layer, z)];
		}

		private void bite(final float x, final float y, final float z) {
			for (int bx = Math.max(-this.reach, Mth.floor(x - 1)); bx <= Math.min(this.reach + 1, Mth.ceil(x + 1)); bx++) {
				for (int bz = Math.max(-this.reach, Mth.floor(z - 1)); bz <= Math.min(this.reach + 1, Mth.ceil(z + 1)); bz++) {
					for (int layer = Math.max(0, Mth.floor(y - 1)); layer <= Math.min(this.layers - 1, Mth.ceil(y + 1)); layer++) {
						if (Mth.square(bx - x) + Mth.square(bz - z) + Mth.square(layer - y) < HOLLOW * HOLLOW) {
							this.leaves[this.index(bx, layer, bz)] = false;
						}
					}
				}
			}
		}
	}

	private void grow(final WorldGenLevel level, final FoliageSetter setter, final RandomSource random, final TreeFeature tree, final FoliageAttachment attachment, final Shape shape, final int offset) {
		int lowest = offset - shape.layers + 1;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		// Three numbers for each place that others can grow from.
		int[] grown = new int[3 * (shape.leaves.length + 4 * (shape.layers + 2))];
		int end = 0;
		for (int x = 0; x < attachment.sizeX(); x++) {
			for (int z = 0; z < attachment.sizeZ(); z++) {
				for (int y = 0; y >= lowest - 1; y--) {
					boolean wood = level.isStateAtPosition(pos.setWithOffset(attachment.pos(), x, y, z), state -> state.is(BlockTags.LOGS));
					if (wood) {
						grown[end++] = x;
						grown[end++] = y - lowest;
						grown[end++] = z;
					} else if (y < 0) {
						break;
					}
				}
			}
		}

		int next = 0;
		for (int distance = 1; distance < LeavesBlock.DECAY_DISTANCE && next < end; distance++) {
			for (int last = end; next < last; next += 3) {
				for (Direction side : SIDES) {
					int x = grown[next] + side.getStepX();
					int layer = grown[next + 1] + side.getStepY();
					int z = grown[next + 2] + side.getStepZ();
					if (!shape.has(x, layer, z)) {
						continue;
					}

					shape.leaves[shape.index(x, layer, z)] = false;
					if (tryPlaceLeaf(level, setter, random, tree, pos.setWithOffset(attachment.pos(), x, layer + lowest, z))) {
						grown[end++] = x;
						grown[end++] = layer;
						grown[end++] = z;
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
