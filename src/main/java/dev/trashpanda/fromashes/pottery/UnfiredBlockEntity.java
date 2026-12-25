package dev.trashpanda.fromashes.pottery;

import dev.trashpanda.fromashes.climate.Drying;
import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.core.Rough;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.List;

/** How dry a pot is, the wood on it, and how long that has burnt. */
public final class UnfiredBlockEntity extends BlockEntity {
	/** Ticks of mild weather. */
	private static final float DRY = 7_200.0F;
	/** A quarter of a day in the fire. */
	private static final float HARD = 6_000.0F;
	private static final float TEMPER_HELPS = 2.0F;
	private static final int INTERVAL = 40;
	private static final int LONGEST_STEP = 24_000;
	/** Looks in the rain until a fire drowns or dry clay is soft again, on average. */
	private static final int RAIN_WINS = 12;

	private final List<ItemStack> wood = new ArrayList<>();
	/** Towards dry, and after that towards hard. */
	private float progress;
	private long clock;

	public UnfiredBlockEntity(final BlockPos pos, final BlockState state) {
		super(Pottery.UNFIRED_ENTITY, pos, state);
	}

	void use(final ServerLevel level, final Player player, final ItemStack held) {
		BlockState state = this.getBlockState();
		UnfiredBlock.Stage stage = state.getValue(UnfiredBlock.STAGE);
		if (state.getValue(UnfiredBlock.LIT)) {
			say(player, "burning", Rough.progress(this.progress / HARD));
		} else if (stage == UnfiredBlock.Stage.WET) {
			say(player, held.isEmpty() ? "drying" : "damp", Rough.progress(this.progress / DRY));
		} else if (held.isEmpty()) {
			this.takeAway(level, player, state, stage);
		} else if (stage == UnfiredBlock.Stage.READY) {
			say(player, "ready");
		} else if (!UnfiredBlock.isInPit(level, this.worldPosition)) {
			say(player, "no_pit");
		} else {
			this.wood.add(held.consumeAndReturn(1, player));
			this.become(level, state.setValue(UnfiredBlock.STAGE, stage == UnfiredBlock.Stage.DRY ? UnfiredBlock.Stage.STACKED : UnfiredBlock.Stage.READY));
			BlockNoises.place(level, this.worldPosition, Blocks.OAK_LOG, 0.7F, 0.9F);
			say(player, stage == UnfiredBlock.Stage.DRY ? "stacked" : "ready");
		}
	}

	/** The wood first, then the pot itself. */
	private void takeAway(final ServerLevel level, final Player player, final BlockState state, final UnfiredBlock.Stage stage) {
		if (stage == UnfiredBlock.Stage.DRY) {
			ItemStack pot = new ItemStack(Pottery.unfired(state.getValue(UnfiredBlock.SHAPE)));
			if (state.getValue(UnfiredBlock.TEMPERED)) {
				// So that it looks the same where it is put down.
				pot.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(UnfiredBlock.TEMPERED, true));
			}

			player.getInventory().placeItemBackInInventory(pot, Prediction.SERVER_ONLY);
			level.removeBlock(this.worldPosition, false);
			BlockNoises.place(level, this.worldPosition, Blocks.DECORATED_POT, 0.5F, 1.2F);
			return;
		}

		if (!this.wood.isEmpty()) {
			player.getInventory().placeItemBackInInventory(this.wood.removeLast(), Prediction.SERVER_ONLY);
		}

		this.become(level, state.setValue(UnfiredBlock.STAGE, stage == UnfiredBlock.Stage.READY ? UnfiredBlock.Stage.STACKED : UnfiredBlock.Stage.DRY));
		BlockNoises.place(level, this.worldPosition, Blocks.OAK_LOG, 0.7F, 0.9F);
	}

	void startBurning(final ServerLevel level) {
		this.clock = level.getOverworldClockTime();
		this.become(level, this.getBlockState().setValue(UnfiredBlock.LIT, true));
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final UnfiredBlockEntity pot) {
		if (!(world instanceof ServerLevel level) || (level.getGameTime() + pos.asLong()) % INTERVAL != 0) {
			return;
		}

		boolean rain = level.isRainingAt(pos.above());
		boolean rainWins = rain && level.getRandom().nextInt(RAIN_WINS) == 0;
		long now = level.getOverworldClockTime();
		if (pot.clock == 0L) {
			// Just made: the time before that does not dry it.
			pot.clock = now;
		}

		if (state.getValue(UnfiredBlock.LIT)) {
			pot.burn(level, state, now, rainWins);
		} else if (state.getValue(UnfiredBlock.STAGE) == UnfiredBlock.Stage.WET) {
			// After a long time away the weather of all that time counts, not that of now.
			if (!rain || now - pot.clock > 2L * INTERVAL) {
				pot.progress += Drying.since(level, pos, pot.clock, INTERVAL) * (state.getValue(UnfiredBlock.TEMPERED) ? TEMPER_HELPS : 1.0F);
			}

			if (pot.progress >= DRY) {
				pot.progress = 0.0F;
				pot.become(level, state.setValue(UnfiredBlock.STAGE, UnfiredBlock.Stage.DRY));
			}
		} else if (rainWins && state.getValue(UnfiredBlock.STAGE) == UnfiredBlock.Stage.DRY) {
			pot.progress = 0.0F;
			pot.become(level, state.setValue(UnfiredBlock.STAGE, UnfiredBlock.Stage.WET));
		}

		pot.clock = now;
		pot.setChanged();
	}

	private void burn(final ServerLevel level, final BlockState state, final long now, final boolean rainWins) {
		BlockPos pos = this.worldPosition;
		if (rainWins) {
			level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.0F);
			this.become(level, state.setValue(UnfiredBlock.LIT, false));
			return;
		}

		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockState next = level.getBlockState(pos.relative(side));
			if (next.is(Pottery.UNFIRED) && Pottery.UNFIRED.canIgnite(next)) {
				Pottery.UNFIRED.ignite(level, pos.relative(side), next);
			}
		}

		this.progress += Math.clamp(now - this.clock, INTERVAL, LONGEST_STEP);
		if (this.progress >= HARD) {
			this.wood.clear();
			BlockNoises.place(level, pos, Blocks.DECORATED_POT, 0.8F, 1.0F);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 10, 0.25, 0.1, 0.25, 0.01);
			level.setBlock(pos, Pottery.FIRED.defaultBlockState().setValue(UnfiredBlock.SHAPE, state.getValue(UnfiredBlock.SHAPE)), Block.UPDATE_ALL);
		}
	}

	private void become(final ServerLevel level, final BlockState state) {
		level.setBlock(this.worldPosition, state, Block.UPDATE_ALL);
		this.setChanged();
	}

	private static void say(final Player player, final String message, final Object... values) {
		player.sendOverlayMessage(Component.translatable("message.from-ashes.pottery." + message, values));
	}

	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		if (this.level != null && !state.getValue(UnfiredBlock.LIT)) {
			this.wood.forEach(log -> Block.popResource(this.level, pos, log));
		}

		this.wood.clear();
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.store("wood", ItemStack.CODEC.listOf(), this.wood);
		output.putFloat("progress", this.progress);
		output.putLong("clock", this.clock);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.wood.clear();
		input.read("wood", ItemStack.CODEC.listOf()).ifPresent(this.wood::addAll);
		this.progress = input.getFloatOr("progress", 0.0F);
		this.clock = input.getLongOr("clock", 0L);
	}
}
