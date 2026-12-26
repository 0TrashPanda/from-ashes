package dev.trashpanda.fromashes.pottery;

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
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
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

/** A shaped pot that dries, then gets logs piled on it in a hole and burns until it is hard. */
public final class UnfiredBlock extends BaseEntityBlock implements Ignitable {
	public enum Stage implements StringRepresentable {
		WET,
		DRY,
		/** With one log. */
		STACKED,
		READY;

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	public static final EnumProperty<Shape> SHAPE = EnumProperty.create("shape", Shape.class);
	public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final BooleanProperty TEMPERED = ClayWorkBlock.TEMPERED;
	private static final VoxelShape PILE = Block.box(0.0, 0.0, 0.0, 16.0, 14.0, 16.0);

	public UnfiredBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(SHAPE, Shape.BOWL).setValue(STAGE, Stage.WET).setValue(LIT, false).setValue(TEMPERED, false));
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || !held.isEmpty() && !held.is(Pottery.FIRING_WOOD) || !(level.getBlockEntity(pos) instanceof UnfiredBlockEntity pot)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			pot.use(server, player, held);
		}

		return InteractionResult.SUCCESS;
	}

	/** The fire needs walls: earth on every side, or the next pot in the same trench. */
	static boolean isInPit(final LevelReader level, final BlockPos pos) {
		return Direction.Plane.HORIZONTAL.stream().allMatch(side -> {
			BlockPos next = pos.relative(side);
			BlockState wall = level.getBlockState(next);
			return wall.is(Pottery.UNFIRED) || wall.is(Pottery.FIRED) || wall.isFaceSturdy(level, next, side.getOpposite());
		});
	}

	@Override
	public boolean canIgnite(final BlockState state) {
		return state.getValue(STAGE) == Stage.READY && !state.getValue(LIT);
	}

	@Override
	public @Nullable Component whyNot(final Level level, final BlockPos pos) {
		return level.isRainingAt(pos.above()) ? Component.translatable("message.from-ashes.fire.wet") : null;
	}

	@Override
	public void ignite(final ServerLevel level, final BlockPos pos, final BlockState state) {
		if (level.getBlockEntity(pos) instanceof UnfiredBlockEntity pot) {
			pot.startBurning(level);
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

		double x = pos.getX() + 0.2 + 0.6 * random.nextDouble();
		double z = pos.getZ() + 0.2 + 0.6 * random.nextDouble();
		if (random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, pos.getY() + 1.0, z, 0.0, 0.05, 0.0);
		}

		if (random.nextInt(10) == 0) {
			level.playLocalSound(x, pos.getY() + 0.5, z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.6F + random.nextFloat(), 0.6F + 0.6F * random.nextFloat(), false);
		}
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new UnfiredBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, Pottery.UNFIRED_ENTITY, UnfiredBlockEntity::tick);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return state.getValue(STAGE).compareTo(Stage.STACKED) >= 0 ? PILE : FiredBlock.outline(state.getValue(SHAPE));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SHAPE, STAGE, LIT, TEMPERED);
	}
}
