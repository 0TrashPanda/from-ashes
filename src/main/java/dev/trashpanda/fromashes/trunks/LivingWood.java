package dev.trashpanda.fromashes.trunks;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import java.util.Optional;

/**
 * The wood of a tree that grew. It is as thick as it is far from its last twig. It gives the logs of its kind, and those are full blocks:
 * what somebody builds from them is a wall.
 */
public abstract sealed class LivingWood extends Block permits TrunkBlock, LyingTrunkBlock, BoughBlock {
	public static final EnumProperty<YoungTree> KIND = EnumProperty.create("kind", YoungTree.class);

	/** Up to this a hand can break it, with patience. */
	private static final int THIN = 6;
	private static final int THICK = 12;
	private static final TagKey<Item> AXES = Ashes.itemTag("splits_wood");
	/** In ticks. */
	private static final float BY_HAND = 90.0F;
	private static final float WITH_AN_EDGE = 40.0F;

	LivingWood(final Properties properties) {
		super(properties);
	}

	/** How thick it is, in sixteenths of a block. */
	public abstract int pixels(BlockState state);

	/** The number of the size that comes closest, from 1. */
	static int closest(final int[] sizes, final float pixels) {
		int best = 0;
		for (int i = 1; i < sizes.length; i++) {
			if (Math.abs(sizes[i] - pixels) < Math.abs(sizes[best] - pixels)) {
				best = i;
			}
		}

		return best + 1;
	}

	/** Too thin for a tool to be needed. */
	public static boolean isThin(final BlockState state) {
		return state.getBlock() instanceof LivingWood wood && wood.pixels(state) <= THIN;
	}

	@Override
	protected float getDestroyProgress(final BlockState state, final Player player, final BlockGetter level, final BlockPos pos) {
		ItemStack held = player.getMainHandItem();
		float asLog = super.getDestroyProgress(state, player, level, pos);
		if (held.is(AXES)) {
			return asLog * Math.max(1.0F, (float) THICK / this.pixels(state));
		}

		if (isThin(state)) {
			return Math.max(asLog, 1.0F / (held.is(CuttingTools.TAG) ? WITH_AN_EDGE : BY_HAND));
		}

		// As for a log. The tag for hands is for the whole block, so the difference is made here.
		return held.isCorrectToolForDrops(state) ? asLog : 0.0F;
	}

	@Override
	protected Optional<ResourceKey<BlockSoundSet>> getSounds(final BlockState state) {
		return state.getValue(KIND).log().defaultBlockState().getSounds();
	}

	@Override
	protected ItemStack getCloneItemStack(final LevelReader level, final BlockPos pos, final BlockState state, final boolean withData) {
		return new ItemStack(state.getValue(KIND).log());
	}
}
