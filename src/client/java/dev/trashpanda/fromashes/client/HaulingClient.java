package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.hauling.Hauled;
import dev.trashpanda.fromashes.hauling.Hauling;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Holding use on a load takes hold of it, a short click does what it always did. While you hold it, the load leads: you walk where it lets
 * you, and only the server decides how it moves.
 */
public final class HaulingClient {
	/** Ticks after which a click is a grip. */
	private static final int CLICK = 5;
	/** Ticks to wait for the server before giving up. */
	private static final int PATIENCE = 60;
	private static final double WALK = 0.25;
	private static final double LETS_GO = 3.5;
	private static final RenderStateDataKey<Reach> REACH = RenderStateDataKey.create(() -> Ashes.id("reach").toString());

	private enum State {
		FREE, PRESSED, ASKED, HOLDING, SPENT
	}

	private static State state = State.FREE;
	private static @Nullable EntityHitResult pressed;
	private static int ticks;
	private static @Nullable Vec3 toward;

	private HaulingClient() {
	}

	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(HaulingClient::tick);
	}

	/** Whether the use button is taken: by a grip, or by a press that may become one. */
	public static boolean use(final Minecraft client) {
		if (state != State.FREE) {
			return true;
		}

		if (client.player == null || client.player.isSecondaryUseActive() || client.player.isHandsBusy()
			|| !(client.hitResult instanceof EntityHitResult hit) || !Hauling.canHold(client.player, hit.getEntity())) {
			return false;
		}

		state = State.PRESSED;
		pressed = hit;
		ticks = 0;
		return true;
	}

	public static boolean isBusy() {
		return state == State.ASKED || state == State.HOLDING;
	}

	private static void tick(final Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.gameMode == null) {
			free();
			return;
		}

		boolean down = client.options.keyUse.isDown() && client.gui.screen() == null;
		ticks++;
		switch (state) {
			case PRESSED -> {
				if (!down) {
					EntityHitResult hit = pressed;
					free();
					if (client.gui.screen() == null && hit != null && player.isWithinEntityInteractionRange(hit.getEntity(), 0.0)) {
						client.gameMode.interact(player, hit.getEntity(), hit, InteractionHand.MAIN_HAND);
					}
				} else if (pressed == null || !Hauling.canHold(player, pressed.getEntity())) {
					state = State.SPENT;
				} else if (ticks > CLICK) {
					ClientPlayNetworking.send(new Hauling.Hands(pressed.getEntity().getId()));
					state = State.ASKED;
					ticks = 0;
				}
			}
			case ASKED, HOLDING -> {
				boolean holds = Hauling.heldBy(player) != null;
				if (!down) {
					ClientPlayNetworking.send(new Hauling.Hands(Hauling.Hands.NOTHING));
					free();
				} else if (holds) {
					state = State.HOLDING;
				} else if (state == State.HOLDING || ticks > PATIENCE) {
					// It is gone, or the server says no. Press again to try again.
					state = State.SPENT;
				}
			}
			case SPENT -> {
				if (!down) {
					free();
				}
			}
			case FREE -> {
			}
		}
	}

	private static void free() {
		state = State.FREE;
		pressed = null;
		toward = null;
	}

	/** Walks along with the load instead of by the keys. */
	public static boolean follow(final LocalPlayer player) {
		Hauled.Stand stand = state == State.HOLDING ? Hauling.stand(player) : null;
		if (stand == null || player.getAbilities().flying || stand.feet().distanceTo(player.position()) > LETS_GO) {
			toward = null;
			return false;
		}

		Entity load = Hauling.heldBy(player);
		Vec3 moved = load.position().subtract(load.xo, load.yo, load.zo).multiply(1.0, 0.0, 1.0);
		Vec3 way = stand.feet().subtract(player.position());
		// Half of the way each tick takes the jolts of the connection out. The load goes on meanwhile, so look a step ahead.
		Vec3 flat = way.multiply(1.0, 0.0, 1.0).add(moved).scale(0.5);
		double fastest = Math.max(WALK, moved.length() + 0.1);
		if (flat.length() > fastest) {
			flat = flat.normalize().scale(fastest);
		}

		double rise = stand.climbs() ? Math.clamp(way.y, -0.4, 0.4) : player.getDeltaMovement().y * 0.98 - player.getGravity();
		player.setDeltaMovement(flat.x, rise, flat.z);
		player.move(MoverType.SELF, player.getDeltaMovement());
		if (stand.climbs()) {
			// Touches the ground where it is flat. In the same move the feet would catch on the edge at the top of a slope.
			player.move(MoverType.SELF, new Vec3(0.0, -0.02, 0.0));
		}

		turn(player, stand.toward());
		return true;
	}

	/** Around a corner you turn with the load, as in a boat, so that forward stays forward. */
	private static void turn(final LocalPlayer player, final Vec3 now) {
		if (toward != null) {
			player.setYRot(player.getYRot() + Mth.wrapDegrees(yaw(now) - yaw(toward)));
		}

		toward = now;
	}

	private static float yaw(final Vec3 way) {
		return (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG);
	}

	// Arms

	public static void extract(final Player player, final AvatarRenderState state, final float partialTicks) {
		if (!(Hauling.heldBy(player) instanceof Hauled load) || player.isLocalPlayer() && !isBusy()) {
			state.setData(REACH, null);
			return;
		}

		Entity entity = (Entity) load;
		Vec3 behind = entity.getPosition(partialTicks).subtract(entity.position());
		Vec3 feet = player.getPosition(partialTicks);
		Vec3 way = load.grip(feet).add(behind).subtract(feet);
		float turned = Mth.wrapDegrees(yaw(way) - state.bodyRot);
		double height = 1.35 * state.scale - way.y;
		// From an arm that hangs down. Hands do not go through the wood, so they never point lower than this.
		float raised = (float) Mth.atan2(way.horizontalDistance(), height);
		state.setData(REACH, new Reach(Math.clamp(raised, 0.6F, 1.9F), turned));
	}

	public static void pose(final PlayerModel model, final AvatarRenderState state) {
		Reach reach = state.getData(REACH);
		if (reach != null) {
			model.rightArm.xRot = -reach.raised();
			model.leftArm.xRot = -reach.raised();
			float turned = Math.clamp(reach.turned(), -75.0F, 75.0F) * Mth.DEG_TO_RAD;
			model.rightArm.yRot = turned - 0.08F;
			model.leftArm.yRot = turned + 0.08F;
			model.rightArm.zRot = 0.0F;
			model.leftArm.zRot = 0.0F;
		}
	}

	public static boolean reaches(final AvatarRenderState state) {
		return state.getData(REACH) != null;
	}

	/** Puts an arm of the first person view on the load. Always in sight, also for somebody who looks ahead or aside. */
	public static void reach(final PoseStack pose, final AvatarRenderState state, final float side) {
		Reach reach = state.getData(REACH);
		float aside = reach == null ? 0.0F : Mth.wrapDegrees(reach.turned() - state.yRot);
		pose.rotateDegrees(Axis.YP, -Math.clamp(aside, -40.0F, 40.0F));
		pose.translate(side * 0.4F, -0.33F, -0.45F);
		pose.rotateDegrees(Axis.XP, Math.clamp(82.0F + 0.35F * (state.xRot - 25.0F), 72.0F, 95.0F));
		pose.rotateDegrees(Axis.ZP, side * -8.0F);
		pose.scale(-1.0F, -1.0F, 1.0F);
		pose.translate(side * 0.3125F, -0.125F, 0.0F);
	}

	/**
	 * @param raised how far the arms are lifted from hanging down
	 * @param turned how far they point aside, seen from the body, in degrees
	 */
	private record Reach(float raised, float turned) {
	}
}
