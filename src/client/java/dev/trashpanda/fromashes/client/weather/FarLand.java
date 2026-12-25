package dev.trashpanda.fromashes.client.weather;

import com.seibel.distanthorizons.api.DhApi;
import net.fabricmc.loader.api.FabricLoader;

/** Distant Horizons draws land beyond the chunks, and clouds of its own that know nothing of the weather. */
final class FarLand {
	private static final boolean THERE = FabricLoader.getInstance().isModLoaded("distanthorizons");

	private static boolean hidden;

	private FarLand() {
	}

	static boolean isThere() {
		return THERE;
	}

	/** Its clouds are only hidden as long as the weather draws some. The settings of the player are not changed. */
	static void hideClouds(final boolean hide) {
		if (THERE && hide != hidden) {
			hidden = Clouds.hide(hide) == hide;
		}
	}

	/** Loaded only when the mod is there. */
	private static final class Clouds {
		/** @return whether they are hidden now */
		static boolean hide(final boolean hide) {
			if (DhApi.Delayed.configs == null) {
				return false;
			}

			var clouds = DhApi.Delayed.configs.graphics().genericRendering().cloudRenderingEnabled();
			if (hide) {
				return clouds.setValue(false, "From Ashes");
			}

			clouds.clearValue();
			return false;
		}
	}
}
