package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.wildlife.Antlers;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Moves any of our animals, on four legs or on two. Which parts there are is up to the shape; this knows them by their names. On top of the poses
 * from the shape it adds what never stops: legs that walk, gallop or hop, wings that beat, a head that looks at things, ears and a tail that twitch.
 */
final class WildAnimalModel extends EntityModel<WildAnimalRenderer.State> {
	/** As vanilla: half a turn of this per block or so. */
	private static final float STRIDE = 0.6662F;
	private static final float WALK_SWING = 1.0F;
	private static final float GALLOP_SWING = 1.15F;
	/** From here on, of 1, it no longer walks but gallops. */
	private static final float GALLOPS = 0.6F;
	private static final float SHIN_FOLDS = 0.9F;
	private static final float BUD_SIZE = 0.5F;
	private static final float HOP = 2.4F;
	private static final float WADDLE = 0.09F;
	/** From here on, of 1, the wings are open. */
	private static final float OPENS = 0.3F;
	private static final float WINGBEAT = 0.95F;
	private static final float BEAT = 0.85F;
	private static final float TIP_BEAT = 0.55F;

	private final AnimalShape shape;
	private final Map<String, ModelPart> parts = new HashMap<>();

	WildAnimalModel(final ModelPart root, final AnimalShape shape) {
		super(root);
		this.shape = shape;
		this.collect(root, shape.parts());
	}

	private void collect(final ModelPart in, final @Nullable Map<String, AnimalShape.Part> names) {
		if (names != null) {
			names.forEach((name, part) -> {
				this.parts.put(name, in.getChild(name));
				this.collect(in.getChild(name), part.parts());
			});
		}
	}

	AnimalShape shape() {
		return this.shape;
	}

	@Override
	public void setupAnim(final WildAnimalRenderer.State state) {
		super.setupAnim(state);
		state.poses.forEach((name, weight) -> this.take(name, weight));
		this.take("dead", state.fallen);
		ModelPart skull = this.parts.get("head");
		skull.xScale = this.shape.headSize();
		skull.yScale = this.shape.headSize();
		skull.zScale = this.shape.headSize();
		if (state.fallen <= 0.0F) {
			this.move(state);
		}

		this.dress(state);
	}

	private void take(final String pose, final float weight) {
		Map<String, float[]> turns = this.shape.poses().get(pose);
		if (turns == null || weight < 0.001F) {
			return;
		}

		turns.forEach((name, turn) -> {
			ModelPart part = this.parts.get(name);
			part.xRot += turn[0] * Mth.DEG_TO_RAD * weight;
			part.yRot += turn[1] * Mth.DEG_TO_RAD * weight;
			part.zRot += turn[2] * Mth.DEG_TO_RAD * weight;
			if (turn.length > 3) {
				part.x += turn[3] * weight;
				part.y += turn[4] * weight;
				part.z += turn[5] * weight;
			}
		});
	}

	private void move(final WildAnimalRenderer.State state) {
		float at = state.walkAnimationPos * STRIDE;
		// Neither in the air nor on a trunk do the legs walk.
		float flying = state.pose("fly");
		float speed = Math.min(1.0F, state.walkAnimationSpeed) * (1.0F - flying) * (1.0F - state.pose("climb"));
		float gallop = Math.clamp((speed - GALLOPS) / (0.95F - GALLOPS), 0.0F, 1.0F);
		gallop = gallop * gallop * (3.0F - 2.0F * gallop);
		if (this.shape.hops()) {
			gallop = 1.0F;
			this.root().y -= HOP * Math.min(1.0F, 2.0F * speed) * Math.abs(Mth.sin(0.5F * at));
		}

		// Walking, the legs across from each other go together. Galloping, both front legs do, and then both hind legs.
		this.leg("left_front", at, at, gallop, speed);
		this.leg("right_front", at + Mth.PI, at + 0.5F, gallop, speed);
		this.leg("left_hind", at + Mth.PI, at + 2.6F, gallop, speed);
		this.leg("right_hind", at, at + 2.1F, gallop, speed);

		this.leg("left", at, at, 0.0F, speed);
		this.leg("right", at + Mth.PI, at + Mth.PI, 0.0F, speed);

		ModelPart body = this.parts.get("body");
		if (this.parts.containsKey("left_leg")) {
			body.zRot += WADDLE * Mth.sin(at) * speed;
			this.beat(state, flying, body);
		}

		float rock = Mth.sin(at + 0.4F) * gallop * speed;
		body.xRot += 0.09F * rock;
		body.y -= Math.abs(Mth.cos(at)) * 1.2F * gallop * Math.min(1.0F, 3.0F * speed);

		// Busy with the ground or not, it only looks around with its head up.
		float free = 1.0F - state.pose("graze") - 0.5F * state.pose("charge") - flying;
		free = Math.max(0.0F, free);
		ModelPart neck = this.parts.get("neck");
		ModelPart head = this.parts.get("head");
		float yaw = state.yRot * Mth.DEG_TO_RAD * free;
		float pitch = state.xRot * Mth.DEG_TO_RAD * free;
		if (neck != null) {
			neck.yRot += 0.45F * yaw;
			neck.xRot += 0.35F * pitch - 0.07F * rock;
			head.yRot += 0.55F * yaw;
			head.xRot += 0.65F * pitch - 0.05F * rock;
		} else {
			head.yRot += 0.8F * yaw;
			head.xRot += 0.8F * pitch - 0.08F * rock;
		}

		// Nibbling.
		head.xRot += 0.06F * state.pose("graze") * Mth.sin(state.ageInTicks * 0.45F) * Math.max(0.0F, Mth.sin(state.ageInTicks * 0.06F));

		this.turn("left_ear", 0.0F, -0.5F * twitch(state.ageInTicks, 97.0F));
		this.turn("right_ear", 0.0F, 0.5F * twitch(state.ageInTicks, 131.0F));
		this.turn("tail", 0.35F * gallop, 0.6F * twitch(state.ageInTicks, 73.0F));
	}

