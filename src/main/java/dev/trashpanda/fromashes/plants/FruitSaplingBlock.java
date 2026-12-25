package dev.trashpanda.fromashes.plants;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** A fruit tree takes a whole warm season to grow up. For half of it this is a sapling, for the other half a young tree. */
public final class FruitSaplingBlock extends SaplingBlock {
	/** In steps, so that neighbours do not differ by weeks. */
	private static final IntegerProperty AGE = BlockStateProperties.AGE_5;
	private static final int OLDEST = 5;
	/** A block gets a random tick about every 68 seconds. Six of these steps are six days. */
	private static final int STEP_ONE_IN = 18;

	private final TagKey<Block> soil;

	public FruitSaplingBlock(final Properties properties, final TreeGrower grower, final TagKey<Block> soil) {
		super(grower, properties);
		this.soil = soil;
		this.registerDefaultState(this.defaultBlockState().setValue(AGE, 0));
	}

	@Override
	protected boolean mayPlaceOn(final BlockState state, final BlockGetter level, final BlockPos pos) {
		return state.is(this.soil);
	}

	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (level.getMaxLocalRawBrightness(pos.above()) >= BRIGHTNESS_FOR_SAPLING_GROWTH && random.nextInt(STEP_ONE_IN) == 0) {
			this.advanceTree(level, pos, state, random);
		}
	}

	@Override
	public void advanceTree(final ServerLevel level, final BlockPos pos, final BlockState state, final RandomSource random) {
		int age = state.getValue(AGE);
		if (age < OLDEST) {
			level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
		} else {
			this.treeGrower.growTree(level, level.getChunkSource().getGenerator(), pos, state, random);
		}
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(AGE);
	}
}
