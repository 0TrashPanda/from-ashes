package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.client.BushyLeaves;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** Cubes darken the corners between them and what they touch. Tufts do so a little, and bare twigs hardly. */
@Mixin(LeavesBlock.class)
public abstract class LeavesBlockMixin extends Block {
	private LeavesBlockMixin(final Properties properties) {
		super(properties);
	}

	@Override
	protected float getShadeBrightness(final BlockState state, final BlockGetter level, final BlockPos pos) {
		return BushyLeaves.shade(state, pos, super.getShadeBrightness(state, level, pos));
	}
}
