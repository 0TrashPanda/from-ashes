package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

/** Hold a key to narrow your eyes and see a little further. Only a little: seeing really far needs a tool. */
public final class Squint {
	private static final KeyMapping KEY = new KeyMapping("key.from-ashes.squint", InputConstants.KEY_C, ThoughtClient.KEYS);
	/** Things look about one and a half times as large. Vanilla's spyglass has 0.1. */
	private static final float VIEW = 0.7F;

	private Squint() {
	}

	static void register() {
		KeyMappingHelper.registerKeyMapping(KEY);
	}

	/** How much of the ordinary view is left. The camera itself moves there smoothly. */
	public static float view() {
		return KEY.isDown() ? VIEW : 1.0F;
	}
}
