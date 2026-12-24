package dev.trashpanda.fromashes.refining;

import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.core.WorkBlockEntity;
import dev.trashpanda.fromashes.tools.AssembledToolItem;
import dev.trashpanda.fromashes.tools.ToolKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The chunks on the stone, and what has been crushed of them. */
public final class CrushingStoneBlockEntity extends WorkBlockEntity {
	public static final int WHOLE = 0;
	public static final int CRUSHED = 1;
	/** Clicking faster does not help. */
	public static final int TICKS_PER_BLOW = 10;
	public static final int TICKS_PER_PICK = 6;
	private static final int ROOM = 32;
	private static final float EXHAUSTION = 0.1F;

	private int blows;
	private long nextMove;

	public CrushingStoneBlockEntity(final BlockPos pos, final BlockState state) {
		super(Refining.CRUSHING_STONE_ENTITY, pos, state, 2);
	}

	static boolean isHammer(final ItemStack stack) {
		return stack.getItem() instanceof AssembledToolItem tool && tool.kind() == ToolKind.HAMMER;
	}

	static boolean belongsHere(final ItemStack stack) {
		return stack.getItem() instanceof CrushedItem || Refining.strike(stack) != null;
	}

	/** One kind at a time, or everything would be mixed again. */
	void lay(final ServerLevel level, final ServerPlayer player, final ItemStack held) {
		Strike strike = Refining.strike(held);
		Item becomes = strike == null ? held.getItem() : strike.result();
		ItemStack whole = this.heap(WHOLE);
		if (!this.heap(CRUSHED).isEmpty() && !this.heap(CRUSHED).is(becomes) || !whole.isEmpty() && !whole.is(held.getItem()) && (strike != null || !becomes(whole, becomes))) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.crushing.other"));
			return;
		}

		if (this.fill(strike == null ? CRUSHED : WHOLE, held, ROOM, player) == 0) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.crushing.full"));
			return;
		}

		this.sound(level, strike == null ? Blocks.GRAVEL : Blocks.STONE, 0.6F, 1.1F);
		this.show();
	}

	private static boolean becomes(final ItemStack whole, final Item item) {
		Strike strike = Refining.strike(whole);
		return strike != null && strike.result() == item;
	}

	void strike(final ServerLevel level, final ServerPlayer player, final ItemStack hammer, final InteractionHand hand) {
		if (this.isBusy(level, TICKS_PER_BLOW)) {
			return;
		}

		ItemStack whole = this.heap(WHOLE);
		Strike strike = Refining.strike(whole);
		if (strike == null) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.crushing.nothing"));
			return;
		}

		if (whole.getCount() < strike.uses()) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.crushing.too_few", strike.uses()));
			return;
		}

		if (this.heap(CRUSHED).getCount() + strike.count() > ROOM) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.crushing.full"));
			return;
		}

		BlockPos pos = this.getBlockPos();
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(whole)),
			pos.getX() + 0.5, pos.getY() + 0.45, pos.getZ() + 0.5, 6, 0.15, 0.05, 0.15, 0.06);
		player.causeFoodExhaustion(EXHAUSTION);
		hammer.hurtAndBreak(1, player, hand);
		this.blows++;
		if (this.blows < strike.blows()) {
			this.sound(level, sounds(whole, Blocks.STONE), 0.9F, 0.8F);
			this.setChanged();
			return;
		}

		this.blows = 0;
		whole.shrink(strike.uses());
		this.add(CRUSHED, strike.results());
		this.sound(level, sounds(strike.results(), Blocks.GRAVEL), 0.8F, 0.8F);
		this.show();
	}

	/** Takes one crushed piece and looks at it. Grit needs no looking at, so all of it comes at once. */
	void pick(final ServerLevel level, final ServerPlayer player) {
		if (this.isBusy(level, TICKS_PER_PICK)) {
			return;
		}

		ItemStack crushed = this.heap(CRUSHED);
		if (crushed.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.crushing.whole"));
			return;
		}

		if (crushed.getItem() instanceof CrushedItem item) {
			ItemStack found = Refining.sort(item.mineral(), Method.HAND, level.getRandom());
			this.sound(level, Blocks.GRAVEL, 0.5F, found.is(Refining.GRIT) ? 0.9F : 1.5F);
			crushed.shrink(1);
			give(player, found);
		} else {
			this.sound(level, Blocks.GRAVEL, 0.5F, 1.2F);
			this.give(player, CRUSHED);
		}

		this.show();
	}

	void takeAll(final ServerLevel level, final ServerPlayer player) {
		this.sound(level, Blocks.GRAVEL, 0.5F, 1.2F);
		this.give(player, WHOLE);
		this.give(player, CRUSHED);
		this.blows = 0;
		this.show();
	}

	private static Block sounds(final ItemStack struck, final Block otherwise) {
		return struck.is(Refining.HAMMERED_COPPER) || struck.is(Items.COPPER_NUGGET) || struck.is(Items.COPPER_INGOT) ? Blocks.COPPER_BLOCK.weathering().unaffected() : otherwise;
	}

	private boolean isBusy(final ServerLevel level, final int ticks) {
		long now = level.getGameTime();
		if (now < this.nextMove) {
			return true;
		}

		this.nextMove = now + ticks;
		return false;
	}

	private void sound(final ServerLevel level, final Block like, final float volume, final float pitch) {
		BlockNoises.place(level, this.getBlockPos(), like, volume, pitch + 0.15F * level.getRandom().nextFloat());
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("blows", this.blows);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.blows = input.getIntOr("blows", 0);
	}
}
