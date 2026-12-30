package dev.trashpanda.fromashes.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.client.model.loading.v1.UnbakedModelDeserializer;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.model.MeshQuadCollection;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.geometry.UnbakedGeometry;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Models that are not made of boxes, for blocks and items alike. Such a file has the type "from-ashes:mesh" and lists loose quads, with the light already in
 * the colours of their corners; art/mesh.py writes them. A block state cannot turn them.
 */
final class MeshModel {
	/** For each corner: x, y, z and u, v in sixteenths, and the colour. */
	private static final int NUMBERS = 6;

	private MeshModel() {
	}

	private record Group(String texture, boolean translucent, int tint, float[][] places, int[][] colors) {
	}

	static void register() {
		UnbakedModelDeserializer.register(Ashes.id("mesh"), (json, context) -> read(json));
	}

	private static UnbakedModel read(final JsonObject json) {
		List<Group> groups = new ArrayList<>();
		for (JsonElement element : json.getAsJsonArray("groups")) {
			JsonObject group = element.getAsJsonObject();
			JsonArray quads = group.getAsJsonArray("quads");
			float[][] places = new float[quads.size()][4 * (NUMBERS - 1)];
			int[][] colors = new int[quads.size()][4];
			for (int quad = 0; quad < quads.size(); quad++) {
				JsonArray numbers = quads.get(quad).getAsJsonArray();
				for (int corner = 0; corner < 4; corner++) {
					for (int i = 0; i < NUMBERS - 1; i++) {
						places[quad][corner * (NUMBERS - 1) + i] = numbers.get(corner * NUMBERS + i).getAsFloat() / 16.0F;
					}

					colors[quad][corner] = (int) numbers.get(corner * NUMBERS + NUMBERS - 1).getAsLong();
				}
			}

			groups.add(new Group(group.get("texture").getAsString().substring(1), group.get("layer").getAsString().equals("translucent"), group.get("tint").getAsInt(), places, colors));
		}

		UnbakedGeometry geometry = (textures, baker, state, name) -> bake(groups, textures, baker, state, name);
		return new CuboidModel(geometry, null, null, null, TextureSlots.parseTextureMap(json.getAsJsonObject("textures")), Identifier.parse(json.get("parent").getAsString()));
	}

	private static QuadCollection bake(final List<Group> groups, final TextureSlots textures, final ModelBaker baker, final ModelState state, final ModelDebugName name) {
		MutableMesh mesh = Renderer.get().mutableMesh();
		QuadEmitter emitter = mesh.emitter();
		for (Group group : groups) {
			TextureAtlasSprite sprite = baker.materials().resolveSlot(textures, group.texture, name).sprite();
			for (int quad = 0; quad < group.places.length; quad++) {
				float[] place = group.places[quad];
				for (int corner = 0; corner < 4; corner++) {
					int at = corner * (NUMBERS - 1);
					emitter.pos(corner, place[at], place[at + 1], place[at + 2]);
					emitter.uv(corner, sprite.getU(place[at + 3]), sprite.getV(place[at + 4]));
					emitter.color(corner, group.colors[quad][corner]);
				}

				BushyLeaves.finish(emitter, group.tint);
				if (group.translucent) {
					emitter.chunkLayer(ChunkSectionLayer.TRANSLUCENT);
				}

				emitter.emit();
			}
		}

		return new MeshQuadCollection(mesh.immutableCopy());
	}
}
