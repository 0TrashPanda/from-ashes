package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.client.weather.CloudDrawing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;

import java.util.function.DoubleSupplier;

/**
 * A shader pack with clouds of its own puts them where Iris says that clouds are. There is only one sky, and it is ours, so they go out of
 * sight. Asking the game for the height is not enough: a pack that is loaded before the world gets a fixed one.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.IrisExclusiveUniforms$WorldInfoUniforms", remap = false)
public abstract class IrisWorldUniformsMixin {
	/** Far below the world, where the land hides them. */
	@Unique
	private static final double FROM_ASHES$OUT_OF_SIGHT = -1_000_000.0;

	@ModifyArg(method = "addWorldInfoUniforms", index = 2, require = 0, remap = false,
		at = @At(value = "INVOKE", ordinal = 0, remap = false,
			target = "Lnet/irisshaders/iris/gl/uniform/UniformHolder;uniform1f(Lnet/irisshaders/iris/gl/uniform/UniformUpdateFrequency;Ljava/lang/String;Ljava/util/function/DoubleSupplier;)Lnet/irisshaders/iris/gl/uniform/UniformHolder;"),
		slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=cloudHeight")))
	private static DoubleSupplier fromAshes$oneSky(final DoubleSupplier height) {
		return () -> CloudDrawing.isLitByPack() ? FROM_ASHES$OUT_OF_SIGHT : height.getAsDouble();
	}
}
