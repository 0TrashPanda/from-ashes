package dev.trashpanda.fromashes.hides;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.climate.Drying;
import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.core.Hints;
import dev.trashpanda.fromashes.core.Rough;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** The work on a hide in a frame, and how dry it is. */
public final class HideBlockEntity extends BlockEntity {
	/** Per side of the hide. Holding use gives five a second. */
	static final int STROKES = 28;
	private static final int STROKE = 4;
	/** How far lime takes the hair off by itself. */
	private static final int LIMED = STROKES * 3 / 4;
	private static final float OCHRE_HELPS = 2.0F;
	private static final int INTERVAL = 40;
	/** A third of a day, or more in the cold. */
	private static final float DRY = 9_600.0F;

	private int strokes;
	private float dried;
	private long clock;
	private long nextStroke;

	public HideBlockEntity(final BlockPos pos, final BlockState state) {
		super(Hides.BLOCK_ENTITY, pos, state);
	}

	private HideStage stage() {
		return this.getBlockState().getValue(FrameBlock.STAGE);
	}

	/** Everything you can do to it. Returns false when the held item has nothing to do with hides. */
	boolean use(final ServerLevel level, final Player player, final ItemStack held) {
		HideStage stage = this.stage();
		if (stage.isDone()) {
			this.takeDown(level, player);
		} else if (stage == HideStage.EMPTY) {
			if (!held.is(Butchering.RAW_HIDE)) {
				Hints.sayUnfit(player, held, held.is(Items.RABBIT_HIDE) ? "hides.too_small" : "hides.empty");
				return false;
			}

			held.consume(1, player);
			this.become(level, HideStage.RAW);
			level.playSound(null, this.worldPosition, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.8F, 0.8F);
			say(player, "raw");
		} else if (held.is(Hides.CURES) && stage != HideStage.RAW) {
			if (!this.getBlockState().getValue(FrameBlock.OCHRED)) {
				level.setBlock(this.worldPosition, this.getBlockState().setValue(FrameBlock.OCHRED, true), Block.UPDATE_ALL);
				this.rub(level, player, held);
			}

			say(player, "ochred");
		} else if (stage.dried() != null) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.hides.drying", Rough.progress(this.dried / DRY)));
		} else if (held.is(CuttingTools.TAG) && stage.scraped() != null) {
			this.scrape(level, player, held);
		} else if (held.is(Hides.LOOSENS_HAIR) && stage == HideStage.FLESHED) {
			if (this.strokes < LIMED) {
				this.strokes = LIMED;
				this.setChanged();
				this.rub(level, player, held);
			}

			say(player, "limed");
		} else if (stage == HideStage.BARE && Hides.isTannin(held) && held.getCount() < Hides.needed(held)) {
			say(player, "more_tannin");
		} else if (held.is(Butchering.FAT) && stage.greased() != null || stage == HideStage.BARE && Hides.isTannin(held)) {
			held.consume(Hides.needed(held), player);
			this.dried = 0.0F;
			this.clock = level.getOverworldClockTime();
			this.become(level, stage.greased());
			level.playSound(null, this.worldPosition, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.6F, 1.2F);
			say(player, "greased");
		} else if (held.isEmpty() && player.isSecondaryUseActive()) {
			this.takeDown(level, player);
		} else {
			say(player, stage.getSerializedName());
		}

		return true;
	}

	private void scrape(final ServerLevel level, final Player player, final ItemStack tool) {
		long now = level.getGameTime();
		if (now < this.nextStroke) {
			return;
		}

		this.nextStroke = now + STROKE - 1;
		this.strokes++;
		this.setChanged();
		if (this.strokes % 2 == 0) {
			Vec3 middle = Vec3.atCenterOf(this.worldPosition);
			ItemStack scraps = new ItemStack(this.stage() == HideStage.RAW ? Butchering.FAT : Butchering.RAW_HIDE);
			level.playSound(null, this.worldPosition, SoundEvents.BRUSH_GENERIC, SoundSource.BLOCKS, 0.7F, 0.9F + 0.3F * level.getRandom().nextFloat());
			level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(scraps)), middle.x, middle.y, middle.z, 2, 0.2, 0.2, 0.2, 0.02);
		}

		if (this.strokes < STROKES) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.hides.scraping", Rough.progress(this.strokes / (float) STROKES)));
			return;
		}

		CuttingTools.wear(tool, player);
		HideStage next = this.stage().scraped();
		// A pause, so that holding use does not go on to take the hair off unasked.
		this.nextStroke = now + 30;
		this.become(level, next);
		say(player, next.getSerializedName());
	}

	private void rub(final ServerLevel level, final Player player, final ItemStack powder) {
		Vec3 middle = Vec3.atCenterOf(this.worldPosition);
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(powder.copyWithCount(1))), middle.x, middle.y, middle.z, 10, 0.25, 0.25, 0.25, 0.02);
		level.playSound(null, this.worldPosition, SoundEvents.BRUSH_SAND, SoundSource.BLOCKS, 0.8F, 1.0F);
		powder.consume(1, player);
	}

	private void takeDown(final ServerLevel level, final Player player) {
		player.getInventory().placeItemBackInInventory(content(this.stage()), Prediction.SERVER_ONLY);
		this.become(level, HideStage.EMPTY);
		level.playSound(null, this.worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.7F, 0.9F);
	}

	private void become(final ServerLevel level, final HideStage stage) {
		this.strokes = 0;
		BlockState state = this.getBlockState();
		if (stage == HideStage.EMPTY || stage.isDone()) {
			state = state.setValue(FrameBlock.OCHRED, false);
		}

		level.setBlock(this.worldPosition, state.setValue(FrameBlock.STAGE, stage), Block.UPDATE_ALL);
		this.setChanged();
	}

	private static void say(final Player player, final String message) {
		player.sendOverlayMessage(Component.translatable("message.from-ashes.hides." + message));
	}

	private static ItemStack content(final HideStage stage) {
		return switch (stage) {
			case EMPTY -> ItemStack.EMPTY;
			case PELT -> new ItemStack(Hides.PELT);
			case LEATHER -> new ItemStack(Items.LEATHER);
			default -> new ItemStack(Butchering.RAW_HIDE);
		};
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final HideBlockEntity hide) {
		if (!(world instanceof ServerLevel level) || level.getGameTime() % INTERVAL != 0) {
			return;
		}

		long now = level.getOverworldClockTime();
		hide.dried += Drying.since(level, pos, hide.clock, INTERVAL) * (state.getValue(FrameBlock.OCHRED) ? OCHRE_HELPS : 1.0F);
		hide.clock = now;
		hide.setChanged();
		HideStage done = state.getValue(FrameBlock.STAGE).dried();
		if (hide.dried >= DRY && done != null) {
			hide.become(level, done);
		}
	}

	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		if (this.level != null && state.getValue(FrameBlock.STAGE) != HideStage.EMPTY) {
			Block.popResource(this.level, pos, content(state.getValue(FrameBlock.STAGE)));
		}
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("strokes", this.strokes);
		output.putFloat("dried", this.dried);
		output.putLong("clock", this.clock);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.strokes = input.getIntOr("strokes", 0);
		this.dried = input.getFloatOr("dried", 0.0F);
		this.clock = input.getLongOr("clock", 0L);
	}
}
