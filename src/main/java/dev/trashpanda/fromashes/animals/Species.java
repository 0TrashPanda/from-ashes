package dev.trashpanda.fromashes.animals;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * What a wild animal is like.
 *
 * @param health half hearts, vanilla's are gone in three blows
 * @param sight  blocks at which it notices somebody walking up to it
 * @param sprint how much faster than walking it flees
 * @param anger  chance that it turns on you when you hurt it, 0 for those that only run
 * @param damage of one charge
 */
record Species(float health, float sight, double sprint, float anger, float damage) {
	private static final Map<EntityType<?>, Species> WILD = Map.of(
		EntityTypes.RABBIT, new Species(4.0F, 14.0F, 2.4, 0.0F, 0.0F),
		EntityTypes.CHICKEN, new Species(4.0F, 7.0F, 1.7, 0.0F, 0.0F),
		EntityTypes.SHEEP, new Species(14.0F, 16.0F, 1.8, 0.0F, 0.0F),
		EntityTypes.PIG, new Species(20.0F, 9.0F, 1.6, 0.8F, 4.0F),
		EntityTypes.COW, new Species(28.0F, 13.0F, 2.1, 0.4F, 6.0F),
		EntityTypes.HORSE, new Species(0.0F, 18.0F, 1.7, 0.0F, 0.0F),
		EntityTypes.DONKEY, new Species(0.0F, 14.0F, 1.7, 0.0F, 0.0F)
	);
	/** They already know how to behave, and only get tougher. */
	private static final Map<EntityType<?>, Float> TOUGH = Map.of(
		EntityTypes.WOLF, 16.0F,
		EntityTypes.POLAR_BEAR, 50.0F,
		EntityTypes.GOAT, 18.0F,
		EntityTypes.FOX, 12.0F
	);

	static @Nullable Species of(final EntityType<?> type) {
		return WILD.get(type);
	}

	/** 0 when vanilla's number stays. */
	static float healthOf(final EntityType<?> type) {
		Species species = of(type);
		return species != null ? species.health : TOUGH.getOrDefault(type, 0.0F);
	}
}
