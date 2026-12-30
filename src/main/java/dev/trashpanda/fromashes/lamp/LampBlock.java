package dev.trashpanda.fromashes.lamp;

import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.core.Ignitable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A bowl with a wick in it. How much fat is left shows in the bowl. */
public final class LampBlock extends BaseEntityBlock implements Ignitable {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	/** Lumps of fat, the one that is burning included. */
	public static final IntegerProperty FAT = IntegerProperty.create("fat", 0, LampBlockEntity.LUMPS);
	public static final BooleanProperty SHADED = BooleanProperty.create("shaded");
	/** There is raw fat in it. */
	public static final BooleanProperty SMOKY = BooleanProperty.create("smoky");
	private static final VoxelShape SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 5.0, 12.0);
	private static final double FLAME = 0.45;

	public LampBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(LIT, false).setValue(FAT, 0).setValue(SHADED, false).setValue(SMOKY, false));
	}

	@Override
	public boolean canIgnite(final BlockState state) {
		return !state.getValue(LIT);
	}

	@Override
	public @Nullable Component whyNot(final Level level, final BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.getValue(FAT) == 0) {
			return LampBlockEntity.message("empty");
		}

		return !state.getValue(SHADED) && level.isRainingAt(pos) ? LampBlockEntity.message("wet") : null;
	}

	@Override
	public void ignite(final ServerLevel level, final BlockPos pos, final BlockState state) {
		if (level.getBlockEntity(pos) instanceof LampBlockEntity lamp) {
			lamp.light(level);
		}
	}

	/** An empty hand looks at it, or pinches out the flame when you sneak. Everything but fat is left to the item, so fire tools work. */
	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (held.is(Lamps.PANES)) {
			if (level instanceof ServerLevel server) {
				shade(server, pos, state, player, held);
			}

			return InteractionResult.SUCCESS;
		}

		if (!(level.getBlockEntity(pos) instanceof LampBlockEntity lamp) || !held.is(Lamps.FUEL) && (!held.isEmpty() || hand != InteractionHand.MAIN_HAND)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			if (!held.isEmpty()) {
				lamp.fill(server, player, held);
			} else if (player.isSecondaryUseActive() && state.getValue(LIT)) {
				lamp.putOut(server);
				level.playSound(null, pos, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 1.0F);
			}

			player.sendOverlayMessage(lamp.describe());
		}

		return InteractionResult.SUCCESS;
	}

	private static void shade(final ServerLevel level, final BlockPos pos, final BlockState state, final Player player, final ItemStack panes) {
		if (!state.getValue(SHADED)) {
			if (panes.getCount() < Lamps.SIDES) {
				player.sendOverlayMessage(LampBlockEntity.message("few_panes"));
				return;
			}

			panes.consume(Lamps.SIDES, player);
			level.setBlock(pos, state.setValue(SHADED, true), Block.UPDATE_ALL);
			BlockNoises.place(level, pos, Blocks.AMETHYST_CLUSTER, 0.8F, 1.3F);
		}

		player.sendOverlayMessage(LampBlockEntity.message("shaded"));
	}

	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		if (!state.getValue(LIT)) {
			return;
		}

		double x = pos.getX() + 0.5;
		double y = pos.getY() + FLAME;
		double z = pos.getZ() + 0.5;
		level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0.0, 0.0, 0.0);
		boolean smoky = state.getValue(SMOKY);
		if (smoky && random.nextInt(2) == 0) {
			level.addParticle(ParticleTypes.LARGE_SMOKE, x, y + 0.1, z, 0.0, 0.01, 0.0);
		}

		if (smoky || random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0, 0.0, 0.0);
		}

		if (random.nextInt(6) == 0) {
			level.playLocalSound(x, y, z, SoundEvents.CANDLE_AMBIENT, SoundSource.BLOCKS, 1.0F + random.nextFloat(), 0.3F + 0.7F * random.nextFloat(), false);
		}
	}

	@Override
	public BlockState getStateForPlacement(final BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FAT, LampBlockEntity.lumps(context.getItemInHand().getOrDefault(Lamps.LEFT, 0)))
			.setValue(SHADED, context.getItemInHand().getOrDefault(Lamps.SHADE, false)).setValue(SMOKY, context.getItemInHand().getOrDefault(Lamps.SMOKES, 0) > 0);
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return canSupportCenter(level, pos.below(), Direction.UP);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
			: super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new LampBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
		return level.isClientSide() || !state.getValue(LIT) ? null : createTickerHelper(type, Lamps.LAMP_ENTITY, LampBlockEntity::tick);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT, FAT, SHADED, SMOKY);
	}
}
