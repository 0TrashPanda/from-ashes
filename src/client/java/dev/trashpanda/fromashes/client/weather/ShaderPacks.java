package dev.trashpanda.fromashes.client.weather;

import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Iris lets a shader pack draw the world. It knows the ways of drawing that vanilla has, but none of ours. */
final class ShaderPacks {
	private static @Nullable MethodHandle inUse = find();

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

	private static @Nullable MethodHandle find() {
		if (!FabricLoader.getInstance().isModLoaded("iris")) {
			return null;
		}

		try {
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			MethodHandles.Lookup lookup = MethodHandles.publicLookup();
			Object iris = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
			return lookup.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(iris);
		} catch (Throwable e) {
			Ashes.LOGGER.warn("Iris is there but cannot be asked", e);
			return null;
		}
	}
}
