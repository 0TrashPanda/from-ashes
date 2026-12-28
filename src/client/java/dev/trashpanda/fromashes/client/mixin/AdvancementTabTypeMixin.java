package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.client.GuideWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Tabs at the right and below stay on the edge of the window, see {@link GuideWindow}. */
@Mixin(targets = "net.minecraft.client.gui.screens.advancements.AdvancementTabType")
public abstract class AdvancementTabTypeMixin {
	@ModifyConstant(method = "getX", constant = @Constant(intValue = 248))
	private int fromAshes$right(final int x) {
		return GuideWindow.width() - 4;
	}

	@ModifyConstant(method = "getY", constant = @Constant(intValue = 136))
	private int fromAshes$below(final int y) {
		return GuideWindow.height() - 4;
	}
}
