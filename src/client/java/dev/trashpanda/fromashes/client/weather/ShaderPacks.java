package dev.trashpanda.fromashes.client.weather;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.loader.api.FabricLoader;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Iris lets a shader pack draw the world. It knows the ways of drawing that vanilla has, and those of ours that it is told about. */
final class ShaderPacks {
	private static @Nullable MethodHandle inUse;
	private static @Nullable MethodHandle assign;
	private static @Nullable Class<?> programs;
	/** Not a part of what Iris promises to others, so it may be gone one day. Then far mountains do not hide the clouds behind them. */
	private static @Nullable MethodHandle farLand;
	private static @Nullable MethodHandle farLandDepth;
	private static @Nullable MethodHandle farLandProjection;

	static {
		if (FabricLoader.getInstance().isModLoaded("iris")) {
			try {
				Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				programs = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
				MethodHandles.Lookup lookup = MethodHandles.publicLookup();
				Object iris = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
				inUse = lookup.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(iris);
				assign = lookup.findVirtual(api, "assignPipeline", MethodType.methodType(void.class, RenderPipeline.class, programs)).bindTo(iris);
			} catch (Throwable e) {
				Ashes.LOGGER.warn("Iris is there but cannot be asked", e);
			}

			try {
				Class<?> compat = Class.forName("net.irisshaders.iris.compat.dh.DHCompatInternal");
				MethodHandles.Lookup lookup = MethodHandles.publicLookup();
				farLandDepth = lookup.findVirtual(compat, "getDepthTexture", MethodType.methodType(GpuTextureView.class, boolean.class));
				farLandProjection = lookup.findStatic(Class.forName("net.irisshaders.iris.compat.dh.DHCompat"), "getProjection", MethodType.methodType(Matrix4f.class));
				farLand = lookup.findStatic(compat, "current", MethodType.methodType(compat));
			} catch (ReflectiveOperationException | LinkageError e) {
				Ashes.LOGGER.info("Iris does not say how deep the land of Distant Horizons is: {}", e.toString());
			}
		}
	}

	private ShaderPacks() {
	}

	static boolean inUse() {
		if (inUse == null) {
			return false;
		}

		try {
			return (boolean) inUse.invoke();
		} catch (Throwable e) {
			Ashes.LOGGER.warn("Could not ask Iris for its shader pack", e);
			inUse = null;
			return false;
		}
	}

	/** The land of Distant Horizons as the pack has drawn it, its water left out. */
	static @Nullable GpuTextureView farLandDepth() {
		if (farLand == null || farLandDepth == null || !inUse()) {
			return null;
		}

		try {
			Object compat = farLand.invoke();
			GpuTextureView depth = compat == null ? null : (GpuTextureView) farLandDepth.invoke(compat, true);
			return depth == null || depth.isClosed() ? null : depth;
		} catch (Throwable e) {
			Ashes.LOGGER.warn("Could not ask Iris for the far land", e);
			farLand = null;
			return null;
		}
	}

	/** From a place in that picture, 0 to 1 to each side, and the depth there, to a place before the eyes. Or null when Iris does not say. */
	static @Nullable Matrix4f fromFarLandPicture() {
		if (farLand == null || farLandProjection == null) {
			return null;
		}

		try {
			return PackDepth.fromPicture((Matrix4f) farLandProjection.invoke());
		} catch (Throwable e) {
			Ashes.LOGGER.warn("Could not ask Iris how it looks at the far land", e);
			farLand = null;
			return null;
		}
	}

	/**
	 * Lets the pack draw with one of its own programs whatever is drawn this way.
	 *
	 * @return whether it does
	 */
	static boolean draws(final RenderPipeline pipeline, final String program) {
		if (assign == null || programs == null) {
			return false;
		}

		try {
			for (Object one : programs.getEnumConstants()) {
				if (((Enum<?>) one).name().equals(program)) {
					assign.invoke(pipeline, one);
					return true;
				}
			}
		} catch (Throwable e) {
			Ashes.LOGGER.warn("Iris does not take {}", pipeline.getLocation(), e);
		}

		return false;
	}
}
