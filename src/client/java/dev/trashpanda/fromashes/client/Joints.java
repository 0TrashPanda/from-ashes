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
 * The game's arms and legs are stiff pieces. This cuts a copy of each in two at the elbow or the knee, with whatever is worn over it, and
 * shows the halves instead while the joint is bent.
 */
public final class Joints {
	/** From the hip to the knee, from the shoulder to the elbow, and from the middle of a limb to its side, in pixels of the model. */
	static final float THIGH = 6.0F;
	static final float UPPER_ARM = 4.0F;
	static final float HALF = 2.0F;
	/** The lower half is a hair narrower, or its sides would flicker with those of the upper one. */
	private static final float NARROWER = 0.985F;
	private static final String UPPER = "from_ashes_upper";
	private static final String LOWER = "from_ashes_lower";

	private Joints() {
	}

	public static void cut(final PlayerModel model) {
		// A knee hinges at the front and an elbow at the back, so that they stay closed there.
		for (ModelPart part : List.of(model.rightLeg, model.leftLeg, model.rightPants, model.leftPants)) {
			cut(part, THIGH, -HALF);
		}

		for (ModelPart part : List.of(model.rightArm, model.leftArm, model.rightSleeve, model.leftSleeve)) {
			cut(part, UPPER_ARM, HALF);
		}

		straighten(model);
	}

	private static void cut(final ModelPart part, final float joint, final float hinge) {
		List<ModelPart.Cube> cubes = ((ModelPartAccessor) (Object) part).fromAshes$cubes();
		if (!cubes.isEmpty()) {
			Map<String, ModelPart> children = ((ModelPartAccessor) (Object) part).fromAshes$children();
			children.put(UPPER, new ModelPart(cubes.stream().map(cube -> half(cube, true, joint, hinge)).toList(), Map.of()));
			ModelPart lower = new ModelPart(cubes.stream().map(cube -> half(cube, false, joint, hinge)).toList(), Map.of());
			lower.setPos(0.0F, joint, hinge);
			lower.xScale = NARROWER;
			children.put(LOWER, lower);
		}
	}

	static void straighten(final PlayerModel model) {
		knees(model, 0.0F, 0.0F);
		elbows(model, 0.0F, 0.0F);
	}

	/** How far the shins are folded back. */
	static void knees(final PlayerModel model, final float right, final float left) {
		bend(model.rightLeg, right);
		bend(model.rightPants, right);
		bend(model.leftLeg, left);
		bend(model.leftPants, left);
	}

	/** How far the lower arms are folded forward. */
	static void elbows(final PlayerModel model, final float right, final float left) {
		bend(model.rightArm, -right);
		bend(model.rightSleeve, -right);
		bend(model.leftArm, -left);
		bend(model.leftSleeve, -left);
	}

	private static void bend(final ModelPart part, final float angle) {
		if (part.hasChild(LOWER)) {
			boolean bent = angle != 0.0F;
			part.skipDraw = bent;
			part.getChild(UPPER).visible = bent;
			part.getChild(LOWER).visible = bent;
			part.getChild(LOWER).xRot = angle;
		}
	}

	private static ModelPart.Cube half(final ModelPart.Cube whole, final boolean upper, final float joint, final float hinge) {
		// Clothes stand off the limb. Their upper half reaches as much further down, which closes the outside of the joint.
		float off = 0.0F;
		for (ModelPart.Polygon side : whole.polygons) {
			for (ModelPart.Vertex corner : side.vertices()) {
				off = Math.max(off, -corner.z() - HALF);
			}
		}

		List<ModelPart.Polygon> sides = new ArrayList<>();
		for (ModelPart.Polygon side : whole.polygons) {
			float up = side.normal().y();
			// The two ends at the joint are inside the limb.
			if (Math.abs(up) < 0.5F || up < 0.0F == upper) {
				ModelPart.Vertex[] corners = new ModelPart.Vertex[side.vertices().length];
				for (int i = 0; i < corners.length; i++) {
					corners[i] = Math.abs(up) < 0.5F ? cut(side.vertices(), side.vertices()[i], upper, upper ? joint + off : joint) : side.vertices()[i];
					if (!upper) {
						corners[i] = new ModelPart.Vertex(corners[i].x(), corners[i].y() - joint, corners[i].z() - hinge, corners[i].u(), corners[i].v());
					}
				}

				sides.add(new ModelPart.Polygon(corners, side.normal()));
			}
		}

		Set<Direction> faces = EnumSet.noneOf(Direction.class);
		faces.addAll(List.of(Direction.values()).subList(0, sides.size()));
		ModelPart.Cube half = new ModelPart.Cube(0, 0, whole.minX, whole.minY, whole.minZ, whole.maxX - whole.minX, whole.maxY - whole.minY, whole.maxZ - whole.minZ, 0.0F, 0.0F, 0.0F, false, 64.0F, 64.0F, faces);
		for (int i = 0; i < sides.size(); i++) {
			half.polygons[i] = sides.get(i);
		}

		return half;
	}

	/** A corner beyond the joint moves up or down along its edge to it, and the picture with it. */
	private static ModelPart.Vertex cut(final ModelPart.Vertex[] corners, final ModelPart.Vertex corner, final boolean upper, final float joint) {
		if (upper ? corner.y() <= joint : corner.y() >= joint) {
			return corner;
		}

		for (ModelPart.Vertex other : corners) {
			if (other.x() == corner.x() && other.z() == corner.z() && other.y() != corner.y()) {
				float part = (joint - other.y()) / (corner.y() - other.y());
				return new ModelPart.Vertex(corner.x(), joint, corner.z(), other.u() + part * (corner.u() - other.u()), other.v() + part * (corner.v() - other.v()));
			}
		}

		return corner;
	}
}
