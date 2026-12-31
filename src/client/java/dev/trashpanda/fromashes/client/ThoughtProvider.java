package dev.trashpanda.fromashes.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Everything the character thinks of, one line each: a name, the words, what brings it up, and what shows that the player knows already.
 *
 * <p>How to write one: at most twelve words, plain and calm. Say what is seen or felt, and which way to look. Never a recipe, a number or a date.
 */
public class ThoughtProvider implements DataProvider {
	/** Texts have a namespace of their own, because the other file of names is written by hand. */
	private static final String TEXTS = "assets/from-ashes-thoughts/lang/en_us.json";

	private final FabricPackOutput output;
	private final Map<String, Thought> thoughts = new LinkedHashMap<>();

	public ThoughtProvider(final FabricPackOutput output) {
		this.output = output;
	}

	private void write() {
		// The first hour
		this.thought("start", "Empty hands. The stones lying around could be a start.", always()).unless(has("#from-ashes:hammerstones"));
		this.thought("tree", "This trunk laughs at bare hands. An axe would not.", sees("#minecraft:logs")).unless(has("from-ashes:celt_head", "from-ashes:axe"));
		this.thought("young_tree", "It only bends. A sharp stone would bite into the foot.", told()).unless(has("from-ashes:pole"));
		this.thought("felled_tree", "Branches first. Then the bark, then poles.", sees("from-ashes:felled_young_tree")).unless(has("from-ashes:pole"));
		this.thought("twigs", "Dry twigs between the leaves. Good for a fire, or a handle.", sees("#minecraft:leaves")).unless(has("minecraft:stick"));
		this.thought("grass", "Tough grass. My hands only tear it. Something sharp would cut.", sees("#from-ashes:fibre_plants")).unless(has("from-ashes:plant_fibre"));
		this.thought("tough_stone", "Heavy and hard. Good for striking other stones.", has("#from-ashes:tough_stones")).unless(has("from-ashes:rock_shard"));
		this.thought("soft_stone", "This one crumbles. Glassy stone would split sharper.", has("from-ashes:limestone_chunk", "from-ashes:sandstone_chunk")).unless(has("from-ashes:rock_shard"));
		this.thought("flint", "Glassy inside. It would break with a sharp edge.", has("from-ashes:flint_chunk")).unless(has("from-ashes:rock_shard"));
		this.thought("obsidian", "Black glass. Nothing cuts better, and nothing breaks sooner.", has("from-ashes:obsidian_chunk"));
		this.thought("shard", "Sharp! This cuts grass, hide and meat.", has("from-ashes:rock_shard"));
		this.thought("knapping", "A stick against its edge would knock small flakes off this.", has("from-ashes:rock_shard")).unless(has("from-ashes:knife_blade", "from-ashes:spear_head", "from-ashes:arrow_tip"));
		this.thought("lap", "Flakes flew everywhere. Leather over my legs would catch them.", has("from-ashes:knife_blade", "from-ashes:spear_head", "from-ashes:arrow_tip")).unless(has("minecraft:leather"));
		this.thought("fibre", "Tough stems. Twisted together, these could make cord.", has("from-ashes:plant_fibre")).unless(has("from-ashes:cord"));
		this.thought("cord", "Strong cord. Now a stone can be tied to a stick.", has("from-ashes:cord")).unless(has("from-ashes:knife", "from-ashes:axe", "from-ashes:hammer", "from-ashes:spear"));
		this.thought("boulder", "Flat and smooth. Wet, it could grind stone into shape.", sees("from-ashes:flat_boulder")).unless(has("from-ashes:celt_head", "from-ashes:knife_blade", "from-ashes:hammer_head", "from-ashes:spear_head"));
		this.thought("tool_head", "Well shaped. Now it needs a handle and something to bind it.", has("from-ashes:celt_head", "from-ashes:knife_blade", "from-ashes:hammer_head", "from-ashes:spear_head")).unless(has("from-ashes:knife", "from-ashes:axe", "from-ashes:hammer", "from-ashes:spear"));

		// Tools
		this.thought("digging_stick", "This loosens the ground. Clay by the water, too.", has("from-ashes:digging_stick")).unless(has("minecraft:clay_ball"));
		this.thought("knife", "A blade with a grip. It will outlast any loose shard.", has("from-ashes:knife"));
		this.thought("axe", "Now the trees will give me wood.", has("from-ashes:axe")).unless(has("#minecraft:planks"));
		this.thought("hammer", "Heavy enough to break solid rock.", has("from-ashes:hammer"));
		this.thought("spear", "Keeps teeth and tusks away. A longer arm could throw it.", has("from-ashes:spear")).unless(has("from-ashes:atlatl"));
		this.thought("atlatl", "A longer arm. The hook holds a spear until I let go.", has("from-ashes:atlatl"));
		this.thought("planks", "Straight boards. A table to work on would make bigger things possible.", has("#minecraft:planks")).unless(has("minecraft:crafting_table"));

		// Fire and light
		this.thought("dark", "It is getting dark. A fire would be good company.", notice("'dark':true")).unless(has("from-ashes:lit_torch"));
		this.thought("campfire", "Tinder, sticks, then logs. Wood rubbed on dry wood gets hot.", places("minecraft:campfire")).unless(has("from-ashes:hand_drill", "from-ashes:bow_drill", "from-ashes:flint_and_pyrite"));
		this.thought("hand_drill", "My palms will burn first. Dry tinder and patience, then fire.", has("from-ashes:hand_drill"));
		this.thought("bow_drill", "The bow does the turning now. Kinder to my hands.", has("from-ashes:bow_drill"));
		this.thought("pyrite", "Struck with flint, this smells of sparks.", has("from-ashes:pyrite_chunk")).unless(has("from-ashes:flint_and_pyrite"));
		this.thought("fire", "Warm at last. It will need more wood, and no rain.", seesLit("minecraft:campfire"));
		this.thought("dying_fire", "The fire is dying down. It needs wood, or it goes out.", notice("'dying_fire':true")).urgent();
		this.thought("torch", "Only a flame is missing. The campfire has one to spare.", has("from-ashes:torch")).unless(has("from-ashes:lit_torch"));
		this.thought("lit_torch", "Light to walk by. It will not last forever.", has("from-ashes:lit_torch"));
		this.thought("lamp", "A small flame could live on fat in this.", has("from-ashes:fat_lamp"));

		// Heat, cold and sleep
		this.thought("first_bed", "Leaves, grass or needles in a heap. Softer than bare ground.", notice("'dark':true")).unless(has("from-ashes:leaf_bed", "from-ashes:pelt_bed"));
		this.thought("leaf_bed", "Good for one night. It will not keep out much cold.", has("from-ashes:leaf_bed")).unless(has("from-ashes:pelt_bed"));
		this.thought("chilly", "I am getting cold. Walls, a fire, dry clothes: anything helps.", notice("'feeling':['chilly','cold','freezing']")).urgent();
		this.thought("hot", "Too hot. I should find shade, or water to stand in.", notice("'feeling':['hot','overheated']")).urgent();
		this.thought("pelt", "So warm and soft. Clothes, or a layer over my bed?", has("from-ashes:pelt")).unless(has("from-ashes:fur_hat", "from-ashes:fur_coat", "from-ashes:fur_trousers", "from-ashes:fur_boots", "from-ashes:pelt_bed"));
		this.thought("fur", "The wind does not reach me in this.", has("from-ashes:fur_hat", "from-ashes:fur_coat", "from-ashes:fur_trousers", "from-ashes:fur_boots"));
		this.thought("slept", "I feel better. My body mends best while I sleep.", notice("'asleep':true"));

		// Water
		this.thought("thirsty", "My mouth is dry. I should follow the land down to water.", notice("'thirst':{'max':10}")).urgent();
		this.thought("running_water", "Clear and moving. I can drink this from my hands.", notice("'water':'fresh'"));
		this.thought("still_water", "This water does not move. Better boil it before drinking.", notice("'water':'still'")).unless(drinksClean());
		this.thought("salt_water", "Salt. It makes thirst worse, but salt keeps food.", notice("'water':'salt'")).unless(has("from-ashes:salt"));
		this.thought("bowl", "Water could travel in this, or boil over a fire.", has("minecraft:bowl")).unless(has("from-ashes:water_bowl"));
		this.thought("waterskin", "Now I can go further from the river.", has("from-ashes:waterskin", "from-ashes:jug"));
		this.thought("ice", "Frozen over. A fire would turn snow back into water.", sees("minecraft:ice"));

		// Food
		this.thought("hungry", "My stomach growls. Berries, roots, or something on legs.", hungry());
		this.thought("raw_meat", "Raw meat can make me sick. It belongs over a fire.", has("minecraft:beef", "minecraft:porkchop", "minecraft:mutton", "minecraft:chicken", "minecraft:rabbit", "minecraft:cod", "minecraft:salmon")).unless(has("minecraft:cooked_beef", "minecraft:cooked_porkchop", "minecraft:cooked_mutton", "minecraft:cooked_chicken", "minecraft:cooked_rabbit", "minecraft:cooked_cod", "minecraft:cooked_salmon"));
		this.thought("cooked_meat", "Good. But the same every day would make me weak.", has("minecraft:cooked_beef", "minecraft:cooked_porkchop", "minecraft:cooked_mutton", "minecraft:cooked_chicken", "minecraft:cooked_rabbit", "minecraft:cooked_cod", "minecraft:cooked_salmon"));
		this.thought("fruit", "Sweet and fresh. Dried, it would last much longer.", has("minecraft:sweet_berries", "minecraft:apple")).unless(has("from-ashes:dried_fruit"));
		this.thought("rotten", "Rotten. Next time I dry it, smoke it, or eat sooner.", has("from-ashes:rotten_food")).unless(has("from-ashes:dried_meat", "from-ashes:smoked_meat", "from-ashes:dried_fish", "from-ashes:smoked_fish", "from-ashes:dried_fruit", "from-ashes:salted_meat", "from-ashes:salted_fish"));
		this.thought("rack", "Air and sun dry it slowly. Smoke from below is faster.", places("from-ashes:drying_rack")).unless(has("from-ashes:smoked_meat", "from-ashes:smoked_fish"));
		this.thought("salt", "Salt! Rubbed into meat, it keeps the rot away.", has("from-ashes:salt")).unless(has("from-ashes:salted_meat", "from-ashes:salted_fish"));
		this.thought("cooking_pot", "Water, a fire below, and anything I can eat.", has("from-ashes:cooking_pot")).unless(has("from-ashes:stew"));
		this.thought("grain", "Hard little grains. Crushed, they would be better food.", has("minecraft:wheat")).unless(has("from-ashes:flour"));
		this.thought("flour", "Flour. With water it sticks together, and then it wants heat.", has("from-ashes:flour")).unless(has("from-ashes:dough", "minecraft:bread"));
		this.thought("needles", "They smell fresh and sharp. Good in hot water, or as tinder.", has("from-ashes:conifer_needles")).unless(has("from-ashes:needle_tea"));
		this.thought("bees", "Honey, if the bees let me. Smoke would calm them.", sees("#minecraft:beehives")).unless(has("from-ashes:honey_bowl", "minecraft:honeycomb"));

		// Animals and hides
		this.thought("moose_antler", "As broad as a shovel. On a stick, it would dig.", has("from-ashes:moose_antler")).unless(has("from-ashes:antler_spade"));
		this.thought("tracks", "Something walked here. The prints show where it went.", sees("from-ashes:tracks"));
		this.thought("prey", "It has not noticed me. Slow and low, from behind.", looksAt("minecraft:cow", "minecraft:pig", "minecraft:rabbit", "minecraft:chicken", "minecraft:horse")).unless(has("from-ashes:raw_hide", "minecraft:rabbit_hide"));
		this.thought("sheep", "So much wool. Food from my hand might make it trust me.", looksAt("minecraft:sheep")).unless(has("#minecraft:wool"));
		this.thought("wolves", "Wolves. They will smell any blood on me.", looksAt("minecraft:wolf"));
		this.thought("kill", "Meat, hide, sinew, bone. Something sharp will get it all.", trigger("minecraft:player_killed_entity", "")).unless(has("from-ashes:raw_hide", "from-ashes:tendon"));
		this.thought("raw_hide", "This will rot if I do not scrape it clean.", has("from-ashes:raw_hide")).unless(has("from-ashes:pelt", "minecraft:leather"));
		this.thought("hide_frame", "Stretched in this, a hide would be easy to scrape.", has("from-ashes:hide_frame")).unless(has("from-ashes:pelt", "minecraft:leather"));
		this.thought("leather", "Leather. Light clothes, or something that holds water.", has("minecraft:leather")).unless(has("from-ashes:waterskin", "minecraft:leather_helmet", "minecraft:leather_chestplate", "minecraft:leather_leggings", "minecraft:leather_boots"));
		this.thought("rabbit_hide", "So small. A few sewn together would be worth something.", has("minecraft:rabbit_hide")).unless(has("from-ashes:raw_hide"));
		this.thought("fat", "Fat. It burns, and it makes hides soft.", has("from-ashes:fat"));
		this.thought("raw_fat", "Fat goes bad like meat. Melted in a pot, it would keep.", has("from-ashes:fat")).unless(has("from-ashes:tallow", "from-ashes:tallow_cake"));
		this.thought("tallow", "Hard, white and clean. This will never rot.", has("from-ashes:tallow", "from-ashes:tallow_cake"));
		this.thought("wooden_spoon", "Holes in it. The liquid runs out, and the rest stays.", has("from-ashes:wooden_spoon"));
		this.thought("tendon", "Sinew. It binds tighter than any cord.", has("from-ashes:tendon"));
		this.thought("bone", "Hard and light. A blade could carve a point on this.", has("minecraft:bone")).unless(has("from-ashes:bone_needle", "from-ashes:bone_awl"));
		this.thought("bone_needle", "With this, furs could become clothes.", has("from-ashes:bone_needle")).unless(has("from-ashes:fur_hat", "from-ashes:fur_coat", "from-ashes:fur_trousers", "from-ashes:fur_boots"));
		this.thought("feather", "This would keep a thrown stick flying straight.", has("minecraft:feather")).unless(has("minecraft:arrow"));

		// Traps
		this.thought("snare", "Something small will step in this, once I am gone.", has("from-ashes:snare"));
		this.thought("pit_cover", "Laid over a deep hole, nobody would see it coming.", has("from-ashes:pit_cover"));
		this.thought("stakes", "At the bottom of a pit, these would end a hunt.", has("from-ashes:stakes"));
		this.thought("fish_trap", "Under water, this will fish while I do other things.", has("from-ashes:fish_trap"));

		// Plants and fields
		this.thought("willow", "Thin and bending. Baskets could be woven from this.", sees("from-ashes:willow"), has("from-ashes:willow_shoots")).unless(has("from-ashes:basket", "from-ashes:gathering_basket", "from-ashes:fish_trap"));
		this.thought("wild_flax", "Blue flowers on long stems. There is fine thread in those.", sees("from-ashes:wild_flax")).unless(has("from-ashes:flax"));
		this.thought("flax", "The threads are stuck inside. Lying in water would loosen them.", has("from-ashes:flax")).unless(has("from-ashes:retted_flax"));
		this.thought("retted_flax", "Soft now. It wants to dry, and then be combed.", has("from-ashes:retted_flax")).unless(has("from-ashes:dried_flax", "from-ashes:flax_fibre"));
		this.thought("flax_fibre", "Fine as hair. Spun together, it would be strong.", has("from-ashes:flax_fibre")).unless(has("minecraft:string"));
		this.thought("wool", "Soft and greasy. Turned on a stick, it could become thread.", has("#minecraft:wool")).unless(has("minecraft:string"));
		this.thought("string", "Fine, strong thread. Cloth, a line to fish with, rope.", has("minecraft:string"));
		this.thought("wild_food", "Food grows here by itself. It could grow near home too.", sees("from-ashes:wild_carrots", "from-ashes:wild_potatoes", "from-ashes:wild_beetroot"));
		this.thought("seeds", "Seeds. They want open ground, water and warm days.", has("minecraft:wheat_seeds", "minecraft:beetroot_seeds", "from-ashes:flax_seeds"));
		this.thought("herbs", "These soothe the skin. Worth keeping with the bandages.", has("#from-ashes:healing_herbs")).unless(has("from-ashes:poultice"));
		this.thought("bark", "Bitter bark. It stains brown, and it twists like fibre.", has("from-ashes:bark"));
		this.thought("compost", "Dark and rich. A field would like this.", has("from-ashes:compost"));
		this.thought("frozen_crop", "The frost got it. Planted too early, or picked too late.", sees("from-ashes:withered_crop"));

		// The year
		this.thought("leaves_turn", "The leaves are turning. I need food that keeps.", notice("'leaves':'turning'"));
		this.thought("last_flowers", "Soon the flowers are gone. Hung up dry, they keep their colour.", notice("'flowers':'last'")).unless(has("#from-ashes:dried_flowers"));
		this.thought("withered_flowers", "Only dry stalks. The roots are asleep, the colours will come back.", notice("'flowers':'gone'"));
		this.thought("winter_flower", "A flower, in this cold. Not everything sleeps.", notice("'flowers':'in_the_cold'"));
		this.thought("bare_trees", "Bare trees. Little grows now, and the nights are cold.", notice("'leaves':'bare'"));
		this.thought("snow", "Snow. In this cold, food will keep for a long time.", sees("minecraft:snow", "minecraft:snow_block"));
		this.thought("bitter_cold", "My breath freezes. Without fur I will not go far.", notice("'air':{'max':-5.0}")).urgent().unless(has("from-ashes:fur_hat", "from-ashes:fur_coat", "from-ashes:fur_trousers", "from-ashes:fur_boots"));
		this.thought("dark_sky", "The sky is turning dark. I want a roof over me.", notice("'darkening':true,'dark':false"));

		// Clay
		this.thought("clay", "Soft and sticky. It keeps any shape I give it.", sees("minecraft:clay"), has("minecraft:clay_ball")).unless(has("from-ashes:unfired_bowl", "from-ashes:unfired_jug", "from-ashes:unfired_pot", "from-ashes:unfired_jar"));
		this.thought("unfired_pot", "Dry, but rain would melt it. Fire makes clay hard.", has("from-ashes:unfired_bowl", "from-ashes:unfired_jug", "from-ashes:unfired_pot", "from-ashes:unfired_jar")).unless(has("minecraft:bowl", "from-ashes:jug", "from-ashes:cooking_pot", "from-ashes:jar"));
		this.thought("charcoal", "Black and light. It burns hotter than any wood.", has("minecraft:charcoal"));
		this.thought("woodpile", "Buried under earth, wood would only smoulder.", has("from-ashes:woodpile")).unless(has("minecraft:charcoal"));
		this.thought("kiln", "Walls keep the heat in. This fire could get fierce.", has("from-ashes:kiln"));
		this.thought("blowpipe", "Breath makes a fire hotter.", has("from-ashes:blowpipe"));

		// Wounds and illness
		this.thought("bleeding", "I am bleeding. Something clean, tied tight, would stop it.", feels("from-ashes:bleeding")).urgent().unless(has("from-ashes:bandage"));
		this.thought("fracture", "Something is broken. Straight sticks could hold it still.", feels("from-ashes:fracture")).urgent().unless(has("from-ashes:splint"));
		this.thought("stomach", "My stomach turns. Clean water and rest, and better food.", feels("from-ashes:stomach_sickness"));
		this.thought("infection", "The wound is hot and smells bad. Herbs, or honey.", feels("from-ashes:infection")).urgent();
		this.thought("chill", "I cannot stop shivering. I need a fire, and rest.", feels("from-ashes:chill")).urgent();
		this.thought("scurvy", "My gums bleed. I have eaten nothing fresh for so long.", feels("from-ashes:scurvy"));

		// Rock and what is in it
		this.thought("green_soil", "Green stains. What is in the rock below?", sees("from-ashes:copper_stained_soil")).unless(has("from-ashes:malachite_chunk", "from-ashes:native_copper_chunk"));
		this.thought("rusty_soil", "Rust in the soil. Something red lies below.", sees("from-ashes:iron_stained_soil")).unless(has("from-ashes:hematite_chunk", "from-ashes:pyrite_chunk"));
		this.thought("malachite", "Bright green veins. Beaten small, the green might come loose.", has("from-ashes:malachite_chunk")).unless(has("from-ashes:crushed_malachite"));
		this.thought("native_copper", "It bends and does not break. What kind of stone is this?", has("from-ashes:native_copper_chunk")).unless(has("from-ashes:crushed_native_copper"));
		this.thought("hematite", "Red dust on my hands. It would colour anything.", has("from-ashes:hematite_chunk")).unless(has("from-ashes:red_ochre"));
		this.thought("crushing_stone", "A hard bed to beat things small on. Rock, or grain.", has("from-ashes:crushing_stone"));
		this.thought("crushed", "Good pieces and dust, all mixed. Water would carry off dust.", has("from-ashes:crushed_malachite", "from-ashes:crushed_native_copper", "from-ashes:crushed_hematite", "from-ashes:crushed_pyrite")).unless(has("from-ashes:washing_pan", "from-ashes:sluice"));
		this.thought("washing_pan", "Swirl it gently. What is heavy stays behind.", has("from-ashes:washing_pan"));
		this.thought("sluice", "If a stream ran through this, my hands would be free.", has("from-ashes:sluice"));
		this.thought("lava", "Even the rock burns here. Not one step closer.", sees("minecraft:lava"));

		// Carts, rope and boats
		this.thought("rails", "Two wooden lines. A heavy load would roll on these.", has("from-ashes:wooden_rail")).unless(has("from-ashes:mine_cart"));
		this.thought("mine_cart", "On rails, this carries more than I ever could.", has("from-ashes:mine_cart"));
		this.thought("rope", "It holds my weight. Down a cliff, or cart to cart.", has("from-ashes:rope"));
		this.thought("floating_logs", "A thick log floats. Hollowed out, it could carry me.", has("#minecraft:logs")).unless(has("#minecraft:boats"));
		this.thought("unfinished_boat", "Fire eats wood faster than any axe does.", sees("from-ashes:unfinished_boat")).unless(has("#minecraft:boats"));

		// Small things
		this.thought("dye", "Such colour. Wool, cloth and fur would take it.", has("#minecraft:dyes"));
		this.thought("linen", "Cloth. Softer than hide, and clean enough for wounds.", has("from-ashes:linen"));
		this.thought("tally_bone", "One cut for every night. Then I can look back.", has("from-ashes:tally_bone"));
		this.thought("shadow_post", "Its shadow moves. Stones could mark where it points.", places("from-ashes:shadow_post"));
	}

