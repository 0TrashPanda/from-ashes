package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.balance.Balance;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Rare animals stay rare for a while. */
@Mixin(NaturalSpawner.class)
public abstract class NaturalSpawnerMixin {
	@Inject(method = "isValidSpawnPostitionForType", at = @At("RETURN"), cancellable = true)
	private static void fromAshes$balance(final ServerLevel level, final MobCategory category, final StructureManager structures, final ChunkGenerator generator,
		final MobSpawnSettings.SpawnerData data, final BlockPos.MutableBlockPos pos, final double distance, final CallbackInfoReturnable<Boolean> result) {
		if (result.getReturnValue() && !Balance.allows(level, data.type(), pos)) {
			result.setReturnValue(false);
		}
	}
}
