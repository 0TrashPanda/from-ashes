package dev.trashpanda.fromashes.client.weather;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Iris lets a shader pack draw the world. It knows the ways of drawing that vanilla has, and those of ours that it is told about. */
final class ShaderPacks {
	private static @Nullable MethodHandle inUse;
	private static @Nullable MethodHandle assign;
	private static @Nullable Class<?> programs;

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
