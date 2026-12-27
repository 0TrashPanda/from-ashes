package dev.trashpanda.fromashes.thoughts;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Keeps the guide short enough to read on the advancements screen. Run datagen after changing a step. */
class GuideTextsTest {
	private static final Path TEXTS = Path.of("src/main/generated/assets/from-ashes-guide/lang/en_us.json");
	private static final int LONGEST_TITLE = 30;
	private static final int LONGEST_TEXT = 30;

	@Test
	void stepsAreShortAndWithoutNumbers() throws IOException {
		JsonObject texts = JsonParser.parseString(Files.readString(TEXTS)).getAsJsonObject();
		assertFalse(texts.isEmpty());
		List<String> problems = new ArrayList<>();
		texts.entrySet().forEach(entry -> {
			String words = entry.getValue().getAsString();
			boolean text = entry.getKey().endsWith(".text");
			if (text ? words.split(" ").length > LONGEST_TEXT : words.length() > LONGEST_TITLE) {
				problems.add("too long: " + words);
			}

			if (words.matches(".*[0-9%].*") || text && !words.matches("[A-Z].*[.!?]")) {
				problems.add("not a plain sentence: " + words);
			}
		});
		assertEquals(List.of(), problems);
	}
}
