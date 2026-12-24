package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.trashpanda.fromashes.ruins.Ruins;
import net.minecraft.core.Holder;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.stream.Stream;

@Mixin(ChunkGeneratorStructureState.class)
public abstract class ChunkGeneratorStructureStateMixin {
	@ModifyExpressionValue(method = "createForNormal", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/HolderLookup;listElements()Ljava/util/stream/Stream;"))
	private static Stream<Holder.Reference<StructureSet>> fromAshes$leaveOut(final Stream<Holder.Reference<StructureSet>> structures) {
		return structures.filter(Ruins::stands);
	}
}
