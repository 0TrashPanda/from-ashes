package dev.trashpanda.fromashes.kiln;

import dev.trashpanda.fromashes.core.Hints;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Clay walls around a fire, open at the top. The charge stands on a grate above the fuel. */
public final class KilnBlock extends BaseEntityBlock implements Ignitable {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final BooleanProperty FUELED = BooleanProperty.create("fueled");
	private static final VoxelShape SHAPE = Shapes.join(Block.box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0), Block.box(3.0, 11.5, 3.0, 13.0, 16.0, 13.0), BooleanOp.ONLY_FIRST);

	public KilnBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(FUELED, false));
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (held.isEmpty()) {
			return hand == InteractionHand.MAIN_HAND ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
		}

		boolean fuel = held.is(Kilns.WOOD) || held.is(Kilns.CHARCOAL);
		if (!(level.getBlockEntity(pos) instanceof KilnBlockEntity kiln)) {
			return InteractionResult.PASS;
		}

		if (!fuel && Kilns.firing(held) == null) {
			if (hand == InteractionHand.MAIN_HAND && !(held.getItem() instanceof BlowpipeItem)) {
				Hints.sayUnfit(player, held, "kiln.unfit");
			}

			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			if (fuel) {
				kiln.feed(server, player, held);
			} else {
				kiln.put(server, player, held);
			}
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof KilnBlockEntity kiln)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			kiln.take(server, player);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean canIgnite(final BlockState state) {
		return !state.getValue(LIT);
	}

	@Override
	public @Nullable Component whyNot(final Level level, final BlockPos pos) {
		return level.getBlockState(pos).getValue(FUELED) ? null : Component.translatable("message.from-ashes.kiln.no_fuel");
	}

	@Override
	public void ignite(final ServerLevel level, final BlockPos pos, final BlockState state) {
		if (level.getBlockEntity(pos) instanceof KilnBlockEntity kiln) {
			kiln.light(level);
		}
	}

	@Override
	public void stepOn(final Level level, final BlockPos pos, final BlockState state, final Entity entity) {
		if (state.getValue(LIT) && level instanceof ServerLevel server && entity instanceof LivingEntity) {
			entity.hurtServer(server, level.damageSources().campfire(), 1.0F);
		}

		super.stepOn(level, pos, state, entity);
	}

	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		if (!state.getValue(LIT)) {
			return;
		}

		double x = pos.getX() + 0.3 + 0.4 * random.nextDouble();
		double z = pos.getZ() + 0.3 + 0.4 * random.nextDouble();
		if (random.nextInt(4) == 0) {
			level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, pos.getY() + 1.0, z, 0.0, 0.05, 0.0);
		}

		level.addParticle(ParticleTypes.SMALL_FLAME, x, pos.getY() + 0.7, z, 0.0, 0.01, 0.0);
		if (random.nextInt(10) == 0) {
			level.playLocalSound(x, pos.getY() + 0.5, z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.6F + random.nextFloat(), 0.6F + 0.4F * random.nextFloat(), false);
		}
	}

	@Override
	public BlockState getStateForPlacement(final BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new KilnBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, Kilns.KILN_ENTITY, KilnBlockEntity::tick);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected BlockState rotate(final BlockState state, final Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(final BlockState state, final Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT, FUELED);
	}
}
