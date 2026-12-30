package dev.trashpanda.fromashes.client;

import com.google.gson.Gson;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Body and poses of one of our animals, written by {@code art/animals.py} to {@code assets/from-ashes/animal_models}.
 *
 * @param texture width and height
 * @param lies    pixels from the middle to the side, and from the middle to the ground, to lay it down when it is dead
 * @param gait    "hop" for those that hop, or nothing
 * @param scale   of the whole body, 0 for as it is
 * @param head    of the head on top of that, 0 for as it is
 * @param flap    how fast its wings beat
 * @param parts   by name, each with the parts that hang on it
 * @param poses   by name, and in them by part: turns in degrees and shifts in pixels on top of how the part is at rest
 */
record AnimalShape(int[] texture, float[] lies, @Nullable String gait, float scale, float head, float flap, Map<String, Part> parts, Map<String, Map<String, float[]>> poses) {
	private static final Gson GSON = new Gson();

	record Part(float[] pivot, float @Nullable [] rotation, @Nullable List<Box> boxes, @Nullable Map<String, Part> parts) {
	}

	record Box(int[] uv, float[] from, float[] size, float grow, boolean mirror) {
	}

	static boolean exists(final String name) {
		return AnimalShape.class.getResource(path(name)) != null;
	}

	private static String path(final String name) {
		return "/assets/" + Ashes.MOD_ID + "/animal_models/" + name + ".json";
	}

	/** Read from the mod itself, because bodies are built before resource packs are there. */
	static AnimalShape read(final String name) {
		String path = path(name);
		try (InputStream file = AnimalShape.class.getResourceAsStream(path)) {
			if (file == null) {
				throw new IOException("There is no " + path);
			}

			return GSON.fromJson(new InputStreamReader(file, StandardCharsets.UTF_8), AnimalShape.class);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	boolean hops() {
		return "hop".equals(this.gait);
	}

	float size() {
		return this.scale == 0.0F ? 1.0F : this.scale;
	}

	float headSize() {
		return this.head == 0.0F ? 1.0F : this.head;
	}

	LayerDefinition build() {
		MeshDefinition mesh = new MeshDefinition();
		add(mesh.getRoot(), this.parts);
		return LayerDefinition.create(mesh, this.texture[0], this.texture[1]);
	}

	private static void add(final PartDefinition to, final @Nullable Map<String, Part> parts) {
		if (parts != null) {
			parts.forEach((name, part) -> add(to.addOrReplaceChild(name, boxes(part), place(part)), part.parts));
		}
	}

	private static CubeListBuilder boxes(final Part part) {
		CubeListBuilder boxes = CubeListBuilder.create();
		if (part.boxes != null) {
			for (Box box : part.boxes) {
				boxes.texOffs(box.uv[0], box.uv[1]).mirror(box.mirror)
					.addBox(box.from[0], box.from[1], box.from[2], box.size[0], box.size[1], box.size[2], new CubeDeformation(box.grow));
			}
		}

		return boxes;
	}

	private static PartPose place(final Part part) {
		float[] turn = part.rotation == null ? new float[3] : part.rotation;
		return PartPose.offsetAndRotation(part.pivot[0], part.pivot[1], part.pivot[2], turn[0] * Mth.DEG_TO_RAD, turn[1] * Mth.DEG_TO_RAD, turn[2] * Mth.DEG_TO_RAD);
	}
}
