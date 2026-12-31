package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.fire.FireStarterItem;
import dev.trashpanda.fromashes.fire.Foot;
import dev.trashpanda.fromashes.fire.Strokes;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Hands that make fire: palms that rub a stick, a bow that spins it, flint struck past pyrite. The tool is drawn here in its parts, and its
 * item model shows nothing meanwhile. Everything is laid out around the foot of the tool: right, up, and toward whoever holds it.
 */
public final class FireClient {
	private static final Identifier PARTS = Ashes.id("textures/effect/fire_tool_parts.png");
	private static final int KINDS = 5;
	private static final int WOOD = 0;
	private static final int CHAR = 1;
	private static final int CORD = 2;
	private static final int FLINT = 3;
	private static final int PYRITE = 4;
	/** Pictures of 8 pixels in a block. */
	private static final float FINE = 3.0F;

	private static final RenderStateDataKey<Work> WORK = RenderStateDataKey.create(() -> Ashes.id("makes_fire").toString());
	private static final RenderStateDataKey<Down> POSTURE = RenderStateDataKey.create(() -> Ashes.id("kneels").toString());

	// The tools, in blocks

	private static final float STICK = 0.55F;
	private static final float SPINDLE = 0.3F;
	private static final float THICK = 0.02F;
	private static final float BURNT = 0.05F;
	/** How far the palms go to and fro, and from the top of the stick to the end of a slide. */
	private static final float RUB = 0.05F;
	private static final float TOP = 0.43F;
	private static final float SLIDE = 0.18F;
	private static final float SAW = 0.14F;
	private static final float BOW_HEIGHT = 0.16F;
	/** The bow from the grip to its tip: how far along it, and how far its wood stands off the cord. */
	private static final float[][] BEND = {{-0.42F, 0.0F}, {-0.3F, 0.0F}, {-0.15F, 0.085F}, {0.0F, 0.11F}, {0.15F, 0.085F}, {0.3F, 0.0F}};

	// Your own view

	/** The tool stands before the tinder as far as this, so that it seems to stand on it. */
	private static final float AWAY = 1.0F;
	/** Smaller, because it is nearer than the tinder. */
	private static final float SMALLER = 0.7F;
	/** From the middle of your arm to its side, for the smaller tool. */
	private static final float YOURS = 0.0554F;
	/** The same toward the stick, for arms that lean: slim ones and wide ones. */
	private static final float YOURS_SLIM = 0.035F;
	private static final float YOURS_WIDE = 0.047F;
	/** The stones, and how far they stick out of the fingers, up and away from you. */
	private static final float STONES = 1.5F;
	private static final Vector3f OUT = new Vector3f(0.0F, 0.06F, -0.04F);
	/** How far from the middle of the view its foot may be. */
	private static final float ASKEW = 0.4F;
	private static final Vector3f SHOULDER = new Vector3f(0.42F, -0.85F, 0.35F);
	/** The arm that presses on the spindle comes from the side, or it would hide it. */
	private static final float ASIDE = 0.65F;
	private static final float ARM_WIDTH = 0.31F;
	private static final float ARM_LENGTH = 1.2F;
	/** Looking straight down, the stick would be a dot. */
	private static final float STEEPEST = 65.0F;
	private static final float EYES = 0.5F;

	// Everybody else

	/** Ticks to get down on the knees. */
	private static final float KNEELING = 8.0F;
	/** A pixel of the model, in blocks. */
	private static final float PIXEL = 0.9375F / 16.0F;
	/** Forward, no further than the hands need. */
	private static final float LEAST_LEAN = 0.12F;
	private static final float MOST_LEAN = 0.65F;
	private static final float STANDING_LEAN = 0.55F;
	/** Down enough to see the work, and not so far that the face is gone. */
	private static final float LOOK = 0.24F;
	/** The same for work right before the face. */
	private static final float LOOK_AHEAD = 0.05F;
	private static final float LEG = 12.0F;
	private static final float BODY = 12.0F;
	private static final float SHIN = LEG - Joints.THIGH;
	/** On one knee the hips are as high as a thigh is long. For work higher than this, in blocks, they rise again. */
	private static final float LOW_WORK = 0.45F;
	private static final float HIGH_WORK = 1.0F;
	private static final float NECK_TO_SHOULDER = 2.0F;
	/** How much elbows point outward rather than down. */
	private static final float OUTWARD = 0.8F;
	/** The same for high work, or the arms would go through the head. */
	private static final float WIDE = 3.0F;
	/** Then the palms are this much lower on the stick. */
	private static final float LOWER = 0.16F;
	private static final float HALF_SHOULDERS = 5.0F;
	/** From the shoulder to the fingers. */
	private static final float ARM = 10.0F;
	/** From the middle of their arm to its side, in blocks. Toward the body it is half of that, because arms hang a bit outward. */
	private static final float THEIRS = 2.0F * PIXEL;
	/** With the elbow up, the side of the arm that lies on the spindle is this much nearer to its middle. */
	private static final float FLAT = 1.3F * PIXEL;
	/** Arms that work stay a little bent. */
	private static final float STRETCH = 0.9F;
	/** How far down on their knees players are. They stay there between two attempts. */
	private static final Map<Player, Kneel> KNEELS = new WeakHashMap<>();
	/** How much larger things are in the picture of the hands than in that of the world, whose view can be wider. */
	private static float larger = 1.0F;

