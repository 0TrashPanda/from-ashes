package dev.trashpanda.fromashes.woods;

import dev.trashpanda.fromashes.core.AshesModule;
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
