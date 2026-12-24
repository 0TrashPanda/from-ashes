package dev.trashpanda.fromashes.tools;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.Materials;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** The materials a tool was put together from. */
public record ToolParts(Holder<Material> head, Holder<Material> handle, Holder<Material> binding) {
	public static final Codec<ToolParts> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Materials.HOLDER_CODEC.fieldOf("head").forGetter(ToolParts::head),
		Materials.HOLDER_CODEC.fieldOf("handle").forGetter(ToolParts::handle),
		Materials.HOLDER_CODEC.fieldOf("binding").forGetter(ToolParts::binding)
	).apply(instance, ToolParts::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, ToolParts> STREAM_CODEC = StreamCodec.composite(
		Materials.HOLDER_STREAM_CODEC, ToolParts::head,
		Materials.HOLDER_STREAM_CODEC, ToolParts::handle,
		Materials.HOLDER_STREAM_CODEC, ToolParts::binding,
		ToolParts::new
	);
}
