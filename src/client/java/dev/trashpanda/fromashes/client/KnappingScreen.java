package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.knapping.Flaker;
import dev.trashpanda.fromashes.knapping.HandKnapping;
import dev.trashpanda.fromashes.knapping.KnappedShape;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.MaterialItem;
import dev.trashpanda.fromashes.material.Materials;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Your own lap, seen from above: the shard on one leg, a hand that holds it and a hand with the tool. The world stays visible
 * around it. What comes off is up to the server, this only shows it.
 */
public final class KnappingScreen extends Screen {
	private static final Identifier LEATHER = Ashes.id("textures/gui/knapping/leather.png");
	private static final Identifier SKIN = Ashes.id("textures/gui/knapping/skin.png");
	private static final Identifier SCAR = Ashes.id("textures/gui/knapping/scar.png");

	/** Everything is laid out on a picture of this size, which is then made to fit the window. */
	private static final float WIDTH = 356.0F;
	private static final float HEIGHT = 215.0F;
	/** The middle of the shard. */
	private static final float X = 182.0F;
	private static final float Y = 100.0F;
	private static final float CELL = 2.75F;
	private static final float REACH = 19.0F;
	/** Left of this the hand holds the stone. */
	private static final float HAND = 10.0F;
	private static final float LOOKS_DOWN = 72.0F;
	private static final float TURN = Mth.PI / 4.0F;
	private static final int FULL_PRESSURE = 20;
	private static final int PATIENCE = 40;
	private static final int MOST_LITTER = 90;

	private final float lookedAt;
	private final List<Chip> chips = new ArrayList<>();
	private final List<Litter> litter = new ArrayList<>();
	private final Random random = new Random();
	private @Nullable KnappedShape shape;
	private float angle;
	private Component says = Component.translatable("screen.from-ashes.knapping.keys");
	private int pause;
	private int pressed = -1;
	private int waited;
	private int hit;
	private float red;
	private boolean thoughtOfHalf;

	private KnappingScreen(final LocalPlayer player) {
		super(Component.translatable("screen.from-ashes.knapping"));
		this.lookedAt = player.getXRot();
		player.setXRot(LOOKS_DOWN);
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(HandKnapping.Answer.TYPE, (answer, context) -> {
			Minecraft client = context.client();
			if (client.gui.screen() instanceof KnappingScreen screen) {
				screen.hear(answer);
			} else if (answer == HandKnapping.Answer.STARTED && client.gui.screen() == null && client.player != null) {
				client.gui.setScreen(new KnappingScreen(client.player));
			}
		});
	}

	/** The hands are drawn here, so the ordinary ones stay away. */
	public static boolean isOpen() {
		return Minecraft.getInstance().gui.screen() instanceof KnappingScreen;
	}

	private void hear(final HandKnapping.Answer answer) {
		switch (answer) {
			case SLIPPED -> this.say(this.holdsStick() ? "slipped_stick" : "slipped");
			case CUT -> {
				this.say(this.holdsStick() ? "cut_stick" : "cut");
				this.red = 0.5F;
			}
			case BROKE -> this.say("broke");
			case CRUMBLED -> this.onClose();
			case STARTED, FLAKED -> {
			}
		}
	}

	private boolean holdsStick() {
		LocalPlayer player = this.minecraft.player;
		return player != null && Flaker.of(player.getMainHandItem()) == Flaker.STICK;
	}

	private void say(final @Nullable String words) {
		this.says = words == null ? CommonComponents.EMPTY : Component.translatable("screen.from-ashes.knapping." + words);
	}

	private static ItemStack piece(final LocalPlayer player) {
		return player.getOffhandItem();
	}

	@Override
	public void tick() {
		LocalPlayer player = this.minecraft.player;
		if (player == null || !player.isAlive()) {
			this.onClose();
			return;
		}

		KnappedShape now = piece(player).get(HandKnapping.SHAPE);
		if (now == null || Flaker.of(player.getMainHandItem()) == null) {
			// Right after the start the piece is still on its way.
			if (this.shape != null || ++this.waited > PATIENCE) {
				this.onClose();
			}

			return;
		}

		if (!now.equals(this.shape)) {
			if (this.shape != null) {
				this.fly(this.shape, now);
				if (now.made() == KnappedShape.Made.KNIFE_BLADE && this.shape.made() == KnappedShape.Made.NOTHING && !this.thoughtOfHalf) {
					this.thoughtOfHalf = true;
					this.say("one_side");
				} else if (now.isThin() && !this.shape.isThin()) {
					this.say("thin");
				}
			}

			this.shape = now;
		}

		this.pause = Math.max(0, this.pause - 1);
		this.hit = Math.max(0, this.hit - 1);
		this.red = Math.max(0.0F, this.red - 0.03F);
		if (this.pressed >= 0) {
			this.pressed++;
		}

		this.chips.forEach(Chip::tick);
		this.chips.removeIf(chip -> chip.y > HEIGHT + 20.0F);
	}

