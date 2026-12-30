package dev.trashpanda.fromashes.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.trashpanda.fromashes.client.FireClient;
import dev.trashpanda.fromashes.client.HaulingClient;
import dev.trashpanda.fromashes.client.KnappingScreen;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {
	@Shadow
	private void submitPlayerHand(final PoseStack pose, final SubmitNodeCollector nodes, final int light, final HumanoidArm arm, final PlayerRenderState player) {
		throw new AssertionError();
	}

	/** Both hands are on the load or make fire, or are shown close by on the shard. */
	@Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void fromAshes$reachOut(final float partialTicks, final PoseStack pose, final SubmitNodeCollector nodes, final PlayerRenderState player,
		final FirstPersonHandsAndItemsRenderState state, final CallbackInfo info) {
		if (KnappingScreen.isOpen()) {
			info.cancel();
			return;
		}

		AvatarRenderState avatar = player.avatarRenderState;
		boolean makesFire = avatar != null && FireClient.works(avatar);
		if (avatar == null || !makesFire && !HaulingClient.reaches(avatar)) {
			return;
		}

		info.cancel();
		if (makesFire) {
			FireClient.submitTool(pose, nodes, avatar);
		}

		if (!avatar.isInvisible) {
			for (HumanoidArm arm : HumanoidArm.values()) {
				pose.pushPose();
				float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
				if (makesFire) {
					FireClient.reach(pose, avatar, side);
				} else {
					HaulingClient.reach(pose, avatar, side);
				}

				this.submitPlayerHand(pose, nodes, avatar.lightCoords, arm, player);
				pose.popPose();
			}
		}
	}
}