	private Thought thought(final String name, final String words, final String... moments) {
		Thought thought = new Thought(words, moments);
		if (this.thoughts.put(name, thought) != null) {
			throw new IllegalStateException("two thoughts are called " + name);
		}

		return thought;
	}

	/** The code brings it up, because no trigger knows about it. */
	static String told() {
		return trigger("minecraft:impossible", "");
	}

	/** As soon as you are in the world. */
	static String always() {
		return trigger("minecraft:location", "");
	}

	/** Picks up, makes or takes any of these. Tags start with #. */
	static String has(final String... items) {
		return trigger("minecraft:inventory_changed", "'items':[{'items':" + anyOf(items) + "}]");
	}

	/** Looks at one of these blocks, up to twelve blocks away. */
	static String sees(final String... blocks) {
		return notice("'looking_at':{'blocks':" + anyOf(blocks) + "}");
	}

	/** The same, but only while it burns. */
	static String seesLit(final String block) {
		return notice("'looking_at':{'blocks':'" + block + "','state':{'lit':'true'}}");
	}

	/** Looks at one of these creatures. */
	private static String looksAt(final String... creatures) {
		return asPlayer("'looking_at':{'minecraft:entity_type':" + anyOf(creatures) + "}");
	}

	private static String hungry() {
		return asPlayer("'food':{'level':{'max':8}}");
	}

