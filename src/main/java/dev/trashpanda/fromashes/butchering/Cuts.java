package dev.trashpanda.fromashes.butchering;

import dev.trashpanda.fromashes.wildlife.WildAnimal;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a body can be taken apart into, in that order: the wool and the hide first, then what is under it.
 *
 * @param drag how much slower you are when you pull it along, 0 to 1
 */
record Cuts(double drag, List<Cut> parts) {
	/** One round of work. */
	record Cut(Item item, int count) {
	}

	/** As much as shearing gives on average. A living sheep grows it back, a dead one does not. */
	private static final int WOOL = 2;
	/** A skin of this many small hides comes off in one large piece. */
	private static final int LARGE_HIDE = 3;
	private static final Map<EntityType<?>, Cuts> OF = new HashMap<>();

	static {
		Cuts cattle = new Cuts(0.5, parts(3, Items.BEEF, 6, 3, 3, 5));
		Cuts horse = new Cuts(0.5, parts(3, Items.BEEF, 5, 1, 4, 5));
		Cuts donkey = new Cuts(0.5, parts(2, Items.BEEF, 5, 1, 4, 5));
		Cuts goat = new Cuts(0.3, parts(1, Items.MUTTON, 3, 1, 2, 3));
		OF.put(EntityTypes.COW, cattle);
		OF.put(EntityTypes.MOOSHROOM, cattle);
		OF.put(EntityTypes.HORSE, horse);
		OF.put(EntityTypes.DONKEY, donkey);
		OF.put(EntityTypes.MULE, donkey);
		OF.put(EntityTypes.LLAMA, donkey);
		OF.put(EntityTypes.PIG, new Cuts(0.35, parts(1, Items.PORKCHOP, 4, 4, 1, 3)));
		OF.put(Wildlife.WILD_BOAR, new Cuts(0.4, parts(1, Items.PORKCHOP, 5, 4, 2, 4)));
		OF.put(Wildlife.RED_DEER, new Cuts(0.4, parts(3, Wildlife.VENISON, 6, 1, 4, 4)));
		OF.put(Wildlife.MOOSE, new Cuts(0.75, parts(6, Wildlife.VENISON, 16, 5, 6, 8)));
		OF.put(Wildlife.HARE, small(1, 2));
		OF.put(Wildlife.SQUIRREL, small(1, 1));
		OF.put(Wildlife.PARTRIDGE, bird(2, 1, 0));
		OF.put(Wildlife.WOOD_PIGEON, bird(2, 1, 0));
		OF.put(Wildlife.DUCK, bird(3, 1, 1));
		OF.put(Wildlife.GOOSE, bird(6, 3, 2));
		OF.put(Wildlife.BROWN_BEAR, new Cuts(0.6, parts(4, Wildlife.BEAR_MEAT, 6, 8, 3, 6)).then(new Cut(Wildlife.CLAW, 4)));
		OF.put(Wildlife.LYNX, new Cuts(0.1, parts(1, null, 0, 0, 1, 2)).then(new Cut(Wildlife.CLAW, 2)));
		OF.put(Wildlife.WOLVERINE, new Cuts(0.1, parts(1, null, 0, 1, 0, 2)).then(new Cut(Wildlife.CLAW, 2)));
		OF.put(EntityTypes.SHEEP, goat);
		OF.put(EntityTypes.GOAT, goat);
		OF.put(EntityTypes.POLAR_BEAR, new Cuts(0.6, parts(4, Items.BEEF, 4, 6, 3, 6)));
		OF.put(EntityTypes.WOLF, new Cuts(0.15, parts(1, null, 0, 0, 1, 2)));
		OF.put(EntityTypes.FOX, new Cuts(0.05, parts(1, null, 0, 0, 0, 1)));
		OF.put(EntityTypes.RABBIT, new Cuts(0.0, List.of(new Cut(Items.RABBIT_HIDE, 1), new Cut(Items.RABBIT, 1), new Cut(Items.BONE, 1))));
		OF.put(EntityTypes.CHICKEN, new Cuts(0.0, List.of(new Cut(Items.FEATHER, 4), new Cut(Items.CHICKEN, 1), new Cut(Items.BONE, 1))));
	}

	private static Cuts small(final int pelts, final int meats) {
		return new Cuts(0.0, List.of(new Cut(Items.RABBIT_HIDE, pelts), new Cut(Wildlife.SMALL_GAME, meats), new Cut(Items.BONE, 1)));
	}

	private static Cuts bird(final int feathers, final int meats, final int fat) {
		List<Cut> parts = new ArrayList<>(List.of(new Cut(Items.FEATHER, feathers), new Cut(Wildlife.FOWL, meats)));
		add(parts, Butchering.FAT, fat);
		return new Cuts(0.0, List.copyOf(parts));
	}

	/** @param hide counted in small hides. What is left over next to a large one comes from the neck and the legs */
	private static List<Cut> parts(final int hide, final Item meat, final int meats, final int fat, final int tendons, final int bones) {
		List<Cut> parts = new ArrayList<>();
		add(parts, Butchering.LARGE_RAW_HIDE, hide / LARGE_HIDE);
		add(parts, Butchering.RAW_HIDE, hide % LARGE_HIDE);
		for (int left = meats; left > 0; left -= 2) {
			parts.add(new Cut(meat, Math.min(2, left)));
		}

		add(parts, Butchering.FAT, fat);
		add(parts, Butchering.TENDON, tendons);
		add(parts, Items.BONE, bones);
		return List.copyOf(parts);
	}

	private static void add(final List<Cut> parts, final Item item, final int count) {
		if (count > 0) {
			parts.add(new Cut(item, count));
		}
	}

	static boolean has(final EntityType<?> type) {
		return OF.containsKey(type);
	}

	static Cuts of(final Mob mob) {
		Cuts cuts = OF.get(mob.getType());
		if (mob instanceof WildAnimal animal && animal.antlers().worth() > 0) {
			return cuts.then(new Cut(Wildlife.antlerOf(mob.getType()), animal.antlers().worth()));
		}

		if (mob.getType() == Wildlife.WILD_BOAR && mob instanceof WildAnimal boar && boar.isMale() && !boar.isBaby() && boar.tameness() < 2) {
			return cuts.then(new Cut(Wildlife.BOAR_TUSK, 2));
		}

		return mob instanceof Sheep sheep && sheep.readyForShearing() ? cuts.under(new Cut(Items.WOOL.pick(sheep.getColor()), WOOL)) : cuts;
	}

	/** They stay on the head until the end. */
	private Cuts then(final Cut last) {
		List<Cut> all = new ArrayList<>(this.parts);
		all.add(last);
		return new Cuts(this.drag, all);
	}

	private Cuts under(final Cut fleece) {
		List<Cut> all = new ArrayList<>(this.parts);
		all.addFirst(fleece);
		return new Cuts(this.drag, all);
	}
}
