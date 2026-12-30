package dev.trashpanda.fromashes.preserving;

import dev.trashpanda.fromashes.climate.Drying;
import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.core.FireStates;
import dev.trashpanda.fromashes.core.Rough;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Four things on a rack, each with its own time. */
public final class RackBlockEntity extends BlockEntity {
	public static final int PLACES = 4;
	/** Half a day of mild, dry weather. */
	static final int NEEDED = 12_000;
	/** Smoke is warm and never rained out. */
	private static final float SMOKE = 2.5F;
	private static final int LONGEST_STEP = 24_000;
	private static final int INTERVAL = 40;

	private final NonNullList<ItemStack> items = NonNullList.withSize(PLACES, ItemStack.EMPTY);
	private final int[] progress = new int[PLACES];
	/** The part of the progress that was smoke. */
	private final int[] smoke = new int[PLACES];
	private long clock;

	public RackBlockEntity(final BlockPos pos, final BlockState state) {
		super(Preserving.RACK_ENTITY, pos, state);
	}

	public ItemStack item(final int place) {
		return this.items.get(place);
	}

	void use(final ServerLevel level, final Player player, final ItemStack held) {
		if (held.isEmpty()) {
			this.take(level, player);
			return;
		}

		if (this.items.stream().noneMatch(Preserving::canHang)) {
			// Nothing was drying, so the time until now does not count.
			this.clock = level.getOverworldClockTime();
		}

		for (int place = 0; place < PLACES; place++) {
			if (this.items.get(place).isEmpty()) {
				this.items.set(place, held.consumeAndReturn(1, player));
				this.progress[place] = 0;
				this.smoke[place] = 0;
				BlockNoises.place(level, this.worldPosition, Blocks.OAK_LOG, 0.4F, 1.3F);
				this.show();
				return;
			}
		}

		player.sendOverlayMessage(Component.translatable("message.from-ashes.rack.full"));
	}

	/** Everything that is ready at once. When nothing is, it tells how long, or gives a piece back when you sneak. */
	private void take(final ServerLevel level, final Player player) {
		boolean taken = false;
		int furthest = -1;
		for (int place = 0; place < PLACES; place++) {
			ItemStack item = this.items.get(place);
			if (item.isEmpty()) {
				continue;
			}

			if (!Preserving.canHang(item)) {
				this.give(player, place);
				taken = true;
			} else if (furthest < 0 || this.progress[place] > this.progress[furthest]) {
				furthest = place;
			}
		}

		if (!taken && furthest >= 0) {
			if (!player.isSecondaryUseActive()) {
				player.sendOverlayMessage(Component.translatable(this.isSmoked(level) ? "message.from-ashes.rack.smoking" : "message.from-ashes.rack.drying",
					Rough.progress(this.progress[furthest] / (float) NEEDED)));
				return;
			}

			this.give(player, furthest);
			taken = true;
		}

		if (taken) {
			BlockNoises.place(level, this.worldPosition, Blocks.OAK_LOG, 0.4F, 1.6F);
			this.show();
		}
	}

	private void give(final Player player, final int place) {
		player.getInventory().placeItemBackInInventory(this.items.get(place), Prediction.SERVER_ONLY);
		this.items.set(place, ItemStack.EMPTY);
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final RackBlockEntity rack) {
		if (world instanceof ServerLevel level && (level.getGameTime() + pos.asLong()) % INTERVAL == 0) {
			if (rack.items.stream().anyMatch(Preserving::canHang)) {
				rack.dry(level);
				rack.clock = level.getOverworldClockTime();
				rack.setChanged();
			}
		}
	}

	private void dry(final ServerLevel level) {
		boolean smoked = this.isSmoked(level);
		int step = smoked ? (int) (SMOKE * Math.clamp(level.getOverworldClockTime() - this.clock, INTERVAL, LONGEST_STEP))
			: (int) Drying.since(level, this.worldPosition, this.clock, INTERVAL);
		boolean changed = false;
		for (int place = 0; place < PLACES; place++) {
			ItemStack item = this.items.get(place);
			if (!Preserving.canHang(item)) {
				continue;
			}

			this.progress[place] += step;
			this.smoke[place] += smoked ? step : 0;
			if (this.progress[place] >= NEEDED) {
				this.items.set(place, Preserving.result(item, 2 * this.smoke[place] >= this.progress[place]));
				changed = true;
			}
		}

		if (changed) {
			this.show();
		}
	}

	/** Charcoal gives no smoke to speak of. */
	private boolean isSmoked(final ServerLevel level) {
		BlockState below = level.getBlockState(this.worldPosition.below());
		return below.is(BlockTags.CAMPFIRES) && below.getValueOrElse(CampfireBlock.LIT, false) && !FireStates.burnsClean(below);
	}

	private void show() {
		this.setChanged();
		if (this.level != null) {
			this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
		}
	}

	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		if (this.level != null) {
			Containers.dropContents(this.level, pos, this.items);
		}
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(final HolderGetter.Provider registries) {
		return this.saveCustomOnly(registries);
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, this.items, true);
		output.putIntArray("progress", this.progress);
		output.putIntArray("smoke", this.smoke);
		output.putLong("clock", this.clock);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.items.clear();
		ContainerHelper.loadAllItems(input, this.items);
		copy(input, "progress", this.progress);
		copy(input, "smoke", this.smoke);
		this.clock = input.getLongOr("clock", 0L);
	}

	private static void copy(final ValueInput input, final String name, final int[] target) {
		input.getIntArray(name).ifPresent(values -> System.arraycopy(values, 0, target, 0, Math.min(PLACES, values.length)));
	}
}
