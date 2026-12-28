package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.client.GuideWindow;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** What is drawn, scrolled and pointed at in the advancements window follows its size, see {@link GuideWindow}. */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabMixin {
	@ModifyConstant(method = {"tick", "extractContents", "extractTooltips", "scroll", "canScrollHorizontally"}, constant = @Constant(intValue = 234), require = 5)
	private int fromAshes$width(final int width) {
		return GuideWindow.insideWidth();
	}

	@ModifyConstant(method = {"tick", "extractContents", "extractTooltips", "scroll", "canScrollVertically"}, constant = @Constant(intValue = 113), require = 5)
	private int fromAshes$height(final int height) {
		return GuideWindow.insideHeight();
	}

	@ModifyConstant(method = "centerIfNeeded", constant = @Constant(intValue = 117))
	private int fromAshes$middleX(final int x) {
		return GuideWindow.insideWidth() / 2;
	}

	@ModifyConstant(method = "centerIfNeeded", constant = @Constant(intValue = 56))
	private int fromAshes$middleY(final int y) {
		return GuideWindow.insideHeight() / 2;
	}

	/** The last column and row of the background. */
	@ModifyConstant(method = "extractContents", constant = @Constant(intValue = 15))
	private int fromAshes$columns(final int columns) {
		return GuideWindow.insideWidth() / 16 + 1;
	}

	@ModifyConstant(method = "extractContents", constant = @Constant(intValue = 8))
	private int fromAshes$rows(final int rows) {
		return GuideWindow.insideHeight() / 16 + 1;
	}
}
