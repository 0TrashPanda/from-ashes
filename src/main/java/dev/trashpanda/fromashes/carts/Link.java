package dev.trashpanda.fromashes.carts;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** One end of a rope between two carts. Both carts remember it. */
record Link(UUID other, ItemStack rope) {
	static final Codec<Link> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		UUIDUtil.CODEC.fieldOf("other").forGetter(Link::other),
		ItemStack.CODEC.fieldOf("rope").forGetter(Link::rope)
	).apply(instance, Link::new));
}
