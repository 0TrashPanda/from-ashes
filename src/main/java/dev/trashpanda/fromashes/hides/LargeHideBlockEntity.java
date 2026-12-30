package dev.trashpanda.fromashes.hides;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.climate.Drying;
import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.core.Rough;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The work on a hide in a large frame. How far each quarter is, everybody can see: that is in the blocks. */
public final class LargeHideBlockEntity extends BlockEntity {
	private final int[] strokes = new int[Quarters.COUNT];
	private float dried;
	private long clock;
	/** For each person, so two of them work twice as fast. */
	private final Map<UUID, Long> nextStroke = new HashMap<>();
	private long rest;

	public LargeHideBlockEntity(final BlockPos pos, final BlockState state) {
		super(Hides.LARGE_BLOCK_ENTITY, pos, state);
	}

	private BlockPos at(final int quarter) {
		return LargeFrameBlock.at(this.worldPosition, this.getBlockState().getValue(LargeFrameBlock.FACING), quarter);
	}

	/** All four, or null if a command took one away. */
	private BlockState @Nullable [] quarters(final Level level) {
		BlockState[] quarters = new BlockState[Quarters.COUNT];
		for (int quarter = 0; quarter < Quarters.COUNT; quarter++) {
			quarters[quarter] = level.getBlockState(this.at(quarter));
			if (!LargeFrameBlock.isPart(quarters[quarter], this.getBlockState(), quarter)) {
				return null;
			}
		}

		return quarters;
	}

	/** Everything you can do to it. Returns false when the held item has nothing to do with hides. */
	boolean use(final ServerLevel level, final Player player, final ItemStack held, final int at) {
		BlockState[] quarters = this.quarters(level);
		if (quarters == null) {
			return false;
		}

		HideStage[] stages = Arrays.stream(quarters).map(state -> state.getValue(LargeFrameBlock.STAGE)).toArray(HideStage[]::new);
		if (stages[0] == HideStage.EMPTY) {
			return this.useEmpty(level, player, held, quarters, at);
		} else if (stages[0].isDone() || held.isEmpty() && player.isSecondaryUseActive()) {
			this.takeDown(level, player, stages[0]);
		} else if (Quarters.all(stages, stage -> stage.dried() != null)) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.hides.drying", Rough.progress(this.dried / HideBlockEntity.DRY)));
		} else if (held.is(CuttingTools.TAG)) {
			this.scrape(level, player, held, stages, at);
		} else if (held.is(HideBlockEntity.LOOSENS_HAIR)) {
			this.loosen(level, player, held, stages, at);
		} else if (held.is(Butchering.WORKS_AS_FAT) || Hides.isTannin(held)) {
			this.rub(level, player, held, stages, at);
		} else {
			HideBlockEntity.say(player, Quarters.whatNext(stages));
		}

