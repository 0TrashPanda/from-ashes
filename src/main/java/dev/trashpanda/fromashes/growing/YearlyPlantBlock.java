package dev.trashpanda.fromashes.growing;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A herb or a low bush that comes back every year. */
public final class YearlyPlantBlock extends VegetationBlock implements YearlyPlant {
	private static final VoxelShape ASLEEP = Block.column(10.0, 0.0, 4.0);
	private final Rhythm rhythm;
	private final TagKey<Block> soil;
	private final VoxelShape grown;

	/** @param height in pixels, when it is grown */
	public YearlyPlantBlock(final Properties properties, final Rhythm rhythm, final TagKey<Block> soil, final double height) {
		super(properties);
		this.rhythm = rhythm;
		this.soil = soil;
		this.grown = Block.column(12.0, 0.0, height);
		this.registerDefaultState(this.stateDefinition.any().setValue(STAGE, Stage.RESTING));
	}

	@Override
	public Rhythm rhythm() {
		return this.rhythm;
	}

	@Override
	protected boolean mayPlaceOn(final BlockState state, final BlockGetter level, final BlockPos pos) {
		return state.is(this.soil);
	}

	@Override
	protected boolean isRandomlyTicking(final BlockState state) {
		return true;
	}

	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		this.turn(state, level, pos);
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		return hand == InteractionHand.MAIN_HAND ? this.pick(state, level, pos, player, hit) : InteractionResult.PASS;
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return state.getValue(STAGE) == Stage.RESTING ? ASLEEP : this.grown;
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(STAGE);
	}
}