	private static String asPlayer(final String condition) {
		return trigger("minecraft:location", "'player':{'type':'minecraft:entity_properties','entity':'this','predicate':{'minecraft:type_specific/player':{" + condition + "}}}");
	}

	/** Puts one of these down. */
	private static String places(final String... blocks) {
		return trigger("minecraft:placed_block", "'location':{'type':'minecraft:match_block','blocks':" + anyOf(blocks) + "}");
	}

	/** Has this effect. */
	private static String feels(final String effect) {
		return trigger("minecraft:effects_changed", "'effects':{'" + effect + "':{}}");
	}

	/** Carries water that was boiled. */
	static String drinksClean() {
		return trigger("minecraft:inventory_changed", "'items':[{'items':'from-ashes:water_bowl','components':{'from-ashes:water':'clean'}}]");
	}

	/** See NoticeTrigger for what can be noticed. */
	static String notice(final String what) {
		return trigger("from-ashes:notice", what);
	}

	static String trigger(final String name, final String conditions) {
		return "{'trigger':'" + name + "','conditions':{" + conditions + "}}";
	}

	/** Vanilla takes a tag on its own, or a list. */
	private static String anyOf(final String... ids) {
		if (ids.length > 1 && Arrays.stream(ids).anyMatch(id -> id.startsWith("#"))) {
			throw new IllegalArgumentException("a tag has to stand alone: " + String.join(", ", ids));
		}

		return ids.length == 1 ? "'" + ids[0] + "'" : Arrays.stream(ids).map(id -> "'" + id + "'").collect(Collectors.joining(",", "[", "]"));
	}

