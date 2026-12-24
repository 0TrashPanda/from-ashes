package dev.trashpanda.fromashes.warmth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The exact state on the server.
 *
 * @param warmth  see {@link WarmthMath}
 * @param wetness 0 dry, 1 soaked
 * @param clock   world time of the last change, to notice a slept night
 */
public record Body(float warmth, float wetness, long clock) {
	static final Codec<Body> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.FLOAT.fieldOf("warmth").forGetter(Body::warmth),
		Codec.FLOAT.fieldOf("wetness").forGetter(Body::wetness),
		Codec.LONG.fieldOf("clock").forGetter(Body::clock)
	).apply(instance, Body::new));
}
