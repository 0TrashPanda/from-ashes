package dev.trashpanda.fromashes.lamp;

import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.Rough;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** What a lamp has left. It burns by the clock, like a campfire, so also through a night's sleep and while nobody is near. */
public final class LampBlockEntity extends BlockEntity {
	/** One lump of fat: a day and a night. */
	public static final int LUMP = 24_000;
	/** Raw fat: only just the longest night. */
	static final int RAW_LUMP = 16_000;
	static final int LUMPS = 3;
	private static final int INTERVAL = 20;
	private static final int ALMOST_EMPTY = 1_800;

	private int left;
	/** How much of that is raw fat, which burns first. */
	private int smokes;
	private long clock;

	public LampBlockEntity(final BlockPos pos, final BlockState state) {
		super(Lamps.LAMP_ENTITY, pos, state);
	}

	static int lumps(final int left) {
		return Math.min(LUMPS, Math.ceilDiv(left, LUMP));
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final LampBlockEntity lamp) {
		if (!(world instanceof ServerLevel level) || (level.getGameTime() + pos.asLong()) % INTERVAL != 0) {
			return;
		}

		long now = level.getOverworldClockTime();
		int passed = (int) Math.clamp(now - lamp.clock, INTERVAL, LUMPS * LUMP);
		lamp.clock = now;
		if (AshesConfig.get().firesBurnOut) {
			lamp.left = Math.max(0, lamp.left - passed);
			lamp.smokes = Math.max(0, lamp.smokes - passed);
		}

		if (lamp.left == 0 || !state.getValue(LampBlock.SHADED) && level.isRainingAt(pos)) {
			lamp.putOut(level);
			level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.2F, 1.6F);
		} else {
			lamp.show(true);
		}
	}

	void light(final ServerLevel level) {
		this.clock = level.getOverworldClockTime();
		this.show(true);
		level.gameEvent(null, GameEvent.BLOCK_CHANGE, this.worldPosition);
	}

	void putOut(final ServerLevel level) {
		this.show(false);
		level.gameEvent(null, GameEvent.BLOCK_CHANGE, this.worldPosition);
	}

	/** Only takes what fits, so no fat is wasted. */
	void fill(final ServerLevel level, final Player player, final ItemStack fat) {
		if (this.left > (LUMPS - 1) * LUMP) {
			return;
		}

		if (fat.is(Lamps.SMOKY_FUEL)) {
			this.left += RAW_LUMP;
			this.smokes += RAW_LUMP;
		} else {
			this.left += LUMP;
		}

		ItemStackTemplate vessel = fat.getItem().getCraftingRemainder();
		fat.consume(1, player);
		if (vessel != null && !player.hasInfiniteMaterials()) {
			player.getInventory().placeItemBackInInventory(vessel.create(), Prediction.SERVER_ONLY);
		}

		this.show(this.getBlockState().getValue(LampBlock.LIT));
		level.playSound(null, this.worldPosition, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.6F, 1.3F);
	}

	private void show(final boolean lit) {
		this.setChanged();
		BlockState state = this.getBlockState().setValue(LampBlock.LIT, lit).setValue(LampBlock.FAT, lumps(this.left)).setValue(LampBlock.SMOKY, this.smokes > 0);
		if (this.level != null && state != this.getBlockState()) {
			this.level.setBlock(this.worldPosition, state, Block.UPDATE_ALL);
		}
	}

	Component describe() {
		return describe(this.left, this.getBlockState().getValue(LampBlock.LIT));
	}

	static Component describe(final int left, final boolean lit) {
		return left == 0 ? message("empty") : left < ALMOST_EMPTY ? message("almost_empty") : message(lit ? "burns" : "left", Rough.lasting(left));
	}

	static Component message(final String name, final Object... values) {
		return Component.translatable("message.from-ashes.lamp." + name, values);
	}

	@Override
	protected void applyImplicitComponents(final DataComponentGetter components) {
		super.applyImplicitComponents(components);
		this.left = Math.min(LUMPS * LUMP, components.getOrDefault(Lamps.LEFT, 0));
		this.smokes = Math.min(this.left, components.getOrDefault(Lamps.SMOKES, 0));
	}

	@Override
	protected void collectImplicitComponents(final DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		if (this.left > 0) {
			components.set(Lamps.LEFT, this.left);
		}

		if (this.smokes > 0) {
			components.set(Lamps.SMOKES, this.smokes);
		}

		if (this.getBlockState().getValue(LampBlock.SHADED)) {
			components.set(Lamps.SHADE, true);
		}
	}

	@Override
	public void removeComponentsFromTag(final ValueOutput output) {
		super.removeComponentsFromTag(output);
		output.discard("left");
		output.discard("smokes");
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("left", this.left);
		output.putInt("smokes", this.smokes);
		output.putLong("clock", this.clock);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.left = input.getIntOr("left", 0);
		this.smokes = input.getIntOr("smokes", 0);
		this.clock = input.getLongOr("clock", 0L);
	}
}
