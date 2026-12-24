package dev.trashpanda.fromashes.fire;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;

import java.util.List;

/** A torch on a wall that burns down and goes out. */
public final class BurningWallTorchBlock extends WallTorchBlock implements AshesTorch {
	public BurningWallTorchBlock(final Properties properties) {
		super(ParticleTypes.FLAME, properties);
		this.registerDefaultState(this.defaultBlockState().setValue(BurningTorch.LIT, false).setValue(BurningTorch.AGE, 0));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(BurningTorch.LIT, BurningTorch.AGE);
	}

	@Override
	protected void onPlace(final BlockState state, final Level level, final BlockPos pos, final BlockState oldState, final boolean movedByPiston) {
		if (!oldState.is(this) || !oldState.getValue(BurningTorch.LIT)) {
			BurningTorch.schedule(level, pos, state);
		}
	}

	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		BurningTorch.burnDown(state, level, pos);
	}

	@Override
	protected boolean isRandomlyTicking(final BlockState state) {
		return state.getValue(BurningTorch.LIT);
	}

	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (level.isRainingAt(pos)) {
			BurningTorch.putOut(state, level, pos);
		}
	}

	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		if (state.getValue(BurningTorch.LIT)) {
			super.animateTick(state, level, pos, random);
		}
	}

	@Override
	protected List<ItemStack> getDrops(final BlockState state, final LootParams.Builder params) {
		return List.of(BurningTorch.drop(state));
	}

	@Override
	protected ItemStack getCloneItemStack(final LevelReader level, final BlockPos pos, final BlockState state, final boolean includeData) {
		return new ItemStack(state.getValue(BurningTorch.LIT) ? Fires.LIT_TORCH : Fires.TORCH);
	}
}
