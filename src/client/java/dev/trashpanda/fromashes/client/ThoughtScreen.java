package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.thoughts.Thoughts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;

/** The thoughts you had before, the newest on top. */
final class ThoughtScreen extends Screen {
	private static final int WIDTH = 300;

	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
	private ScrollableLayout list;

	ThoughtScreen(final Minecraft minecraft) {
		super(minecraft, minecraft.font, Component.translatable("screen.from-ashes.thoughts"));
	}

	@Override
	protected void init() {
		this.layout.addTitleHeader(this.title, this.font);
		LinearLayout lines = LinearLayout.vertical().spacing(8);
		List<Identifier> thoughts = ThoughtClient.memories().reversed();
		int width = Math.min(WIDTH, this.width - 40);
		if (thoughts.isEmpty()) {
			lines.addChild(new MultiLineTextWidget(Component.translatable("screen.from-ashes.thoughts.none"), this.font).setMaxWidth(width));
		}

		thoughts.forEach(thought -> lines.addChild(new MultiLineTextWidget(Thoughts.text(thought), this.font).setMaxWidth(width)));
		this.list = new ScrollableLayout(this.minecraft, lines, this.layout.getContentHeight());
		this.list.setMinWidth(width);
		this.layout.addToContents(this.list);
		this.layout.addToFooter(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).build());
		this.layout.visitWidgets(this::addRenderableWidget);
		this.repositionElements();
	}

	@Override
	protected void repositionElements() {
		// First, or it does not know yet how high the lines are together.
		this.list.arrangeElements();
		this.list.setMaxHeight(this.layout.getContentHeight());
		this.layout.arrangeElements();
	}

	@Override
	public boolean isPauseScreen() {
		return true;
	}
}
