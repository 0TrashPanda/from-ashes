package dev.trashpanda.fromashes.regrowth;

import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.trunks.LivingWood;
import dev.trashpanda.fromashes.trunks.Quarter;
import dev.trashpanda.fromashes.trunks.TrunkBlock;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.Locale;

/** What a cut tree leaves in the ground. Many kinds send up long straight shoots from it, again and again. Others just rot. */
public final class StumpBlock extends Block {
	public static final EnumProperty<YoungTree> KIND = EnumProperty.create("kind", YoungTree.class);
	public static final EnumProperty<Size> SIZE = EnumProperty.create("size", Size.class);
	/** 0 none, 1 short, 2 long enough to cut. */
	public static final IntegerProperty SHOOTS = IntegerProperty.create("shoots", 0, 2);

	/** In ticks. It is hard work without something to dig with. */
	private static final float BY_HAND = 240.0F;
	private static final float WITH_A_TOOL = 60.0F;
	/** Random ticks for one step, about four warm days. */
	private static final int SPROUTS_ONE_IN = 70;
	/** About a year, for one that is dead. */
	private static final int ROTS_ONE_IN = 800;
	private static final int RODS = 3;
	private static final double HEIGHT = 5.0;

	/** As thick as the trunk was. Of a great one each of the four keeps its quarter. */
	public enum Size implements StringRepresentable {
		SLIM(7), MIDDLE(10), THICK(14), NORTH_WEST(Quarter.NORTH_WEST), NORTH_EAST(Quarter.NORTH_EAST), SOUTH_WEST(Quarter.SOUTH_WEST), SOUTH_EAST(Quarter.SOUTH_EAST);

		private static final double GREAT = 13.0;

		private final Quarter quarter;
		private final float radius;
		private final VoxelShape shape;

		Size(final int pixels) {
			this.quarter = Quarter.WHOLE;
			this.radius = pixels / 32.0F;
			this.shape = Block.column(pixels, 0.0, HEIGHT);
		}

		Size(final Quarter quarter) {
			this.quarter = quarter;
			this.radius = (float) GREAT / 16.0F;
			double x = 16.0 * quarter.cornerX();
			double z = 16.0 * quarter.cornerZ();
			this.shape = Block.box(Math.max(0.0, x - GREAT), 0.0, Math.max(0.0, z - GREAT), Math.min(16.0, x + GREAT), HEIGHT, Math.min(16.0, z + GREAT));
		}

		static Size of(final BlockState wood) {
			Quarter quarter = wood.getValueOrElse(TrunkBlock.QUARTER, Quarter.WHOLE);
			if (quarter != Quarter.WHOLE) {
				return valueOf(quarter.name());
			}

			int pixels = wood.getBlock() instanceof LivingWood trunk ? trunk.pixels(wood) : 0;
			return pixels <= 6 ? SLIM : pixels <= 10 ? MIDDLE : THICK;
		}

		public Quarter quarter() {
			return this.quarter;
		}

		/** From its middle to its bark, in blocks. */
		public float radius() {
			return this.radius;
		}

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	StumpBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.defaultBlockState().setValue(KIND, YoungTree.OAK).setValue(SIZE, Size.MIDDLE).setValue(SHOOTS, 0));
	}

	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (state.getValue(KIND).sproutsFromStump()) {
			if (state.getValue(SHOOTS) < 2 && random.nextInt(SPROUTS_ONE_IN) == 0) {
				level.setBlockAndUpdate(pos, state.cycle(SHOOTS));
			}
		} else if (random.nextInt(ROTS_ONE_IN) == 0) {
			level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
		}
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (state.getValue(SHOOTS) < 2 || !held.isEmpty() && !held.is(CuttingTools.TAG)) {
			return super.useItemOn(held, state, level, pos, player, hand, hit);
		}

		cut(state, level, pos, player);
		return InteractionResult.SUCCESS;
	}

	/** Who hits a stump with a knife wants the shoots and not the stump. */
	@Override
	protected void attack(final BlockState state, final Level level, final BlockPos pos, final Player player) {
		if (state.getValue(SHOOTS) == 2 && player.getMainHandItem().is(CuttingTools.TAG)) {
			cut(state, level, pos, player);
		}
	}

	private static void cut(final BlockState state, final Level level, final BlockPos pos, final Player player) {
		if (level instanceof ServerLevel server) {
			ItemStack held = player.getMainHandItem();
			boolean edge = held.is(CuttingTools.TAG);
			// Torn off by hand, some of them split.
			Block.popResource(server, pos.above(), new ItemStack(YoungTrees.HAZEL_RODS, edge ? RODS : 1));
			if (edge && !player.isCreative()) {
				CuttingTools.wear(held, player);
			}

			server.setBlockAndUpdate(pos, state.setValue(SHOOTS, 0));
			server.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F, 0.9F);
		}
	}

	@Override
	protected List<ItemStack> getDrops(final BlockState state, final LootParams.Builder params) {
		ItemStack roots = new ItemStack(Items.STICK, 2);
		return state.getValue(SHOOTS) == 2 ? List.of(roots, new ItemStack(YoungTrees.HAZEL_RODS, RODS)) : List.of(roots);
	}

	@Override
	protected float getDestroyProgress(final BlockState state, final Player player, final BlockGetter level, final BlockPos pos) {
		ItemStack held = player.getMainHandItem();
		boolean digs = held.getDestroySpeed(Blocks.DIRT.defaultBlockState()) > 1.0F || held.getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()) > 1.0F;
		return 1.0F / (digs ? WITH_A_TOOL : BY_HAND);
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction side, final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbour, random);
	}

	@Override
	protected ItemStack getCloneItemStack(final LevelReader level, final BlockPos pos, final BlockState state, final boolean withData) {
		return new ItemStack(state.getValue(KIND).sapling());
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return state.getValue(SIZE).shape;
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(KIND, SIZE, SHOOTS);
	}
}
