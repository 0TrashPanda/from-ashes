package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.geology.StainedSoilBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Sheep also eat the grass on stained soil. What is left is the bare soil. */
@Mixin(EatBlockGoal.class)
abstract class EatBlockGoalMixin {
	@WrapOperation(method = {"canUse", "tick"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Ljava/lang/Object;)Z"))
	private boolean fromAshes$isGrass(final BlockState state, final Object block, final Operation<Boolean> original) {
		return original.call(state, block) || state.getValueOrElse(StainedSoilBlock.GRASSY, false);
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
	private boolean fromAshes$leaveSoil(final Level level, final BlockPos pos, final BlockState dirt, final int flags, final Operation<Boolean> original) {
		BlockState eaten = level.getBlockState(pos);
		return original.call(level, pos, eaten.getBlock() instanceof StainedSoilBlock ? eaten.setValue(StainedSoilBlock.GRASSY, false) : dirt, flags);
	}
}
