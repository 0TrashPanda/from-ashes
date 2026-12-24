package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.trashpanda.fromashes.baskets.FishTrapBlock;
import dev.trashpanda.fromashes.baskets.FishTrapBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Hangs the food under the sticks of a trap, two and two. */
public final class FishTrapRenderer implements BlockEntityRenderer<FishTrapBlockEntity, FishTrapRenderer.State> {
	private static final float SIZE = 0.45F;
	private final ItemModelResolver items;

	public FishTrapRenderer(final BlockEntityRendererProvider.Context context) {
		this.items = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(final FishTrapBlockEntity trap, final State state, final float partialTicks, final Vec3 camera, final ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(trap, state, partialTicks, camera, breaking);
		state.turn = -trap.getBlockState().getValue(FishTrapBlock.FACING).toYRot();
		state.items.clear();
		for (int place = 0; place < FishTrapBlockEntity.ROOM; place++) {
			ItemStackRenderState item = new ItemStackRenderState();
			this.items.updateForTopItem(item, trap.fish(place), ItemDisplayContext.FIXED, trap.getLevel(), null, place);
			state.items.add(item);
		}
	}

	@Override
	public void submit(final State state, final PoseStack poses, final SubmitNodeCollector collector, final CameraRenderState camera) {
		for (int place = 0; place < state.items.size(); place++) {
			ItemStackRenderState item = state.items.get(place);
			if (item.isEmpty()) {
				continue;
			}

			poses.pushPose();
			poses.translate(0.5F, 0.3F, 0.5F);
			poses.rotateDegrees(Axis.YP, state.turn);
			poses.translate(-0.12F + 0.12F * place, 0.03F * place, 0.15F - 0.12F * place);
			poses.rotateDegrees(Axis.YP, 90.0F);
			poses.rotateDegrees(Axis.ZP, 45.0F);
			poses.scale(SIZE, SIZE, SIZE);
			item.submit(poses, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			poses.popPose();
		}
	}

	public static final class State extends BlockEntityRenderState {
		private final List<ItemStackRenderState> items = new ArrayList<>();
		private float turn;
	}
}
