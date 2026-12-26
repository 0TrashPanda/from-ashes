package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.trashpanda.fromashes.climate.SnowCover;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The sides of grass are also white when the snow above it lies around something. */
@Mixin(SnowyBlock.class)
public abstract class SnowyBlockMixin {
	@ModifyReturnValue(method = "updateShape", at = @At("RETURN"))
	private BlockState fromAshes$snowAround(final BlockState result, final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos,
		final Direction direction, final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return direction == Direction.UP && result.hasProperty(SnowyBlock.SNOWY) && SnowCover.around(level, neighbourPos, neighbour) > 0 ? result.setValue(SnowyBlock.SNOWY, true) : result;
	}
}
