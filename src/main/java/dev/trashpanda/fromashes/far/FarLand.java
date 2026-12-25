package dev.trashpanda.fromashes.far;

import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.loader.api.FabricLoader;

/** The land that Distant Horizons draws behind the real chunks. Everything runs without that mod too, and then nothing here is loaded. */
public final class FarLand implements AshesModule {
	@Override
	public void initialize() {
		if (isDrawn()) {
			StoredLand.register();
		}
	}

	public static boolean isDrawn() {
		return AshesConfig.get().seasonalFarLand && AshesConfig.get().seasonalWeather && FabricLoader.getInstance().isModLoaded("distanthorizons");
	}
}
