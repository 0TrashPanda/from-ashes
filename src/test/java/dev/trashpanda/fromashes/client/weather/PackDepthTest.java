package dev.trashpanda.fromashes.client.weather;

import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PackDepthTest {
	private static final float WIDE = 16.0F / 9.0F;

	/** As Iris does it: the nearest place is a fifth of the distance to the last chunk, less to the corners, and the farthest one behind the last land. */
	private static float near(final int chunks) {
		double up = Math.tan(Math.toRadians(35.0));
		return (float) Math.max(1.0, chunks * 16 * 0.2 / Math.sqrt(1.0 + up * up * (WIDE * WIDE + 1.0)));
	}

	private static float far(final int chunksOfFarLand) {
		return (float) ((chunksOfFarLand * 16 + 512) * Math.sqrt(2.0));
	}

	@Test
	void landIsAsFarAwayAsItWasDrawn() {
		for (int chunks : new int[]{2, 8, 12, 32}) {
			for (int farChunks : new int[]{64, 256, 1024}) {
				Matrix4f projection = new Matrix4f().setPerspective((float) Math.toRadians(70.0), WIDE, near(chunks), far(farChunks));
				Matrix4f back = PackDepth.fromPicture(projection);
				for (float distance : new float[]{50, 200, 519, 757, 1_091, 1_328}) {
					for (float side : new float[]{-0.6F, 0.0F, 0.8F}) {
						Vector4f land = new Vector4f(side * distance, 0.3F * distance, -distance, 1.0F);
						Vector4f clip = projection.transform(land, new Vector4f());
						// The graphics card keeps 1 for the nearest place and 0 for the farthest.
						Vector4f seen = new Vector4f(clip.x / clip.w * 0.5F + 0.5F, clip.y / clip.w * 0.5F + 0.5F, 0.5F - 0.5F * clip.z / clip.w, 1.0F);
						Vector4f there = back.transform(seen);
						assertEquals(-distance, there.z / there.w, distance * 0.01F);
						assertEquals(land.x, there.x / there.w, distance * 0.01F);
						assertEquals(land.y, there.y / there.w, distance * 0.01F);
					}
				}
			}
		}
	}
}
