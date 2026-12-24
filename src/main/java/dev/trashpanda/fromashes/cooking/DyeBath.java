package dev.trashpanda.fromashes.cooking;

import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Hot water draws the colour out of plants. Which plant gives which colour is in the item tags {@code dye_stuffs/<colour>}. */
public final class DyeBath {
	/** Dyes from one piece. Crushing a flower in the grid gives half of that. */
	private static final int DYES = 2;
	private static final Map<DyeColor, TagKey<Item>> STUFFS = new EnumMap<>(DyeColor.class);

	static {
		for (DyeColor color : DyeColor.values()) {
			STUFFS.put(color, Ashes.itemTag("dye_stuffs/" + color.getSerializedName()));
		}
	}

	private DyeBath() {
	}

	/** Null for what gives no colour. */
	public static @Nullable DyeColor color(final ItemStack stack) {
		for (var stuff : STUFFS.entrySet()) {
			if (stack.is(stuff.getValue())) {
				return stuff.getKey();
			}
		}

		return null;
	}

	static boolean isDyeStuff(final ItemStack stack) {
		// What can be eaten goes into the stew.
		return !stack.isEmpty() && color(stack) != null && !Stew.isIngredient(stack);
	}

	/** Every piece gives its own colour, also in one pot together. */
	static List<ItemStack> simmer(final List<ItemStack> stuffs) {
		Map<DyeColor, Integer> counts = new EnumMap<>(DyeColor.class);
		for (ItemStack stuff : stuffs) {
			DyeColor color = color(stuff);
			if (color != null) {
				counts.merge(color, DYES, Integer::sum);
			}
		}

		List<ItemStack> dyes = new ArrayList<>();
		counts.forEach((color, count) -> dyes.add(new ItemStack(Items.DYE.pick(color), count)));
		return dyes;
	}
}
