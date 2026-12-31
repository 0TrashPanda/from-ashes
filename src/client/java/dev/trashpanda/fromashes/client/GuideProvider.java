package dev.trashpanda.fromashes.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.resources.Identifier;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

import static dev.trashpanda.fromashes.client.ThoughtProvider.always;
import static dev.trashpanda.fromashes.client.ThoughtProvider.drinksClean;
import static dev.trashpanda.fromashes.client.ThoughtProvider.has;
import static dev.trashpanda.fromashes.client.ThoughtProvider.notice;
import static dev.trashpanda.fromashes.client.ThoughtProvider.sees;
import static dev.trashpanda.fromashes.client.ThoughtProvider.seesLit;
import static dev.trashpanda.fromashes.client.ThoughtProvider.trigger;

/**
 * The guide: advancements that lead through the stone age like the quests of a modpack, on the game's own screen for them. Each chapter is a tab. All of
 * them are open from the start, and the game shows what is done and the next two steps.
 *
 * <p>It never holds anyone back: a step counts whenever it is done, whatever came before. A step only comes after another one when it needs what that one
 * gives, and never just because it is better or belongs to a later time.
 *
 * <p>How to write a step: the title is what you get out of it, the text says how to do it, in one or two short sentences. Unlike a thought it may name the
 * thing to use and the button. How much and how likely stays hidden, except for how many pieces something takes.
 */
public class GuideProvider implements DataProvider {
	private static final String TEXTS = "assets/from-ashes-guide/lang/en_us.json";

	private final FabricPackOutput output;
	private final Map<String, Step> steps = new LinkedHashMap<>();
	private String chapter = "";

	public GuideProvider(final FabricPackOutput output) {
		this.output = output;
	}

