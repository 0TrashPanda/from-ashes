package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.growing.Flowers;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.BiPredicate;

/** Bees stay home when it rains or freezes where they are, and see whether a flower has withered. */
@Mixin(targets = "net.minecraft.world.entity.animal.bee.Bee$BeePollinateGoal")
public abstract class BeePollinateGoalMixin {
	@Shadow
	@Final
	Bee this$0;

	@WrapOperation(method = {"canBeeUse", "canBeeContinueToUse"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;isRaining()Z"))
	private boolean fromAshes$rainsHere(final Level level, final Operation<Boolean> original) {
		return LocalWeather.isRaining(level, this.this$0.blockPosition()) || Flowers.isTooColdForBees(level, this.this$0.blockPosition());
	}

	@ModifyArg(method = "findNearbyFlower", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/blockscan/OrderedBlockMatcher;findFirst(Ljava/util/function/BiPredicate;)Ljava/util/Optional;"))
	private BiPredicate<BlockPos, BlockState> fromAshes$inBloom(final BiPredicate<BlockPos, BlockState> reachable) {
		return (pos, state) -> !Flowers.isWithered(this.this$0.level(), state, pos) && reachable.test(pos, state);
	}
}
