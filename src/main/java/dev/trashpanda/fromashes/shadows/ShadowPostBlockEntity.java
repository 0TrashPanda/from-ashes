package dev.trashpanda.fromashes.shadows;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Only there so that the shadow can be drawn. It remembers nothing. */
public final class ShadowPostBlockEntity extends BlockEntity {
	public ShadowPostBlockEntity(final BlockPos pos, final BlockState state) {
		super(Shadows.POST_ENTITY, pos, state);
	}
}
