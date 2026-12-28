package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.thoughts.Thoughts;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Shows a thought for a few seconds, low on the screen and above the messages, and keeps the old ones for {@link ThoughtScreen}. */
final class ThoughtClient {
	/** A group of its own, because among the keys of the game nobody finds it. */
	static final KeyMapping.Category KEYS = KeyMapping.Category.register(Ashes.id("keys"));
	private static final KeyMapping KEY = new KeyMapping("key.from-ashes.thoughts", InputConstants.KEY_J, KEYS);
	/** Above the message line, which vanilla draws at 68. */
	private static final int ABOVE_BOTTOM = 84;
	private static final int WIDEST = 280;
	/** Warm paper white, so that it does not look like a message of the game. */
	private static final int COLOR = 0xFFF0E8D8;

	private static final int FADE_IN = 15;
	private static final int FADE_OUT = 30;
	/** Long enough to read calmly: a base, and more for every letter. */
	private static final int READING = 50;
	private static final float PER_LETTER = 1.4F;
	/** When two arrive while you had your inventory open. */
	private static final int PAUSE = 40;

	private static final List<Identifier> MEMORIES = new ArrayList<>();
	private static final Deque<Component> COMING = new ArrayDeque<>();
	private static @Nullable Component shown;
	private static int age;
	private static int pause;
	/** Something urgent is next. */
	private static boolean hurry;

	private ThoughtClient() {
	}

	static void register() {
		KeyMappingHelper.registerKeyMapping(KEY);
		HudElementRegistry.attachElementAfter(VanillaHudElements.OVERLAY_MESSAGE, Ashes.id("thought"), ThoughtClient::draw);
		ClientTickEvents.END_CLIENT_TICK.register(ThoughtClient::tick);
		ClientPlayNetworking.registerGlobalReceiver(Thoughts.Thought.TYPE, (thought, context) -> think(thought));
		ClientPlayNetworking.registerGlobalReceiver(Thoughts.Memories.TYPE, (memories, context) -> {
			MEMORIES.clear();
			MEMORIES.addAll(memories.ids());
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			MEMORIES.clear();
			COMING.clear();
			shown = null;
		}));
	}

	/** The oldest first. */
	static List<Identifier> memories() {
		return List.copyOf(MEMORIES);
	}

	private static void think(final Thoughts.Thought thought) {
		MEMORIES.remove(thought.id());
		MEMORIES.add(thought.id());
		// Everybody can switch it off for themselves. The thought can still be read later.
		if (!AshesConfig.get().thoughts) {
			return;
		}

		Component words = Thoughts.text(thought.id());
		if (!thought.urgent()) {
			COMING.add(words);
			return;
		}

		COMING.addFirst(words);
		pause = 0;
		if (shown != null) {
			hurry = true;
			age = Math.max(age, lasts(shown) - FADE_OUT);
		}
	}

	private static void tick(final Minecraft client) {
		if (client.player == null) {
			return;
		}

		// A thought waits until you look at the world again.
		if (client.gui.screen() != null || client.isPaused()) {
			return;
		}

		while (KEY.consumeClick()) {
			client.gui.setScreen(new ThoughtScreen(client));
		}

		if (shown != null) {
			if (++age > lasts(shown)) {
				shown = null;
				pause = hurry ? 0 : PAUSE;
				hurry = false;
			}
		} else if (pause > 0) {
			pause--;
		} else if (!COMING.isEmpty()) {
			shown = COMING.poll();
			age = 0;
			client.getNarrator().saySystemQueued(shown);
		}
	}

	private static int lasts(final Component thought) {
		return FADE_IN + READING + (int) (PER_LETTER * thought.getString().length()) + FADE_OUT;
	}

	private static void draw(final GuiGraphicsExtractor graphics) {
		// The lap would hide half of the words.
		if (shown == null || KnappingScreen.isOpen()) {
			return;
		}

		float time = age + graphics.deltaTracker().getGameTimeDeltaPartialTick(false);
		float visible = Math.clamp(Math.min(time / FADE_IN, (lasts(shown) - time) / FADE_OUT), 0.0F, 1.0F);
		int alpha = Math.round(255.0F * visible * visible * (3.0F - 2.0F * visible));
		// Vanilla's font draws almost invisible text as solid.
		if (alpha < 8) {
			return;
		}

		Font font = Minecraft.getInstance().font;
		List<FormattedCharSequence> lines = font.split(shown.copy().withStyle(ChatFormatting.ITALIC), Math.min(WIDEST, graphics.guiWidth() - 40));
		int y = graphics.guiHeight() - ABOVE_BOTTOM - (lines.size() - 1) * (font.lineHeight + 1);
		for (FormattedCharSequence line : lines) {
			graphics.centeredText(font, line, graphics.guiWidth() / 2, y, ARGB.color(alpha, COLOR));
			y += font.lineHeight + 1;
		}
	}
}
