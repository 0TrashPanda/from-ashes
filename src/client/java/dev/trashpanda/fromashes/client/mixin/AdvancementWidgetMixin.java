package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.client.GuideWindow;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** The text of a step opens upwards only near the lower edge of the window, see {@link GuideWindow}. */
@Mixin(AdvancementWidget.class)
public abstract class AdvancementWidgetMixin {
	@ModifyConstant(method = "extractHover", constant = @Constant(intValue = 113))
	private int fromAshes$height(final int height) {
		return GuideWindow.insideHeight();
	}
}