	private void fly(final KnappedShape before, final KnappedShape after) {
		int gone = 0;
		float middleX = 0.0F;
		float middleY = 0.0F;
		List<float[]> cells = new ArrayList<>();
		for (int y = 0; y < KnappedShape.HEIGHT; y++) {
			for (int x = 0; x < KnappedShape.WIDTH; x++) {
				if (before.has(x, y) && !after.has(x, y)) {
					float[] at = this.place(x, y);
					middleX += at[0];
					middleY += at[1];
					gone++;
					cells.add(at);
				}
			}
		}

		if (gone > 0) {
			float x = middleX / gone;
			float y = middleY / gone;
			this.chips.add(new Chip(x, y, 1.5F + 2.0F * this.random.nextFloat(), -2.5F, cells.stream().limit(40).map(at -> new float[]{at[0] - x, at[1] - y}).toList()));
		}

		if (this.litter.size() < MOST_LITTER) {
			boolean left = this.random.nextInt(5) < 2;
			this.litter.add(new Litter(left ? 5.0F + 40.0F * this.random.nextFloat() : 255.0F + 95.0F * this.random.nextFloat(), 40.0F + 165.0F * this.random.nextFloat(),
				this.random.nextFloat() * Mth.TWO_PI, 4.0F + 6.0F * this.random.nextFloat()));
		}
	}

	/** Where the middle of a cell is on the picture. */
	private float[] place(final int x, final int y) {
		float across = (x - KnappedShape.WIDTH / 2.0F + 0.5F) * CELL;
		float down = (y - KnappedShape.HEIGHT / 2.0F + 0.5F) * CELL;
		float cos = Mth.cos(this.angle);
		float sin = Mth.sin(this.angle);
		return new float[]{X + across * cos - down * sin, Y + across * sin + down * cos};
	}

	private float scale() {
		return Math.min(this.width / WIDTH, this.height / HEIGHT);
	}

	private float pictureX(final double x) {
		return (float) (x - this.width / 2.0) / this.scale() + WIDTH / 2.0F;
	}

	private float pictureY(final double y) {
		return (float) (y - this.height / 2.0) / this.scale() + HEIGHT / 2.0F;
	}

	/** The spot on the edge closest to the pointer. */
	private @Nullable Spot aim(final float x, final float y) {
		Spot best = null;
		float closest = REACH;
		if (this.shape != null) {
			for (int row = 0; row < KnappedShape.HEIGHT; row++) {
				for (int column = 0; column < KnappedShape.WIDTH; column++) {
					if (this.shape.isEdge(column, row)) {
						float[] at = this.place(column, row);
						float distance = (float) Math.hypot(at[0] - x, at[1] - y);
						if (distance < closest) {
							closest = distance;
							best = new Spot(column, row, at[0], at[1]);
						}
					}
				}
			}
		}

		return best;
	}

	private void blow(final float x, final float y, final float pressure) {
		LocalPlayer player = this.minecraft.player;
		Flaker flaker = player == null ? null : Flaker.of(player.getMainHandItem());
		if (flaker == null || this.pause > 0 || this.shape == null) {
			return;
		}

		Spot spot = this.aim(x, y);
		if (spot == null) {
			this.say("edge");
		} else if (spot.blocked()) {
			this.say("blocked");
		} else {
			this.say(null);
			this.pause = HandKnapping.PAUSE;
			this.hit = 3;
			ClientPlayNetworking.send(new HandKnapping.Blow(spot.column, spot.row, pressure));
		}
	}

	private boolean feelsPressure() {
		LocalPlayer player = this.minecraft.player;
		Flaker flaker = player == null ? null : Flaker.of(player.getMainHandItem());
		return flaker != null && flaker.feelsPressure();
	}

	private float pressure() {
		return Math.clamp(this.pressed / (float) FULL_PRESSURE, 0.0F, 1.0F);
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (event.isRightMouse()) {
			this.onClose();
		} else if (event.isLeftMouse()) {
			if (this.feelsPressure()) {
				this.pressed = 0;
			} else {
				this.blow(this.pictureX(event.x()), this.pictureY(event.y()), 0.0F);
			}
		}

		return true;
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		if (event.isLeftMouse() && this.pressed >= 0) {
			this.blow(this.pictureX(event.x()), this.pictureY(event.y()), this.pressure());
			this.pressed = -1;
		}

		return true;
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		if (scrollY != 0.0) {
			this.angle += scrollY > 0.0 ? -TURN : TURN;
		}

		return true;
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.minecraft.options.keyInventory.matches(event)) {
			this.onClose();
			return true;
		}