	@Override
	public CompletableFuture<?> run(final CachedOutput cache) {
		this.thoughts.clear();
		this.write();
		Map<Path, JsonElement> files = new TreeMap<>();
		JsonObject texts = new JsonObject();
		this.thoughts.forEach((name, thought) -> {
			texts.addProperty("thought.from-ashes." + name, thought.words);
			files.put(this.output.getOutputFolder().resolve("data/from-ashes/advancement/thought/" + name + ".json"), thought.json());
		});
		files.put(this.output.getOutputFolder().resolve(TEXTS), texts);
		return CompletableFuture.allOf(files.entrySet().stream().map(file -> DataProvider.saveStable(cache, file.getValue(), file.getKey())).toArray(CompletableFuture[]::new));
	}

	@Override
	public String getName() {
		return "From Ashes thoughts";
	}

	/** Any one moment is enough, and anything the player knows already settles it without a word. */
	private static final class Thought {
		private final String words;
		private final String[] moments;
		private final List<String> known = new ArrayList<>();
		private boolean urgent;

		private Thought(final String words, final String... moments) {
			this.words = words;
			this.moments = moments;
		}

		/** Does not wait for its turn, and also comes while you bleed or freeze. */
		private Thought urgent() {
			this.urgent = true;
			return this;
		}

		private void unless(final String... known) {
			this.known.addAll(List.of(known));
		}

		private JsonObject json() {
			JsonObject criteria = new JsonObject();
			JsonArray names = new JsonArray();
			this.add(criteria, names, this.urgent ? "urgent" : "noticed", List.of(this.moments));
			this.add(criteria, names, "known", this.known);
			JsonArray requirements = new JsonArray();
			requirements.add(names);
			JsonObject json = new JsonObject();
			json.add("criteria", criteria);
			json.add("requirements", requirements);
			return json;
		}

		private void add(final JsonObject criteria, final JsonArray names, final String kind, final List<String> triggers) {
			for (int i = 0; i < triggers.size(); i++) {
				String name = triggers.size() == 1 ? kind : kind + "_" + (i + 1);
				criteria.add(name, JsonParser.parseString(triggers.get(i).replace('\'', '"')));
				names.add(name);
			}
		}
	}
}
