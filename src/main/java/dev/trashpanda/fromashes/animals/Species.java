package dev.trashpanda.fromashes.animals;

import dev.trashpanda.fromashes.wildlife.Wildlife;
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
 * @param open   the same as sight, but for one that stands under the open sky with nothing around it
 * @param defends blocks at which it goes for you, instead of running, when it is wounded or has young with it. 0 for never
 * @param herd   blocks at which the others hear that something is wrong
 */
record Species(float health, float sight, double sprint, float anger, float damage, float open, float defends, double herd) {
	private static final double EARSHOT = 12.0;

	private static final Map<EntityType<?>, Species> WILD = Map.ofEntries(
		Map.entry(EntityTypes.RABBIT, new Species(4.0F, 14.0F, 2.4, 0.0F, 0.0F)),
		Map.entry(EntityTypes.CHICKEN, new Species(4.0F, 7.0F, 1.7, 0.0F, 0.0F)),
		Map.entry(EntityTypes.SHEEP, new Species(14.0F, 16.0F, 1.8, 0.0F, 0.0F)),
		Map.entry(EntityTypes.PIG, new Species(20.0F, 9.0F, 1.6, 0.8F, 4.0F)),
		Map.entry(EntityTypes.COW, new Species(28.0F, 13.0F, 2.1, 0.4F, 6.0F)),
		Map.entry(EntityTypes.HORSE, new Species(0.0F, 18.0F, 1.7, 0.0F, 0.0F)),
		Map.entry(EntityTypes.DONKEY, new Species(0.0F, 14.0F, 1.7, 0.0F, 0.0F)),
		// Seen from afar in open country, where it wants a lot of room. In a forest you get closer.
		Map.entry(Wildlife.RED_DEER, new Species(18.0F, 20.0F, 2.1, 0.0F, 0.0F, 34.0F, 0.0F, 26.0)),
		// Bad eyes, bad temper.
		Map.entry(Wildlife.WILD_BOAR, new Species(24.0F, 10.0F, 1.7, 0.8F, 5.0F, 12.0F, 6.0F, 16.0)),
		Map.entry(Wildlife.HARE, new Species(6.0F, 10.0F, 2.6, 0.0F, 0.0F, 20.0F, 0.0F, 8.0)),
		Map.entry(Wildlife.SQUIRREL, new Species(3.0F, 9.0F, 2.0, 0.0F, 0.0F, 13.0F, 0.0F, 8.0)),
		// Lets you come close, and then the whole covey bursts up at your feet.
		Map.entry(Wildlife.PARTRIDGE, new Species(4.0F, 6.0F, 1.9, 0.0F, 0.0F, 8.0F, 0.0F, 14.0)),
		Map.entry(Wildlife.WOOD_PIGEON, new Species(4.0F, 13.0F, 1.6, 0.0F, 0.0F, 22.0F, 0.0F, 18.0)),
		Map.entry(Wildlife.DUCK, new Species(5.0F, 14.0F, 1.6, 0.0F, 0.0F, 20.0F, 0.0F, 18.0)),
		Map.entry(Wildlife.GOOSE, new Species(10.0F, 16.0F, 1.6, 0.6F, 1.0F, 26.0F, 5.0F, 24.0)),
		// The nose tells it that you come. It leaves, unless there is something to defend.
		Map.entry(Wildlife.BROWN_BEAR, new Species(46.0F, 15.0F, 1.8, 0.8F, 8.0F, 24.0F, 9.0F, 14.0)),
		Map.entry(Wildlife.LYNX, new Species(14.0F, 20.0F, 2.1, 0.3F, 3.0F, 30.0F, 4.0F, 10.0)),
		Map.entry(Wildlife.WOLVERINE, new Species(16.0F, 11.0F, 1.7, 0.9F, 4.0F, 17.0F, 6.0F, 10.0)),
		// Knows how large it is. It lets you come rather close, and then walks off, or does not.
		Map.entry(Wildlife.MOOSE, new Species(54.0F, 10.0F, 1.7, 0.6F, 9.0F, 14.0F, 8.0F, 12.0))
	);
	/** They already know how to behave, and only get tougher. */
	private static final Map<EntityType<?>, Float> TOUGH = Map.of(
		EntityTypes.WOLF, 16.0F,
		EntityTypes.POLAR_BEAR, 50.0F,
		EntityTypes.GOAT, 18.0F,
		EntityTypes.FOX, 12.0F
	);

	private Species(final float health, final float sight, final double sprint, final float anger, final float damage) {
		this(health, sight, sprint, anger, damage, sight, 0.0F, EARSHOT);
	}

	static @Nullable Species of(final EntityType<?> type) {
		return WILD.get(type);
	}

	/** 0 when vanilla's number stays. */
	static float healthOf(final EntityType<?> type) {
		Species species = of(type);
		return species != null ? species.health : TOUGH.getOrDefault(type, 0.0F);
	}
}
