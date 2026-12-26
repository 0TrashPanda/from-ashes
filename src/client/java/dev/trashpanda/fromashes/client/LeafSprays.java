package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;

/**
 * Cuts ragged sprays out of leaf textures while the game loads, so that they fit every tree, every mod and every texture pack.
 *
 * @param textures how the names of the block textures end that get a spray
 * @param shape    a picture in {@code textures/leaf_spray}: what is left of the leaves, and how light they are
 * @param light    makes a dark texture lighter
 * @param kind     what it is for, so that one texture can have more than one
 */
record LeafSprays(String textures, Identifier shape, float light, String kind) implements SpriteSource {
	static final MapCodec<LeafSprays> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		Codec.STRING.fieldOf("textures").forGetter(LeafSprays::textures),
		Identifier.CODEC.fieldOf("shape").forGetter(LeafSprays::shape),
		Codec.floatRange(0.0F, 4.0F).optionalFieldOf("light", 1.0F).forGetter(LeafSprays::light),
		Codec.STRING.optionalFieldOf("kind", "spray").forGetter(LeafSprays::kind)
	).apply(instance, LeafSprays::new));
	/** The mipmaps of vanilla's leaves: from far away the gaps are dark, not see-through. */
	private static final TextureMetadataSection FAR_AWAY = new TextureMetadataSection(false, false, MipmapStrategy.DARK_CUTOUT, 0.0F);
	/** The same leaves, white with snow. */
	static final String SNOWED = "snowed";
	private static final String FOLDER = "textures/block";
	/** The shapes are drawn for textures of this size. */
	private static final int BLOCK = 16;

	/** The spray of a texture. */
	static Identifier of(final Identifier texture) {
		return of(texture, "spray");
	}

	static Identifier of(final Identifier texture, final String kind) {
		return Ashes.id(kind + "/" + texture.getNamespace() + "/" + texture.getPath());
	}

	@Override
	public void run(final ResourceManager resources, final Output output) {
		Optional<Resource> outline = resources.getResource(this.shape.withPath(path -> "textures/leaf_spray/" + path + ".png"));
		if (outline.isEmpty()) {
			Ashes.LOGGER.warn("No leaf spray called {}", this.shape);
			return;
		}

		resources.listResources(FOLDER, file -> file.getPath().endsWith(this.textures + ".png")).forEach((file, leaves) -> {
			Identifier id = of(TEXTURE_ID_CONVERTER.fileToId(file), this.kind);
			output.add(id, (DiscardableLoader) loader -> this.cut(id, leaves, outline.get()));
		});
	}

	private @Nullable SpriteContents cut(final Identifier id, final Resource leaves, final Resource outline) {
		try (InputStream leavesFile = leaves.open(); NativeImage from = NativeImage.read(leavesFile); InputStream outlineFile = outline.open(); NativeImage shape = NativeImage.read(outlineFile)) {
			// A texture that moves has its pictures below each other. The first one will do.
			int block = from.getWidth();
			int size = block * shape.getWidth() / BLOCK;
			NativeImage spray = new NativeImage(size, size, true);
			for (int x = 0; x < size; x++) {
				for (int y = 0; y < size; y++) {
					int shade = shape.getPixel(x * shape.getWidth() / size, y * shape.getHeight() / size);
					if (ARGB.alpha(shade) > 0) {
						// From the middle, so that the leaves lie as they do on the block.
						int leaf = brighten(ARGB.multiply(from.getPixel((x + block / 2) % block, (y + block / 2) % block), shade), this.light);
						spray.setPixel(x, y, this.kind.equals(SNOWED) ? snowed(leaf) : leaf);
					}
				}
			}

			return new SpriteContents(id, new FrameSize(size, size), spray, Optional.empty(), List.of(), Optional.of(FAR_AWAY));
		} catch (IOException e) {
			Ashes.LOGGER.warn("Could not cut leaves for {}", id, e);
			return null;
		}
	}

	/** Each leaf can still be told from the next, by a little blue shade. */
	private static int snowed(final int leaf) {
		float light = Math.min(1.0F, (ARGB.red(leaf) + ARGB.green(leaf) + ARGB.blue(leaf)) / 480.0F);
		return ARGB.color(ARGB.alpha(leaf), (int) (205.0F + 48.0F * light), (int) (215.0F + 39.0F * light), (int) (230.0F + 25.0F * light));
	}

	private static int brighten(final int color, final float light) {
		return ARGB.color(ARGB.alpha(color), Math.min(255, (int) (ARGB.red(color) * light)), Math.min(255, (int) (ARGB.green(color) * light)), Math.min(255, (int) (ARGB.blue(color) * light)));
	}

	@Override
	public MapCodec<LeafSprays> codec() {
		return CODEC;
	}
}
