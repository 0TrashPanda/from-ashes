package dev.trashpanda.fromashes.boats;

import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.core.Rough;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** How far a boat is: strokes of the axe, and how long it has burnt. */
public final class UnfinishedBoatBlockEntity extends BlockEntity {
	/** To hollow it out, and again to scrape out what is charred. */
	static final int STROKES = 5;
	/** Holding the button is as fast as clicking. */
	static final int TICKS_PER_STROKE = 10;
	/** A quarter of a day. */
	private static final int BURNS = 6_000;
	private static final int INTERVAL = 40;
	private static final int LONGEST_STEP = 24_000;
	/** Looks in the rain until the fire drowns, on average. */
	private static final int RAIN_WINS = 12;

	private int strokes;
	private int burnt;
	private long clock;
	private long nextStroke;

	public UnfinishedBoatBlockEntity(final BlockPos pos, final BlockState state) {
		super(Boats.UNFINISHED_ENTITY, pos, state);
	}

	private BlockPos otherHalf() {
		return this.worldPosition.relative(this.getBlockState().getValue(UnfinishedBoatBlock.FACING));
	}

	void work(final ServerLevel level, final Player player) {
		BlockState state = this.getBlockState();
		UnfinishedBoatBlock.Stage stage = state.getValue(UnfinishedBoatBlock.STAGE);
		if (stage == UnfinishedBoatBlock.Stage.HOLLOW) {
			this.describe(player);
			return;
		}

		if (level.getGameTime() < this.nextStroke) {
			return;
		}

		this.nextStroke = level.getGameTime() + TICKS_PER_STROKE;
		this.strokes++;
		CuttingTools.wear(player.getMainHandItem(), player);
		BlockNoises.place(level, this.worldPosition, stage == UnfinishedBoatBlock.Stage.CUT ? Blocks.OAK_LOG : Blocks.GRAVEL, 0.8F, 0.8F + 0.2F * level.getRandom().nextFloat());
		for (BlockPos half : new BlockPos[]{this.worldPosition, this.otherHalf()}) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, stage == UnfinishedBoatBlock.Stage.CUT ? Blocks.STRIPPED_OAK_LOG.defaultBlockState() : Blocks.COAL_BLOCK.defaultBlockState()),
				half.getX() + 0.5, half.getY() + 0.8, half.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.05);
		}

		this.setChanged();
		if (this.strokes < STROKES) {
			return;
		}

		this.strokes = 0;
		if (stage == UnfinishedBoatBlock.Stage.CUT) {
			this.become(level, state.setValue(UnfinishedBoatBlock.STAGE, UnfinishedBoatBlock.Stage.HOLLOW));
			this.describe(player);
		} else {
			this.finish(level, state);
		}
	}

	private void finish(final ServerLevel level, final BlockState state) {
		BlockPos pos = this.worldPosition;
		BlockPos other = this.otherHalf();
		level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		level.updateNeighborsAt(other, state.getBlock());
		Block.popResource(level, pos, new ItemStack(state.getValue(UnfinishedBoatBlock.WOOD).boat()));
	}

	void light(final ServerLevel level) {
		this.clock = level.getOverworldClockTime();
		this.become(level, this.getBlockState().setValue(UnfinishedBoatBlock.LIT, true));
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final UnfinishedBoatBlockEntity boat) {
		if (world instanceof ServerLevel level && (level.getGameTime() + pos.asLong()) % INTERVAL == 0) {
			boat.burn(level, state);
		}
	}

	private void burn(final ServerLevel level, final BlockState state) {
		if (UnfinishedBoatBlock.isRainedOn(level, this.worldPosition, state) && level.getRandom().nextInt(RAIN_WINS) == 0) {
			level.playSound(null, this.worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.0F);
			this.become(level, state.setValue(UnfinishedBoatBlock.LIT, false));
			return;
		}

		long now = level.getOverworldClockTime();
		this.burnt += (int) Math.clamp(now - this.clock, INTERVAL, LONGEST_STEP);
		this.clock = now;
		if (this.burnt >= BURNS) {
			level.playSound(null, this.worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.25F, 0.8F);
			this.become(level, state.setValue(UnfinishedBoatBlock.STAGE, UnfinishedBoatBlock.Stage.CHARRED).setValue(UnfinishedBoatBlock.LIT, false));
		}

		this.setChanged();
	}

	/** Changes both halves. */
	private void become(final ServerLevel level, final BlockState state) {
		BlockPos other = this.otherHalf();
		level.setBlock(this.worldPosition, state, Block.UPDATE_ALL);
		level.setBlock(other, state.setValue(UnfinishedBoatBlock.FACING, state.getValue(UnfinishedBoatBlock.FACING).getOpposite()), Block.UPDATE_ALL);
		this.setChanged();
	}

	void describe(final Player player) {
		BlockState state = this.getBlockState();
		String message = state.getValue(UnfinishedBoatBlock.LIT) ? "burning" : switch (state.getValue(UnfinishedBoatBlock.STAGE)) {
			case CUT -> "cut";
			case HOLLOW -> this.burnt > 0 ? "went_out" : "hollow";
			case CHARRED -> "charred";
		};
		player.sendOverlayMessage(Component.translatable("message.from-ashes.boat." + message, Rough.progress(this.burnt / (float) BURNS)));
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("strokes", this.strokes);
		output.putInt("burnt", this.burnt);
		output.putLong("clock", this.clock);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.strokes = input.getIntOr("strokes", 0);
		this.burnt = input.getIntOr("burnt", 0);
		this.clock = input.getLongOr("clock", 0L);
	}
}