	private void write() {
		this.chapter("first_day", "limestone_cobble", "minecraft:campfire", "From Ashes", "You start with nothing. Follow the steps, or find your own way.");
		this.step("stone", "root", "from-ashes:granite_chunk", "A Stone to Strike With", "Use a loose stone on the ground to pick it up. Granite and basalt are the toughest, flint also works.", has("#from-ashes:hammerstones"));
		this.step("shard", "stone", "from-ashes:rock_shard", "A Sharp Edge", "Hold the tough stone and break a loose flint, obsidian or quartz that lies on the ground.", has("from-ashes:rock_shard"));
		this.step("fibre", "shard", "from-ashes:plant_fibre", "Tough Stems", "Cut grass or ferns with the shard.", has("from-ashes:plant_fibre"));
		this.step("knapping", "shard", "from-ashes:knife_blade", "Flake by Flake", "Hold a stick, and a shard in your other hand. Use the stick, then click along the edge of the shard. One sharp side makes a knife blade.",
			has("from-ashes:knife_blade", "from-ashes:spear_head", "from-ashes:arrow_tip"));
		this.step("cord", "fibre", "from-ashes:cord", "Something to Tie With", "Twist three plant fibres or pieces of bark into a cord.", has("from-ashes:cord"));
		this.step("tool_head", "cord", "from-ashes:celt_head", "Grinding Stone", "Find a flat boulder by the water. Use a tough stone on it, choose a shape, then hold use to grind.",
			has("from-ashes:celt_head", "from-ashes:hammer_head", "from-ashes:chisel"));
		this.step("axe", "tool_head", "from-ashes:axe", "Down With the Trees", "Craft an axe from an axe head, a stick and a cord. Leaves drop sticks.", has("from-ashes:axe")).goal();
		this.step("planks", "axe", "minecraft:oak_planks", "Straight Boards", "Split a log with the axe in the crafting grid. The axe stays.", has("#minecraft:planks"));
		this.step("table", "planks", "minecraft:crafting_table", "Room to Work", "Make a crafting table for bigger things.", has("minecraft:crafting_table"));
		this.step("knife", "knapping", "from-ashes:knife", "A Blade With a Grip", "Tie a knife blade to a stick with a cord.", has("from-ashes:knife"));
		this.step("digging_stick", "shard", "from-ashes:digging_stick", "Loose Ground", "Sharpen a stick with the shard. It digs earth and clay.", has("from-ashes:digging_stick"));
		this.step("fire_drill", "fibre", "from-ashes:hand_drill", "Wood on Wood", "Make a hand drill from two sticks. Flint and pyrite struck together work too.", has("from-ashes:hand_drill", "from-ashes:bow_drill", "from-ashes:flint_and_pyrite"));
		this.step("fire", "fire_drill", "minecraft:campfire", "Fire!", "On dry ground lay tinder such as plant fibre, then sticks, then logs. Hold use with the drill, and keep trying.", seesLit("minecraft:campfire")).goal();
		this.step("torch", "fire", "from-ashes:lit_torch", "Light to Carry", "Craft a torch from a stick and two plant fibres, and light it at the fire.", has("from-ashes:lit_torch"));
		this.step("bow_drill", "fire_drill", "from-ashes:bow_drill", "Easier on the Hands", "Add a stick and a cord to the hand drill. It lights a fire sooner.", has("from-ashes:bow_drill"));
		this.step("water", "root", "from-ashes:water_bowl", "Running Water", "Find a river. Hold use on it with an empty hand to drink. Ponds make you ill, and the sea makes you thirsty.", notice("'water':'fresh'"));
		this.step("bed", "fibre", "from-ashes:leaf_bed", "Softer Than Stone", "Make a leaf bed from four handfuls of leaf litter, needles, dry grass or fibre.", has("from-ashes:leaf_bed", "from-ashes:pelt_bed"));
		this.step("night", "bed", "from-ashes:leaf_bed", "The First Night", "Sleep near a fire, with walls and a roof. Rest heals more than anything else.", notice("'asleep':true")).goal();

		this.chapter("hunting", "granite_cobble", "from-ashes:spear", "The Hunt", "Animals see, hear and outrun you. Come slowly, or let a trap wait for them.");
		this.step("tracks", "root", "from-ashes:venison", "Something Walked Here", "Look for prints in snow, sand, mud and bare soil. They point where the animal went.", sees("from-ashes:tracks"));
		this.step("snare", "root", "from-ashes:snare", "Patience", "Make a snare from three sticks and a cord. Set it down, lay some bait on it and walk away.", has("from-ashes:snare"));
		this.step("pit", "root", "from-ashes:pit_cover", "Mind the Gap", "Dig a deep hole and lay pit covers over it. Sneak when you cross them yourself.", has("from-ashes:pit_cover"));
		this.step("stakes", "root", "from-ashes:stakes", "Sharp Landing", "Cut sticks into stakes and set them at the bottom of the pit.", has("from-ashes:stakes"));
		this.step("spear", "root", "from-ashes:spear", "Longer Than Teeth", "Knock flakes off both long sides of a shard and off its tip. A stick will do, a bone slips less. Add two sticks and a cord.", has("from-ashes:spear"));
		this.step("arrow_tip", "spear", "from-ashes:arrow_tip", "Small and Sharp", "Knock a shard in two and work one half to a small point. An arrow tip makes twice as many arrows as a rough shard.", has("from-ashes:arrow_tip"));
		this.step("atlatl", "spear", "from-ashes:atlatl", "A Longer Arm", "Make an atlatl from a stick, a cord and a hook of bone, antler or tusk. It throws the spears you carry.", has("from-ashes:atlatl"));
		this.step("bow", "root", "minecraft:bow", "Quiet and Far", "String a bow with tendon or string.", has("minecraft:bow", "from-ashes:yew_bow"));
		this.step("kill", "root", "minecraft:beef", "The First Kill", "Sneak up from behind, strike, then follow the blood. Animals tire sooner than you do.", trigger("minecraft:player_killed_entity", "")).goal();
		this.step("butcher", "kill", "from-ashes:raw_hide", "Nothing Goes to Waste", "Hold use on the dead animal with a knife or shard. Sneak and use to drag it home first.", has("from-ashes:raw_hide", "minecraft:rabbit_hide", "from-ashes:large_raw_hide", "from-ashes:tendon"));
		this.step("cooked", "kill", "minecraft:cooked_beef", "A Warm Meal", "Roast the meat over a campfire. Raw meat makes you ill.",
			has("minecraft:cooked_beef", "minecraft:cooked_porkchop", "minecraft:cooked_mutton", "minecraft:cooked_chicken", "minecraft:cooked_rabbit", "from-ashes:cooked_venison", "from-ashes:cooked_fowl", "from-ashes:cooked_small_game", "from-ashes:cooked_bear_meat"));
		this.step("rack", "root", "from-ashes:drying_rack", "Hung Out to Dry", "Make a drying rack from six sticks and two cords. Hang meat, fish or fruit on it in dry weather.", has("from-ashes:drying_rack"));
		this.step("dried", "rack", "from-ashes:dried_meat", "It Will Keep", "Wait until the food on the rack is dry. A fire nearby helps, rain does not.", has("from-ashes:dried_meat", "from-ashes:dried_fish", "from-ashes:dried_fruit"));
		this.step("smoked", "rack", "from-ashes:smoked_meat", "Up in Smoke", "Hang the rack over a burning campfire. Smoke is faster than sun, and rain does not matter.", has("from-ashes:smoked_meat", "from-ashes:smoked_fish"));
		this.step("tendon", "butcher", "from-ashes:tendon", "Stronger Than Cord", "Cut tendon from a dead animal. Tools bound with it last longer.", has("from-ashes:tendon"));
		this.step("needle", "butcher", "from-ashes:bone_needle", "The Eye of the Needle", "Carve a needle from a bone with a knife or shard. Furs are sewn with it.", has("from-ashes:bone_needle"));
		this.step("frame", "butcher", "from-ashes:hide_frame", "Stretched Tight", "Make a hide frame from four sticks and two cords. Stretch a raw hide in it.", has("from-ashes:hide_frame"));
		this.step("pelt", "frame", "from-ashes:pelt", "Soft and Warm", "Scrape the flesh off with something sharp, rub the hide with fat and let it dry.", has("from-ashes:pelt", "from-ashes:large_pelt"));
		this.step("fur", "pelt", "from-ashes:fur_coat", "Dressed for Winter", "Sew a full set of fur clothes: hat, coat, trousers and boots.", has("from-ashes:fur_hat"))
			.and(has("from-ashes:fur_coat")).and(has("from-ashes:fur_trousers")).and(has("from-ashes:fur_boots")).goal();
		this.step("pelt_bed", "pelt", "from-ashes:pelt_bed", "Under the Furs", "Lay three pelts over a heap of bedding. This bed keeps the cold out.", has("from-ashes:pelt_bed"));
		this.step("leather", "frame", "minecraft:leather", "Scraped Bare", "Keep scraping until the hair is off too, then rub in fat or bark and let it dry.", has("minecraft:leather", "from-ashes:large_leather"));
		this.step("lap", "leather", "minecraft:leather", "Mind Your Legs", "Wear leather or trousers while you knock flakes off a stone. They keep the flakes out of your leg.", trigger("minecraft:location", "'player':{'type':'minecraft:entity_properties','entity':'this','predicate':{'minecraft:equipment':{'legs':{'count':{'min':1}}}}}"));
		this.step("awl", "butcher", "from-ashes:bone_awl", "Through Thick Hide", "Carve an awl from a bone and a stick. Leather needs one.", has("from-ashes:bone_awl"));
		this.step("waterskin", "leather", "from-ashes:waterskin", "Water on the Way", "Sew a waterskin from two pieces of leather, a thread and some fat or wax.", has("from-ashes:waterskin"));
		this.step("antler", "root", "from-ashes:antler", "Left Behind", "Follow the deer. Stags drop their antlers at the end of winter.", has("from-ashes:antler"));
		this.step("antler_hammer", "antler", "from-ashes:antler_hammer", "A Softer Blow", "Cut the antler into a hammer. It gets more shards out of flint and obsidian.", has("from-ashes:antler_hammer"));
		this.step("antler_spade", "root", "from-ashes:antler_spade", "A Shovel That Grew", "Cut the broad antler of a moose into a blade and tie it to a stick. Nothing made of wood digs as fast.", has("from-ashes:antler_spade"));

		this.chapter("home", "limestone_soil", "from-ashes:cooking_pot", "Hearth and Field", "Clay, baskets, thread and bread: what makes a camp a home.");
		this.step("clay", "root", "minecraft:clay_ball", "Soft and Sticky", "Dig clay by the water.", has("minecraft:clay_ball"));
		this.step("shape", "clay", "from-ashes:unfired_bowl", "In Good Shape", "Lay clay on the ground: three for a bowl, five for a jug, six for a pot, eight for a jar. Smooth it by hand and let it dry.",
			has("from-ashes:unfired_bowl", "from-ashes:unfired_jug", "from-ashes:unfired_pot", "from-ashes:unfired_jar"));
		this.step("fired", "shape", "minecraft:bowl", "Hard as Stone", "Put the dry pot in a hole, lay two logs on it and light them. Come back when it has burnt out.", has("minecraft:bowl", "from-ashes:jug", "from-ashes:cooking_pot", "from-ashes:jar")).goal();
		this.step("clean_water", "fired", "from-ashes:water_bowl", "Safe to Drink", "Fill a bowl and boil it on a campfire.", drinksClean());
		this.step("lamp", "fired", "from-ashes:fat_lamp", "A Small Flame", "Put a wick of plant fibre in a bowl and feed it fat. It burns through the night.", has("from-ashes:fat_lamp"));
		this.step("pot", "fired", "from-ashes:cooking_pot", "What Is Cooking?", "Fire a cooking pot and set it over a campfire.", has("from-ashes:cooking_pot"));
		this.step("stew", "pot", "from-ashes:stew", "A Bit of Everything", "Pour water into the pot, add some food and wait. Take it out with a bowl.", has("from-ashes:stew"));
		this.step("salt", "pot", "from-ashes:salt", "Salt of the Sea", "Boil sea water dry in the pot. Salt keeps meat and fish.", has("from-ashes:salt"));
		this.step("tallow", "pot", "from-ashes:tallow_cake", "Fat That Keeps", "Melt fat with water in the pot. Scoop out the scraps with a wooden spoon, let the fire go out, and lift out the tallow when it is white.", has("from-ashes:tallow", "from-ashes:tallow_cake"));
		this.step("wicker", "root", "from-ashes:willow_shoots", "Bends, Never Breaks", "Cut willow by the water with a knife. Reeds, hazel rods and rattan can be woven too.", has("#from-ashes:wicker"));
		this.step("basket", "wicker", "from-ashes:basket", "Room for More", "Weave a basket to store things in.", has("from-ashes:basket"));
		this.step("gathering_basket", "wicker", "from-ashes:gathering_basket", "Hands Free", "Weave a gathering basket. Hold it, and the plants you pick go straight in.", has("from-ashes:gathering_basket"));
		this.step("fish_trap", "wicker", "from-ashes:fish_trap", "Dinner Swims In", "Weave a fish trap and set it in still, open water, all the way under.", has("from-ashes:fish_trap"));
		this.step("seeds", "root", "minecraft:wheat_seeds", "Next Year's Bread", "Find wild wheat, barley, millet or flax in open land. Open the ground with a digging stick and sow when it is warm.",
			has("minecraft:wheat_seeds", "from-ashes:barley", "from-ashes:millet", "from-ashes:flax_seeds"));
		this.step("compost", "root", "from-ashes:compost", "Dark and Rich", "Fill a composter with scraps. Compost makes a field grow faster.", has("from-ashes:compost"));
		this.step("flour", "seeds", "from-ashes:flour", "The Daily Grind", "Lay three wheat, barley or millet on a crushing stone and strike it with a hammer.", has("from-ashes:flour"));
		this.step("bread", "flour", "minecraft:bread", "Fresh Bread", "Mix flour with a bowl of water, and bake the dough on a campfire.", has("minecraft:bread")).goal();
		this.step("flax", "seeds", "from-ashes:flax", "Blue Flowers", "Grow flax and harvest it when it is ripe.", has("from-ashes:flax"));
		this.step("retted_flax", "flax", "from-ashes:retted_flax", "A Long Bath", "Lay the flax under water for some days, until the stems are soft.", has("from-ashes:retted_flax"));
		this.step("flax_fibre", "retted_flax", "from-ashes:flax_fibre", "Fine as Hair", "Dry the flax on a rack, then comb it with a flax comb made of bone.", has("from-ashes:flax_fibre"));
		this.step("string", "root", "minecraft:string", "Spinning a Yarn", "Make a spindle from two sticks and some clay, and spin wool or combed flax.", has("minecraft:string"));
		this.step("linen", "string", "from-ashes:linen", "Whole Cloth", "Weave six strings into linen.", has("from-ashes:linen"));
		this.step("rope", "root", "from-ashes:rope", "Hold On", "Make a rope from cord or string. It hangs down cliffs and ties carts together.", has("from-ashes:rope"));
		this.step("boat", "root", "minecraft:oak_boat", "Hollow Log", "Lay two logs of one kind end to end and hold use on them with an axe. Burn the hollow out, then scrape it clean.", has("#minecraft:boats")).goal();

		this.chapter("body", "sandstone_soil", "from-ashes:bandage", "Body and Seasons", "Wounds, illness and winter. Each has a cause, and something that helps.");
		this.step("bandage", "root", "from-ashes:bandage", "Stop the Blood", "Make a bandage from four plant fibres and keep it with you. Use it when you bleed.", has("from-ashes:bandage"));
		this.step("poultice", "bandage", "from-ashes:poultice", "Healing Herbs", "Add two healing flowers, such as yarrow or dandelion, to a bandage. It keeps a wound clean.", has("from-ashes:poultice"));
		this.step("splint", "root", "from-ashes:splint", "Hold Still", "Make a splint from two sticks and two cords, for the day you fall.", has("from-ashes:splint"));
		this.step("tea", "root", "from-ashes:needle_tea", "Winter Greens", "Put conifer needles or rose hips in a bowl of boiled water. Without anything fresh to eat, you get scurvy.", has("from-ashes:needle_tea", "from-ashes:rose_hip_tea"));
		this.step("tally_bone", "root", "from-ashes:tally_bone", "Counting Days", "Hold a bone in your off hand and cut a notch with a knife. One each day tells how far the year is.", has("from-ashes:tally_bone"));
		this.step("shadow_post", "root", "from-ashes:shadow_post", "Long Shadows", "Set up a shadow post and mark its noon shadow with a stone. It grows as winter comes.", has("from-ashes:shadow_post"));
		this.step("autumn", "root", "minecraft:leaf_litter", "The Leaves Turn", "Watch the trees. When they change colour, start storing food and firewood.", notice("'leaves':'turning'"));
		this.step("winter", "autumn", "minecraft:snowball", "Bare Trees", "Reach the time when the trees stand bare. Little grows now, but food keeps longer.", notice("'leaves':'bare'")).goal();

		this.chapter("copper", "basalt_cobble", "minecraft:copper_ingot", "Rock and Copper", "The ground shows what lies below, and fire gets the metal out of it.");
		this.step("crushing_stone", "root", "from-ashes:crushing_stone", "Between Two Stones", "Make a crushing stone from five chunks of granite or basalt.", has("from-ashes:crushing_stone"));
		this.step("green_soil", "root", "from-ashes:copper_stained_soil", "Green Stains", "Look for green patches in the soil. There is copper in the rock below.", sees("from-ashes:copper_stained_soil"));
		this.step("ore", "green_soil", "from-ashes:malachite_chunk", "Green and Gold", "Dig down below the stains with a hammer, to malachite or native copper.",
			has("from-ashes:malachite_chunk", "from-ashes:native_copper_chunk", "from-ashes:crushed_malachite", "from-ashes:crushed_native_copper"));
		this.step("crushed", "ore", "from-ashes:crushed_malachite", "Beaten Small", "Lay the chunks on a crushing stone and strike them with a hammer.", has("from-ashes:crushed_malachite", "from-ashes:crushed_native_copper"));
		this.step("clean", "crushed", "from-ashes:malachite", "Sorted Out", "Sort what you crushed by hand on the crushing stone, or wash it in a pan.", has("from-ashes:malachite", "minecraft:copper_nugget"));
		this.step("washing_pan", "root", "from-ashes:washing_pan", "Swirl It Gently", "Cut a washing pan from two planks with a knife. Hold use on water to wash dust and crushed rock.", has("from-ashes:washing_pan"));
		this.step("sluice", "root", "from-ashes:sluice", "Let the River Work", "Build a sluice and let water run in at its high end.", has("from-ashes:sluice"));
		this.step("hammered_copper", "clean", "from-ashes:hammered_copper", "Bends, Does Not Break", "Beat three copper nuggets flat on a crushing stone. The sheet can be ground into a blade.", has("from-ashes:hammered_copper"));
		this.step("woodpile", "root", "from-ashes:woodpile", "Slow Burn", "Stack three logs into a woodpile. Cover it with earth, leave one side open, light it there and close the hole quickly.", has("from-ashes:woodpile"));
		this.step("charcoal", "woodpile", "minecraft:charcoal", "Hotter Than Wood", "When the smoke stops, dig the charcoal out.", has("minecraft:charcoal"));
		this.step("kiln", "root", "from-ashes:kiln", "Walls Around a Fire", "Build a kiln from six blocks of clay and two plant fibres, with the middle left open.", has("from-ashes:kiln"));
		this.step("blowpipe", "root", "from-ashes:blowpipe", "A Deep Breath", "Make a blowpipe from two reeds and some clay. Hold use on the burning kiln to make it hotter.", has("from-ashes:blowpipe"));
		this.step("ingot", "clean", "minecraft:copper_ingot", "Molten", "Put nine malachite or copper nuggets in a kiln with charcoal, light it, and make it hotter with a blowpipe.", has("minecraft:copper_ingot")).goal();
		this.step("copper_axe", "ingot", "from-ashes:axe", "The First Metal", "Grind the ingot into an axe head on a wet boulder, and give it a handle.",
			trigger("minecraft:inventory_changed", "'items':[{'items':'from-ashes:axe','components':{'from-ashes:material':'from-ashes:copper'}}]")).challenge();
		this.step("rails", "root", "from-ashes:wooden_rail", "Two Wooden Lines", "Make wooden rails. Use one on a rail to add it at the far end, and sneak while breaking to lift the whole track.", has("from-ashes:wooden_rail"));
		this.step("cart", "root", "from-ashes:mine_cart", "Heavy Load", "Build a mine cart and set it on the rails. Hold use with an empty hand to push or pull it.", has("from-ashes:mine_cart"));
	}

