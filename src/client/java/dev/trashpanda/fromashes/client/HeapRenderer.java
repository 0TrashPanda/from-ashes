package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.trashpanda.fromashes.kiln.KilnBlock;
import dev.trashpanda.fromashes.kiln.KilnBlockEntity;
import dev.trashpanda.fromashes.kiln.Kilns;
import dev.trashpanda.fromashes.refining.CrushingStoneBlockEntity;
import dev.trashpanda.fromashes.refining.SluiceBlock;
import dev.trashpanda.fromashes.refining.SluiceBlockEntity;
import dev.trashpanda.fromashes.core.WorkBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Shows what lies on a crushing stone, in a sluice or in a kiln: the more there is, the more of it you see. */
public final class HeapRenderer<T extends WorkBlockEntity> implements BlockEntityRenderer<T, HeapRenderer.State> {
	private static final float SLOPE = 22.5F;
	private final ItemModelResolver items;

	public HeapRenderer(final BlockEntityRendererProvider.Context context) {
		this.items = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(final T work, final State state, final float partialTicks, final Vec3 camera, final ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(work, state, partialTicks, camera, breaking);
		state.lying.clear();
		state.turn = 0.0F;
		state.floor = 0.262F;
		state.sluice = work instanceof SluiceBlockEntity;
		if (state.sluice) {
			state.turn = 180.0F - work.getBlockState().getValue(SluiceBlock.FACING).toYRot();
			this.row(work, state, SluiceBlockEntity.CRUSHED, 0.27F, 4);
			this.row(work, state, SluiceBlockEntity.CLEAN, -0.04F, 3);
			this.row(work, state, SluiceBlockEntity.GRIT, -0.28F, 3);
		} else if (work instanceof KilnBlockEntity) {
			this.grate(work, state);
		} else {
			this.pile(work, state);
		}
	}

	/** Side by side behind one of the bars. */
	private void row(final T work, final State state, final int heap, final float z, final int most) {
		ItemStack stack = work.heap(heap);
		int shown = Math.min(most, (stack.getCount() + 7) / 8);
		for (int i = 0; i < shown; i++) {
			this.lay(work, state, stack, (i - (shown - 1) / 2.0F) * 0.18F, 0.012F * i, z, 40.0F * i + 20.0F * heap, 0.3F);
		}
	}

	/** Four places on the grate of a kiln. Pots stand, and what melts lies. Over the fire all of it glows. */
	private void grate(final T work, final State state) {
		state.floor = 0.738F;
		if (work.getBlockState().getValue(KilnBlock.LIT)) {
			state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
		}

		for (int place = 0; place < KilnBlockEntity.PLACES; place++) {
			this.lay(work, state, work.heap(place), place % 2 == 0 ? -0.145F : 0.145F, 0.003F * place, place < 2 ? -0.145F : 0.145F, 90.0F * place, 0.32F);
		}
	}

	/** Whole chunks around the edge of the hollow, and crushed ones in the middle. */
	private void pile(final T work, final State state) {
		ItemStack crushed = work.heap(CrushingStoneBlockEntity.CRUSHED);
		int heaps = Math.min(5, (crushed.getCount() + 3) / 4);
		for (int i = 0; i < heaps; i++) {
			double angle = i * 2.4;
			float out = i == 0 ? 0.0F : 0.13F;
			this.lay(work, state, crushed, out * (float) Math.cos(angle), 0.02F * i, out * (float) Math.sin(angle), 73.0F * i, 0.36F);
		}

		ItemStack whole = work.heap(CrushingStoneBlockEntity.WHOLE);
		int chunks = Math.min(8, whole.getCount());
		for (int i = 0; i < chunks; i++) {
			double angle = i * Math.PI / 2.0 + (i < 4 ? 0.6 : 1.3);
			float out = i < 4 ? 0.2F : 0.12F;
			float height = (heaps > 0 ? 0.07F : 0.0F) + (i < 4 ? 0.0F : 0.05F) + 0.004F * i;
			this.lay(work, state, whole, out * (float) Math.cos(angle), height, out * (float) Math.sin(angle), 97.0F * i, 0.34F);
		}
	}

	private void lay(final T work, final State state, final ItemStack stack, final float x, final float y, final float z, final float turn, final float size) {
		ItemStackRenderState item = new ItemStackRenderState();
		this.items.updateForTopItem(item, stack, ItemDisplayContext.FIXED, work.getLevel(), null, state.lying.size());
		state.lying.add(new Lying(item, x, y, z, turn, size, Kilns.stands(stack)));
	}

	@Override
	public void submit(final State state, final PoseStack poses, final SubmitNodeCollector collector, final CameraRenderState camera) {
		for (Lying lying : state.lying) {
			poses.pushPose();
			if (state.sluice) {
				poses.translate(0.5F, 6.5F / 16.0F, 0.5F);
				poses.rotateDegrees(Axis.YP, state.turn);
				poses.rotateDegrees(Axis.XP, -SLOPE);
				poses.translate(lying.x, 0.055F + lying.y, lying.z);
			} else {
				poses.translate(0.5F + lying.x, state.floor + lying.y, 0.5F + lying.z);
			}

			poses.rotateDegrees(Axis.YP, lying.turn);
			if (lying.stands) {
				// Blocks are drawn half size here, around their middle.
				poses.translate(0.0F, lying.size / 2.0F, 0.0F);
				poses.scale(2.0F * lying.size, 2.0F * lying.size, 2.0F * lying.size);
			} else {
				poses.rotateDegrees(Axis.XP, 90.0F);
				poses.scale(lying.size, lying.size, lying.size);
			}

			lying.item.submit(poses, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			poses.popPose();
		}
	}

	private record Lying(ItemStackRenderState item, float x, float y, float z, float turn, float size, boolean stands) {
	}

	public static final class State extends BlockEntityRenderState {
		private final List<Lying> lying = new ArrayList<>();
		private boolean sluice;
		private float turn;
		private float floor;
	}
}
