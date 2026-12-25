package dev.trashpanda.fromashes.kiln;

import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.core.Rough;
import dev.trashpanda.fromashes.core.WorkBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Four places above one fire. Each has its own time, and it only counts while the kiln is hot enough for it. */
public final class KilnBlockEntity extends WorkBlockEntity {
	public static final int PLACES = 4;
	private static final int LONGEST_STEP = 24_000;

	private final int[] progress = new int[PLACES];
	private KilnFire fire = KilnFire.OUT;
	private long clock;

	public KilnBlockEntity(final BlockPos pos, final BlockState state) {
		super(Kilns.KILN_ENTITY, pos, state, PLACES);
	}

	public float heat() {
		return this.fire.heat();
	}

	void feed(final ServerLevel level, final Player player, final ItemStack held) {
		if (!this.fire.hasRoom()) {
			player.sendOverlayMessage(message("fuel_full"));
			return;
		}

		this.fire = this.fire.fed(held.is(Kilns.CHARCOAL));
		held.consume(1, player);
		BlockNoises.place(level, this.worldPosition, held.is(Kilns.CHARCOAL) ? Blocks.GRAVEL : Blocks.OAK_LOG, 0.6F, 0.9F);
		this.become(level, KilnBlock.FUELED, true);
		player.sendOverlayMessage(this.describe());
	}

	void put(final ServerLevel level, final Player player, final ItemStack held) {
		Firing firing = Kilns.firing(held);
		if (firing == null) {
			return;
		}

		if (held.getCount() < firing.count()) {
			player.sendOverlayMessage(message("too_few", firing.count()));
			return;
		}

		for (int place = 0; place < PLACES; place++) {
			if (this.heap(place).isEmpty()) {
				this.fill(place, held, firing.count(), player);
				this.progress[place] = 0;
				BlockNoises.place(level, this.worldPosition, Blocks.DECORATED_POT, 0.5F, 1.2F);
				this.show();
				return;
			}
		}

		player.sendOverlayMessage(message("full"));
	}

	/** What is done. Sneak to take the rest out too. */
	void take(final ServerLevel level, final Player player) {
		boolean taken = false;
		for (int place = 0; place < PLACES; place++) {
			ItemStack item = this.heap(place);
			if (!item.isEmpty() && (player.isSecondaryUseActive() || Kilns.firing(item) == null)) {
				this.give(player, place);
				this.progress[place] = 0;
				taken = true;
			}
		}

		if (taken) {
			BlockNoises.place(level, this.worldPosition, Blocks.DECORATED_POT, 0.5F, 1.4F);
			this.show();
		} else {
			player.sendOverlayMessage(this.describe());
		}
	}

	void light(final ServerLevel level) {
		this.clock = level.getOverworldClockTime();
		this.become(level, KilnBlock.LIT, true);
	}

	void blow(final ServerLevel level) {
		this.fire = this.fire.blown();
		this.setChanged();
		BlockPos pos = this.worldPosition;
		level.playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.6F, 1.5F + 0.3F * level.getRandom().nextFloat());
		level.sendParticles(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 4, 0.15, 0.1, 0.15, 0.03);
	}

	/** The colour of the glow tells how hot it is, as it always has. */
	Component describe() {
		if (!this.getBlockState().getValue(KilnBlock.LIT) && this.fire.heat() < 100.0F) {
			return this.fire.fuel() == 0 ? message("no_fuel") : message("ready", Math.max(1, this.fire.fuel() / 1_200));
		}

		float heat = this.fire.heat();
		String glow = heat < 450 ? "warm" : heat < 700 ? "dark_red" : heat < 900 ? "red" : heat < KilnFire.COPPER_MELTS ? "orange" : "yellow";
		MutableComponent text = message("glow." + glow);
		float furthest = -1.0F;
		boolean tooCool = false;
		for (int place = 0; place < PLACES; place++) {
			Firing firing = Kilns.firing(this.heap(place));
			if (firing != null) {
				tooCool |= this.fire.heat() < firing.heat();
				furthest = Math.max(furthest, this.progress[place] / (float) firing.ticks());
			}
		}

		if (tooCool) {
			text.append(message("too_cool"));
		} else if (furthest >= 0.0F) {
			text.append(message("done", Rough.progress(furthest)));
		}

		return text;
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final KilnBlockEntity kiln) {
		if (!(world instanceof ServerLevel level) || (level.getGameTime() + pos.asLong()) % KilnFire.STEP != 0) {
			return;
		}

		long now = level.getOverworldClockTime();
		boolean lit = state.getValue(KilnBlock.LIT);
		if (!lit && kiln.fire.heat() < KilnFire.COLD + 1.0F) {
			kiln.clock = now;
			return;
		}

		boolean finished = false;
		int steps = (int) (Math.clamp(now - kiln.clock, KilnFire.STEP, LONGEST_STEP) / KilnFire.STEP);
		for (int step = 0; step < steps; step++) {
			kiln.fire = kiln.fire.after(lit);
			finished |= kiln.bake();
		}

		kiln.clock = now;
		kiln.setChanged();
		if (finished) {
			level.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.8F, 0.8F);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.01);
			kiln.show();
		}

		if (lit && kiln.fire.fuel() == 0) {
			level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 0.8F);
			level.setBlock(pos, state.setValue(KilnBlock.LIT, false).setValue(KilnBlock.FUELED, false), Block.UPDATE_ALL);
		}
	}

	private boolean bake() {
		boolean finished = false;
		for (int place = 0; place < PLACES; place++) {
			Firing firing = Kilns.firing(this.heap(place));
			if (firing != null && this.fire.heat() >= firing.heat()) {
				this.progress[place] += KilnFire.STEP;
				if (this.progress[place] >= firing.ticks()) {
					this.set(place, new ItemStack(firing.to(), firing.made()));
					this.progress[place] = 0;
					finished = true;
				}
			}
		}

		return finished;
	}

	private void become(final ServerLevel level, final BooleanProperty property, final boolean value) {
		level.setBlock(this.worldPosition, this.getBlockState().setValue(property, value), Block.UPDATE_ALL);
		this.setChanged();
	}

	private static MutableComponent message(final String name, final Object... values) {
		return Component.translatable("message.from-ashes.kiln." + name, values);
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.putIntArray("progress", this.progress);
		output.putFloat("heat", this.fire.heat());
		output.putInt("wood", this.fire.wood());
		output.putInt("charcoal", this.fire.charcoal());
		output.putFloat("air", this.fire.air());
		output.putLong("clock", this.clock);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		input.getIntArray("progress").ifPresent(values -> System.arraycopy(values, 0, this.progress, 0, Math.min(PLACES, values.length)));
		this.fire = new KilnFire(input.getFloatOr("heat", KilnFire.COLD), input.getIntOr("wood", 0), input.getIntOr("charcoal", 0), input.getFloatOr("air", 0.0F));
		this.clock = input.getLongOr("clock", 0L);
	}
}
