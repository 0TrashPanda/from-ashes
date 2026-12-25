package dev.trashpanda.fromashes;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Every reason the code gives has words, and none of the messages counts in percentages (docs/DESIGN.md, rules 3 and 4). */
class ReasonsTest {
	private static final Path NAMES = Path.of("src/main/resources/assets/from-ashes/lang/en_us.json");
	private static final Pattern REASON = Pattern.compile("(?:Hints\\.say|new PickyBlockItem)\\w*\\(.*");
	private static final Pattern KEY = Pattern.compile("\"([a-z_]+(?:\\.[a-z_]+)*)\"(?! *\\+)(?=[ ,):;])");

	@Test
	void everyReasonHasWords() throws IOException {
		var names = JsonParser.parseString(Files.readString(NAMES)).getAsJsonObject();
		List<String> problems = new ArrayList<>();
		try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
			for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
				Set<String> keys = REASON.matcher(Files.readString(file)).results().flatMap(call -> KEY.matcher(call.group()).results())
					.map(key -> key.group(1)).collect(Collectors.toSet());
				keys.stream().filter(key -> !names.has("message.from-ashes." + key)).forEach(key -> problems.add(file.getFileName() + ": " + key));
			}
		}

		names.entrySet().stream().filter(name -> name.getValue().getAsString().contains("%%")).forEach(name -> problems.add("percentage: " + name.getKey()));
		assertEquals(List.of(), problems);
	}
}