		if (this.minecraft.options.keyLeft.matches(event) || this.minecraft.options.keyRight.matches(event)) {
			this.angle += this.minecraft.options.keyLeft.matches(event) ? -TURN : TURN;
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		if (this.minecraft.player != null) {
			this.minecraft.player.setXRot(this.lookedAt);
			ClientPlayNetworking.send(new HandKnapping.Stop());
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics) {
		// The ground in front of you is the background.
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return;
		}

		Holder<Material> material = piece(player).get(Materials.MATERIAL);
		int stone = material == null ? 0xFF9A9A9A : brighter(material.value().color());
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(this.width / 2.0F, this.height / 2.0F);
		pose.scale(this.scale(), this.scale());
		pose.translate(-WIDTH / 2.0F, -HEIGHT / 2.0F);
		for (Litter flake : this.litter) {
			pose.pushMatrix();
			pose.translate(flake.x, flake.y);
			pose.rotate(flake.angle);
			pose.scale(flake.length / 4.0F, 0.75F);
			graphics.fill(-2, -1, 2, 3, ARGB.scaleRGB(stone, 0.5F));
			graphics.fill(-2, -2, 2, 1, ARGB.scaleRGB(stone, 0.9F));
			pose.popMatrix();
		}

		PlayerSkin skin = player.getSkin();
		Identifier body = skin.body().texturePath();
		limb(graphics, body, 20, 52, 4, 9, 50.0F, 45.0F, 19.0F, 0.05F);
		limb(graphics, body, 4, 20, 4, 9, 140.0F, 22.0F, 22.0F, -0.04F);
		if (HandKnapping.isCovered(player)) {
			pose.pushMatrix();
			pose.translate(117.5F, 27.5F);
			pose.scale(10.0F, 10.0F);
			graphics.blit(GuiPipeline.TEXTURED, LEATHER, 0, 0, 0.0F, 0.0F, 13, 15, 13, 15);
			pose.popMatrix();
		}

		int armWidth = skin.model() == PlayerModelType.SLIM ? 3 : 4;
		boolean rightHanded = player.getMainArm() == HumanoidArm.RIGHT;
		arm(graphics, body, !rightHanded, armWidth, X - 6.0F, Y + 14.0F, -1.85F, 0, 12);
		if (this.shape != null) {
			this.stone(graphics, this.shape, stone);
		}

		// The thumb lies over the stone.
		arm(graphics, body, !rightHanded, 2, X - 18.0F, Y + 14.0F, -1.85F, 10, 2);
		for (Chip chip : this.chips) {
			float x = Mth.lerp(graphics.partialTicks(), chip.oldX, chip.x);
			float y = Mth.lerp(graphics.partialTicks(), chip.oldY, chip.y);
			for (float[] cell : chip.cells) {
				pose.pushMatrix();
				pose.translate(x + cell[0] - CELL / 2.0F, y + cell[1] - CELL / 2.0F);
				pose.scale(CELL, CELL);
				graphics.fill(0, 0, 1, 1, stone);
				pose.popMatrix();
			}
		}

		float mouseX = this.pictureX(graphics.mouseX());
		float mouseY = this.pictureY(graphics.mouseY());
		Spot spot = this.aim(mouseX, mouseY);
		if (spot != null) {
			pose.pushMatrix();
			pose.translate(spot.x, spot.y);
			graphics.outline(-3, -3, 6, 6, spot.blocked() ? 0xFFE05A4A : 0xFFFFFFFF);
			pose.popMatrix();
		}

		float back = this.hit > 0 ? 0.0F : 4.0F + 8.0F * this.pressure();
		pose.pushMatrix();
		pose.translate(mouseX + back, mouseY - back);
		arm(graphics, body, rightHanded, armWidth, 38.0F, -38.0F, 0.75F, 0, 12);
		pose.scale(4.0F, 4.0F);
		graphics.fakeItem(player.getMainHandItem(), 0, -16);
		pose.popMatrix();
		pose.popMatrix();

		if (this.red > 0.0F) {
			graphics.fill(0, 0, this.width, this.height, ARGB.color((int) (this.red * 255.0F), 0xBE1414));
		}

		this.words(graphics);
	}

