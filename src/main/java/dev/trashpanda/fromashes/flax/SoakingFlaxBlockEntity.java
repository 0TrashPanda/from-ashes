package dev.trashpanda.fromashes.flax;

import dev.trashpanda.fromashes.climate.Climate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Goes on while nobody is near: waiting is the whole point. */
public final class SoakingFlaxBlockEntity extends BlockEntity {
	/** Two days in mild water. */
	private static final float NEEDED = 48_000.0F;
	private static final int INTERVAL = 40;

	private float progress;
	private long clock = -1L;
	private int sheaves = 1;

	public SoakingFlaxBlockEntity(final BlockPos pos, final BlockState state) {
		super(Flax.SOAKING_ENTITY, pos, state);
	}

	int percent() {
		return (int) (100.0F * this.progress / NEEDED);
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final SoakingFlaxBlockEntity flax) {
		int sheaves = state.getValue(SoakingFlaxBlock.SHEAVES);
		if (sheaves > flax.sheaves) {
			// Fresh sheaves between the old ones hold the lot back.
			flax.progress *= (float) flax.sheaves / sheaves;
			flax.sheaves = sheaves;
		}

		if (!(world instanceof ServerLevel level) || (level.getGameTime() + pos.asLong()) % INTERVAL != 0) {
			return;
		}

		long now = level.getOverworldClockTime();
		flax.progress += speed(Climate.temperature(level, pos)) * (flax.clock < 0L ? INTERVAL : Math.max(INTERVAL, now - flax.clock));
		flax.clock = now;
		flax.setChanged();
		if (flax.progress >= NEEDED) {
			level.setBlock(pos, state.setValue(SoakingFlaxBlock.RETTED, true), Block.UPDATE_ALL);
		}
	}

	/** It is a kind of rotting, so warmth helps. */
	private static float speed(final float celsius) {
		return Math.clamp(celsius / 15.0F, 0.2F, 1.5F);
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.putFloat("progress", this.progress);
		output.putLong("clock", this.clock);
		output.putInt("sheaves", this.sheaves);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.progress = input.getFloatOr("progress", 0.0F);
		this.clock = input.getLongOr("clock", -1L);
		this.sheaves = input.getIntOr("sheaves", 1);
	}
}
