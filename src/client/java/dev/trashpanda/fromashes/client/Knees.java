package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.client.mixin.ModelPartAccessor;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The game's legs are one stiff piece. This cuts a copy of each in two at the knee, with whatever is worn over it, and shows the halves
 * instead while the knee is bent.
 */
public final class Knees {
	/** From the hip to the knee, and from the middle of a leg to its front, in pixels of the model. */
	static final float THIGH = 6.0F;
	static final float FRONT = 2.0F;
	/** The shin is a hair narrower, or its sides would flicker with those of the thigh. */
	private static final float NARROWER = 0.985F;
	private static final String UPPER = "from_ashes_thigh";
	private static final String LOWER = "from_ashes_shin";

	private Knees() {
	}

	public static void cut(final PlayerModel model) {
		for (ModelPart part : List.of(model.rightLeg, model.leftLeg, model.rightPants, model.leftPants)) {
			List<ModelPart.Cube> cubes = ((ModelPartAccessor) (Object) part).fromAshes$cubes();
			if (!cubes.isEmpty()) {
				Map<String, ModelPart> children = ((ModelPartAccessor) (Object) part).fromAshes$children();
				children.put(UPPER, new ModelPart(cubes.stream().map(cube -> half(cube, true)).toList(), Map.of()));
				ModelPart shin = new ModelPart(cubes.stream().map(cube -> half(cube, false)).toList(), Map.of());
				shin.setPos(0.0F, THIGH, -FRONT);
				shin.xScale = NARROWER;
				children.put(LOWER, shin);
			}
		}

		bend(model, 0.0F, 0.0F);
	}

	/** How far the shins are folded back. */
	static void bend(final PlayerModel model, final float right, final float left) {
		bend(model.rightLeg, right);
		bend(model.rightPants, right);
		bend(model.leftLeg, left);
		bend(model.leftPants, left);
	}

	private static void bend(final ModelPart part, final float angle) {
		if (part.hasChild(LOWER)) {
			boolean bent = angle > 0.0F;
			part.skipDraw = bent;
			part.getChild(UPPER).visible = bent;
			part.getChild(LOWER).visible = bent;
			part.getChild(LOWER).xRot = angle;
		}
	}

	private static ModelPart.Cube half(final ModelPart.Cube whole, final boolean upper) {
		// Clothes stand off the leg. Their thigh reaches as much further down, which closes the front of the knee.
		float off = 0.0F;
		for (ModelPart.Polygon side : whole.polygons) {
			for (ModelPart.Vertex corner : side.vertices()) {
				off = Math.max(off, -corner.z() - FRONT);
			}
		}

		List<ModelPart.Polygon> sides = new ArrayList<>();
		for (ModelPart.Polygon side : whole.polygons) {
			float up = side.normal().y();
			// The two ends at the knee are inside the leg.
			if (Math.abs(up) < 0.5F || up < 0.0F == upper) {
				ModelPart.Vertex[] corners = new ModelPart.Vertex[side.vertices().length];
				for (int i = 0; i < corners.length; i++) {
					corners[i] = Math.abs(up) < 0.5F ? cut(side.vertices(), side.vertices()[i], upper, upper ? THIGH + off : THIGH) : side.vertices()[i];
					if (!upper) {
						corners[i] = new ModelPart.Vertex(corners[i].x(), corners[i].y() - THIGH, corners[i].z() + FRONT, corners[i].u(), corners[i].v());
					}
				}

				sides.add(new ModelPart.Polygon(corners, side.normal()));
			}
		}

		Set<Direction> faces = EnumSet.noneOf(Direction.class);
		faces.addAll(List.of(Direction.values()).subList(0, sides.size()));
		ModelPart.Cube half = new ModelPart.Cube(0, 0, whole.minX, whole.minY, whole.minZ, whole.maxX - whole.minX, THIGH, whole.maxZ - whole.minZ, 0.0F, 0.0F, 0.0F, false, 64.0F, 64.0F, faces);
		for (int i = 0; i < sides.size(); i++) {
			half.polygons[i] = sides.get(i);
		}

		return half;
	}

	/** A corner beyond the knee moves up or down along its edge to it, and the picture with it. */
	private static ModelPart.Vertex cut(final ModelPart.Vertex[] corners, final ModelPart.Vertex corner, final boolean upper, final float knee) {
		if (upper ? corner.y() <= knee : corner.y() >= knee) {
			return corner;
		}

		for (ModelPart.Vertex other : corners) {
			if (other.x() == corner.x() && other.z() == corner.z() && other.y() != corner.y()) {
				float part = (knee - other.y()) / (corner.y() - other.y());
				return new ModelPart.Vertex(corner.x(), knee, corner.z(), other.u() + part * (corner.u() - other.u()), other.v() + part * (corner.v() - other.v()));
			}
		}

		return corner;
	}
}
