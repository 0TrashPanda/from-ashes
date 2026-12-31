package dev.trashpanda.fromashes.core;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Knives, and the sharp chips of stone that do the same for a while. */
public final class CuttingTools {
	public static final TagKey<Item> TAG = Ashes.itemTag("cutting_tools");
	/** How many strokes the shard on top of a stack has done. It is no damage, because items with that never lie together. */
	private static final DataComponentType<Integer> BLUNTED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("blunted"),
		new DataComponentType.Builder<Integer>().persistent(ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).ignoreSwapAnimation().build());
	/** In strokes. About one tall young tree. */
	public static final int SHARD_LASTS = 100;
	/** A piece of work, such as a cut of meat, is as many strokes. A shard does twelve of them. */
	static final int PIECE_OF_WORK = 8;

	private CuttingTools() {
	}

	/** So that what is saved with an item is known before the first world is read. */
	public static void register() {
		// Being called is enough.
	}

	/** One piece of work done with the tool in the main hand. */
	public static void wear(final ItemStack tool, final Player player) {
		if (tool.has(DataComponents.MAX_DAMAGE)) {
			tool.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
		} else {
			blunt(tool, player, PIECE_OF_WORK);
		}
	}

	/**
	 * One stroke of a longer job, with the tool in the main hand. A shard wears with every stroke, and a real tool with every piece of work.
	 *
	 * @param done whether this stroke finished a piece of work
	 */
	public static void stroke(final ItemStack tool, final Player player, final boolean done) {
		if (!tool.has(DataComponents.MAX_DAMAGE)) {
			blunt(tool, player, 1);
		} else if (done) {
			wear(tool, player);
		}
	}

	/** How much of the edge is gone, from 0 to 1. */
	public static float blunted(final ItemStack shard) {
		return Math.min(1.0F, shard.getOrDefault(BLUNTED, 0) / (float) SHARD_LASTS);
	}

	private static void blunt(final ItemStack shard, final Player player, final int strokes) {
		if (player.isCreative()) {
			return;
		}

		int blunted = shard.getOrDefault(BLUNTED, 0) + strokes;
		if (blunted < SHARD_LASTS) {
			shard.set(BLUNTED, blunted);
			return;
		}

		// The next one in the stack is still sharp.
		shard.remove(BLUNTED);
		shard.consume(1, player);
		player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 0.5F, 1.4F);
	}
}
