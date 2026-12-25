package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.trashpanda.fromashes.climate.SnowCover;
import dev.trashpanda.fromashes.growing.Growing;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Questions for every plant and every small thing, also those of other mods: whether it grows, and the snow that lies around it. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateMixin implements SnowCover.Holder {
	@Unique
	private int fromAshes$snow;

	@Shadow
	protected abstract BlockState asState();

	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void fromAshes$grow(final ServerLevel level, final BlockPos pos, final RandomSource random, final CallbackInfo info) {
		BlockState state = this.asState();
		if (state.is(Growing.SEASONAL) && !Growing.mayGrow(state, level, pos, random)) {
			info.cancel();
		}
	}

	@Override
	public int fromAshes$snow() {
		return this.fromAshes$snow;
	}

	@Override
	public void fromAshes$snow(final int answer) {
		this.fromAshes$snow = answer;
	}

	@ModifyReturnValue(method = "getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("RETURN"))
	private VoxelShape fromAshes$shapeInSnow(final VoxelShape own, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SnowCover.shape(level, pos, this.asState(), context, own, false);
	}

	@ModifyReturnValue(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("RETURN"))
	private VoxelShape fromAshes$walkOnSnow(final VoxelShape own, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SnowCover.shape(level, pos, this.asState(), context, own, true);
	}

	@Inject(method = "getDestroyProgress", at = @At("HEAD"), cancellable = true)
	private void fromAshes$digSnow(final Player player, final BlockGetter level, final BlockPos pos, final CallbackInfoReturnable<Float> info) {
		if (SnowCover.aimsAtSnow(player, level, pos, this.asState())) {
			info.setReturnValue(Blocks.SNOW.defaultBlockState().getDestroyProgress(player, level, pos));
		}
	}

	/** What is under the snow cannot be reached. */
	@Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
	private void fromAshes$underSnow(final Level level, final Player player, final BlockHitResult hit, final CallbackInfoReturnable<InteractionResult> info) {
		if (SnowCover.isBuried(player, level, hit.getBlockPos(), this.asState())) {
			info.setReturnValue(InteractionResult.PASS);
		}
	}
}
