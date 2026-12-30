package dev.trashpanda.fromashes.charcoal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** How long a pile has glowed, and how long air has got to it. Goes on by the clock, also while nobody is near. */
public final class WoodpileBlockEntity extends BlockEntity {
	/** A third of a day. */
	public static final int NEEDED = 8_000;
	/** From here on it is worth something when it is dug out. */
	public static final int CHARS = 5_000;
	/** Half a minute to close the hole. */
	public static final int BURNS_UP = 600;
	private static final int INTERVAL = 20;

	private int glowed;
	private int inTheOpen;
	private long clock;

	public WoodpileBlockEntity(final BlockPos pos, final BlockState state) {
		super(Charcoal.WOODPILE_ENTITY, pos, state);
	}

	void startGlowing(final ServerLevel level) {
		this.clock = level.getOverworldClockTime();
		this.setChanged();
		level.setBlock(this.worldPosition, this.getBlockState().setValue(WoodpileBlock.LIT, true), Block.UPDATE_ALL);
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final WoodpileBlockEntity pile) {
		if (!(world instanceof ServerLevel level) || (level.getGameTime() + pos.asLong()) % INTERVAL != 0) {
			return;
		}

		long now = level.getOverworldClockTime();
		pile.glowed += (int) Math.clamp(now - pile.clock, INTERVAL, NEEDED);
		pile.clock = now;
		pile.setChanged();
		if (WoodpileBlock.openSides(level, pos) > 0) {
			// Counted while somebody is near, so nothing is lost because a chunk was not there.
			pile.inTheOpen += INTERVAL;
			level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 6, 0.45, 0.45, 0.45, 0.01);
			level.playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.7F, 1.0F);
			if (pile.inTheOpen >= BURNS_UP) {
				level.removeBlock(pos, false);
				level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 0.7F);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 20, 0.35, 0.35, 0.35, 0.02);
				return;
			}
		} else {
			pile.inTheOpen = 0;
		}

		if (pile.glowed >= NEEDED) {
			level.setBlock(pos, Charcoal.CHARCOAL_HEAP.defaultBlockState(), Block.UPDATE_ALL);
			level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.2F, 0.6F);
		} else if (pile.glowed >= CHARS && !state.getValue(WoodpileBlock.CHARRED)) {
			level.setBlock(pos, state.setValue(WoodpileBlock.CHARRED, true), Block.UPDATE_ALL);
		}
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("glowed", this.glowed);
		output.putInt("in_the_open", this.inTheOpen);
		output.putLong("clock", this.clock);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.glowed = input.getIntOr("glowed", 0);
		this.inTheOpen = input.getIntOr("in_the_open", 0);
		this.clock = input.getLongOr("clock", 0L);
	}
}