	private void leg(final String name, final float walking, final float galloping, final float gallop, final float speed) {
		ModelPart leg = this.parts.get(name + "_leg");
		if (leg == null) {
			return;
		}

		float swing = Mth.lerp(gallop, Mth.cos(walking) * WALK_SWING, Mth.cos(galloping) * GALLOP_SWING) * speed;
		leg.xRot += swing;
		ModelPart shin = this.parts.get(name + "_shin");
		if (shin != null) {
			// Lifted on its way to the front.
			float lift = Mth.lerp(gallop, Math.max(0.0F, Mth.sin(walking)), Math.max(0.0F, Mth.sin(galloping)));
			shin.xRot += lift * SHIN_FOLDS * speed;
		}
	}

	/** Wings up and down, with the tips behind them, and now and then a moment of gliding. */
	private void beat(final WildAnimalRenderer.State state, final float flying, final ModelPart body) {
		if (flying < OPENS || !this.parts.containsKey("left_flight")) {
			return;
		}

		float time = (state.ageInTicks + 13 * state.look) * WINGBEAT * this.shape.flap();
		float glides = Math.clamp(3.0F * Mth.sin(state.ageInTicks * 0.05F + state.look) - 1.6F, 0.0F, 1.0F);
		float beat = BEAT * (1.0F - glides);
		float up = Mth.sin(time) * beat + 0.12F;
		float tip = Mth.sin(time - 1.1F) * TIP_BEAT * (1.0F - glides);
		this.parts.get("left_flight").zRot -= up;
		this.parts.get("right_flight").zRot += up;
		this.parts.get("left_flight_tip").zRot -= tip;
		this.parts.get("right_flight_tip").zRot += tip;
		body.y += 0.7F * Mth.sin(time) * (1.0F - glides);
	}

	private void turn(final String name, final float pitch, final float yaw) {
		ModelPart part = this.parts.get(name);
		if (part != null) {
			part.xRot += pitch;
			part.yRot += yaw;
		}
	}

	/** Still most of the time, and a quick flick now and then. */
	private static float twitch(final float age, final float every) {
		float at = age % every;
		return at < 8.0F ? Mth.sin(at / 8.0F * Mth.TWO_PI) : 0.0F;
	}

	private void dress(final WildAnimalRenderer.State state) {
		boolean flies = state.pose("fly") >= OPENS && state.fallen <= 0.0F;
		for (String side : new String[] {"left", "right"}) {
			this.show(side + "_flight", flies);
			this.show(side + "_wing", !flies || !this.parts.containsKey("left_flight"));
		}

		this.show("mane", state.male);
		boolean velvet = state.antlers == Antlers.BUD || state.antlers == Antlers.VELVET;
		this.show("left_antler", state.antlers == Antlers.HARD || state.antlers == Antlers.ONE);
		this.show("right_antler", state.antlers == Antlers.HARD);
		for (String side : new String[] {"left_velvet", "right_velvet"}) {
			this.show(side, velvet);
			ModelPart antler = this.parts.get(side);
			if (antler != null && state.antlers == Antlers.BUD) {
				antler.xScale = BUD_SIZE;
				antler.yScale = BUD_SIZE;
				antler.zScale = BUD_SIZE;
			}
		}
	}

	private void show(final String name, final boolean visible) {
		ModelPart part = this.parts.get(name);
		if (part != null) {
			part.visible = visible;
		}
	}
}
