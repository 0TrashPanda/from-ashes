package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.core.HandPicked;
import dev.trashpanda.fromashes.growing.Growing;
import dev.trashpanda.fromashes.regrowth.Traces;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Block.class)
public abstract class BlockMixin {
	@Inject(method = "setPlacedBy", at = @At("HEAD"))
	private void fromAshes$planted(final Level level, final BlockPos pos, final BlockState state, final LivingEntity by, final ItemStack stack, final CallbackInfo info) {
		if (by instanceof Player player) {
			Growing.planted(level, pos, state, player);
			Traces.placed(level, pos, state);
		}
	}

	@Inject(method = "playerDestroy", at = @At("TAIL"))
	private void fromAshes$comesToHand(final ServerLevel level, final ServerPlayer player, final BlockPos pos, final BlockState state, final BlockEntity entity, final ItemStack tool, final CallbackInfo info) {
		HandPicked.broken(level, pos, state, player);
	}
}
