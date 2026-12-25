package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.quarry.FireSetting;
import dev.trashpanda.fromashes.quarry.HotRock;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.CampfireRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Soot on the rock around a fire, and a glow in its cracks once it is hot. Both fade out with the distance, so no block shows as a block. */
public final class HotRockRenderer {
	private static final Identifier SOOT = Ashes.id("textures/effect/soot.png");
	private static final Identifier EMBERS = Ashes.id("textures/effect/embers.png");
	private static final RenderStateDataKey<Look> LOOK = RenderStateDataKey.create(() -> "from-ashes hot rock");
	/** Kept for a moment, because looking for the rock takes longer than drawing it. */
	private static final Map<CampfireBlockEntity, Found> FOUND = new WeakHashMap<>();
	private static final int KEEP = 10;

	/** The pictures cover this many blocks. */
	private static final int BLOCKS = 4;
	/** A face is drawn in this many parts each way, so that it fades round. */
	private static final int PARTS = 2;
	/** The heat looks round, while it really goes from block to block. */
	private static final int REACH = HotRock.REACH + 1;
	private static final float FULL = 1.2F;
	private static final float GONE = 3.2F;
	private static final float SOOT_LIFT = 0.004F;
	private static final float EMBERS_LIFT = 0.007F;

	private HotRockRenderer() {
	}

	public static void extract(final CampfireBlockEntity campfire, final CampfireRenderState state) {
		Level level = campfire.getLevel();
		int stage = FireSetting.stage(campfire);
		if (level == null || stage == 0) {
			state.setData(LOOK, null);
			return;
		}

		long now = level.getGameTime();
		Found found = FOUND.get(campfire);
		if (found == null || Math.abs(now - found.time) >= KEEP) {
			found = new Found(now, faces(level, campfire.getBlockPos()));
			FOUND.put(campfire, found);
		}

		state.setData(LOOK, new Look(stage, 0.85F + 0.15F * Mth.sin(now * 0.07F), found.faces));
	}

	private static List<Face> faces(final Level level, final BlockPos fire) {
		List<Face> faces = new ArrayList<>();
		for (BlockPos pos : HotRock.around(level, fire, REACH).rocks()) {
			for (Direction way : Direction.values()) {
				BlockPos next = pos.relative(way);
				if (!level.getBlockState(next).isSolidRender()) {
					faces.add(new Face(pos.subtract(fire), pos, way, LightCoordsUtil.getLightCoords(level, next)));
				}
			}
		}

		return faces;
	}

	public static void submit(final CampfireRenderState state, final PoseStack poses, final SubmitNodeCollector collector) {
		Look look = state.getData(LOOK);
		if (look == null) {
			return;
		}

		float soot = 0.45F + 0.18F * look.stage;
		collector.submitCustomGeometry(poses, RenderTypes.entityTranslucent(SOOT), (pose, vertices) ->
			look.faces.forEach(face -> draw(pose, vertices, face, SOOT_LIFT, soot, face.light)));
		if (look.stage > 1) {
			float glow = look.pulse * (look.stage == FireSetting.GLOWS ? 1.0F : 0.4F);
			collector.submitCustomGeometry(poses, RenderTypes.entityTranslucentEmissive(EMBERS), (pose, vertices) ->
				look.faces.forEach(face -> draw(pose, vertices, face, EMBERS_LIFT, glow, LightCoordsUtil.FULL_BRIGHT)));
		}
	}

	private static void draw(final PoseStack.Pose pose, final VertexConsumer vertices, final Face face, final float lift, final float alpha, final int light) {
		for (int i = 0; i < PARTS * PARTS; i++) {
			float left = (float) (i % PARTS) / PARTS;
			float low = (float) (i / PARTS) / PARTS;
			float right = left + 1.0F / PARTS;
			float high = low + 1.0F / PARTS;
			// Seen from outside, the corners have to go round the same way on every side.
			boolean turned = switch (face.way) {
				case SOUTH, WEST, DOWN -> false;
				case NORTH, EAST, UP -> true;
			};
			corner(pose, vertices, face, left, low, lift, alpha, light);
			corner(pose, vertices, face, turned ? left : right, turned ? high : low, lift, alpha, light);
			corner(pose, vertices, face, right, high, lift, alpha, light);
			corner(pose, vertices, face, turned ? right : left, turned ? low : high, lift, alpha, light);
		}
	}

	/**
	 * @param across along the first axis that lies in the face
	 * @param up     along the other one
	 */
	private static void corner(final PoseStack.Pose pose, final VertexConsumer vertices, final Face face, final float across, final float up, final float lift, final float alpha, final int light) {
		Direction way = face.way;
		float out = way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0F + lift : -lift;
		float x = face.from.getX() + (way.getAxis() == Direction.Axis.X ? out : across);
		float y = face.from.getY() + (way.getAxis() == Direction.Axis.Y ? out : up);
		float z = face.from.getZ() + (way.getAxis() == Direction.Axis.Z ? out : way.getAxis() == Direction.Axis.X ? across : up);
		int column = way.getAxis() == Direction.Axis.X ? face.at.getZ() : face.at.getX();
		int row = way.getAxis() == Direction.Axis.Y ? face.at.getZ() : face.at.getY();
		float distance = Mth.sqrt(Mth.square(x - 0.5F) + Mth.square(y - 0.5F) + Mth.square(z - 0.5F));
		vertices.addVertex(pose, x, y, z)
			.setColor(1.0F, 1.0F, 1.0F, alpha * Math.clamp((GONE - distance) / (GONE - FULL), 0.0F, 1.0F))
			.setUv((Math.floorMod(column, BLOCKS) + across) / BLOCKS, 1.0F - (Math.floorMod(row, BLOCKS) + up) / BLOCKS)
			.setOverlay(OverlayTexture.NO_OVERLAY)
			.setLight(light)
			.setNormal(pose, way.getStepX(), way.getStepY(), way.getStepZ());
	}

	/** One side of a block of hot rock that you can see. */
	private record Face(BlockPos from, BlockPos at, Direction way, int light) {
	}

	private record Found(long time, List<Face> faces) {
	}

	private record Look(int stage, float pulse, List<Face> faces) {
	}
}
