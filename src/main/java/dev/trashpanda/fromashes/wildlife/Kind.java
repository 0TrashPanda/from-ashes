package dev.trashpanda.fromashes.wildlife;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** What one of our own animals is made of. How it notices, flees and fights is in {@code animals.Species}, as for vanilla's animals. */
public final class Kind {
	private static final Map<EntityType<?>, Kind> KINDS = new HashMap<>();

	private final EntityDimensions adult;
	private final EntityDimensions young;
	private final EntityDimensions carcass;
	private final TagKey<Item> food;
	private final TagKey<EntityType<?>> prey;
	private final TagKey<EntityType<?>> weakPrey;
	private final TagKey<Block> browse;
	private final Set<Habit> habits = EnumSet.noneOf(Habit.class);
	private double speed = 0.2;
	private Voice voice = Voice.SILENT;
	private Voice squeak = Voice.SILENT;
	private @Nullable Season calls;
	private int family = 6;
	private int shy = 4;
	private float fertile = 1.0F;
	private float female = 1.0F;
	private float hottest = Float.MAX_VALUE;
	private int generations;
	private Wings wings = Wings.NONE;
	private @Nullable Supplier<? extends EntityType<? extends Animal>> tamed;

	/** Vanilla sounds by their name, null for silence, and how much higher or lower they are played. */
	public record Voice(@Nullable String ambient, @Nullable String hurt, @Nullable String death, @Nullable String angry, @Nullable String call, @Nullable String step, float pitch) {
		private static final Voice SILENT = new Voice(null, null, null, null, null, null, 1.0F);
	}

	/**
	 * @param speed blocks per tick
	 * @param far   blocks it flies when it is startled
	 * @param high  blocks above the trees or the ground
	 * @param beat  ticks between two wingbeats that you hear
	 * @param pitch of those, and of the noise when it takes off
	 */
	public record Wings(double speed, int far, int high, int beat, float pitch) {
		private static final Wings NONE = new Wings(0.0, 0, 0, 20, 1.0F);
	}

	/**
	 * It eats what is in the item tag {@code food/<name>}, from your hand and as bait.
	 *
	 * @param adult   width, height and eyes
	 * @param young   the same for one that is not grown up
	 * @param carcass how much room it takes when it lies dead
	 */
	Kind(final String name, final EntityDimensions adult, final EntityDimensions young, final EntityDimensions carcass) {
		this.food = Ashes.itemTag("food/" + name);
		this.prey = TagKey.create(Registries.ENTITY_TYPE, Ashes.id("prey/" + name));
		this.weakPrey = TagKey.create(Registries.ENTITY_TYPE, Ashes.id("prey/" + name + "_weak"));
		this.browse = TagKey.create(Registries.BLOCK, Ashes.id("browse/" + name));
		this.adult = adult;
		this.young = young;
		this.carcass = carcass;
	}

	/** The movement speed attribute, a cow has 0.2. */
	Kind speed(final double speed) {
		this.speed = speed;
		return this;
	}

	Kind voices(final Voice grown, final Voice young) {
		this.voice = grown;
		this.squeak = young;
		return this;
	}

	/** The season in which the males call. */
	Kind calls(final Season season) {
		this.calls = season;
		return this;
	}

	/** With this many together no more young are born. */
	Kind family(final int most) {
		this.family = most;
		return this;
	}

	/** Part of the springs in which she has young. */
	Kind fertile(final float chance) {
		this.fertile = chance;
		return this;
	}

	/** How large females are compared to males. */
	Kind females(final float size) {
		this.female = size;
		return this;
	}

	/** It is only found where the average of the whole year is not above this, in degrees. */
	Kind upTo(final float yearAverage) {
		this.hottest = yearAverage;
		return this;
	}

	/** Days on which a grown one has to be fed before it trusts people for good. The young need half as many. */
	Kind shy(final int meals) {
		this.shy = meals;
		return this;
	}

	/** Raised by people it changes a little with every generation, and the young of the last one are this farm animal. */
	Kind tames(final int generations, final Supplier<? extends EntityType<? extends Animal>> into) {
		this.generations = generations;
		this.tamed = into;
		return this;
	}

	/** Takes off when it is startled. */
	Kind flies(final double blocksPerTick, final int far, final int high, final int beat, final float pitch) {
		this.wings = new Wings(blocksPerTick, far, high, beat, pitch);
		return this;
	}

	Kind habits(final Habit... habits) {
		this.habits.addAll(Set.of(habits));
		return this;
	}

	static void put(final EntityType<?> type, final Kind kind) {
		KINDS.put(type, kind);
	}

	static Kind of(final EntityType<?> type) {
		return KINDS.get(type);
	}

	EntityDimensions adult() {
		return this.adult;
	}

	EntityDimensions young() {
		return this.young;
	}

	EntityDimensions carcass() {
		return this.carcass;
	}

	double speed() {
		return this.speed;
	}

	TagKey<Item> food() {
		return this.food;
	}

	TagKey<EntityType<?>> prey() {
		return this.prey;
	}

	/** What it only catches when it is young. */
	TagKey<EntityType<?>> weakPrey() {
		return this.weakPrey;
	}

	TagKey<Block> browse() {
		return this.browse;
	}

	float fertile() {
		return this.fertile;
	}

	float female() {
		return this.female;
	}

	float hottest() {
		return this.hottest;
	}

	Voice voice() {
		return this.voice;
	}

	Voice squeak() {
		return this.squeak;
	}

	@Nullable Season calls() {
		return this.calls;
	}

	Wings wings() {
		return this.wings;
	}

	boolean flies() {
		return this.wings != Wings.NONE;
	}

	int family() {
		return this.family;
	}

	int shy() {
		return this.shy;
	}

	/** How many generations it takes, 0 for those that always stay wild. */
	int generations() {
		return this.generations;
	}

	@Nullable EntityType<? extends Animal> tamed() {
		return this.tamed == null ? null : this.tamed.get();
	}

	public boolean has(final Habit habit) {
		return this.habits.contains(habit);
	}

	/** Names of sounds that the game does not know, for the tests. */
	public static List<String> unknownSounds() {
		return KINDS.values().stream().flatMap(kind -> Stream.of(kind.voice, kind.squeak))
			.flatMap(voice -> Stream.of(voice.ambient, voice.hurt, voice.death, voice.angry, voice.call, voice.step))
			.filter(name -> name != null && sound(name) == null).toList();
	}

	static @Nullable SoundEvent sound(final @Nullable String name) {
		return name == null ? null : BuiltInRegistries.SOUND_EVENT.getValue(Identifier.withDefaultNamespace(name));
	}
}
