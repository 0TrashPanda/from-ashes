package dev.trashpanda.fromashes.boats;

import dev.trashpanda.fromashes.core.Ignitable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** Half of a boat in the making. Each half faces the other, and one of the two remembers how far it is. */
public final class UnfinishedBoatBlock extends BaseEntityBlock implements Ignitable {
	public enum Stage implements StringRepresentable {
		/** Cut open, but not deep yet. */
		CUT,
		/** As deep as an axe gets. The rest is for the fire. */
		HOLLOW,
		CHARRED;

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	/** Where the other half is. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final EnumProperty<BoatWood> WOOD = EnumProperty.create("wood", BoatWood.class);
	public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 13.0, 16.0);

	public UnfinishedBoatBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WOOD, BoatWood.OAK).setValue(STAGE, Stage.CUT).setValue(LIT, false));
	}

	private static boolean remembers(final BlockState state) {
		return state.getValue(FACING).getAxisDirection() == Direction.AxisDirection.POSITIVE;
	}

	/** What both halves share, whichever of them is asked. */
	static @Nullable UnfinishedBoatBlockEntity boat(final Level level, final BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(Boats.UNFINISHED)) {
			return null;
		}

		return level.getBlockEntity(remembers(state) ? pos : pos.relative(state.getValue(FACING))) instanceof UnfinishedBoatBlockEntity boat ? boat : null;
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || !held.isEmpty() && !held.is(Boats.AXES)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			UnfinishedBoatBlockEntity boat = boat(level, pos);
			if (boat != null && held.isEmpty()) {
				boat.describe(player);
			} else if (boat != null) {
				boat.work(server, player);
			}
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean canIgnite(final BlockState state) {
		return state.getValue(STAGE) == Stage.HOLLOW && !state.getValue(LIT);
	}

	@Override
	public @Nullable Component whyNot(final Level level, final BlockPos pos) {
		return isRainedOn(level, pos, level.getBlockState(pos)) ? Component.translatable("message.from-ashes.fire.wet") : null;
	}

	static boolean isRainedOn(final Level level, final BlockPos pos, final BlockState state) {
		return level.isRainingAt(pos.above()) || level.isRainingAt(pos.relative(state.getValue(FACING)).above());
	}

	@Override
	public void ignite(final ServerLevel level, final BlockPos pos, final BlockState state) {
		UnfinishedBoatBlockEntity boat = boat(level, pos);
		if (boat != null) {
			boat.light(level);
		}
	}

	/** Half a boat is firewood. */
	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		if (direction == state.getValue(FACING) && (!neighbour.is(this) || neighbour.getValue(FACING) != direction.getOpposite())) {
			return Blocks.AIR.defaultBlockState();
		}

		return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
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
		level.addParticle(ParticleTypes.SMOKE, x, pos.getY() + 0.8, z, 0.0, 0.02, 0.0);
		if (random.nextInt(5) == 0) {
			level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, pos.getY() + 1.0, z, 0.0, 0.05, 0.0);
		}

		if (random.nextInt(12) == 0) {
			level.playLocalSound(x, pos.getY() + 0.5, z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.5F + random.nextFloat(), 0.6F + 0.6F * random.nextFloat(), false);
		}
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return remembers(state) ? new UnfinishedBoatBlockEntity(pos, state) : null;
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
		return level.isClientSide() || !state.getValue(LIT) ? null : createTickerHelper(type, Boats.UNFINISHED_ENTITY, UnfinishedBoatBlockEntity::tick);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, WOOD, STAGE, LIT);
	}
}
