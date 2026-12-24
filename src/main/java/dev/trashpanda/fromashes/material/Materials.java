package dev.trashpanda.fromashes.material;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.codec.RegistryCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;

import com.mojang.serialization.Codec;

public final class Materials implements AshesModule {
	public static final ResourceKey<Registry<Material>> REGISTRY = ResourceKey.createRegistryKey(Ashes.id("material"));
	public static final Codec<Holder<Material>> HOLDER_CODEC = RegistryCodecs.holder(REGISTRY);
	public static final StreamCodec<RegistryFriendlyByteBuf, Holder<Material>> HOLDER_STREAM_CODEC = ByteBufCodecs.holderRegistry(REGISTRY);

	/** The material an item consists of. */
	public static final DataComponentType<Holder<Material>> MATERIAL = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE,
		Ashes.id("material"),
		new DataComponentType.Builder<Holder<Material>>().persistent(HOLDER_CODEC).networkSynchronized(HOLDER_STREAM_CODEC).cacheEncoding().build()
	);

	public static ResourceKey<Material> key(final String name) {
		return ResourceKey.create(REGISTRY, Ashes.id(name));
	}

	@Override
	public void initialize() {
		DynamicRegistries.registerSynced(REGISTRY, Material.CODEC);
	}
}
