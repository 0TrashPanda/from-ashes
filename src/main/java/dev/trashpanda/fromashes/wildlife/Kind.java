package dev.trashpanda.fromashes.wildlife;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/** What one of our own animals is made of. How it notices, flees and fights is in {@code animals.Species}, as for vanilla's animals. */
public final class Kind {
	private static final Map<EntityType<?>, Kind> KINDS = new HashMap<>();

	private final EntityDimensions adult;
	private final EntityDimensions young;
	private final EntityDimensions carcass;
	private final TagKey<Item> food;
	private final Set<Habit> habits = EnumSet.noneOf(Habit.class);
	private double speed = 0.2;
	private Voice voice = Voice.SILENT;
	private Voice squeak = Voice.SILENT;
	private @Nullable Season calls;
	private int family = 6;
	private int shy = 4;
	private int generations;
	private @Nullable Supplier<? extends EntityType<? extends Animal>> tamed;

	/** Vanilla sounds by their name, null for silence, and how much higher or lower they are played. */
	public record Voice(@Nullable String ambient, @Nullable String hurt, @Nullable String death, @Nullable String angry, @Nullable String call, @Nullable String step, float pitch) {
		private static final Voice SILENT = new Voice(null, null, null, null, null, null, 1.0F);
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

	Voice voice() {
		return this.voice;
	}

	Voice squeak() {
		return this.squeak;
	}

	@Nullable Season calls() {
		return this.calls;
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

	static @Nullable SoundEvent sound(final @Nullable String name) {
		return name == null ? null : BuiltInRegistries.SOUND_EVENT.getValue(Identifier.withDefaultNamespace(name));
	}
}