	/** Starts a tab, open from the start. Everything after it belongs there. */
	private void chapter(final String name, final String background, final String icon, final String title, final String text) {
		this.chapter = name;
		this.add("root", new Step(null, "from-ashes:block/" + background, icon, title, text, always()));
	}

	/** @param moments any one of them is enough */
	private Step step(final String name, final String after, final String icon, final String title, final String text, final String... moments) {
		String parent = this.chapter + "/" + after;
		if (!this.steps.containsKey(parent)) {
			throw new IllegalStateException(name + " comes after " + parent + ", which is not there yet");
		}

		return this.add(name, new Step(parent, null, icon, title, text, moments));
	}

	private Step add(final String name, final Step step) {
		if (!BuiltInRegistries.ITEM.containsKey(Identifier.parse(step.icon))) {
			throw new IllegalStateException("no item to show for " + this.chapter + "/" + name + ": " + step.icon);
		}

		if (this.steps.put(this.chapter + "/" + name, step) != null) {
			throw new IllegalStateException("two steps are called " + this.chapter + "/" + name);
		}

		return step;
	}

	@Override
	public CompletableFuture<?> run(final CachedOutput cache) {
		this.steps.clear();
		this.write();
		Map<Path, JsonElement> files = new TreeMap<>();
		JsonObject texts = new JsonObject();
		this.steps.forEach((name, step) -> {
			String key = "guide.from-ashes." + name.replace('/', '.');
			texts.addProperty(key, step.title);
			texts.addProperty(key + ".text", step.text);
			files.put(this.output.getOutputFolder().resolve("data/from-ashes/advancement/guide/" + name + ".json"), step.json(key));
		});
		files.put(this.output.getOutputFolder().resolve(TEXTS), texts);
		return CompletableFuture.allOf(files.entrySet().stream().map(file -> DataProvider.saveStable(cache, file.getValue(), file.getKey())).toArray(CompletableFuture[]::new));
	}

