package dev.trashpanda.fromashes;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Keeps modules separable: a package may only use the ones listed for it. */
class ModuleBoundariesTest {
	private static final Path ROOT = Path.of("src/main/java/dev/trashpanda/fromashes");
	private static final Pattern USE = Pattern.compile("dev\\.trashpanda\\.fromashes\\.([a-z]+)\\.");
	private static final Map<String, Set<String>> ALLOWED = Map.ofEntries(
		Map.entry("core", Set.of()),
		Map.entry("material", Set.of("core")),
		Map.entry("geology", Set.of("core", "material")),
		Map.entry("masonry", Set.of("core", "geology")),
		Map.entry("biomes", Set.of("core")),
		Map.entry("land", Set.of("core")),
		Map.entry("rivers", Set.of("core", "geology", "land", "climate", "thirst")),
		Map.entry("tools", Set.of("core", "material")),
		Map.entry("knapping", Set.of("core", "material", "geology", "tools")),
		Map.entry("whetstone", Set.of("core", "material", "geology", "tools", "thirst")),
		Map.entry("harvest", Set.of("core")),
		Map.entry("climate", Set.of("core")),
		Map.entry("weather", Set.of("core", "climate")),
		Map.entry("far", Set.of("core", "climate", "land")),
		Map.entry("warmth", Set.of("core", "climate", "weather")),
		Map.entry("fire", Set.of("core", "weather")),
		Map.entry("lamp", Set.of("core")),
		Map.entry("thirst", Set.of("core", "climate", "warmth", "weather")),
		Map.entry("food", Set.of("core", "climate")),
		Map.entry("corpse", Set.of("core", "warmth", "thirst")),
		Map.entry("wounds", Set.of("core", "warmth", "thirst", "food")),
		Map.entry("disease", Set.of("core", "warmth", "thirst", "food", "wounds")),
		Map.entry("wildlife", Set.of("core", "climate")),
		Map.entry("butchering", Set.of("core", "food", "wildlife")),
		Map.entry("tally", Set.of("core")),
		Map.entry("shadows", Set.of("core", "climate", "geology", "weather")),
		Map.entry("animals", Set.of("core", "butchering", "corpse", "weather", "wildlife", "wounds")),
		Map.entry("balance", Set.of("core", "animals", "wildlife")),
		Map.entry("tracking", Set.of("core", "butchering", "climate", "wounds")),
		Map.entry("traps", Set.of("core")),
		Map.entry("hides", Set.of("core", "climate", "butchering", "youngtrees")),
		Map.entry("pottery", Set.of("core", "climate", "thirst")),
		Map.entry("cooking", Set.of("core", "climate", "thirst", "food", "pottery", "refining")),
		Map.entry("preserving", Set.of("core", "climate", "thirst", "food")),
		Map.entry("baskets", Set.of("core", "climate", "food")),
		Map.entry("flax", Set.of("core", "climate", "harvest", "preserving")),
		Map.entry("woods", Set.of("core", "material")),
		Map.entry("plants", Set.of("core", "growing", "food", "cooking", "refining", "preserving")),
		Map.entry("youngtrees", Set.of("core", "harvest", "plants", "woods")),
		Map.entry("regrowth", Set.of("core", "climate", "growing", "trunks", "youngtrees")),
		Map.entry("trunks", Set.of("core", "climate", "growing", "youngtrees")),
		Map.entry("growing", Set.of("core", "climate")),
		Map.entry("hauling", Set.of("core")),
		Map.entry("carts", Set.of("core", "geology", "hauling")),
		Map.entry("refining", Set.of("core", "material", "geology", "tools")),
		Map.entry("boats", Set.of("core")),
		Map.entry("charcoal", Set.of("core", "fire", "thirst")),
		Map.entry("kiln", Set.of("core", "geology", "pottery", "refining")),
		Map.entry("quarry", Set.of("core", "material", "geology", "masonry", "refining", "fire", "thirst", "warmth")),
		Map.entry("ruins", Set.of("core", "material", "tools", "fire", "carts", "refining", "kiln")),
		Map.entry("thoughts", Set.of("core", "climate", "warmth", "weather", "thirst", "growing", "fire")),
		Map.entry("vanilla", Set.of("core")),
		Map.entry("debug", Set.of("core", "balance", "climate", "geology", "thirst", "warmth", "weather")),
		// Hooks into Minecraft for any module. They only pass calls on.
		Map.entry("mixin", Set.of("core", "animals", "balance", "baskets", "biomes", "butchering", "climate", "corpse", "far", "fire", "geology", "growing", "harvest", "land", "regrowth", "rivers", "ruins", "thoughts", "trunks", "vanilla", "weather", "whetstone", "wildlife", "wounds", "youngtrees"))
	);

	@Test
	void modulesOnlyUseWhatTheyMay() throws IOException {
		List<String> problems = new ArrayList<>();
		try (Stream<Path> files = Files.walk(ROOT)) {
			for (Path file : files.filter(path -> path.toString().endsWith(".java") && !path.getParent().equals(ROOT)).toList()) {
				String module = ROOT.relativize(file).getName(0).toString();
				Set<String> allowed = ALLOWED.get(module);
				if (allowed == null) {
					problems.add(module + " is not listed");
					continue;
				}

				Matcher uses = USE.matcher(Files.readString(file));
				while (uses.find()) {
					if (!uses.group(1).equals(module) && !allowed.contains(uses.group(1))) {
						problems.add(file.getFileName() + " uses " + uses.group(1));
					}
				}
			}
		}

		assertEquals(List.of(), problems);
	}
}
