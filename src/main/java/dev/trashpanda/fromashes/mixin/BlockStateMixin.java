package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.growing.Growing;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** One question for every plant, also those of other mods. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateMixin {
	@Shadow
	protected abstract BlockState asState();

	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void fromAshes$grow(final ServerLevel level, final BlockPos pos, final RandomSource random, final CallbackInfo info) {
		BlockState state = this.asState();
		if (state.is(Growing.SEASONAL) && !Growing.mayGrow(state, level, pos, random)) {
			info.cancel();
		}
	}
}
