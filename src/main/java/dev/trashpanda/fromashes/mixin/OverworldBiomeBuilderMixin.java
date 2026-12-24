package dev.trashpanda.fromashes.mixin;

import com.mojang.datafixers.util.Pair;
import dev.trashpanda.fromashes.biomes.BiomeChanges;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.OverworldBiomeBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Consumer;

@Mixin(OverworldBiomeBuilder.class)
public abstract class OverworldBiomeBuilderMixin {
	@ModifyVariable(method = "addBiomes", at = @At("HEAD"), argsOnly = true)
	private Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> fromAshes$leaveOut(final Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> biomes) {
		return BiomeChanges.change(biomes);
	}
}
