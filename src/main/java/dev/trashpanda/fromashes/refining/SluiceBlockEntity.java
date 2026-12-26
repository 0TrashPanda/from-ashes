package dev.trashpanda.fromashes.refining;

import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.core.WorkBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Arrays;

/** What still has to be washed, and what the water has sorted. It goes on by the clock, so also while nobody is near. */
public final class SluiceBlockEntity extends WorkBlockEntity {
	public static final int CRUSHED = 0;
	public static final int CLEAN = 1;
	public static final int GRIT = 2;
	/** Dust holds several minerals, and they do not go on one heap. */
	private static final int[] CLEAN_HEAPS = {CLEAN, 3, 4, 5};
	/** For a crushed piece. A full load takes two and a half minutes. */
	public static final int TICKS_PER_PIECE = 100;
	private static final int ROOM = 32;
	private static final int INTERVAL = 20;

	private long clock;

	public SluiceBlockEntity(final BlockPos pos, final BlockState state) {
		super(Refining.SLUICE_ENTITY, pos, state, 6);
	}

	void load(final ServerLevel level, final ServerPlayer player, final ItemStack held) {
		if (!this.heap(CRUSHED).isEmpty() && !this.heap(CRUSHED).is(held.getItem())) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.sluice.other"));
			return;
		}

		if (this.heap(CRUSHED).isEmpty()) {
			this.clock = level.getOverworldClockTime();
		}

		int room = held.getItem() instanceof DustItem ? held.getMaxStackSize() : ROOM;
		if (this.heap(CRUSHED).getCount() >= room) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.sluice.full"));
			return;
		}

		this.fill(CRUSHED, held, room, player);
		// Out with what is done, so it never mixes or overflows.
		this.giveSorted(player);
		BlockNoises.place(level, this.worldPosition, Blocks.GRAVEL, 0.6F, 1.1F);
		if (!this.getBlockState().getValue(SluiceBlock.RUNNING)) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.sluice.dry"));
		}

		this.show();
	}

	/** What is sorted. Sneak to take the rest too. */
	void take(final ServerLevel level, final ServerPlayer player) {
		boolean all = player.isSecondaryUseActive();
		int left = this.heap(CRUSHED).getCount();
		if (this.isAllUnsorted() && !(all && left > 0)) {
			String message = !this.getBlockState().getValue(SluiceBlock.RUNNING) ? "dry" : left > 0 ? "washing" : "empty";
			player.sendOverlayMessage(Component.translatable("message.from-ashes.sluice." + message, left));
			return;
		}

		this.giveSorted(player);
		if (all) {
			this.give(player, CRUSHED);
		} else if (left > 0) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.sluice.washing", left));
		}

		BlockNoises.place(level, this.worldPosition, Blocks.GRAVEL, 0.5F, 1.2F);
		this.show();
	}

	private boolean isAllUnsorted() {
		return this.heap(GRIT).isEmpty() && Arrays.stream(CLEAN_HEAPS).allMatch(heap -> this.heap(heap).isEmpty());
	}

	private void giveSorted(final ServerPlayer player) {
		for (int heap : CLEAN_HEAPS) {
			this.give(player, heap);
		}

		this.give(player, GRIT);
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final SluiceBlockEntity sluice) {
		if (!(world instanceof ServerLevel level) || (level.getGameTime() + pos.asLong()) % INTERVAL != 0) {
			return;
		}

		boolean fed = SluiceBlock.isFed(level, pos, state);
		if (fed != state.getValue(SluiceBlock.RUNNING)) {
			level.setBlock(pos, state.setValue(SluiceBlock.RUNNING, fed), Block.UPDATE_ALL);
		}

		sluice.wash(level, fed);
	}

	private void wash(final ServerLevel level, final boolean fed) {
		long now = level.getOverworldClockTime();
		if (!(this.heap(CRUSHED).getItem() instanceof Washable washable)) {
			return;
		}

		if (!fed || now < this.clock) {
			this.clock = now;
			this.setChanged();
			return;
		}

		int ticks = TICKS_PER_PIECE / washable.atOnce();
		int pieces = (int) Math.min((now - this.clock) / ticks, this.heap(CRUSHED).getCount());
		if (pieces == 0) {
			return;
		}

		this.clock += (long) pieces * ticks;
		for (int i = 0; i < pieces; i++) {
			ItemStack sorted = washable.sort(Method.SLUICE, level.getRandom());
			this.add(sorted.is(Refining.GRIT) ? GRIT : this.cleanHeap(sorted), sorted);
		}

		this.heap(CRUSHED).shrink(pieces);
		this.show();
	}

	private int cleanHeap(final ItemStack sorted) {
		return Arrays.stream(CLEAN_HEAPS).filter(heap -> this.heap(heap).isEmpty() || this.heap(heap).is(sorted.getItem())).findFirst().orElseThrow();
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.putLong("clock", this.clock);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.clock = input.getLongOr("clock", 0L);
	}
}
