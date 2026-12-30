package dev.trashpanda.fromashes.cooking;

import dev.trashpanda.fromashes.core.Hints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** Hangs from two poles when there is a campfire under it. */
public final class CookingPotBlock extends BaseEntityBlock {
	public enum Content implements StringRepresentable {
		NOTHING,
		WATER,
		/** Water with things in it. */
		RAW,
		STEW,
		SALT,
		/** Water with dye stuffs in it, or the dyes that came out of them. */
		DYE,
		/** Cubes of raw fat, heaped in water. */
		FAT,
		SOFT_FAT,
		/** Melted, with the scraps still in it. */
		GOLDEN_FAT,
		CLEAR_FAT,
		/** Cold and solid. */
		TALLOW;

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	public static final EnumProperty<Content> CONTENT = EnumProperty.create("content", Content.class);
	public static final BooleanProperty HANGING = BooleanProperty.create("hanging");
	/** Shows bubbles. */
	public static final BooleanProperty BOILING = BooleanProperty.create("boiling");
	/** Only means something for a dye bath. */
	public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);
	private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 10.0, 14.0);

	public CookingPotBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(CONTENT, Content.NOTHING).setValue(HANGING, false).setValue(BOILING, false).setValue(COLOR, DyeColor.WHITE));
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || !(level.getBlockEntity(pos) instanceof CookingPotBlockEntity pot)) {
			return InteractionResult.PASS;
		}

		if (!held.isEmpty() && !CookingPotBlockEntity.takes(held)) {
			Hints.sayUnfit(player, held, "cooking.unfit");
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			pot.use(server, player, held);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		if (!state.getValue(BOILING)) {
			return;
		}

		double x = pos.getX() + 0.3 + 0.4 * random.nextDouble();
		double z = pos.getZ() + 0.3 + 0.4 * random.nextDouble();
		level.addParticle(ParticleTypes.BUBBLE_POP, x, pos.getY() + 0.48, z, 0.0, 0.0, 0.0);
		if (random.nextInt(2) == 0) {
			level.addParticle(ParticleTypes.WHITE_SMOKE, x, pos.getY() + 0.7, z, 0.0, 0.03, 0.0);
		}

		if (random.nextInt(6) == 0) {
			level.playLocalSound(x, pos.getY() + 0.5, z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.25F, 0.6F + 0.4F * random.nextFloat(), false);
		}
	}

	private static boolean overFire(final LevelReader level, final BlockPos pos) {
		return level.getBlockState(pos.below()).is(BlockTags.CAMPFIRES);
	}

	@Override
	public BlockState getStateForPlacement(final BlockPlaceContext context) {
		return this.defaultBlockState().setValue(HANGING, overFire(context.getLevel(), context.getClickedPos()));
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return overFire(level, pos) || canSupportCenter(level, pos.below(), Direction.UP);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		if (direction != Direction.DOWN) {
			return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
		}

		if (!state.canSurvive(level, pos)) {
			ticks.scheduleTick(pos, this, 1);
		}

		return state.setValue(HANGING, overFire(level, pos));
	}

	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (!state.canSurvive(level, pos)) {
			level.destroyBlock(pos, true);
		}
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new CookingPotBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, Cooking.POT_ENTITY, CookingPotBlockEntity::tick);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CONTENT, HANGING, BOILING, COLOR);
	}
}