		return true;
	}

	private boolean useEmpty(final ServerLevel level, final Player player, final ItemStack held, final BlockState[] quarters, final int at) {
		int loose = Quarters.next(quarters, at, state -> !state.getValue(LargeFrameBlock.LASHED));
		if (Hides.isLargeHide(held)) {
			if (loose >= 0) {
				HideBlockEntity.say(player, "loose_corners");
				return true;
			}

			held.consume(1, player);
			for (int quarter = 0; quarter < Quarters.COUNT; quarter++) {
				this.become(level, quarter, HideStage.RAW);
			}

			level.playSound(null, this.at(at), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.9F, 0.6F);
			HideBlockEntity.say(player, "raw");
		} else if (held.is(Hides.STRETCHABLE)) {
			HideBlockEntity.say(player, "too_small_for_large");
		} else if (held.is(Hides.LASHES) && loose >= 0) {
			this.lash(level, player, held, loose);
		} else {
			return false;
		}

		return true;
	}

	void lash(final ServerLevel level, final Player player, final ItemStack cord, final int quarter) {
		cord.consume(1, player);
		BlockPos pos = this.at(quarter);
		level.setBlock(pos, level.getBlockState(pos).setValue(LargeFrameBlock.LASHED, true), Block.UPDATE_ALL);
		level.playSound(null, pos, SoundEvents.LEAD_TIED, SoundSource.BLOCKS, 0.8F, 0.9F);
		BlockState[] quarters = this.quarters(level);
		HideBlockEntity.say(player, quarters != null && Quarters.all(quarters, state -> state.getValue(LargeFrameBlock.LASHED)) ? "firm" : "lashing");
	}

	private void scrape(final ServerLevel level, final Player player, final ItemStack tool, final HideStage[] stages, final int at) {
		// First the flesh, from all of it.
		boolean flesh = Quarters.any(stages, stage -> stage == HideStage.RAW);
		boolean greased = Quarters.any(stages, stage -> stage == HideStage.DRYING_FUR);
		int quarter = greased ? -1 : Quarters.next(stages, at, stage -> toScrape(stage, flesh));
		if (quarter < 0) {
			HideBlockEntity.say(player, Quarters.whatNext(stages));
			return;
		}

		long now = level.getGameTime();
		if (now < this.rest || now < this.nextStroke.getOrDefault(player.getUUID(), 0L)) {
			return;
		}

		this.nextStroke.put(player.getUUID(), now + HideBlockEntity.STROKE - 1);
		this.strokes[quarter]++;
		this.setChanged();
		if (this.strokes[quarter] % 2 == 0) {
			HideBlockEntity.scraps(level, this.at(quarter), flesh);
		}

		if (this.strokes[quarter] >= Quarters.strokes(stages[quarter])) {
			stages[quarter] = stages[quarter].scraped();
			this.become(level, quarter, stages[quarter]);
			if (!Quarters.any(stages, stage -> toScrape(stage, flesh))) {
				CuttingTools.wear(tool, player);
				// A pause, so that holding use does not go on to take the hair off unasked.
				this.rest = now + HideBlockEntity.PAUSE;
				this.nextStroke.clear();
				HideBlockEntity.say(player, stages[quarter].getSerializedName());
				return;
			}
		}

		float done = 0.0F;
		for (int i = 0; i < Quarters.COUNT; i++) {
			done += toScrape(stages[i], flesh) ? this.strokes[i] / (float) Quarters.strokes(stages[i]) : 1.0F;
		}

		player.sendOverlayMessage(Component.translatable("message.from-ashes.hides.scraping", Rough.progress(done / Quarters.COUNT)));
	}

	private static boolean toScrape(final HideStage stage, final boolean flesh) {
		return flesh ? stage == HideStage.RAW : stage.scraped() != null;
	}

	private void loosen(final ServerLevel level, final Player player, final ItemStack ash, final HideStage[] stages, final int at) {
		boolean tooSoonOrLate = Quarters.any(stages, stage -> stage == HideStage.RAW || stage == HideStage.DRYING_FUR);
		int quarter = tooSoonOrLate ? -1 : Quarters.next(stages, at, stage -> stage == HideStage.FLESHED);
		if (quarter < 0) {
			HideBlockEntity.say(player, Quarters.whatNext(stages));
			return;
		}

		ash.consume(1, player);
		HideBlockEntity.ashes(level, this.at(quarter));
		this.spread(level, stages, quarter, HideStage.LOOSENED);
		HideBlockEntity.say(player, Quarters.any(stages, stage -> stage == HideStage.FLESHED) ? "rub_on" : "loose");
	}

	private void rub(final ServerLevel level, final Player player, final ItemStack rubbed, final HideStage[] stages, final int at) {
		boolean hairy = Quarters.all(stages, stage -> stage == HideStage.FLESHED || stage == HideStage.DRYING_FUR);
		boolean bare = Quarters.all(stages, stage -> stage == HideStage.BARE || stage == HideStage.DRYING_BARE);
		if (!bare && !(hairy && rubbed.is(Butchering.WORKS_AS_FAT))) {
			HideBlockEntity.say(player, Quarters.whatNext(stages));
			return;
		} else if (rubbed.getCount() < Hides.needed(rubbed)) {
			HideBlockEntity.say(player, "more_tannin");
			return;
		}

		int quarter = Quarters.next(stages, at, stage -> stage.greased() != null);
		rubbed.consume(Hides.needed(rubbed), player);
		level.playSound(null, this.at(quarter), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.6F, 1.1F);
		this.dried = 0.0F;
		this.clock = level.getOverworldClockTime();
		this.spread(level, stages, quarter, stages[quarter].greased());
		HideBlockEntity.say(player, Quarters.any(stages, stage -> stage.greased() != null) ? "rub_on" : "greased");
	}

	/** Treats a quarter, and the last one too when only that is left. */
	private void spread(final ServerLevel level, final HideStage[] stages, final int quarter, final HideStage to) {
		HideStage from = stages[quarter];
		stages[quarter] = to;
		this.become(level, quarter, to);
		int last = Quarters.next(stages, quarter, stage -> stage == from);
		if (last >= 0 && Quarters.spreadsOverTheRest(Quarters.count(stages, stage -> stage == from))) {
			stages[last] = to;
			this.become(level, last, to);
		}
	}

	private void takeDown(final ServerLevel level, final Player player, final HideStage stage) {
		player.getInventory().placeItemBackInInventory(content(stage), Prediction.SERVER_ONLY);
		for (int quarter = 0; quarter < Quarters.COUNT; quarter++) {
			this.become(level, quarter, HideStage.EMPTY);
		}

		level.playSound(null, this.worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8F, 0.7F);
	}

	private void become(final ServerLevel level, final int quarter, final HideStage stage) {
		this.strokes[quarter] = 0;
		BlockPos pos = this.at(quarter);
		level.setBlock(pos, level.getBlockState(pos).setValue(LargeFrameBlock.STAGE, stage), Block.UPDATE_ALL);
		this.setChanged();
	}

	private static ItemStack content(final HideStage stage) {
		return switch (stage) {
			case EMPTY -> ItemStack.EMPTY;
			case PELT -> new ItemStack(Hides.LARGE_PELT);
			case LEATHER -> new ItemStack(Hides.LARGE_LEATHER);
			default -> new ItemStack(Butchering.LARGE_RAW_HIDE);
		};
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final LargeHideBlockEntity hide) {
		if (!(world instanceof ServerLevel level) || level.getGameTime() % HideBlockEntity.INTERVAL != 0) {
			return;
		}

		BlockState[] quarters = hide.quarters(level);
		HideStage done = state.getValue(LargeFrameBlock.STAGE).dried();
		if (quarters == null || done == null || !Quarters.all(quarters, quarter -> quarter.getValue(LargeFrameBlock.STAGE).dried() != null)) {
			return;
		}

		// Rain falls on the upper half, which keeps it off the lower one.
		hide.dried += Drying.since(level, pos.above(), hide.clock, HideBlockEntity.INTERVAL);
		hide.clock = level.getOverworldClockTime();
		hide.setChanged();
		if (hide.dried >= HideBlockEntity.DRY) {
			for (int quarter = 0; quarter < Quarters.COUNT; quarter++) {
				hide.become(level, quarter, done);
			}
		}
	}

	/** Only this quarter gives the hide back, so it always comes back once. */
	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		ItemStack content = content(state.getValue(LargeFrameBlock.STAGE));
		if (this.level != null && !content.isEmpty()) {
			Block.popResource(this.level, pos, content);
		}
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.putIntArray("strokes", this.strokes);
		output.putFloat("dried", this.dried);
		output.putLong("clock", this.clock);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		int[] saved = input.getIntArray("strokes").orElse(new int[0]);
		System.arraycopy(Arrays.copyOf(saved, Quarters.COUNT), 0, this.strokes, 0, Quarters.COUNT);
		this.dried = input.getFloatOr("dried", 0.0F);
		this.clock = input.getLongOr("clock", 0L);
	}
}
