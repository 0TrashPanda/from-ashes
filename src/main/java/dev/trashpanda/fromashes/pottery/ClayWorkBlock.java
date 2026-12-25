package dev.trashpanda.fromashes.pottery;

import dev.trashpanda.fromashes.core.BlockNoises;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Clay on the ground that grows coil by coil. How much you use decides what it becomes. */
public final class ClayWorkBlock extends Block {
	public static final IntegerProperty CLAY = IntegerProperty.create("clay", 1, Shape.MOST_CLAY);
	/** With grit, dust or crushed mineral kneaded into it. */
	public static final BooleanProperty TEMPERED = BooleanProperty.create("tempered");

	public ClayWorkBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(CLAY, 1).setValue(TEMPERED, false));
	}

	/** Lays the first piece on the ground. */
	static InteractionResult begin(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		ItemStack held = player.getItemInHand(hand);
		BlockPos pos = hit.getBlockPos().above();
		if (!held.is(Items.CLAY_BALL) || player.isSpectator() || hit.getDirection() != Direction.UP || !level.getBlockState(pos).canBeReplaced()
			|| !level.getFluidState(pos).isEmpty() || !level.getBlockState(hit.getBlockPos()).isFaceSturdy(level, hit.getBlockPos(), Direction.UP)
			|| !level.mayInteract(player, pos)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			held.consume(1, player);
			show(server, pos, player, Pottery.CLAY_WORK.defaultBlockState());
		}

		return InteractionResult.SUCCESS;
	}

	private static void show(final ServerLevel level, final BlockPos pos, final Player player, final BlockState state) {
		level.setBlock(pos, state, Block.UPDATE_ALL);
		BlockNoises.place(level, pos, Blocks.MUD, 0.4F, 0.7F + 0.05F * state.getValue(CLAY));
		int clay = state.getValue(CLAY);
		Shape now = Shape.of(clay);
		Shape next = Shape.after(clay);
		player.sendOverlayMessage(now != null ? Component.translatable("message.from-ashes.pottery.enough", now.displayName())
			: Component.translatable("message.from-ashes.pottery.more", next.clay() - clay, next.displayName()));
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (held.is(Pottery.TEMPER)) {
			if (level instanceof ServerLevel server) {
				if (!state.getValue(TEMPERED)) {
					server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(held.copyWithCount(1))),
						pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 8, 0.15, 0.1, 0.15, 0.02);
					held.consume(1, player);
					server.setBlock(pos, state.setValue(TEMPERED, true), Block.UPDATE_ALL);
					BlockNoises.place(server, pos, Blocks.SAND, 0.5F, 0.9F);
				}

				player.sendOverlayMessage(Component.translatable("message.from-ashes.pottery.tempered"));
			}

			return InteractionResult.SUCCESS;
		}

		if (!held.is(Items.CLAY_BALL) || state.getValue(CLAY) == Shape.MOST_CLAY) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}

		if (level instanceof ServerLevel server) {
			held.consume(1, player);
			show(server, pos, player, state.setValue(CLAY, state.getValue(CLAY) + 1));
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (!player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			int clay = state.getValue(CLAY);
			Shape shape = Shape.of(clay);
			if (shape == null) {
				Shape next = Shape.after(clay);
				player.sendOverlayMessage(Component.translatable("message.from-ashes.pottery.more", next.clay() - clay, next.displayName()));
			} else {
				server.setBlock(pos, Pottery.UNFIRED.defaultBlockState().setValue(UnfiredBlock.SHAPE, shape).setValue(TEMPERED, state.getValue(TEMPERED)), Block.UPDATE_ALL);
				BlockNoises.place(server, pos, Blocks.MUD, 0.5F, 1.1F);
				player.sendOverlayMessage(Component.translatable("message.from-ashes.pottery.smoothed"));
			}
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		if (direction == Direction.DOWN && !state.canSurvive(level, pos)) {
			ticks.scheduleTick(pos, this, 1);
		}

		return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (!state.canSurvive(level, pos)) {
			level.destroyBlock(pos, true);
		}
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return Block.box(3.0, 0.0, 3.0, 13.0, 1.0 + 1.25 * state.getValue(CLAY), 13.0);
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CLAY, TEMPERED);
	}
}
