package dev.trashpanda.fromashes.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.client.GuideWindow;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** The advancements window fills the screen, see {@link GuideWindow}. */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenMixin {
	/** The parts of the frame's picture that keep their size: the edges, the title and the shadow inside. */
	@Unique
	private static final int SIDE = 16;
	@Unique
	private static final int TOP = 24;
	@Unique
	private static final int BOTTOM = 16;
	@Shadow
	@Final
	private Map<AdvancementHolder, AdvancementTab> tabs;

	@ModifyConstant(method = {"repositionElements", "mouseClicked"}, constant = @Constant(intValue = GuideWindow.VANILLA_WIDTH), require = 2)
	private int fromAshes$width(final int width) {
		return GuideWindow.width();
	}

	@ModifyConstant(method = {"repositionElements", "mouseClicked"}, constant = @Constant(intValue = GuideWindow.VANILLA_HEIGHT), require = 2)
	private int fromAshes$height(final int height) {
		return GuideWindow.height();
	}

	/** After the game window changed its size, what is in ours belongs in the middle again. */
	@Inject(method = "repositionElements", at = @At("TAIL"))
	private void fromAshes$center(final CallbackInfo info) {
		for (AdvancementTab tab : this.tabs.values()) {
			((AdvancementTabAccessor) tab).fromAshes$setCentered(false);
			tab.centerIfNeeded();
		}
	}

	@ModifyConstant(method = "extractInside", constant = @Constant(intValue = 234))
	private int fromAshes$insideWidth(final int width) {
		return GuideWindow.insideWidth();
	}

	@ModifyConstant(method = "extractInside", constant = @Constant(intValue = 113), require = 2)
	private int fromAshes$insideHeight(final int height) {
		return GuideWindow.insideHeight();
	}

	@ModifyConstant(method = "extractInside", constant = @Constant(intValue = 117))
	private int fromAshes$middleX(final int x) {
		return GuideWindow.insideWidth() / 2;
	}

	@ModifyConstant(method = "extractInside", constant = @Constant(intValue = 56))
	private int fromAshes$middleY(final int y) {
		return GuideWindow.insideHeight() / 2;
	}

	/** The corners stay as they are, the edges between them are drawn out. */
	@WrapOperation(method = "extractWindow", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
	private void fromAshes$frame(final GuiGraphicsExtractor graphics, final GuiPipeline pipeline, final Identifier texture, final int left, final int top, final float u, final float v, final int width, final int height, final int textureWidth, final int textureHeight, final Operation<Void> original) {
		int[] x = {0, SIDE, GuideWindow.width() - SIDE, GuideWindow.width()};
		int[] y = {0, TOP, GuideWindow.height() - BOTTOM, GuideWindow.height()};
		int[] fromX = {0, SIDE, width - SIDE, width};
		int[] fromY = {0, TOP, height - BOTTOM, height};
		for (int column = 0; column < 3; column++) {
			for (int row = 0; row < 3; row++) {
				graphics.blit(pipeline, texture, left + x[column], top + y[row], u + fromX[column], v + fromY[row], x[column + 1] - x[column], y[row + 1] - y[row],
					fromX[column + 1] - fromX[column], fromY[row + 1] - fromY[row], textureWidth, textureHeight);
			}
		}
	}
}
