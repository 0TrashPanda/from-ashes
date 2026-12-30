package dev.trashpanda.fromashes.plants;

import dev.trashpanda.fromashes.growing.Rhythm;
import dev.trashpanda.fromashes.growing.Stage;
import dev.trashpanda.fromashes.growing.YearlyPlant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TintedParticleLeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/** The crown of a fruit tree. All of it blossoms, and some of the blocks bear: always the same ones, so the harvest has a size. */
public final class FruitLeavesBlock extends TintedParticleLeavesBlock implements YearlyPlant {
	private static final float FALLING_LEAVES = 0.01F;
	private final Rhythm rhythm;
	private final int bearsOneIn;

	public FruitLeavesBlock(final Properties properties, final Rhythm rhythm, final int bearsOneIn, final boolean evergreen) {
		super(evergreen ? 0.0F : FALLING_LEAVES, properties);
		this.rhythm = rhythm;
		this.bearsOneIn = bearsOneIn;
		this.registerDefaultState(this.defaultBlockState().setValue(STAGE, Stage.RESTING));
	}

	@Override
	public Rhythm rhythm() {
		return this.rhythm;
	}

	/** One block in every short row bears, so that the fruit is spread over the crown. Leaves that somebody laid somewhere are only leaves. */
	@Override
	public boolean bears(final BlockState state, final BlockPos pos) {
		int row = Math.floorDiv(pos.getX(), this.bearsOneIn);
		int chosen = Math.floorMod(Mth.murmurHash3Mixer(row * 31 + pos.getY() * 7_919 ^ pos.getZ() * 104_729), this.bearsOneIn);
		return !state.getValue(PERSISTENT) && Math.floorMod(pos.getX(), this.bearsOneIn) == chosen;
	}

	@Override
	public BlockState turned(final BlockState state, final Level level, final long clock, final BlockPos pos) {
		BlockState date = YearlyPlant.super.turned(state, level, clock, pos);
		return this.bears(state, pos) || date.getValue(STAGE) == Stage.BLOOM && !state.getValue(PERSISTENT) ? date : date.setValue(STAGE, Stage.RESTING);
	}

	/** No fruit without blossom. A tree that grew too late in the year bears in the next one. */
	@Override
	public boolean mayTurn(final Stage now, final Stage date) {
		return now != Stage.RESTING || date != Stage.GREEN && date != Stage.RIPE;
	}

	@Override
	protected boolean isRandomlyTicking(final BlockState state) {
		return !state.getValue(PERSISTENT);
	}

	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		super.randomTick(state, level, pos, random);
		if (!this.decaying(state)) {
			this.turn(state, level, pos);
		}
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		return hand == InteractionHand.MAIN_HAND && this.bears(state, pos) ? this.pick(state, level, pos, player, hit) : InteractionResult.PASS;
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(STAGE);
	}
}
