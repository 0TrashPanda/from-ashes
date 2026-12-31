package dev.trashpanda.fromashes.youngtrees;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.CuttingTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/** The thin trunk of a young tree. Under a hand it bends. A sharp stone or an axe cuts it down, see {@link Chopping}. */
public final class YoungTrunkBlock extends Block implements BonemealableBlock {
	public static final EnumProperty<YoungTree> KIND = EnumProperty.create("kind", YoungTree.class);
	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
	/** The notch is in the foot, and only what is above it bends. A stump has any but {@link Strain#NONE} while its chips still lie around it. */
	public static final EnumProperty<Strain> STRAIN = EnumProperty.create("strain", Strain.class);

	private static final TagKey<Item> AXES = Ashes.itemTag("splits_wood");
	/** In ticks, to dig out the stump. */
	private static final float BY_HAND = 80.0F;
	private static final float WITH_AN_EDGE = 50.0F;
	private static final float WITH_AN_AXE = 25.0F;
	/** Random ticks until the stump of a hazel has a new crown: about ten warm days. */
	private static final int SPROUTS_ONE_IN = 180;
	/** Until any other stump is gone: about ten warm days too. Whether a new tree comes up there is for the forest to say. */
	private static final int ROTS_ONE_IN = 180;
	private static final float FED_GROWS = 0.3F;
	private static final int RODS = 3;
	private static final VoxelShape[] SHAPES = Arrays.stream(Part.values()).map(part -> Block.column(part.width(), 0.0, part.height())).toArray(VoxelShape[]::new);

	YoungTrunkBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.defaultBlockState().setValue(KIND, YoungTree.OAK).setValue(PART, Part.FOOT).setValue(STRAIN, Strain.NONE));
	}

	static boolean is(final BlockState state, final YoungTree kind) {
		return state.is(YoungTrees.TRUNK) && state.getValue(KIND) == kind;
	}

	public static boolean standsOnGround(final BlockState state) {
		return state.is(YoungTrees.TRUNK) && (state.getValue(PART) == Part.FOOT || state.getValue(PART) == Part.STUMP);
	}

	/** When nobody took the trouble to work on it. A pole for each block of trunk; its top is too thin for that and is only good for sticks, or for baskets if it is hazel. */
	static List<ItemStack> gives(final BlockState state, final RandomSource random) {
		boolean hazel = state.getValue(KIND).sproutsAgain();
		return switch (state.getValue(PART)) {
			case STUMP -> state.getValue(STRAIN) == Strain.NONE ? List.of(new ItemStack(Items.STICK)) : List.of(new ItemStack(Items.STICK), chips(state));
			case FOOT -> hazel ? List.of(new ItemStack(YoungTrees.POLE), new ItemStack(YoungTrees.HAZEL_RODS, RODS)) : List.of(new ItemStack(YoungTrees.POLE));
			case STEM -> List.of(new ItemStack(YoungTrees.POLE));
			case TOP -> List.of(hazel ? new ItemStack(YoungTrees.HAZEL_RODS, RODS) : new ItemStack(Items.STICK, 1 + random.nextInt(2)));
		};
	}

	/** What was hacked out of its foot. It is the best tinder that its bark makes, and there is one handful of it for each tree. */
	private static ItemStack chips(final BlockState stump) {
		return new ItemStack(stump.getValue(KIND).bark());
	}

	@Override
	protected List<ItemStack> getDrops(final BlockState state, final LootParams.Builder params) {
		return gives(state, params.getLevel().getRandom());
	}

	@Override
	protected float getDestroyProgress(final BlockState state, final Player player, final BlockGetter level, final BlockPos pos) {
		if (state.getValue(PART) != Part.STUMP) {
			return 0.0F;
		}

		ItemStack held = player.getMainHandItem();
		float ticks = held.is(AXES) ? WITH_AN_AXE : held.is(CuttingTools.TAG) ? WITH_AN_EDGE : BY_HAND;
		return 1.0F / ticks;
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (hand == InteractionHand.MAIN_HAND && held.isEmpty() && state.getValue(PART) == Part.STUMP && state.getValue(STRAIN) != Strain.NONE) {
			if (level instanceof ServerLevel server) {
				server.setBlockAndUpdate(pos, state.setValue(STRAIN, Strain.NONE));
				server.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3F, 0.9F + 0.2F * server.getRandom().nextFloat());
				player.getInventory().placeItemBackInInventory(chips(state), Prediction.SERVER_ONLY);
			}

			return InteractionResult.SUCCESS;
		}

		if (hand != InteractionHand.MAIN_HAND || state.getValue(PART) == Part.STUMP || !held.isEmpty() && !Chopping.isSharp(held)) {
			return super.useItemOn(held, state, level, pos, player, hand, hit);
		}

		if (player instanceof ServerPlayer worker) {
			Chopping.work(worker, pos);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockState playerWillDestroy(final Level level, final BlockPos pos, final BlockState state, final Player player) {
		if (level instanceof ServerLevel server) {
			YoungTree kind = state.getValue(KIND);
			YoungTrees.fell(server, pos.above(), kind, !player.isCreative(), pos);
			YoungTrees.strip(server, List.of(pos), kind, !player.isCreative());
		}

		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	public void playerDestroy(final ServerLevel level, final ServerPlayer player, final BlockPos pos, final BlockState state, final @Nullable BlockEntity entity, final ItemStack tool) {
		super.playerDestroy(level, player, pos, state, entity, tool);
		// A knife or an axe wears as with every other block.
		if (tool.is(CuttingTools.TAG) && !tool.has(DataComponents.MAX_DAMAGE)) {
			CuttingTools.wear(player.getMainHandItem(), player);
		}
	}

	/** Water, fire or a piston may take it away as well. */
	@Override
	protected void affectNeighborsAfterRemoval(final BlockState state, final ServerLevel level, final BlockPos pos, final boolean movedByPiston) {
		YoungTrees.fell(level, pos.above(), state.getValue(KIND), true, pos);
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		return standsOnGround(state) ? below.isFaceSturdy(level, pos.below(), Direction.UP) || state.getValue(KIND).sapling().defaultBlockState().canSurvive(level, pos)
			: is(below, state.getValue(KIND));
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction side, final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		if (side == Direction.DOWN && !state.canSurvive(level, pos)) {
			ticks.scheduleTick(pos, this, 1);
		}

		return super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbour, random);
	}

	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		Strain strain = state.getValue(STRAIN);
		if (strain.leans() != null) {
			Strain next = strain.next();
			level.setBlock(pos, state.setValue(STRAIN, next), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			if (next != Strain.NONE) {
				level.scheduleTick(pos, this, next.lasts());
			}
		}

		if (!state.canSurvive(level, pos)) {
			level.destroyBlock(pos, true);
		}
	}

	@Override
	protected boolean isRandomlyTicking(final BlockState state) {
		return standsOnGround(state);
	}

	/** Only when it is warm enough, like everything that grows. */
	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		boolean stump = state.getValue(PART) == Part.STUMP;
		if (stump && !lives(state)) {
			if (random.nextInt(ROTS_ONE_IN) == 0) {
				level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			}

			return;
		}

		int oneIn = stump ? SPROUTS_ONE_IN : state.getValue(KIND).growsOneIn();
		if (canGrow(state) && random.nextInt(oneIn) == 0) {
			grow(state, level, pos, random);
		}
	}

	/** Whether this is a tree, or a stump that is one again soon. Any other stump only rots. */
	public static boolean lives(final BlockState state) {
		return state.is(YoungTrees.TRUNK) && (state.getValue(PART) != Part.STUMP || state.getValue(KIND).sproutsAgain());
	}

	/** Not once somebody began to cut it. */
	private static boolean canGrow(final BlockState state) {
		return state.getValue(PART) == Part.STUMP ? lives(state) : standsOnGround(state) && !state.getValue(STRAIN).isNotched();
	}

	static void grow(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (state.getValue(PART) == Part.STUMP) {
			YoungTrees.place(level, pos, state.getValue(KIND), random, true);
		} else {
			YoungTrees.growUp(level, pos, random);
		}
	}

	@Override
	public boolean isValidBonemealTarget(final LevelReader level, final BlockPos pos, final BlockState state, final BonemealSource source) {
		return canGrow(state);
	}

	@Override
	public boolean isBonemealSuccess(final Level level, final RandomSource random, final BlockPos pos, final BlockState state, final BonemealSource source) {
		return random.nextFloat() < FED_GROWS;
	}

	@Override
	public void performBonemeal(final ServerLevel level, final RandomSource random, final BlockPos pos, final BlockState state, final BonemealSource source) {
		grow(state, level, pos, random);
	}

	@Override
	protected ItemStack getCloneItemStack(final LevelReader level, final BlockPos pos, final BlockState state, final boolean withData) {
		return new ItemStack(state.getValue(KIND).sapling());
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPES[state.getValue(PART).ordinal()];
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(KIND, PART, STRAIN);
	}
}
