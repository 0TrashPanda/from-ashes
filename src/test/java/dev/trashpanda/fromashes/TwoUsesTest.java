package dev.trashpanda.fromashes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Everything has at least two uses (docs/DESIGN.md, rule 6). This counts the things an item is made into and the tags that give it
 * a job. What code does with an item cannot be counted, so such an item is written down in uses.json, with its uses in words.
 */
class TwoUsesTest {
	private static final String MOD = "from-ashes:";
	private static final Path DATA = Path.of("src/main/resources/data");
	private static final Path NAMES = Path.of("src/main/resources/assets/from-ashes/lang/en_us.json");
	private static final Path WRITTEN_DOWN = Path.of("src/test/resources/uses.json");
	/** Tags that only describe an item, or say that it burns. */
	private static final Set<String> NO_USE = Set.of("removed", "ruins", "gathered", "keeps", "fuel", "not_in_stew", "sickens", "water", "tinder");

	@Test
	void everythingHasTwoUses() throws IOException {
		Map<String, Set<String>> uses = new TreeMap<>();
		JsonParser.parseString(Files.readString(NAMES)).getAsJsonObject().keySet().stream()
			.filter(key -> key.matches("(item|block)\\.from-ashes\\.[a-z_]+")).forEach(key -> uses.put(MOD + key.substring(key.lastIndexOf('.') + 1), new TreeSet<>()));
		each("recipe", (name, json) -> {
			JsonElement result = json.remove("result");
			String made = result == null ? json.has("tool") ? json.get("tool").getAsString() : name : result.isJsonObject() ? result.getAsJsonObject().get("id").getAsString() : result.getAsString();
			strings(json, text -> items(text).forEach(item -> uses.computeIfPresent(item, (key, all) -> with(all, "makes " + made))));
		});
		each("tags/item", (name, json) -> {
			if (!NO_USE.contains(name.split("/")[0])) {
				strings(json, text -> items(text).forEach(item -> uses.computeIfPresent(item, (key, all) -> with(all, "is in " + name.split("/")[0]))));
			}
		});

		JsonObject writtenDown = JsonParser.parseString(Files.readString(WRITTEN_DOWN)).getAsJsonObject();
		Map<String, Set<String>> missing = new TreeMap<>(uses);
		missing.entrySet().removeIf(entry -> entry.getValue().size() >= 2 || writtenDown.has(entry.getKey().substring(MOD.length())));
		assertEquals(Map.of(), missing, "Give these a second use, or write their uses down in " + WRITTEN_DOWN);
	}

	private static Set<String> with(final Set<String> all, final String use) {
		all.add(use);
		return all;
	}

	private static Set<String> items(final String text) {
		Set<String> items = new HashSet<>();
		collect(text, items, new HashSet<>());
		return items;
	}

	private static void collect(final String text, final Set<String> items, final Set<String> seen) {
		if (!text.startsWith("#")) {
			items.add(text);
			return;
		}

		int colon = text.indexOf(':');
		Path tag = colon < 0 ? null : DATA.resolve(text.substring(1, colon)).resolve("tags/item").resolve(text.substring(colon + 1) + ".json");
		if (tag != null && seen.add(text) && Files.exists(tag)) {
			strings(read(tag), value -> collect(value, items, seen));
		}
	}

	private static void each(final String kind, final BiConsumer<String, JsonObject> reader) throws IOException {
		try (Stream<Path> namespaces = Files.list(DATA)) {
			for (Path root : namespaces.map(namespace -> namespace.resolve(kind)).filter(Files::exists).toList()) {
				try (Stream<Path> files = Files.walk(root)) {
					files.filter(file -> file.toString().endsWith(".json")).forEach(file ->
						reader.accept(root.relativize(file).toString().replace('\\', '/').replace(".json", ""), read(file)));
				}
			}
		}
	}

	private static JsonObject read(final Path file) {
		try {
			return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void strings(final JsonElement json, final Consumer<String> consumer) {
		if (json instanceof JsonObject object) {
			object.entrySet().forEach(entry -> strings(entry.getValue(), consumer));
		} else if (json instanceof JsonArray array) {
			array.forEach(value -> strings(value, consumer));
		} else if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
			consumer.accept(json.getAsString());
		}
	}
}
