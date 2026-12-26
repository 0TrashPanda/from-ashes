package dev.trashpanda.fromashes.woods;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.material.Materials;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.MapColor;

import java.util.ArrayList;
import java.util.List;

/** The woods of trees that vanilla does not have. A new one is a line here, a line in art/wood_textures.py, and its trees. */
public final class Woods implements AshesModule {
	private static final List<Wood> ALL = new ArrayList<>();

	public static final Wood WALNUT = wood("walnut", MapColor.TERRACOTTA_BROWN, MapColor.COLOR_GRAY);
	public static final Wood OLIVE = wood("olive", MapColor.SAND, MapColor.STONE);
	/** Apple, pear, plum and fig. */
	public static final Wood FRUITWOOD = wood("fruitwood", MapColor.TERRACOTTA_ORANGE, MapColor.COLOR_BROWN);
	/** Not vanilla's, which is a pink garden tree. */
	public static final Wood SWEET_CHERRY = wood("sweet_cherry", MapColor.TERRACOTTA_RED, MapColor.TERRACOTTA_PURPLE);
	public static final Wood DATE_PALM = add(new Wood("date_palm", MapColor.DIRT, MapColor.PODZOL, true));

	public static final Wood PINE = wood("pine", MapColor.TERRACOTTA_YELLOW, MapColor.TERRACOTTA_BROWN);
	public static final Wood BEECH = wood("beech", MapColor.TERRACOTTA_WHITE, MapColor.STONE);
	public static final Wood ASH = wood("ash", MapColor.SAND, MapColor.TERRACOTTA_LIGHT_GREEN);
	public static final Wood WILLOW = wood("willow", MapColor.TERRACOTTA_LIGHT_GRAY, MapColor.COLOR_BROWN);
	public static final Wood LIME = wood("lime", MapColor.QUARTZ, MapColor.TERRACOTTA_CYAN);
	public static final Wood MAPLE = wood("maple", MapColor.SAND, MapColor.COLOR_GRAY);
	public static final Wood ALDER = wood("alder", MapColor.COLOR_ORANGE, MapColor.COLOR_BLACK);
	public static final Wood YEW = wood("yew", MapColor.TERRACOTTA_ORANGE, MapColor.TERRACOTTA_RED);

	public static final Wood HOLM_OAK = wood("holm_oak", MapColor.TERRACOTTA_BROWN, MapColor.COLOR_GRAY);
	public static final Wood LAUREL = wood("laurel", MapColor.TERRACOTTA_LIGHT_GREEN, MapColor.TERRACOTTA_GRAY);
	/** Black, and so heavy that it sinks. */
	public static final Wood EBONY = wood("ebony", MapColor.COLOR_BLACK, MapColor.TERRACOTTA_BLACK);

	/** Lights at once, even when nothing else will. */
	public static final Item BIRCH_BARK = Ashes.item("birch_bark", Item::new, new Item.Properties());
	/** The inner bark of the lime: long and soft, so it needs no spinning. */
	public static final Item LIME_BAST = Ashes.item("lime_bast", Item::new, new Item.Properties());
	// Split from the trunk along the grain. They make a better handle than a stick from the ground, and a bow in one piece.
	public static final Item ASH_STAVE = stave("ash");
	public static final Item YEW_STAVE = stave("yew");
	public static final Item EBONY_STAVE = stave("ebony");
	public static final Item YEW_BOW = Ashes.item("yew_bow", YewBowItem::new, new Item.Properties().durability(512));

	private static Item stave(final String wood) {
		return Ashes.item(wood + "_stave", Item::new, new Item.Properties().stacksTo(16).delayedHolderComponent(Materials.MATERIAL, Materials.key(wood)));
	}

	private static Wood wood(final String name, final MapColor color, final MapColor bark) {
		return add(new Wood(name, color, bark, false));
	}

	private static Wood add(final Wood wood) {
		ALL.add(wood);
		return wood;
	}

	public static List<Wood> all() {
		return ALL;
	}

	@Override
	public void initialize() {
	}
}
