package dev.trashpanda.fromashes.geology;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import org.jspecify.annotations.Nullable;

/**
 * Scatters loose rocks that match the ground below, so what lies around tells you where you are. Pieces of ore near a deposit are
 * how you find it.
 *
 * @param waterDistance 0 to ignore water, otherwise how close water has to be
 * @param rockDepth     0 to ignore what is below, otherwise how deep under the ground the rock may be
 * @param boulder       a block to place instead now and then. With {@link #ROCK} it is of the rock below
 */
public record LooseRocksFeature(int minCount, int maxCount, int spread, int minSlope, int waterDistance, int rockDepth, float boulderChance, Block boulder) implements Feature {
	public static final MapCodec<LooseRocksFeature> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		Codec.intRange(1, 32).fieldOf("min_count").forGetter(LooseRocksFeature::minCount),
		Codec.intRange(1, 32).fieldOf("max_count").forGetter(LooseRocksFeature::maxCount),
		Codec.intRange(0, 16).fieldOf("spread").forGetter(LooseRocksFeature::spread),
		Codec.intRange(0, 8).optionalFieldOf("min_slope", 0).forGetter(LooseRocksFeature::minSlope),
		Codec.intRange(0, 8).optionalFieldOf("water_distance", 0).forGetter(LooseRocksFeature::waterDistance),
		Codec.intRange(0, 8).optionalFieldOf("rock_depth", 0).forGetter(LooseRocksFeature::rockDepth),
		Codec.floatRange(0.0F, 1.0F).optionalFieldOf("boulder_chance", 0.0F).forGetter(LooseRocksFeature::boulderChance),
		BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("boulder", Blocks.AIR).forGetter(LooseRocksFeature::boulder)
	).apply(instance, LooseRocksFeature::new));

	/** What a boulder is made of. Limestone wears away before it is any use. */
	public static final EnumProperty<Rock> ROCK = EnumProperty.create("rock", Rock.class, Rock.SANDSTONE, Rock.GRANITE, Rock.BASALT);
	/** Rivers and glaciers carry flint far from where it formed, so nobody starts without a cutting edge. */
	private static final float FLINT_CHANCE = 0.12F;
	private static final float OBSIDIAN_CHANCE = 0.03F;
	private static final float ORE_CHANCE = 0.35F;
	private static final float QUARTZ_CHANCE = 0.05F;

	@Override
	public MapCodec<LooseRocksFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(final WorldGenLevel level, final ChunkGenerator generator, final RandomSource random, final BlockPos origin) {
		Geology geology = WorldGeology.of(level.getLevel());
		int wanted = this.minCount + random.nextInt(Math.max(1, this.maxCount - this.minCount + 1));
		int placed = 0;

		for (int attempt = 0; attempt < wanted * 4 && placed < wanted; attempt++) {
			int x = origin.getX() + random.nextInt(this.spread + 1) - random.nextInt(this.spread + 1);
			int z = origin.getZ() + random.nextInt(this.spread + 1) - random.nextInt(this.spread + 1);
			BlockPos pos = new BlockPos(x, height(level, x, z), z);
			if (!this.fits(level, pos)) {
				continue;
			}

			Geology.Column column = geology.column(x, z);
			boolean big = random.nextFloat() < this.boulderChance;
			BlockState state = big ? this.boulder(column.rock(pos.getY() - 1)) : choose(column, pos.getY() - 1, random).defaultBlockState();
			if (state == null) {
				continue;
			}

			if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
				state = state.setValue(HorizontalDirectionalBlock.FACING, Direction.from2DDataValue(random.nextInt(4)));
			}

			level.setBlock(pos, state, Block.UPDATE_CLIENTS);
			placed++;
		}

		return placed > 0;
	}

	/** A river brings boulders from elsewhere. Away from it, there are none where the rock is too soft. */
	private @Nullable BlockState boulder(final Rock rock) {
		BlockState state = this.boulder.defaultBlockState();
		if (!state.hasProperty(ROCK)) {
			return state;
		}

		if (ROCK.getPossibleValues().contains(rock)) {
			return state.setValue(ROCK, rock);
		}

		return this.waterDistance > 0 ? state : null;
	}

	private static Block choose(final Geology.Column column, final int y, final RandomSource random) {
		if (random.nextFloat() < FLINT_CHANCE) {
			return GeologyBlocks.loose(Mineral.FLINT);
		}

		Rock rock = column.rock(y);
		if (rock == Rock.BASALT) {
			if (random.nextFloat() < OBSIDIAN_CHANCE) {
				return GeologyBlocks.LOOSE_OBSIDIAN;
			}

			if (random.nextFloat() < ORE_CHANCE * column.field(Mineral.MALACHITE)) {
				return GeologyBlocks.loose(random.nextInt(4) == 0 ? Mineral.NATIVE_COPPER : Mineral.MALACHITE);
			}
		} else if (rock == Rock.GRANITE) {
			if (random.nextFloat() < ORE_CHANCE * column.field(Mineral.PYRITE)) {
				return GeologyBlocks.loose(Mineral.PYRITE);
			}

			if (random.nextFloat() < QUARTZ_CHANCE) {
				return GeologyBlocks.loose(Mineral.QUARTZ);
			}
		} else if (random.nextFloat() < ORE_CHANCE * column.field(Mineral.HEMATITE)) {
			return GeologyBlocks.loose(Mineral.HEMATITE);
		}

		return GeologyBlocks.loose(rock);
	}

	private boolean fits(final WorldGenLevel level, final BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		return level.getBlockState(pos).canBeReplaced()
			&& level.getFluidState(pos).isEmpty()
			&& below.is(GeologyBlocks.ROCKS_LIE_ON)
			&& below.isFaceSturdy(level, pos.below(), Direction.UP)
			&& slope(level, pos) >= this.minSlope
			&& (this.waterDistance == 0 || nearWater(level, pos, this.waterDistance))
			&& (this.rockDepth == 0 || overRock(level, pos, this.rockDepth));
	}

	private static int height(final WorldGenLevel level, final int x, final int z) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
	}

	private static int slope(final WorldGenLevel level, final BlockPos pos) {
		int min = pos.getY();
		int max = pos.getY();
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			int height = height(level, pos.getX() + direction.getStepX(), pos.getZ() + direction.getStepZ());
			min = Math.min(min, height);
			max = Math.max(max, height);
		}

		return max - min;
	}

	private static boolean overRock(final WorldGenLevel level, final BlockPos pos, final int depth) {
		for (int down = 1; down <= depth; down++) {
			if (level.getBlockState(pos.below(down)).is(GeologyBlocks.NATURAL_ROCK)) {
				return true;
			}
		}

		return false;
	}

	private static boolean nearWater(final WorldGenLevel level, final BlockPos pos, final int distance) {
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-distance, -2, -distance), pos.offset(distance, -1, distance))) {
			if (level.getFluidState(near).is(FluidTags.WATER)) {
				return true;
			}
		}

		return false;
	}
}
