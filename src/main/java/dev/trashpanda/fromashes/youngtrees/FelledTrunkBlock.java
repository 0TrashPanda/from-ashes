package dev.trashpanda.fromashes.youngtrees;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** One block of a young tree that was cut and lies on the ground. It stays there until somebody makes a pole of it. */
public final class FelledTrunkBlock extends Block {
	public static final EnumProperty<YoungTree> KIND = YoungTrunkBlock.KIND;
	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class, Part.FOOT, Part.STEM, Part.TOP);
	/** Where its top points. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final EnumProperty<Trim> TRIM = EnumProperty.create("trim", Trim.class);

	private static final double WIDE = 5.0;

	FelledTrunkBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.defaultBlockState().setValue(KIND, YoungTree.OAK).setValue(PART, Part.FOOT).setValue(FACING, Direction.NORTH).setValue(TRIM, Trim.BRANCHES));
	}

	/** Whether the tree goes on at one of its ends. */
	public static boolean goesOn(final BlockGetter level, final BlockPos pos, final BlockState state, final boolean toTop) {
		Direction facing = state.getValue(FACING);
		BlockState next = level.getBlockState(pos.relative(toTop ? facing : facing.getOpposite()));
		if (!next.is(state.getBlock()) || next.getValue(KIND) != state.getValue(KIND) || next.getValue(FACING) != facing) {
			return false;
		}

		// Another tree that lies in line with it begins with its own foot.
		return toTop ? state.getValue(PART) != Part.TOP && next.getValue(PART) != Part.FOOT : state.getValue(PART) != Part.FOOT && next.getValue(PART) != Part.TOP;
	}

	/** Nothing has to be cut any more: it is a pole that lies there. */
	static boolean isLoose(final BlockGetter level, final BlockPos pos, final BlockState state) {
		return !goesOn(level, pos, state, true) && !goesOn(level, pos, state, false);
	}

	/** What comes off with the branches. */
	static List<ItemStack> branches(final BlockState state, final RandomSource random) {
		YoungTree kind = state.getValue(KIND);
		Part part = state.getValue(PART);
		List<ItemStack> branches = new ArrayList<>();
		if (kind.sproutsAgain()) {
			branches.add(new ItemStack(YoungTrees.HAZEL_RODS, Labour.RODS));
		} else if (kind.hasTwigs()) {
			branches.add(new ItemStack(Items.STICK, switch (part) {
				case TOP -> Labour.TOP_STICKS;
				case STEM -> Labour.STEM_STICKS + random.nextInt(Labour.STEM_STICKS_SPREAD);
				default -> Labour.FOOT_STICKS;
			}));
		}

		if (part == Part.TOP) {
			branches.add(new ItemStack(kind.leaves(), Labour.TOP_LEAVES));
		}

		return branches;
	}

	/** When something else than work takes it away. */
	@Override
	protected List<ItemStack> getDrops(final BlockState state, final LootParams.Builder params) {
		return gives(state, params.getLevel().getRandom());
	}

	/** Everything that is still on it, without the bark. */
	static List<ItemStack> gives(final BlockState state, final RandomSource random) {
		List<ItemStack> all = new ArrayList<>(state.getValue(TRIM) == Trim.BRANCHES ? branches(state, random) : List.of());
		all.add(new ItemStack(YoungTrees.POLE));
		return all;
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || !held.isEmpty() && !Chopping.isSharp(held)) {
			return super.useItemOn(held, state, level, pos, player, hand, hit);
		}

		if (player instanceof ServerPlayer worker) {
			Chopping.work(worker, pos);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction side, final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		ticks.scheduleTick(pos, this, 2);
		return super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbour, random);
	}

	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		YoungTrees.check(level, pos, state);
	}

	/** Never at once. See {@link Chopping}. */
	@Override
	protected float getDestroyProgress(final BlockState state, final Player player, final BlockGetter level, final BlockPos pos) {
		return 0.0F;
	}

	@Override
	protected ItemStack getCloneItemStack(final LevelReader level, final BlockPos pos, final BlockState state, final boolean withData) {
		return new ItemStack(YoungTrees.POLE);
	}

	private static VoxelShape along(final BlockState state, final double wide, final double high) {
		double side = (16.0 - wide) / 2.0;
		return state.getValue(FACING).getAxis() == Direction.Axis.X ? Block.box(0.0, 0.0, side, 16.0, high, 16.0 - side) : Block.box(side, 0.0, 0.0, 16.0 - side, high, 16.0);
	}

	/** Its branches can be hit as well. */
	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		if (state.getValue(TRIM) != Trim.BRANCHES) {
			return along(state, WIDE, WIDE);
		}

		return switch (state.getValue(PART)) {
			case TOP -> along(state, 14.0, 12.0);
			case STEM -> along(state, 11.0, 9.0);
			default -> along(state, 7.0, 6.0);
		};
	}

	/** They give way to feet, the trunk does not. */
	@Override
	protected VoxelShape getCollisionShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return along(state, WIDE, WIDE);
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(KIND, PART, FACING, TRIM);
	}
}
