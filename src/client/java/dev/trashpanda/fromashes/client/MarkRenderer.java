package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.trashpanda.fromashes.shadows.ShadowMarkBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws the loose rock of a mark, half as big, on the exact spot where it was laid. */
public final class MarkRenderer implements BlockEntityRenderer<ShadowMarkBlockEntity, MarkRenderer.State> {
	private static final float SIZE = 0.5F;
	/** The middle of the rock in its own model. */
	private static final float MIDDLE_X = 5.5F / 16.0F;
	private static final float MIDDLE_Z = 6.0F / 16.0F;

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(final ShadowMarkBlockEntity mark, final State state, final float partialTicks, final Vec3 camera, final ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(mark, state, partialTicks, camera, breaking);
		state.rock = null;
		if (!(mark.getLevel() instanceof ClientLevel level) || !(mark.rock().getItem() instanceof BlockItem item)) {
			return;
		}

		MovingBlockRenderState rock = new MovingBlockRenderState();
		rock.randomSeedPos = mark.getBlockPos();
		rock.blockPos = mark.getBlockPos();
		rock.blockState = item.getBlock().defaultBlockState();
		rock.biome = level.getBiome(mark.getBlockPos());
		rock.cardinalLighting = level.cardinalLighting();
		rock.lightEngine = level.getLightEngine();
		state.rock = rock;
		state.x = (mark.x() + 0.5F) / 16.0F;
		state.z = (mark.z() + 0.5F) / 16.0F;
	}

	@Override
	public void submit(final State state, final PoseStack poses, final SubmitNodeCollector collector, final CameraRenderState camera) {
		if (state.rock == null) {
			return;
		}

		poses.pushPose();
		poses.translate(state.x - SIZE * MIDDLE_X, 0.0F, state.z - SIZE * MIDDLE_Z);
		poses.scale(SIZE, SIZE, SIZE);
		collector.submitMovingBlock(poses, state.rock, 0);
		poses.popPose();
	}

	public static final class State extends BlockEntityRenderState {
		private @Nullable MovingBlockRenderState rock;
		private float x;
		private float z;
	}
}
