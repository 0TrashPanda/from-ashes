package dev.trashpanda.fromashes.whetstone;

import dev.trashpanda.fromashes.core.Hints;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.thirst.Vessels;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wet boulder. Use an item on it to choose a shape, hold use to grind, sneak with an empty hand to take the work back.
 * Beside water it stays wet. Anywhere else it dries after a while, and then unfinished work waits for more water.
 */
public class WhetstoneBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	/** Only a boulder with unfinished work on it can be dry. Any other becomes a {@link FlatBoulderBlock} again. */
	public static final BooleanProperty WET = BooleanProperty.create("wet");
	/** One bowl is enough for a few axe heads. */
	public static final int STAYS_WET = 3_600;

	public WhetstoneBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FlatBoulderBlock.ROCK, Rock.SANDSTONE).setValue(WET, true));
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
		builder.add(FACING, FlatBoulderBlock.ROCK, WET);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return FlatBoulderBlock.SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new WhetstoneBlockEntity(pos, state);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction, final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		if (state.getValue(WET) && FlatBoulderBlock.waterSide(level, pos) == null) {
			ticks.scheduleTick(pos, this, STAYS_WET);
		}

		return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (!state.getValue(WET) || FlatBoulderBlock.waterSide(level, pos) != null || !(level.getBlockEntity(pos) instanceof WhetstoneBlockEntity whetstone)) {
			return;
		}

		long left = whetstone.wetUntil() - level.getGameTime();
		if (left > 0) {
			level.scheduleTick(pos, this, (int) Math.min(left, STAYS_WET));
		} else {
			level.setBlock(pos, whetstone.isWorking() ? state.setValue(WET, false) : dry(state), Block.UPDATE_ALL);
		}
	}

	@Override
	public void handlePrecipitation(final BlockState state, final Level level, final BlockPos pos, final Biome.Precipitation precipitation) {
		if (precipitation == Biome.Precipitation.RAIN && level instanceof ServerLevel server) {
			wet(server, pos);
		}
	}

	private static BlockState dry(final BlockState state) {
		return Whetstones.FLAT_BOULDER.withPropertiesOf(state);
	}

	/** Works on dry boulders, and keeps a wet one wet for longer. */
	static void wet(final ServerLevel level, final BlockPos pos) {
		BlockState wet = Whetstones.WHETSTONE.withPropertiesOf(level.getBlockState(pos)).setValue(WET, true);
		if (level.getBlockState(pos) != wet) {
			level.setBlock(pos, wet, Block.UPDATE_ALL);
		}

		if (level.getBlockEntity(pos) instanceof WhetstoneBlockEntity whetstone) {
			whetstone.stayWetUntil(level.getGameTime() + STAYS_WET);
			level.scheduleTick(pos, Whetstones.WHETSTONE, STAYS_WET);
		}
	}

	/** Somebody wets it, so it can be seen and heard. */
	static void splash(final ServerLevel level, final BlockPos pos, final Player player) {
		wet(level, pos);
		if (level.getBlockEntity(pos) instanceof WhetstoneBlockEntity whetstone && !whetstone.isWorking()) {
			Hints.say(player, "whetstone.empty");
		}

		level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6F, 1.4F);
		level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.55, pos.getZ() + 0.5, 14, 0.25, 0.0, 0.25, 0.0);
	}

	/** Pours from whatever the player holds, about a bowl. Beside water nobody wastes any. */
	static boolean pour(final Level level, final BlockPos pos, final Player player, final InteractionHand hand) {
		if (!player.getAbilities().mayBuild || Vessels.amount(player.getItemInHand(hand)) == 0 || FlatBoulderBlock.waterSide(level, pos) != null) {
			return false;
		}

		if (level instanceof ServerLevel server) {
			Vessels.pourOut(player, hand, Vessels.BOWL);
			splash(server, pos, player);
		}

		return true;
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (pour(level, pos, player, hand)) {
			return InteractionResult.SUCCESS;
		}

		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}

		if (!(level.getBlockEntity(pos) instanceof WhetstoneBlockEntity whetstone)) {
			return InteractionResult.PASS;
		}

		if (!state.getValue(WET)) {
			return this.useDry(state, serverLevel, pos, serverPlayer, whetstone);
		}

		if (whetstone.isWorking()) {
			whetstone.stroke(serverLevel, serverPlayer);
			return InteractionResult.SUCCESS;
		}

		if (hand == InteractionHand.MAIN_HAND && Sharpening.isWorn(held)) {
			whetstone.sharpen(serverLevel, serverPlayer, held);
			return InteractionResult.SUCCESS;
		}

		var recipes = Whetstones.recipesFor(serverLevel, held);
		if (recipes.isEmpty() || hand != InteractionHand.MAIN_HAND) {
			// Water beside a wet boulder is for drinking.
			if (hand == InteractionHand.MAIN_HAND && Vessels.amount(held) == 0) {
				Hints.sayUnfit(player, held, held.isEmpty() ? "whetstone.empty" : held.is(ToolItems.SHARD) ? "whetstone.shard" : "whetstone.unfit");
			}

			return InteractionResult.PASS;
		}

		if (recipes.size() == 1) {
			whetstone.start(serverPlayer, recipes.getFirst());
		} else {
			serverPlayer.openDialog(WhetstoneDialog.create(pos, held, recipes));
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof WhetstoneBlockEntity whetstone)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer && whetstone.isWorking()) {
			if (!state.getValue(WET)) {
				return this.useDry(state, serverLevel, pos, serverPlayer, whetstone);
			}

			if (player.isSecondaryUseActive()) {
				whetstone.takeBack(serverPlayer);
			} else {
				whetstone.stroke(serverLevel, serverPlayer);
			}
		}

		return InteractionResult.SUCCESS;
	}

	private InteractionResult useDry(final BlockState state, final ServerLevel level, final BlockPos pos, final ServerPlayer player, final WhetstoneBlockEntity whetstone) {
		if (player.isSecondaryUseActive()) {
			whetstone.takeBack(player);
			level.setBlock(pos, dry(state), Block.UPDATE_ALL);
		} else if (FlatBoulderBlock.canSplash(level, pos)) {
			splash(level, pos, player);
		} else {
			Hints.say(player, "whetstone.dried");
		}

		return InteractionResult.SUCCESS;
	}
}
