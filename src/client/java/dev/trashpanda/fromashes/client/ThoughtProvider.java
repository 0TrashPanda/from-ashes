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
		this.thought("start", "Empty hands. The stones lying around could be a start.", always()).unless(has("#from-ashes:tough_stones"), has("from-ashes:flint_chunk"));
		this.thought("tough_stone", "Heavy and hard. Good for striking other stones.", has("#from-ashes:tough_stones")).unless(has("from-ashes:rock_shard"));
		this.thought("flint", "Glassy inside. It would break with a sharp edge.", has("from-ashes:flint_chunk", "from-ashes:obsidian_chunk")).unless(has("from-ashes:rock_shard"));
		this.thought("shard", "Sharp! This cuts grass, hide and meat.", has("from-ashes:rock_shard"));
		this.thought("fibre", "Tough stems. Twisted together, these could make cord.", has("from-ashes:plant_fibre")).unless(has("from-ashes:cord"));
		this.thought("green_soil", "Green stains. What is in the rock below?", sees("from-ashes:copper_stained_soil")).unless(has("from-ashes:malachite_chunk", "from-ashes:native_copper_chunk"));
		this.thought("dark", "It is getting dark. A fire would be good company.", notice("'dark':true")).unless(has("from-ashes:lit_torch"));
		this.thought("chilly", "I am getting cold. Walls, a fire, dry clothes: anything helps.", notice("'feeling':['chilly','cold']"));
		this.thought("still_water", "This water does not move. Better boil it before drinking.", notice("'water':'still'"));
		this.thought("raw_hide", "This will rot if I do not scrape it clean.", has("from-ashes:raw_hide")).unless(has("from-ashes:pelt", "minecraft:leather"));
		this.thought("leaves_turn", "The leaves are turning. I need food that keeps.", notice("'leaves':'turning'"));
	}

	private Thought thought(final String name, final String words, final String... moments) {
		Thought thought = new Thought(words, moments, new ArrayList<>());
		if (this.thoughts.put(name, thought) != null) {
			throw new IllegalStateException("two thoughts are called " + name);
		}

		return thought;
	}

	/** As soon as you are in the world. */
	private static String always() {
		return trigger("minecraft:location", "");
	}

	/** Picks up, makes or takes any of these. Tags start with #. */
	private static String has(final String... items) {
		return trigger("minecraft:inventory_changed", "'items':[{'items':" + anyOf(items) + "}]");
	}

	/** Looks at one of these blocks, up to twelve blocks away. */
	private static String sees(final String... blocks) {
		return notice("'looking_at':{'blocks':" + anyOf(blocks) + "}");
	}

	/** See NoticeTrigger for what can be noticed. */
	private static String notice(final String what) {
		return trigger("from-ashes:notice", what);
	}

	private static String trigger(final String name, final String conditions) {
		return "{'trigger':'" + name + "','conditions':{" + conditions + "}}";
	}

	/** Vanilla takes a tag on its own, or a list. */
	private static String anyOf(final String... ids) {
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
	private record Thought(String words, String[] moments, List<String> known) {
		private void unless(final String... known) {
			this.known.addAll(List.of(known));
		}

		private JsonObject json() {
			JsonObject criteria = new JsonObject();
			JsonArray names = new JsonArray();
			this.add(criteria, names, "noticed", List.of(this.moments));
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
