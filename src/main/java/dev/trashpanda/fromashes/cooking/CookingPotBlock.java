package dev.trashpanda.fromashes.cooking;

import dev.trashpanda.fromashes.core.Hints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.CommonColors;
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
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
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
		/** A yellow broth with the last lumps in it. */
		MELTING_FAT,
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
	/** Bubbles and steam. Melted fat has foam for as long as it is hot. */
	public static final BooleanProperty BOILING = BooleanProperty.create("boiling");
	/** Only means something for a dye bath. */
	public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);
	/** Of the round belly and the neck, and open above. */
	private static final VoxelShape SHAPE = Shapes.join(Shapes.or(Block.box(3.0, 0.0, 3.0, 13.0, 1.0, 13.0), Block.box(2.0, 1.0, 3.0, 14.0, 7.0, 13.0), Block.box(3.0, 1.0, 2.0, 13.0, 7.0, 14.0)), Block.box(3.0, 6.0, 3.0, 13.0, 7.0, 13.0), BooleanOp.ONLY_FIRST);
	/** How high the food stands, in blocks. */
	private static final double SURFACE = 0.39;
	private static final double WIDE = 0.25;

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

	/** On the client, every tick. Water boils hard; fat begins slowly, simmers, and gets quiet when the last water has left as steam. */
	private static void simmer(final Level level, final BlockPos pos, final BlockState state, final CookingPotBlockEntity pot) {
		Content content = state.getValue(CONTENT);
		float bubbles = switch (content) {
			case FAT -> 0.06F;
			case SOFT_FAT -> 0.3F;
			case MELTING_FAT -> 0.4F;
			case GOLDEN_FAT, CLEAR_FAT -> 0.02F;
			default -> 0.35F;
		};
		float steam = switch (content) {
			case FAT -> 0.12F;
			case SOFT_FAT -> 0.16F;
			case MELTING_FAT -> 0.05F;
			case GOLDEN_FAT, CLEAR_FAT -> 0.0F;
			default -> 0.2F;
		};
		RandomSource random = level.getRandom();
		if (random.nextFloat() < bubbles) {
			double x = pos.getX() + 0.5 + WIDE * (2.0 * random.nextDouble() - 1.0) * 0.8;
			double z = pos.getZ() + 0.5 + WIDE * (2.0 * random.nextDouble() - 1.0) * 0.8;
			// The speed of a bubble is its colour, since it goes nowhere.
			switch (content) {
				case FAT, SOFT_FAT -> level.addParticle(Cooking.BUBBLE, x, pos.getY() + SURFACE, z, 0.90, 0.87, 0.74);
				case MELTING_FAT, GOLDEN_FAT, CLEAR_FAT -> level.addParticle(Cooking.BUBBLE, x, pos.getY() + SURFACE, z, 1.0, 0.86, 0.48);
				case STEW -> level.addParticle(Cooking.BUBBLE, x, pos.getY() + SURFACE, z, 0.80, 0.62, 0.42);
				case DYE -> {
					int dye = ARGB.srgbLerp(0.35F, CommonColors.TEXTURE_TINT_COLORS.pick(state.getValue(COLOR)), CommonColors.WHITE);
					level.addParticle(Cooking.BUBBLE, x, pos.getY() + SURFACE, z, ARGB.redFloat(dye), ARGB.greenFloat(dye), ARGB.blueFloat(dye));
				}
				default -> level.addParticle(Cooking.BUBBLE, x, pos.getY() + SURFACE, z, 0.55, 0.72, 0.86);
			}

			if (random.nextInt(5) == 0) {
				level.playLocalSound(x, pos.getY() + SURFACE, z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.2F, 0.6F + 0.4F * random.nextFloat(), false);
			}
		}

		if (random.nextFloat() < steam) {
			level.addParticle(Cooking.STEAM, pos.getX() + 0.5 + WIDE * (random.nextDouble() - 0.5), pos.getY() + SURFACE + 0.1, pos.getZ() + 0.5 + WIDE * (random.nextDouble() - 0.5), 0.0, 0.022, 0.0);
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
		if (level.isClientSide()) {
			return state.getValue(BOILING) ? createTickerHelper(type, Cooking.POT_ENTITY, CookingPotBlock::simmer) : null;
		}

		return createTickerHelper(type, Cooking.POT_ENTITY, CookingPotBlockEntity::tick);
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
