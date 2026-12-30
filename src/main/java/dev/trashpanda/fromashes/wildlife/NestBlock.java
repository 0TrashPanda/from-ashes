package dev.trashpanda.fromashes.wildlife;

import dev.trashpanda.fromashes.core.HandPicked;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Eggs hatch in it as long as something keeps them warm: a mother, or a fire next to it. */
public final class NestBlock extends BaseEntityBlock {
	public static final int MOST = 4;
	public static final IntegerProperty EGGS = IntegerProperty.create("eggs", 0, MOST);
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 4, 14);
	/** Out of so many random ticks, an empty nest falls apart in one. */
	private static final int ROTS = 12;

	public NestBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(EGGS, 0));
	}

	static boolean hasEggs(final BlockState state) {
		return state.is(Wildlife.NEST) && state.getValue(EGGS) > 0;
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		EntityType<?> bird = Wildlife.birdOf(held);
		if (bird == null || state.getValue(EGGS) >= MOST || !(level.getBlockEntity(pos) instanceof NestBlockEntity nest) || state.getValue(EGGS) > 0 && nest.bird() != bird) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}

		if (level instanceof ServerLevel server) {
			held.consume(1, player);
			server.setBlock(pos, state.setValue(EGGS, state.getValue(EGGS) + 1), Block.UPDATE_ALL);
			nest.laid(server, bird);
			server.playSound(null, pos, SoundEvents.CHICKEN_EGG, SoundSource.BLOCKS, 0.4F, 1.4F);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (state.getValue(EGGS) == 0 || !(level.getBlockEntity(pos) instanceof NestBlockEntity nest)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			server.setBlock(pos, state.setValue(EGGS, state.getValue(EGGS) - 1), Block.UPDATE_ALL);
			HandPicked.drop(server, pos, Wildlife.eggOf(nest.bird()), player, hit.getLocation());
			server.playSound(null, pos, SoundEvents.CHICKEN_EGG, SoundSource.BLOCKS, 0.4F, 1.1F);
			Wildlife.ROBBED.invoker().onRobbed(server, pos, nest.bird(), player);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (state.getValue(EGGS) > 0 && level.getBlockEntity(pos) instanceof NestBlockEntity nest) {
			nest.brood(level, state);
		} else if (random.nextInt(ROTS) == 0) {
			level.removeBlock(pos, false);
		}
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new NestBlockEntity(pos, state);
	}

	@Override
	protected RenderShape getRenderShape(final BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(EGGS);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return state.canSurvive(level, pos) ? super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random) : Blocks.AIR.defaultBlockState();
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		return below.is(BlockTags.LEAVES) || below.isFaceSturdy(level, pos.below(), Direction.UP);
	}
}
