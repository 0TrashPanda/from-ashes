package dev.trashpanda.fromashes.wildlife;

import dev.trashpanda.fromashes.climate.Season;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * What one of our own animals is made of. How it notices, flees and fights is in {@code animals.Species}, as for vanilla's animals.
 *
 * @param adult   width, height and eyes
 * @param young   the same for one that is not grown up
 * @param carcass how much room it takes when it lies dead
 * @param speed   walking speed attribute, a cow has 0.2
 * @param food    what it eats from your hand, and takes as bait
 * @param voice   of the grown ones
 * @param squeak  of the young
 * @param antlers whether the males carry antlers and drop them every winter
 * @param roots   turns the soil over with its nose instead of grazing
 * @param calls   the season in which the males call, null for never
 * @param family  with this many together no more young are born
 */
public record Kind(EntityDimensions adult, EntityDimensions young, EntityDimensions carcass, double speed, TagKey<Item> food, Voice voice, Voice squeak,
	boolean antlers, boolean roots, @Nullable Season calls, int family) {
	private static final Map<EntityType<?>, Kind> KINDS = new HashMap<>();

	/** Vanilla sounds by their name, null for silence, and how much higher or lower they are played. */
	public record Voice(@Nullable String ambient, @Nullable String hurt, @Nullable String death, @Nullable String angry, @Nullable String call, String step, float pitch) {
	}

	static void put(final EntityType<?> type, final Kind kind) {
		KINDS.put(type, kind);
	}

	static Kind of(final EntityType<?> type) {
		return KINDS.get(type);
	}

	static @Nullable SoundEvent sound(final @Nullable String name) {
		return name == null ? null : BuiltInRegistries.SOUND_EVENT.getValue(Identifier.withDefaultNamespace(name));
	}
}
