package dev.trashpanda.fromashes.traps;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Remembers the bait on a trap, and who is caught in it. */
public final class TrapBlockEntity extends BlockEntity {
	/** How long an animal holds out in a snare. */
	static final int HOLDS_OUT = 3_600;
	private static final int STRUGGLE = 50;
	private static final float TEARS_LOOSE = 0.02F;
	private static final float SNARE_WEARS_OUT = 0.25F;
	private static final int GIVE_UP_LOOKING = 100;

	private ItemStack bait = ItemStack.EMPTY;
	private @Nullable UUID captive;
	private int held;
	private int missing;

	public TrapBlockEntity(final BlockPos pos, final BlockState state) {
		super(Traps.BLOCK_ENTITY, pos, state);
	}

	public ItemStack bait() {
		return this.bait;
	}

	/** Whether it can catch something. */
	boolean isArmed() {
		return !this.bait.isEmpty() && (!this.getBlockState().is(Traps.SNARE) || this.getBlockState().getValue(SnareBlock.STAGE) == SnareBlock.Stage.SET);
	}

	/** Lays food on the trap, or takes it off with an empty hand. */
	InteractionResult use(final Player player, final ItemStack held) {
		if (this.bait.isEmpty() ? !held.is(Traps.BAIT) : !held.isEmpty()) {
			return InteractionResult.PASS;
		}

		if (this.level instanceof ServerLevel server) {
			if (this.bait.isEmpty()) {
				this.bait = held.consumeAndReturn(1, player);
				player.sendOverlayMessage(Component.translatable("message.from-ashes.traps.baited"));
			} else {
				player.getInventory().placeItemBackInInventory(this.bait, Prediction.SERVER_ONLY);
				this.bait = ItemStack.EMPTY;
			}

			server.playSound(null, this.worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.4F, 1.4F);
			this.show();
		}

		return InteractionResult.SUCCESS;
	}

	void eatBait() {
		this.bait = ItemStack.EMPTY;
		this.show();
	}

	void hold(final LivingEntity animal) {
		this.captive = animal.getUUID();
		this.held = 0;
		this.missing = 0;
		this.eatBait();
	}

	boolean holds(final LivingEntity animal) {
		return animal.getUUID().equals(this.captive);
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final TrapBlockEntity trap) {
		if (trap.captive == null || !(world instanceof ServerLevel level)) {
			return;
		}

		if (!(level.getEntity(trap.captive) instanceof LivingEntity animal)) {
			// Entities load a little later than blocks.
			if (++trap.missing > GIVE_UP_LOOKING) {
				trap.release(level);
			}

			return;
		}

		trap.missing = 0;
		if (!animal.isAlive()) {
			trap.release(level);
			return;
		}

		Vec3 middle = Vec3.atBottomCenterOf(pos);
		if (animal.position().distanceToSqr(middle) > 0.25) {
			animal.teleportTo(middle.x, middle.y, middle.z);
		}

		if (++trap.held % STRUGGLE != 0) {
			return;
		}

		trap.setChanged();
		level.playSound(null, pos, SoundEvents.LEAD_TIED, SoundSource.BLOCKS, 0.5F, 0.8F + 0.3F * level.getRandom().nextFloat());
		if (animal.is(Traps.BREAKS_SNARES) && level.getRandom().nextFloat() < TEARS_LOOSE) {
			trap.captive = null;
			level.destroyBlock(pos, false);
			Block.popResource(level, pos, new ItemStack(Items.STICK));
		} else if (trap.held >= HOLDS_OUT) {
			animal.hurtServer(level, level.damageSources().source(Traps.SNARE_DAMAGE), 10.0F * animal.getMaxHealth());
			trap.release(level);
		}
	}

	/** Lets go of the animal, dead or alive. Sometimes the cord does not survive it. */
	void release(final ServerLevel level) {
		this.captive = null;
		this.setChanged();
		if (level.getRandom().nextFloat() < SNARE_WEARS_OUT) {
			level.destroyBlock(this.worldPosition, false);
			Block.popResource(level, this.worldPosition, new ItemStack(Items.STICK));
		} else {
			level.setBlock(this.worldPosition, this.getBlockState().setValue(SnareBlock.STAGE, SnareBlock.Stage.SPRUNG), Block.UPDATE_ALL);
		}
	}

	private void show() {
		this.setChanged();
		if (this.level != null) {
			this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
		}
	}

	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		if (this.level != null && !this.bait.isEmpty()) {
			Block.popResource(this.level, pos, this.bait);
			this.bait = ItemStack.EMPTY;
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
		output.store("bait", ItemStack.OPTIONAL_CODEC, this.bait);
		output.storeNullable("captive", UUIDUtil.CODEC, this.captive);
		output.putInt("held", this.held);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.bait = input.read("bait", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
		this.captive = input.read("captive", UUIDUtil.CODEC).orElse(null);
		this.held = input.getIntOr("held", 0);
	}
}
