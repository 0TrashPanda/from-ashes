package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.ruins.Ruins;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.structures.MineshaftPieces;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(MineshaftPieces.MineShaftCorridor.class)
public abstract class MineShaftCorridorMixin {
	@ModifyArg(method = "createChest", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/WorldGenLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
	private Entity fromAshes$woodenCart(final Entity cart) {
		return Ruins.aged(cart);
	}

	/** Where vanilla hangs a floor from iron chains, the post that starts there simply goes on to the ceiling. */
	@ModifyArg(method = "fillPillarDownOrChainUp", index = 1, at = @At(value = "INVOKE", ordinal = 1,
		target = "Lnet/minecraft/world/level/levelgen/structure/structures/MineshaftPieces$MineShaftCorridor;fillColumnBetween(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos$MutableBlockPos;II)V"))
	private BlockState fromAshes$woodenPost(final WorldGenLevel level, final BlockState chain, final BlockPos.MutableBlockPos post, final int bottom, final int top) {
		return Ruins.aged(chain) == chain ? chain : level.getBlockState(post);
	}
}
