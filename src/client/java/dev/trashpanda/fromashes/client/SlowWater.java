package dev.trashpanda.fromashes.client;

import com.mojang.serialization.MapCodec;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.metadata.animation.AnimationFrame;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * The picture of flowing water, vanilla's or that of a resource pack, at a third of its pace. Adapted from Rivers and Streams
 * (MIT, LegendarySpy), see THIRD_PARTY.md.
 */
public record SlowWater() implements SpriteSource {
	public static final MapCodec<SlowWater> CODEC = MapCodec.unit(SlowWater::new);
	public static final Identifier SPRITE = Ashes.id("block/water_flow_slow");
	private static final Identifier FLOWING = Identifier.withDefaultNamespace("block/water_flow");
	private static final int PACE = 3;

	/** Set whenever the models of fluids are made. */
	public static volatile Material.@Nullable Baked baked;

	@Override
	public void run(final ResourceManager resources, final Output output) {
		resources.getResource(TEXTURE_ID_CONVERTER.idToFile(FLOWING)).ifPresent(water ->
			output.add(SPRITE, new Resource(water.source(), water::open, () -> slowed(water.metadata()))));
	}

	@Override
	public MapCodec<SlowWater> codec() {
		return CODEC;
	}

	private static ResourceMetadata slowed(final ResourceMetadata original) {
		return new ResourceMetadata() {
			@Override
			@SuppressWarnings("unchecked")
			public <T> Optional<T> getSection(final MetadataSectionType<T> type) {
				Optional<T> section = original.getSection(type);
				return type != AnimationMetadataSection.TYPE ? section : (Optional<T>) section.map(animation -> slowed((AnimationMetadataSection) animation));
			}
		};
	}

	private static AnimationMetadataSection slowed(final AnimationMetadataSection animation) {
		Optional<List<AnimationFrame>> frames = animation.frames().map(list -> list.stream()
			.map(frame -> new AnimationFrame(frame.index(), frame.time().map(time -> time * PACE))).toList());
		return new AnimationMetadataSection(frames, animation.frameWidth(), animation.frameHeight(), animation.defaultFrameTime() * PACE, true);
	}
}