	private FireClient() {
	}

	static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(FireClient::submit);
		ClientTickEvents.END_LEVEL_TICK.register(FireClient::tick);
	}

	/** How many strokes this player has done, or -1 for one who is not making fire. */
	private static float stroke(final Player player, final float partialTicks) {
		if (!player.isUsingItem() || !(player.getItemInHand(player.getUsedItemHand()).getItem() instanceof FireStarterItem starter)) {
			return -1.0F;
		}

		int ticks = starter.getUseDuration(player.getItemInHand(player.getUsedItemHand()), player);
		return starter.strokes().at(ticks - player.getUseItemRemainingTicks() - 1.0F + partialTicks, ticks);
	}

	private static void tick(final ClientLevel level) {
		for (Player player : level.players()) {
			boolean works = way(player) != null && player.isUsingItem() && !player.isPassenger() && !player.isInWater();
			Kneel kneel = KNEELS.get(player);
			if (works || kneel != null) {
				float before = kneel == null ? 0.0F : kneel.now;
				float now = Math.clamp(before + (works ? 1.0F : -1.0F) / KNEELING, 0.0F, 1.0F);
				if (before == 0.0F && now == 0.0F) {
					KNEELS.remove(player);
				} else {
					Kneel next = new Kneel(before, now);
					next.last = kneel == null ? null : kneel.last;
					KNEELS.put(player, next);
				}
			}
		}
	}

	private static @Nullable Strokes way(final Player player) {
		return player.getItemInHand(player.getUsedItemHand()).getItem() instanceof FireStarterItem starter ? starter.strokes() : null;
	}

	/** The side of the hand with the tool: 1 is right, -1 is left. The other one helps. */
	private static float side(final Player player) {
		return player.getMainArm() == HumanoidArm.RIGHT == (player.getUsedItemHand() == InteractionHand.MAIN_HAND) ? 1.0F : -1.0F;
	}

	// The motion

	/** Where the fingers of a hand end. */
	private static Vector3f hand(final Strokes way, final float stroke, final float main, final float side, final float thick, final float inner) {
		return switch (way) {
			// The stick is between the middles of the palms.
			case PALMS -> new Vector3f(side * (THICK + inner), TOP - SLIDE * Strokes.slide(stroke), -0.8F * thick + side * RUB * Strokes.sway(stroke));
			case BOW -> side == main ? bow(stroke, main, -0.4F, 0.0F) : new Vector3f(side * (inner - thick), SPINDLE + 0.045F + thick, -0.8F * thick);
			case STRIKE -> {
				float lift = Strokes.lift(stroke);
				// The stone gives way a little under the blow.
				yield side == main ? new Vector3f(side * (0.07F + inner + 0.1F * lift), 0.19F + 0.27F * lift, -0.03F + 0.12F * lift)
					: new Vector3f(side * (0.03F + inner), 0.115F + 0.015F * lift, 0.03F);
			}
		};
	}

	/** A place on the bow, which goes to and fro past the spindle. */
	private static Vector3f bow(final float stroke, final float main, final float along, final float off) {
		float ahead = along + SAW * Strokes.sway(stroke);
		float beside = off + THICK;
		return new Vector3f(main * (0.6F * beside - 0.8F * ahead), BOW_HEIGHT, -0.6F * ahead - 0.8F * beside);
	}

	/**
	 * @param flint  the fingers that hold it, or the bow
	 * @param pyrite the fingers of the other hand
	 */
	private static List<Bar> tool(final Strokes way, final float stroke, final float main, final Vector3f flint, final Vector3f pyrite, final float size) {
		List<Bar> bars = new ArrayList<>();
		switch (way) {
			case PALMS -> spinning(bars, STICK, RUB * Strokes.sway(stroke) / THICK);
			case BOW -> {
				float turn = SAW * Strokes.sway(stroke) / THICK;
				spinning(bars, SPINDLE, turn);
				// The piece that the hand presses on, and the cord around the spindle.
				bars.add(new Bar(new Vector3f(0.0F, SPINDLE - 0.01F, 0.0F), new Vector3f(0.0F, SPINDLE + 0.05F, 0.0F), 0.05F, 0.04F, 0.0F, WOOD));
				bars.add(new Bar(new Vector3f(0.0F, BOW_HEIGHT - 0.018F, 0.0F), new Vector3f(0.0F, BOW_HEIGHT + 0.018F, 0.0F), 0.026F, 0.026F, turn, CORD));
				for (int i = 1; i < BEND.length; i++) {
					bars.add(new Bar(bow(stroke, main, BEND[i - 1][0], BEND[i - 1][1]), bow(stroke, main, BEND[i][0], BEND[i][1]), 0.014F, 0.014F, 0.0F, WOOD));
				}

				bars.add(new Bar(bow(stroke, main, -0.3F, 0.0F), bow(stroke, main, 0.3F, 0.0F), 0.005F, 0.005F, 0.0F, CORD));
			}
			case STRIKE -> {
				bars.add(stone(pyrite, new Vector3f(main * 0.06F, -0.03F, -0.03F), new Vector3f(main * 0.075F, 0.06F, -0.03F), 0.055F, 0.04F, 0.4F, PYRITE, size));
				bars.add(stone(flint, new Vector3f(main * 0.02F, 0.03F, 0.0F), new Vector3f(main * -0.08F, 0.0F, -0.07F), 0.045F, 0.014F, 0.3F, FLINT, size));
			}
		}

		return bars;
	}

	private static Bar stone(final Vector3f hand, final Vector3f from, final Vector3f to, final float thick, final float thin, final float turn, final int kind, final float size) {
		return new Bar(from.mul(size).add(hand), to.mul(size).add(hand), thick * size, thin * size, turn, kind);
	}

	/** A flat piece of wood, with the holes of earlier fires along its edge and a tuft of tinder under the notch. */
	private static void board(final List<Bar> bars) {
		for (int i = 0; i < 3; i++) {
			float back = 0.075F - 0.05F * i;
			bars.add(new Bar(new Vector3f(-0.24F + 0.02F * (i % 2), 0.02F, back), new Vector3f(0.24F, 0.02F, back), 0.026F, 0.026F, 0.0F, WOOD));
		}

		for (int i = 1; i < 3; i++) {
			bars.add(new Bar(new Vector3f(0.09F * i, 0.03F, 0.0F), new Vector3f(0.09F * i, 0.048F, 0.0F), 0.02F, 0.018F, 0.4F, CHAR));
		}

		for (int i = 0; i < 9; i++) {
			float angle = 2.4F * i;
			Vector3f middle = new Vector3f(0.0F, 0.015F, -0.12F);
			bars.add(new Bar(middle, new Vector3f(0.09F * Mth.cos(angle), 0.03F + 0.012F * (i % 3), 0.06F * Mth.sin(angle)).add(middle), 0.012F, 0.004F, 0.0F, CORD));
		}
	}

	/** An upright stick with a burnt foot. */
	private static void spinning(final List<Bar> bars, final float length, final float turn) {
		bars.add(new Bar(new Vector3f(), new Vector3f(0.0F, BURNT, 0.0F), 0.8F * THICK, THICK, turn, CHAR));
		bars.add(new Bar(new Vector3f(0.0F, BURNT, 0.0F), new Vector3f(0.0F, length, 0.0F), THICK, THICK, turn, WOOD));
	}

	// Your own view

	public static boolean works(final AvatarRenderState state) {
		return state.getData(WORK) != null;
	}

	private static float inner(final AvatarRenderState state) {
		return state.skin.model() == PlayerModelType.SLIM ? YOURS_SLIM : YOURS_WIDE;
	}

	private static float steep(final AvatarRenderState state) {
		return Math.clamp(state.xRot, 0.0F, STEEPEST);
	}

	/** The tool stands upright in the world, in front of the tinder. */
	public static void submitTool(final PoseStack pose, final SubmitNodeCollector nodes, final AvatarRenderState state) {
		Work work = state.getData(WORK);
		if (work != null) {
			pose.pushPose();
			pose.translate(work.foot.x, work.foot.y, work.foot.z);
			pose.rotateDegrees(Axis.XP, steep(state));
			pose.scale(SMALLER, SMALLER, SMALLER);
			Vector3f flint = hand(work.way, work.stroke, work.main, work.main, YOURS, inner(state));
			Vector3f pyrite = hand(work.way, work.stroke, work.main, -work.main, YOURS, inner(state));
			submit(pose, nodes, tool(work.way, work.stroke, work.main, flint.add(OUT), pyrite.add(OUT), STONES), state.lightCoords);
			pose.popPose();
		}
	}

	/** Puts an arm of the first person view where its hand works. */
	public static void reach(final PoseStack pose, final AvatarRenderState state, final float side) {
		Work work = state.getData(WORK);
		if (work == null) {
			return;
		}

		Vector3f at = hand(work.way, work.stroke, work.main, side, YOURS, inner(state)).mul(SMALLER);
		float steep = steep(state) * Mth.DEG_TO_RAD;
		Vector3f hand = new Vector3f(at.x, at.y * Mth.cos(steep) - at.z * Mth.sin(steep), at.y * Mth.sin(steep) + at.z * Mth.cos(steep)).add(work.foot);
		boolean presses = work.way == Strokes.BOW && side != work.main;
		Vector3f arm = new Vector3f(side * (presses ? ASIDE : SHOULDER.x), SHOULDER.y, SHOULDER.z).sub(hand).normalize();
		float turn = (float) Mth.atan2(arm.x, arm.z) * Mth.RAD_TO_DEG;
		pose.translate(hand.x, hand.y, hand.z);
		pose.rotateDegrees(Axis.YP, turn);
		pose.rotateDegrees(Axis.XP, (float) Math.acos(arm.y) * Mth.RAD_TO_DEG);
		pose.rotateDegrees(Axis.YP, -turn);
		pose.scale(ARM_WIDTH, ARM_LENGTH, ARM_WIDTH);
		// From the fingers to the shoulder, around which the game turns an arm that hangs down a little outward.
		pose.translate(side * -0.05F, 0.625F, 0.0F);
		pose.rotateDegrees(Axis.ZP, side * -5.73F);
		pose.scale(-1.0F, -1.0F, 1.0F);
		pose.translate(side * 0.3125F, -0.125F, 0.0F);
	}

	// Everybody else

	public static void extract(final Player player, final AvatarRenderState state, final float partialTicks) {
		float stroke = stroke(player, partialTicks);
		Strokes way = way(player);
		Kneel kneel = KNEELS.get(player);
		float down = kneel == null ? 0.0F : smooth(Mth.lerp(partialTicks, kneel.before, kneel.now));
		if (stroke < 0.0F || way == null) {
			state.setData(WORK, null);
			state.setData(POSTURE, down > 0.0F && kneel.last != null ? kneel.last.at(down) : null);
			if (down > 0.0F && kneel.last != null) {
				state.x += kneel.last.foot.x() * kneel.last.foot.moved() * down;
				state.z += kneel.last.foot.z() * kneel.last.foot.moved() * down;
			}

			return;
		}

		Vec3 feet = player.getPosition(partialTicks);
		BlockPos target = FireStarterItem.target(player.level(), player);
		Foot foot = Foot.of(player, feet, target);
		if (kneel != null) {
			// Sneaking lowers a player in another way.
			state.isCrouching = false;
		}

		// The body turns to the work, and the head still looks where it did.
		float turned = Mth.wrapDegrees((float) (Mth.atan2(-foot.x(), foot.z()) * Mth.RAD_TO_DEG) - state.bodyRot);
		state.bodyRot += turned;
		state.yRot = Mth.wrapDegrees(state.yRot - turned);
		state.rightHandItemState.clear();
		state.leftHandItemState.clear();
		float main = side(player);
		Posture posture = posture(way, stroke, main, foot, down, state.scale);
		// In a boat or in water they stay as they are, and only the arms work.
		float reached = kneel == null ? 0.0F : down;
		Arm right = arm(way, stroke, main, foot, posture, reached, 1.0F, state.scale);
		Arm left = arm(way, stroke, main, foot, posture, reached, -1.0F, state.scale);
		if (kneel != null) {
			kneel.last = new Last(posture(way, stroke, main, foot, 1.0F, state.scale), right, left, foot);
			state.setData(POSTURE, new Down(posture, right, left, down));
		} else {
			state.setData(POSTURE, new Down(posture, right, left, 1.0F));
		}

		state.x += foot.x() * foot.moved() * reached;
		state.z += foot.z() * foot.moved() * reached;
		state.setData(WORK, new Work(way, stroke, main, inView(player, target, partialTicks)));
	}

	/** Where the tinder is in the picture of the hands, which has its own middle and its own width. */
	private static Vector3f inView(final Player player, final @Nullable BlockPos target, final float partialTicks) {
		float pitch = player.getViewXRot(partialTicks) * Mth.DEG_TO_RAD;
		float yaw = player.getViewYRot(partialTicks) * Mth.DEG_TO_RAD;
		if (target == null) {
			return new Vector3f(0.0F, 0.0F, -AWAY);
		}

		Vec3 way = Vec3.atLowerCornerWithOffset(target, 0.5, Foot.TINDER - Foot.INTO, 0.5).subtract(player.getEyePosition(partialTicks));
		double right = -way.x * Mth.cos(yaw) - way.z * Mth.sin(yaw);
		double ahead = way.z * Mth.cos(yaw) - way.x * Mth.sin(yaw);
		double up = way.y * Mth.cos(pitch) + ahead * Mth.sin(pitch);
		double deep = Math.max(0.1, ahead * Mth.cos(pitch) - way.y * Mth.sin(pitch));
		return new Vector3f(Math.clamp((float) (right / deep) * larger, -ASKEW, ASKEW), Math.clamp((float) (up / deep) * larger, -ASKEW, ASKEW), -1.0F).mul(AWAY);
	}

	private static float smooth(final float part) {
		return part * part * (3.0F - 2.0F * part);
	}

	/** On one knee, and bent forward until the hands reach the work. With the palms the back goes down and up. */
	private static Posture posture(final Strokes way, final float stroke, final float main, final Foot foot, final float down, final float scale) {
		float high = high(foot);
		float hip = Mth.lerp(high, Joints.THIGH, LEG);
		Vector3f hands = new Vector3f(0.0F, (float) foot.at().y + switch (way) {
			case PALMS -> TOP - LOWER * high - SLIDE * Strokes.slide(stroke);
			case BOW -> 0.5F * (SPINDLE + BOW_HEIGHT);
			case STRIKE -> (float) Foot.ABOVE + 0.2F;
		}, -(float) foot.reach());
		float least = LEAST_LEAN;
		float most = Mth.lerp(high, MOST_LEAN, STANDING_LEAN);
		for (int i = 0; i < 10; i++) {
			float middle = 0.5F * (least + most);
			Vector3f to = shoulder(Posture.of(hip, middle, main, 1.0F), 0.0F, scale).sub(hands);
			// The hands are nearer to each other than the shoulders.
			if (Math.hypot(to.length(), 0.5F * HALF_SHOULDERS * PIXEL) > STRETCH * ARM * PIXEL * scale) {
				least = middle;
			} else {
				most = middle;
			}
		}

		return Posture.of(hip, most, main, down);
	}

	/** From 0 for work that is done on one knee to 1 for work that is done standing. */
	private static float high(final Foot foot) {
		return Math.clamp(((float) foot.at().y - LOW_WORK) / (HIGH_WORK - LOW_WORK), 0.0F, 1.0F);
	}

	/** The shoulder and the elbow turn so that the fingers are at the work. The elbow points down and outward, or up. */
	private static Arm arm(final Strokes way, final float stroke, final float main, final Foot foot, final Posture posture, final float down, final float side, final float scale) {
		float high = high(foot);
		boolean presses = way == Strokes.BOW && side != main;
		float up = switch (way) {
			case PALMS -> -LOWER * high;
			case BOW -> presses ? -FLAT : 0.0F;
			case STRIKE -> (float) Foot.ABOVE;
		};
		Vector3f to = hand(way, stroke, main, side, THEIRS, 0.5F * THEIRS).add(0.0F, (float) foot.at().y + up, -away(foot, down))
			.sub(shoulder(posture, side, scale)).div(PIXEL * scale);
		// The hinge of the elbow is at its back: so far from the shoulder, and the fingers so far from it.
		float above = (float) Math.hypot(Joints.UPPER_ARM, Joints.HALF);
		float below = (float) Math.hypot(ARM - Joints.UPPER_ARM, Joints.HALF);
		float length = Math.clamp(to.length(), 4.0F, ARM - 0.01F);
		float between = (float) Math.acos(Math.clamp((above * above + below * below - length * length) / (2.0F * above * below), -1.0F, 1.0F));
		float bend = Math.max(0.0F, Mth.PI - (float) Math.atan2(Joints.HALF, Joints.UPPER_ARM) - (float) Math.atan2(Joints.HALF, ARM - Joints.UPPER_ARM) - between);
		// The fingers and the back of the elbow, along an arm that hangs down. The model has right and up the other way around.
		Vector3f fingers = new Vector3f(0.0F, ARM - Joints.UPPER_ARM, -Joints.HALF).rotateX(-bend).add(0.0F, Joints.UPPER_ARM, Joints.HALF).normalize();
		Vector3f behind = new Vector3f(0.0F, -fingers.z, fingers.y);
		Vector3f there = new Vector3f(-to.x, -to.y, to.z).normalize();
		// An arm that presses down has its elbow up, and shows what is below it.
		Vector3f elbow = presses ? new Vector3f(-side, -1.0F, 0.0F) : new Vector3f(-side * Mth.lerp(high, OUTWARD, WIDE), 1.0F, 0.4F);
		elbow.sub(new Vector3f(there).mul(elbow.dot(there))).normalize();
		Matrix3f turn = new Matrix3f(new Vector3f(there).cross(elbow), there, elbow).mul(new Matrix3f(new Vector3f(1.0F, 0.0F, 0.0F), fingers, behind).transpose());
		return new Arm(new Quaternionf().setFromNormalized(turn), bend, new Vector3f(to).normalize(length * PIXEL * scale));
	}

	/** From the middle of the body to the foot of the tool. */
	private static float away(final Foot foot, final float down) {
		return (float) (foot.reach() + foot.moved() * (1.0F - down));
	}

	/** Seen from the feet: right, up and back, like the tool. */
	private static Vector3f shoulder(final Posture posture, final float side, final float scale) {
		return new Vector3f(side * HALF_SHOULDERS, LEG + BODY - posture.neck - NECK_TO_SHOULDER * Mth.cos(posture.lean), posture.ahead + NECK_TO_SHOULDER * Mth.sin(posture.lean)).mul(PIXEL * scale);
	}

	/** Where the fingers of a hand really are, seen from the foot of the tool. */
	private static Vector3f fingers(final Arm arm, final Foot foot, final Posture posture, final float down, final float side, final float scale) {
		return new Vector3f(arm.reaches).add(shoulder(posture, side, scale)).sub(0.0F, (float) foot.at().y, -away(foot, down));
	}

	public static void pose(final PlayerModel model, final AvatarRenderState state) {
		Down kneels = state.getData(POSTURE);
		if (kneels == null) {
			Joints.straighten(model);
			return;
		}

		Posture posture = kneels.posture;
		if (posture.hip < LEG || posture.lean > 0.0F) {
			float back = NECK_TO_SHOULDER * Mth.sin(posture.lean);
			float below = NECK_TO_SHOULDER * Mth.cos(posture.lean);
			model.head.y = posture.neck;
			model.head.z = posture.ahead;
			model.head.xRot = Mth.lerp(kneels.down, model.head.xRot, Math.min(model.head.xRot, Mth.lerp((posture.hip - Joints.THIGH) / (LEG - Joints.THIGH), LOOK, LOOK_AHEAD)));
			model.body.y = posture.neck;
			model.body.z = posture.ahead;
			model.body.xRot = posture.lean;
			model.rightArm.y = posture.neck + below;
			model.rightArm.z = posture.ahead + back;
			model.leftArm.y = posture.neck + below;
			model.leftArm.z = posture.ahead + back;
			boolean right = posture.main > 0.0F;
			// One knee on the ground and the other foot in front.
			leg(model.rightLeg, posture, right ? 0.0F : posture.thigh);
			leg(model.leftLeg, posture, right ? posture.thigh : 0.0F);
			Joints.knees(model, right ? posture.shin : posture.thigh, right ? posture.thigh : posture.shin);
		} else {
			Joints.straighten(model);
		}

		arm(model.rightArm, kneels.right, kneels.down);
		arm(model.leftArm, kneels.left, kneels.down);
		Joints.elbows(model, kneels.right.bend * kneels.down, kneels.left.bend * kneels.down);
	}

	private static void leg(final ModelPart leg, final Posture posture, final float forward) {
		leg.y = LEG + LEG - posture.hip;
		leg.z = 0.0F;
		leg.xRot = -forward;
		leg.yRot = 0.0F;
		leg.zRot = 0.0F;
	}

	private static void arm(final ModelPart part, final Arm arm, final float down) {
		Vector3f turned = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).slerp(arm.turn, down).getEulerAnglesZYX(new Vector3f());
		part.setRotation(turned.x, turned.y, turned.z);
	}

	private static void submit(final LevelSubmitContext context) {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		if (level == null) {
			return;
		}

		float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		CameraRenderState view = context.levelState().cameraRenderState;
		larger = view.projectionMatrix.m11() == 0.0F ? 1.0F : Math.abs(view.projectionMatrix.m11()) * (float) Math.tan(view.hudFov * Mth.DEG_TO_RAD / 2.0F);
		Vec3 camera = view.pos;
		for (Player player : level.players()) {
			float stroke = stroke(player, partialTicks);
			Strokes way = way(player);
			// Whoever looks through these eyes sees their own hands instead.
			if (stroke < 0.0F || way == null || player.getEyePosition().distanceTo(camera) < EYES) {
				continue;
			}

			Vec3 feet = player.getPosition(partialTicks);
			Foot foot = Foot.of(player, feet, FireStarterItem.target(level, player));
			Kneel kneel = KNEELS.get(player);
			float main = side(player);
			float down = kneel == null ? 0.0F : smooth(Mth.lerp(partialTicks, kneel.before, kneel.now));
			float scale = player.getScale();
			Posture posture = posture(way, stroke, main, foot, down, scale);
			Vector3f flint = fingers(arm(way, stroke, main, foot, posture, down, main, scale), foot, posture, down, main, scale);
			Vector3f pyrite = fingers(arm(way, stroke, main, foot, posture, down, -main, scale), foot, posture, down, -main, scale);
			List<Bar> bars = tool(way, stroke, main, flint.add(OUT), pyrite.add(OUT), STONES);
			if (foot.board() && way != Strokes.STRIKE) {
				board(bars);
			}

			Vec3 at = feet.add(foot.at()).subtract(camera);
			PoseStack pose = context.poseStack();
			pose.pushPose();
			pose.translate(at.x, at.y, at.z);
			pose.rotateDegrees(Axis.YP, (float) Mth.atan2(-foot.x(), -foot.z()) * Mth.RAD_TO_DEG);
			submit(pose, context.submitNodeCollector(), bars, LightCoordsUtil.getLightCoords(level, player.blockPosition().above()));
			pose.popPose();
		}
	}

	// Drawing

	private static void submit(final PoseStack poses, final SubmitNodeCollector nodes, final List<Bar> bars, final int light) {
		nodes.submitCustomGeometry(poses, RenderTypes.entityTranslucent(PARTS), (pose, vertices) -> bars.forEach(bar -> draw(pose, vertices, bar, light)));
	}

	private static void draw(final PoseStack.Pose pose, final VertexConsumer vertices, final Bar bar, final int light) {
		Vector3f along = new Vector3f(bar.to).sub(bar.from);
		float length = along.length();
		along.div(length);
		Vector3f right = new Vector3f(along).cross(Math.abs(along.y) > 0.9F ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
		Vector3f front = new Vector3f(along).cross(right);
		Vector3f[] out = new Vector3f[4];
		for (int i = 0; i < 4; i++) {
			float angle = bar.turn + (i + 0.5F) * Mth.HALF_PI;
			out[i] = new Vector3f(right).mul(Mth.cos(angle)).add(new Vector3f(front).mul(Mth.sin(angle))).mul(Mth.SQRT_OF_TWO);
		}

		float high = Math.min(1.0F, FINE * length);
		for (int i = 0; i < 4; i++) {
			Vector3f a = out[i];
			Vector3f b = out[(i + 1) % 4];
			Vector3f way = new Vector3f(a).add(b).normalize();
			// Two pixels of the picture for each side.
			float u = i / 4.0F;
			corner(pose, vertices, bar, bar.from, a, bar.thick, u, high, way, light);
			corner(pose, vertices, bar, bar.from, b, bar.thick, u + 0.25F, high, way, light);
			corner(pose, vertices, bar, bar.to, b, bar.thin, u + 0.25F, 0.0F, way, light);
			corner(pose, vertices, bar, bar.to, a, bar.thin, u, 0.0F, way, light);
		}

		Vector3f back = new Vector3f(along).mul(-1.0F);
		for (int i = 0; i < 4; i++) {
			corner(pose, vertices, bar, bar.to, out[i], bar.thin, i == 1 || i == 2 ? 0.25F : 0.0F, i > 1 ? 0.25F : 0.0F, along, light);
		}

		for (int i = 0; i < 4; i++) {
			corner(pose, vertices, bar, bar.from, out[3 - i], bar.thick, i == 1 || i == 2 ? 0.25F : 0.0F, i > 1 ? 0.25F : 0.0F, back, light);
		}
	}

	private static void corner(final PoseStack.Pose pose, final VertexConsumer vertices, final Bar bar, final Vector3f end, final Vector3f out, final float thick,
		final float u, final float v, final Vector3f way, final int light) {
		vertices.addVertex(pose, end.x + out.x * thick, end.y + out.y * thick, end.z + out.z * thick)
			.setColor(1.0F, 1.0F, 1.0F, 1.0F)
			.setUv((bar.kind + u) / KINDS, v)
			.setOverlay(OverlayTexture.NO_OVERLAY)
			.setLight(light)
			.setNormal(pose, way.x, way.y, way.z);
	}

	/**
	 * A part of a tool with four sides.
	 *
	 * @param thick from its middle to a side, where it begins
	 * @param thin  the same at its end
	 * @param turn  around its own length
	 * @param kind  what it is made of
	 */
	private record Bar(Vector3f from, Vector3f to, float thick, float thin, float turn, int kind) {
	}

	/**
	 * @param turn    of the shoulder
	 * @param bend    of the elbow
	 * @param reaches from the shoulder to the fingers
	 */
	private record Arm(Quaternionf turn, float bend, Vector3f reaches) {
	}

	/**
	 * A body on its way down, in pixels of the model. The soles stay on the ground all the way.
	 *
	 * @param hip   its height
	 * @param neck  how far it went down
	 * @param ahead where the neck is, before the hips if negative
	 * @param main  the side whose knee goes to the ground
	 * @param thigh how far the other one goes forward, with its shin upright
	 * @param shin  how far the shin of the kneeling leg lies back, with its thigh upright
	 */
	private record Posture(float hip, float neck, float ahead, float lean, float main, float thigh, float shin) {
		private static Posture of(final float hip, final float lean, final float main, final float down) {
			float high = Mth.lerp(down, LEG, hip);
			float bent = lean * down;
			float above = Math.clamp(high - SHIN, 0.0F, Joints.THIGH);
			// The shin hangs at the front edge of the knee.
			float edge = (float) Math.atan2(Joints.HALF, Joints.THIGH);
			float thigh = Math.max(0.0F, (float) Math.acos(above / Math.hypot(Joints.THIGH, Joints.HALF)) - edge);
			return new Posture(high, LEG + BODY - high - BODY * Mth.cos(bent), -BODY * Mth.sin(bent), bent, main, thigh, (float) Math.acos(Math.min(1.0F, above / SHIN)));
		}
	}

	/** @param down how far the arms are on their way to the work, from 0 to 1 */
	private record Down(Posture posture, Arm right, Arm left, float down) {
	}

	/** How somebody knelt when the work ended, for the way up. */
	private record Last(Posture posture, Arm right, Arm left, Foot foot) {
		private Down at(final float down) {
			return new Down(Posture.of(this.posture.hip, this.posture.lean, this.posture.main, down), this.right, this.left, down);
		}
	}

	/** Down on the knees, from 0 to 1. */
	private static final class Kneel {
		private final float before;
		private final float now;
		private @Nullable Last last;

		private Kneel(final float before, final float now) {
			this.before = before;
			this.now = now;
		}
	}

	/** @param foot of the tool in your own view */
	private record Work(Strokes way, float stroke, float main, Vector3f foot) {
	}
}
