package dev.trashpanda.fromashes.client.mixin;

import com.mojang.serialization.MapCodec;
import dev.trashpanda.fromashes.client.SlowWater;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSources;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpriteSources.class)
public abstract class SpriteSourcesMixin {
	@Inject(method = "bootstrap", at = @At("TAIL"))
	private static void fromAshes$slowWater(final WritableRegistry<MapCodec<? extends SpriteSource>> registry, final CallbackInfo info) {
		Registry.register(registry, Ashes.id("slow_water"), SlowWater.CODEC);
	}
}
