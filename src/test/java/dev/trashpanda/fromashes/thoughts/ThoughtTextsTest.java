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

/** Keeps the thoughts short and in their own voice. Run datagen after changing one. */
class ThoughtTextsTest {
	private static final Path TEXTS = Path.of("src/main/generated/assets/from-ashes-thoughts/lang/en_us.json");
	private static final int LONGEST = 12;

	@Test
	void thoughtsAreShortAndNeverCount() throws IOException {
		JsonObject texts = JsonParser.parseString(Files.readString(TEXTS)).getAsJsonObject();
		assertFalse(texts.isEmpty());
		List<String> problems = new ArrayList<>();
		texts.entrySet().forEach(entry -> {
			String words = entry.getValue().getAsString();
			if (words.split(" ").length > LONGEST) {
				problems.add("too long: " + words);
			}

			if (!words.matches("[A-Z].*[.!?]") || words.matches(".*[0-9%].*")) {
				problems.add("not a plain sentence: " + words);
			}

			if (words.matches("(?i).*\\b(click|press|sneak|craft|spring|summer|autumn|day \\w+ of)\\b.*")) {
				problems.add("about the game, not the world: " + words);
			}
		});
		assertEquals(List.of(), problems);
	}
}
