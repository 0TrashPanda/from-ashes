package dev.trashpanda.fromashes.client.weather;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/**
 * How Iris keeps the depth of the land of Distant Horizons. It does not take the projection of that mod but one of its own, whose nearest
 * place is several times farther away. Read with the wrong one, land would seem that much nearer and hide the clouds before it.
 */
final class PackDepth {
	private PackDepth() {
	}

	/**
	 * @param projection as packs know it, with depth from -1 at the nearest place to 1 at the farthest. In the picture that is 1 to 0
	 * @return from a place in the picture, 0 to 1 to each side, and the depth there, to a place before the eyes
	 */
	static Matrix4f fromPicture(final Matrix4fc projection) {
		return projection.invert(new Matrix4f()).translate(-1.0F, -1.0F, 1.0F).scale(2.0F, 2.0F, -2.0F);
	}
}
