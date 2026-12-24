package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.carts.CartMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** A big chest with a bar that shows how much still fits. */
public final class CartScreen extends AbstractContainerScreen<CartMenu> {
	private static final Identifier CHEST = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
	private static final int BAR_WIDTH = 64;
	private static final int BAR_X = 104;
	private static final int BAR_Y = 6;
	private static final int FILLED = 0xFF7087D4;
	private static final int FULL = 0xFFD05C4C;

	public CartScreen(final CartMenu menu, final Inventory inventory, final Component title) {
		super(menu, inventory, title, 176, 114 + CartMenu.ROWS * 18);
		this.inventoryLabelY = this.imageHeight - 94;
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.blit(GuiPipeline.TEXTURED, CHEST, this.leftPos, this.topPos, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
		int x = this.leftPos + BAR_X;
		int y = this.topPos + BAR_Y;
		// Sunken like a slot.
		graphics.fill(x - 1, y - 1, x + BAR_WIDTH + 1, y + 7, 0xFF373737);
		graphics.fill(x, y, x + BAR_WIDTH + 1, y + 7, 0xFFFFFFFF);
		graphics.fill(x, y, x + BAR_WIDTH, y + 6, 0xFF8B8B8B);
		float share = this.menu.share();
		int width = share == 0.0F ? 0 : Math.max(1, Math.round(share * BAR_WIDTH));
		int color = share >= 1.0F ? FULL : FILLED;
		graphics.fill(x, y, x + width, y + 6, color);
		graphics.fill(x, y, x + width, y + 1, lighter(color));
	}

	@Override
	public void extractContents(final GuiGraphicsExtractor graphics) {
		super.extractContents(graphics);
		if (this.isHovering(BAR_X, BAR_Y, BAR_WIDTH, 6, graphics.mouseX(), graphics.mouseY())) {
			graphics.setTooltipForNextFrame(Component.translatable("message.from-ashes.cart.load", Math.round(this.menu.share() * 100.0F)), graphics.mouseX(), graphics.mouseY());
		}
	}

	private static int lighter(final int color) {
		return 0xFF000000 | (color >> 1 & 0x7F7F7F) + 0x7F7F7F;
	}
}
