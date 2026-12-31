package dev.trashpanda.fromashes.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Which creative tab every item is in, and beside what. A word in braces stands for each of its kinds in turn. */
public enum CreativeOrder {
	ROCK_AND_SOIL("granite", """
		granite gneiss granite_soil baked_granite
		basalt bubbly_basalt weathered_basalt basalt_soil basalt_with_granite
		limestone chalk flinty_limestone sandy_limestone limestone_soil
		sandstone limy_sandstone rusty_sandstone sandstone_soil
		crumbly_{rock}
		chert calcite quartz mica magnetite hanging_lodestone banded_ironstone iron_stained_soil
		malachite green_copper_rock copper_stained_soil copper_lode pyrite_vein pyrite_crystals
		broken_rock compost
		rock_shard
		{rock}_chunk
		flint_chunk quartz_chunk obsidian_chunk
		pyrite_chunk hematite_chunk malachite_chunk native_copper_chunk
		{rock}_dust
		grit salt red_ochre lime
		crushed_native_copper crushed_malachite crushed_hematite crushed_pyrite
		"""),
	BUILDING("granite_bricks", """
		{rock}_cobble {rock}_cobble_stairs {rock}_cobble_slab {rock}_cobble_wall
		{rock}_bricks {rock}_brick_stairs {rock}_brick_slab {rock}_brick_wall
		polished_{rock} polished_{rock}_stairs polished_{rock}_slab
		{rock}_pillar chiseled_{rock}
		whitewashed_{rock}_cobble whitewashed_{rock}_bricks
		whitewashed_mud
		thatch thatch_stairs thatch_slab
		"""),
	WOOD("lime_log", """
		{wood}_log {wood}_wood stripped_{wood}_log stripped_{wood}_wood {wood}_planks {wood}_stairs {wood}_slab {wood}_fence {wood}_fence_gate {wood}_door {wood}_trapdoor {wood}_pressure_plate {wood}_button {wood}_shelf {wood}_sign {wood}_hanging_sign {wood}_boat {wood}_chest_boat
		"""),
	PLANTS("heather", """
		{sapling}_sapling
		{leaf}_leaves
		heather bilberry lingonberry wild_rose yarrow aloe prickly_pear iceland_moss moss_handful
		cattail common_reed reeds nettles rattan banana_plant taro
		wild_wheat wild_barley wild_millet wild_flax wild_peas wild_lentils wild_carrots wild_potatoes wild_beetroot wild_garlic wild_yam
		snowdrop winter_aconite christmas_rose dry_stalks
		dried_white_flowers dried_light_gray_flowers dried_yellow_flowers dried_orange_flowers dried_red_flowers dried_pink_flowers dried_magenta_flowers dried_blue_flowers
		barley millet flax_seeds kale_seeds madder_seeds weld_seeds woad_seeds
		madder_roots weld_stalks woad_leaves walnut_hulls
		plant_fibre bark birch_bark lime_bast willow_shoots hazel_rods wood_chips heather_twigs conifer_needles cattail_fluff flax retted_flax dried_flax flax_fibre
		"""),
	FOOD("bilberries", """
		bilberries lingonberries cherries plum pear fig olives dates bananas rose_hips laurel_berries
		acorn sweet_acorns hazelnuts walnuts
		yam taro_root cattail_roots tulip_bulb kale garlic_leaves nettle_tops peas lentils
		small_game fowl venison bear_meat wild_egg
		cooked_small_game cooked_fowl cooked_venison cooked_bear_meat roasted_egg baked_yam baked_taro
		flour dough stew honey_bowl fat tallow tallow_cake fat_scraps cracklings oil
		dried_meat dried_fish dried_fruit dried_peas smoked_meat smoked_fish salted_meat salted_fish salted_olives pemmican rotten_food
		water_bowl barley_water needle_tea rose_hip_tea
		willow_tea yarrow_tea iceland_moss_tea poppy_tea peony_tea madder_tea
		willow_bark yarrow_flowers aloe_leaf laurel_sprig bandage poultice splint
		"""),
	TOOLS("axe", """
		knife_blade celt_head hammer_head spear_head arrow_tip
		knife axe hammer spear chisel digging_stick antler_spade antler_hammer crushing_stone claw bone_awl bone_needle
		hand_drill bow_drill flint_and_pyrite blowpipe torch lit_torch
		yew_bow atlatl snare fish_trap pit_cover stakes
		spindle flax_comb washing_pan sluice tally_bone shadow_post
		mine_cart wooden_rail copper_topped_rail
		"""),
	HOME("cooking_pot", """
		cooking_pot wooden_spoon jar jug unfired_pot unfired_jar unfired_jug unfired_bowl kiln
		basket gathering_basket waterskin fat_lamp
		drying_rack hide_frame woodpile charcoal_heap charred_wood nest
		leaf_bed pelt_bed leather_hanging fur_hanging
		fur_hat fur_coat fur_trousers fur_boots
		"""),
	MATERIALS("pelt", """
		raw_hide large_raw_hide pelt large_pelt large_leather tendon antler moose_antler boar_tusk
		cord rope linen pole ash_stave yew_stave ebony_stave
		wood_ash hammered_copper
		{animal}_spawn_egg
		""");

	private static final String[][] KINDS = {
		{"{rock}", "granite", "basalt", "limestone", "sandstone"},
		{"{wood}", "alder", "ash", "beech", "lime", "maple", "willow", "walnut", "sweet_cherry", "fruitwood", "holm_oak", "olive", "laurel", "pine", "yew", "ebony", "date_palm"},
		{"{sapling}", "alder", "ash", "beech", "lime", "maple", "willow", "pine", "yew", "ebony"},
		{"{leaf}", "alder", "ash", "beech", "lime", "maple", "willow", "walnut", "hazel", "cherry", "plum", "pear", "apple", "holm_oak", "olive", "fig", "laurel", "pine", "yew", "ebony", "date", "banana", "taro"},
		{"{animal}", "red_deer", "wild_boar", "moose", "brown_bear", "wolverine", "lynx", "hare", "squirrel", "partridge", "wood_pigeon", "duck", "goose"},
	};

	private final String icon;
	private final List<String> names;

	CreativeOrder(final String icon, final String items) {
		this.icon = icon;
		this.names = List.of(items.strip().split("\\R"));
	}

	String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	String icon() {
		return this.icon;
	}

	/** In order. What is named together on a line stays together for each kind. */
	List<String> names() {
		List<String> all = new ArrayList<>();
		for (String line : this.names) {
			String[] words = line.strip().split(" +");
			String[] kinds = kinds(line);
			if (kinds == null) {
				all.addAll(List.of(words));
				continue;
			}

			for (int kind = 1; kind < kinds.length; kind++) {
				for (String word : words) {
					all.add(word.replace(kinds[0], kinds[kind]));
				}
			}
		}

		return all;
	}

	private static String[] kinds(final String line) {
		for (String[] kinds : KINDS) {
			if (line.contains(kinds[0])) {
				return kinds;
			}
		}

		return null;
	}
}
