package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No sapling becomes a tall tree overnight. */
@Mixin(TreeGrower.class)
public abstract class TreeGrowerMixin {
	@Inject(method = "growTree", at = @At("HEAD"), cancellable = true)
	private void fromAshes$young(final ServerLevel level, final ChunkGenerator generator, final BlockPos pos, final BlockState state, final RandomSource random, final CallbackInfoReturnable<Boolean> info) {
		if (YoungTrees.comesFirst(state)) {
			info.setReturnValue(YoungTrees.sprout(level, pos, state, random));
		}
	}
}
