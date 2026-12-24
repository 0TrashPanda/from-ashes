package dev.trashpanda.fromashes.geology;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Rock with a mineral you can see in it. How much you see is how much there is, see {@link Composition}, so you can follow it to the rich part. */
public class MineralRockBlock extends Block {
	/** Each is a composition of its own. */
	public static final IntegerProperty AMOUNT = IntegerProperty.create("amount", 1, 4);
	/** The lowest concentration in the ground that becomes each amount. */
	private static final float[] FROM = {Geology.VISIBLE, 0.2F, 0.4F, 0.62F};

	public MineralRockBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(AMOUNT, 3));
	}

	/** For world generation. Once the block is there, only the block counts. */
	public BlockState withConcentration(final float concentration) {
		int amount = 1;
		while (amount < FROM.length && concentration >= FROM[amount]) {
			amount++;
		}

		return this.defaultBlockState().setValue(AMOUNT, amount);
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AMOUNT);
	}
}
