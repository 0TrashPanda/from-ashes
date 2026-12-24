package dev.trashpanda.fromashes.geology;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Rock with a mineral in four amounts, from before every rock had a block of its own. It only lies in worlds that were made then. It looks like the rock
 * that lies there in a new world, and is mined like it.
 */
public class MineralRockBlock extends Block {
	public static final IntegerProperty AMOUNT = IntegerProperty.create("amount", 1, 4);
	/** The average concentration in the ground that became each amount. */
	private static final float[] CONCENTRATION = {0.12F, 0.3F, 0.49F, 0.7F};

	private final Mineral mineral;

	public MineralRockBlock(final Properties properties, final Mineral mineral) {
		super(properties);
		this.mineral = mineral;
		this.registerDefaultState(this.stateDefinition.any().setValue(AMOUNT, 3));
	}

	public RockVariety variety(final int amount) {
		return Geology.variety(this.mineral, CONCENTRATION[amount - 1]);
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AMOUNT);
	}
}
