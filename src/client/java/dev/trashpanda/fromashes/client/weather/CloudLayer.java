package dev.trashpanda.fromashes.client.weather;

import net.minecraft.client.renderer.CloudRenderer;
import org.jspecify.annotations.Nullable;

/** A second, third and so on renderer of vanilla's clouds, for those of another colour and height. */
public interface CloudLayer {
	/** Draws exactly this from now on. */
	void fromAshes$show(CloudRenderer.@Nullable TextureData clouds);
}