	private void words(final GuiGraphicsExtractor graphics) {
		int below = Math.round(this.height / 2.0F + (Y + KnappedShape.HEIGHT / 2.0F * CELL + 7.0F - HEIGHT / 2.0F) * this.scale());
		MaterialItem made = this.shape == null ? null : HandKnapping.item(this.shape.made());
		if (made != null) {
			this.line(graphics, new ItemStack(made).getHoverName(), below, 0xFFFFFFFF);
		}

		if (!this.says.getString().isEmpty()) {
			this.line(graphics, this.says, below + 13, 0xFFE4E4E4);
		}
	}

	/** Readable on snow, too. */
	private void line(final GuiGraphicsExtractor graphics, final Component words, final int y, final int color) {
		int half = this.font.width(words) / 2 + 4;
		graphics.fill(this.width / 2 - half, y - 2, this.width / 2 + half, y + 10, 0x90000000);
		graphics.centeredText(this.font, words, this.width / 2, y, color);
	}

	private void stone(final GuiGraphicsExtractor graphics, final KnappedShape piece, final int color) {
		Matrix3x2fStack pose = graphics.pose();
		for (boolean shadow : new boolean[]{true, false}) {
			pose.pushMatrix();
			pose.translate(X, shadow ? Y + 4.0F : Y);
			pose.rotate(this.angle);
			pose.scale(CELL, CELL);
			pose.translate(-KnappedShape.WIDTH / 2.0F, -KnappedShape.HEIGHT / 2.0F);
			for (int y = 0; y < KnappedShape.HEIGHT; y++) {
				int x = 0;
				while (x < KnappedShape.WIDTH) {
					if (!piece.has(x, y)) {
						x++;
						continue;
					}

					// Everything that looks the same in one go.
					int start = x;
					int shade = piece.shade(x, y);
					boolean edge = piece.isEdge(x, y);
					do {
						x++;
					} while (piece.has(x, y) && (shadow || piece.shade(x, y) == shade && piece.isEdge(x, y) == edge));

					if (shadow) {
						graphics.fill(start, y, x, y + 1, ARGB.scaleRGB(color, 0.3F));
					} else {
						float light = shade < 0 ? edge ? 0.62F : 0.95F : edge ? 1.3F : 0.72F + 0.06F * shade;
						graphics.blit(GuiPipeline.TEXTURED, shade < 0 ? SKIN : SCAR, start, y, (float) start, (float) y, x - start, 1, KnappedShape.WIDTH, KnappedShape.HEIGHT, ARGB.scaleRGB(color, light));
					}
				}
			}

			pose.popMatrix();
		}
	}

	/** A leg, with the knee up. The player's skin has the hip up. */
	private static void limb(final GuiGraphicsExtractor graphics, final Identifier skin, final int u, final int v, final int width, final int height, final float x, final float y, final float texel, final float lean) {
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(x + width * texel / 2.0F, y + height * texel / 2.0F);
		pose.rotate(Mth.PI + lean);
		pose.scale(texel, texel);
		pose.translate(-width / 2.0F, -height / 2.0F);
		graphics.blit(GuiPipeline.TEXTURED, skin, 0, 0, (float) u, (float) v, width, height, 64, 64);
		pose.popMatrix();
	}

	/** An arm whose fingers end at this spot. */
	private static void arm(final GuiGraphicsExtractor graphics, final Identifier skin, final boolean right, final int width, final float x, final float y, final float angle, final int from, final int length) {
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.rotate(angle);
		pose.scale(11.0F, 11.0F);
		pose.translate(-width / 2.0F, -length);
		graphics.blit(GuiPipeline.TEXTURED, skin, 0, 0, right ? 44.0F : 36.0F, (right ? 20.0F : 52.0F) + from, width, length, 64, 64);
		pose.popMatrix();
	}

	private static int brighter(final int color) {
		return ARGB.scaleRGB(0xFF000000 | color, 1.15F);
	}

	private record Spot(int column, int row, float x, float y) {
		private boolean blocked() {
			return this.x < X - HAND;
		}
	}

	private record Litter(float x, float y, float angle, float length) {
	}

	private static final class Chip {
		private final List<float[]> cells;
		private final float speedX;
		private float speedY;
		private float x;
		private float y;
		private float oldX;
		private float oldY;

		private Chip(final float x, final float y, final float speedX, final float speedY, final List<float[]> cells) {
			this.x = this.oldX = x;
			this.y = this.oldY = y;
			this.speedX = speedX;
			this.speedY = speedY;
			this.cells = cells;
		}

		private void tick() {
			this.oldX = this.x;
			this.oldY = this.y;
			this.x += this.speedX;
			this.y += this.speedY;
			this.speedY += 1.4F;
		}
	}
}