	@Override
	public String getName() {
		return "From Ashes guide";
	}

	private static final class Step {
		private final String parent;
		private final String background;
		private final String icon;
		private final String title;
		private final String text;
		private final List<List<String>> needs = new ArrayList<>();
		private String frame = "task";

		private Step(final String parent, final String background, final String icon, final String title, final String text, final String... moments) {
			this.parent = parent;
			this.background = background;
			this.icon = icon;
			this.title = title;
			this.text = text;
			this.needs.add(List.of(moments));
		}

		/** This has to happen as well. */
		private Step and(final String... moments) {
			this.needs.add(List.of(moments));
			return this;
		}

		/** A milestone, with a round frame. */
		private Step goal() {
			this.frame = "goal";
			return this;
		}

		/** The largest there is. */
		private void challenge() {
			this.frame = "challenge";
		}

		private JsonObject json(final String key) {
			JsonObject display = new JsonObject();
			JsonObject item = new JsonObject();
			item.addProperty("id", this.icon);
			display.add("icon", item);
			display.add("title", translate(key));
			display.add("description", translate(key + ".text"));
			display.addProperty("frame", this.frame);
			display.addProperty("announce_to_chat", false);
			if (this.background != null) {
				display.addProperty("background", this.background);
				display.addProperty("show_toast", false);
			}

			JsonObject criteria = new JsonObject();
			JsonArray requirements = new JsonArray();
			for (List<String> any : this.needs) {
				JsonArray names = new JsonArray();
				for (String moment : any) {
					String name = "done_" + (criteria.size() + 1);
					criteria.add(name, JsonParser.parseString(moment.replace('\'', '"')));
					names.add(name);
				}

				requirements.add(names);
			}

			JsonObject json = new JsonObject();
			if (this.parent != null) {
				json.addProperty("parent", "from-ashes:guide/" + this.parent);
			}

			json.add("display", display);
			json.add("criteria", criteria);
			json.add("requirements", requirements);
			return json;
		}

		private static JsonObject translate(final String key) {
			JsonObject text = new JsonObject();
			text.addProperty("translate", key);
			return text;
		}
	}
}
