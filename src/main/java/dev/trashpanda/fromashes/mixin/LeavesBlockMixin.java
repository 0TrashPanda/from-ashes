package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.trunks.Twigs;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;

/** Vanilla's leaves do not say how large they are, because every block is a cube unless it says otherwise. */
@Mixin(LeavesBlock.class)
public abstract class LeavesBlockMixin extends Block {
	private LeavesBlockMixin(final Properties properties) {
		super(properties);
	}

	/** It is not the same in winter. */
	@Override
	public boolean hasDynamicShape() {
		return true;
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return Twigs.outline(state, level, pos);
	}

	@Override
	protected VoxelShape getCollisionShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return Twigs.holds(state, level, pos, context);
	}
}
