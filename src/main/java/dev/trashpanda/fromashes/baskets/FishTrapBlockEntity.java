package dev.trashpanda.fromashes.baskets;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

public final class FishTrapBlockEntity extends BlockEntity {
	public static final ResourceKey<LootTable> CATCH = Ashes.key(Registries.LOOT_TABLE, "gameplay/fish_trap");
	public static final int ROOM = 3;
	/** On average, for a trap that has the water to itself. */
	private static final int TICKS_PER_FISH = 10_000;
	private static final float IN_WINTER = 0.3F;
	private static final int INTERVAL = 100;
	private static final int LONGEST_STEP = 24_000;
	/** Of the 45 blocks around it, at its own depth and just below and above. */
	private static final int WATER_NEEDED = 20;
	/** Traps this close catch the same fish. */
	private static final int SHARES_WITHIN = 8;

	private final NonNullList<ItemStack> fish = NonNullList.withSize(ROOM, ItemStack.EMPTY);
	private long clock = -1L;

	public FishTrapBlockEntity(final BlockPos pos, final BlockState state) {
		super(Baskets.FISH_TRAP_ENTITY, pos, state);
	}

	public ItemStack fish(final int place) {
		return this.fish.get(place);
	}

	void empty(final ServerLevel level, final Player player) {
		if (this.fish.stream().allMatch(ItemStack::isEmpty)) {
			player.sendOverlayMessage(Component.translatable(hasRoomToSwim(level, this.worldPosition) ? "message.from-ashes.fish_trap.empty" : "message.from-ashes.fish_trap.shallow"));
			return;
		}

		for (int place = 0; place < ROOM; place++) {
			player.getInventory().placeItemBackInInventory(this.fish.get(place), Prediction.SERVER_ONLY);
			this.fish.set(place, ItemStack.EMPTY);
		}

		level.playSound(null, this.worldPosition, SoundEvents.BUCKET_FILL_FISH, SoundSource.BLOCKS, 0.7F, 1.0F);
		this.show();
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final FishTrapBlockEntity trap) {
		if (!(world instanceof ServerLevel level) || (level.getGameTime() + pos.asLong()) % INTERVAL != 0) {
			return;
		}

		long now = level.getOverworldClockTime();
		long passed = trap.clock < 0L ? INTERVAL : Math.clamp(now - trap.clock, INTERVAL, LONGEST_STEP);
		trap.clock = now;
		trap.setChanged();
		float expected = (float) passed / TICKS_PER_FISH * (Seasons.now(level).season() == Season.WINTER ? IN_WINTER : 1.0F);
		int tries = (int) expected + (level.getRandom().nextFloat() < expected % 1.0F ? 1 : 0);
		if (tries > 0 && hasRoomToSwim(level, pos)) {
			int sharing = trapsAround(level, pos);
			for (int i = 0; i < tries; i++) {
				if (level.getRandom().nextInt(sharing) == 0) {
					trap.catchFish(level);
				}
			}
		}
	}

	public void catchFish(final ServerLevel level) {
		for (int place = 0; place < ROOM; place++) {
			if (this.fish.get(place).isEmpty()) {
				LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(this.worldPosition)).create(LootContextParamSets.CHEST);
				this.fish.set(place, level.getServer().reloadableRegistries().getLootTable(CATCH).getRandomItems(params).stream().findFirst().orElse(ItemStack.EMPTY));
				level.playSound(null, this.worldPosition, SoundEvents.FISH_SWIM, SoundSource.BLOCKS, 0.8F, 1.0F);
				this.show();
				return;
			}
		}
	}

	private static boolean hasRoomToSwim(final ServerLevel level, final BlockPos pos) {
		int water = 0;
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, 2))) {
			water += level.getFluidState(near).is(FluidTags.WATER) ? 1 : 0;
		}

		return water >= WATER_NEEDED;
	}

	/** This one included. */
	private static int trapsAround(final ServerLevel level, final BlockPos pos) {
		int traps = 0;
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-SHARES_WITHIN, -2, -SHARES_WITHIN), pos.offset(SHARES_WITHIN, 2, SHARES_WITHIN))) {
			traps += level.getBlockState(near).is(Baskets.FISH_TRAP) ? 1 : 0;
		}

		return Math.max(1, traps);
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
			Containers.dropContents(this.level, pos, this.fish);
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
		ContainerHelper.saveAllItems(output, this.fish, true);
		output.putLong("clock", this.clock);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.fish.clear();
		ContainerHelper.loadAllItems(input, this.fish);
		this.clock = input.getLongOr("clock", -1L);
	}
}
