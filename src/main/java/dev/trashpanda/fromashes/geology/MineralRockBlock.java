package dev.trashpanda.fromashes.geology;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Rock with a mineral you can see in it. How much you see tells how much there is, so you can follow it to the rich part. */
public class MineralRockBlock extends GroundRockBlock {
	/** Only the look. What you get depends on the exact concentration. */
	public static final IntegerProperty AMOUNT = IntegerProperty.create("amount", 1, 4);
	/** The lowest concentration that looks like each amount. */
	private static final float[] FROM = {Geology.VISIBLE, 0.2F, 0.4F, 0.62F};

	private final Mineral mineral;

	public MineralRockBlock(final Properties properties, final Mineral mineral) {
		super(properties, mineral.host());
		this.mineral = mineral;
		this.registerDefaultState(this.stateDefinition.any().setValue(AMOUNT, 3));
	}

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

	/** Never less than it looks like, which also makes blocks right that were placed by hand. */
	@Override
	protected float concentration(final BlockState state, final Geology.Column column, final Mineral mineral, final int y) {
		float real = super.concentration(state, column, mineral, y);
		return mineral == this.mineral ? Math.max(real, FROM[state.getValue(AMOUNT) - 1]) : real;
	}
}
