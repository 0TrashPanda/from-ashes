package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.trunks.Twigs;
import dev.trashpanda.fromashes.youngtrees.Chopping;
import dev.trashpanda.fromashes.youngtrees.Part;
import dev.trashpanda.fromashes.youngtrees.Strain;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import dev.trashpanda.fromashes.youngtrees.YoungTrunkBlock;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** The bark of the grown tree on a thin trunk, so that no kind of tree needs a model of its own. It shows how far somebody has cut it, and gives way to a hand. */
final class YoungTrunkModel extends WrapperBlockStateModel {
	private static final int SIDES = 6;
	private static final float PIXEL = 1.0F / 16.0F;
	private static final Vector3f UP = new Vector3f(0.0F, 1.0F, 0.0F);
	/** The leaves of a young tree are at most so many steps from its trunk, and its trunk is at most so high. */
	private static final int CROWN = 2;
	private static final int TALLEST = 4;

	private final BlockState log;
	private final Part part;
	private final Strain strain;

	YoungTrunkModel(final BlockStateModel model, final BlockState trunk) {
		super(model);
		this.log = trunk.getValue(YoungTrunkBlock.KIND).log().defaultBlockState();
		this.part = trunk.getValue(YoungTrunkBlock.PART);
		this.strain = trunk.getValue(YoungTrunkBlock.STRAIN);
	}

	@Override
	public Material.Baked particleMaterial() {
		return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(this.log).particleMaterial();
	}

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
		BlockState above = level.getBlockState(pos.above());
		TextureAtlasSprite bark = this.particleMaterial().sprite();
		int hash = BushyLeaves.hash(pos);
		float radius = radius(this.part);
		float foot = YoungTrunkBlock.standsOnGround(state) ? radius * Limbs.FLARE : radius;
		if (this.part == Part.STUMP) {
			stump(emitter, bark, foot, radius, hash);
			if (this.strain != Strain.NONE) {
				TornWood.chips(emitter, level, pos, hash, true);
			}

			Limbs.snow(emitter, level, pos);
			return;
		}

		boolean goesOn = above.is(state.getBlock());
		float top = goesOn ? radius(above.getValue(YoungTrunkBlock.PART)) : above.getBlock() instanceof LeavesBlock ? Limbs.TIP : radius;
		int height = height(level, pos, state);
		Vector3f from = leaning(this.strain, height, 0.0F);
		Vector3f to = leaning(goesOn && this.part == Part.FOOT ? above.getValue(YoungTrunkBlock.STRAIN) : this.strain, height + 1, 1.0F);
		if (this.part == Part.FOOT && level instanceof FallingTreeRenderer.Falling) {
			broken(emitter, bark, radius, top, hash);
		} else if (this.strain.isNotched()) {
			TornWood.notched(emitter, bark, from, to, foot, top, this.strain.left(), Chopping.NOTCH, hash, SIDES);
			TornWood.chips(emitter, level, pos, hash, this.strain == Strain.THIN);
		} else {
			Limbs.limb(emitter, bark, from, to, foot, top, SIDES);
		}

		if (YoungTrunkBlock.standsOnGround(state)) {
			Limbs.snow(emitter, level, pos);
		}

		if (top == radius && !goesOn) {
			Limbs.cut(emitter, BushyLeaves.sprite(Ashes.id("block/pole_end")), 1.0F, top, SIDES, true);
		}
	}

	/** What stays in the ground: bark below, and pale wood that broke above it. */
	private static void stump(final QuadEmitter emitter, final TextureAtlasSprite bark, final float foot, final float radius, final int hash) {
		float edge = Chopping.NOTCH - 1.8F * PIXEL;
		Vector3f low = new Vector3f(0.5F, edge, 0.5F);
		Vector3f high = new Vector3f(0.5F, edge + 1.0F * PIXEL, 0.5F);
		Limbs.limb(emitter, bark, new Vector3f(0.5F, 0.0F, 0.5F), low, foot, radius, SIDES);
		Limbs.limb(emitter, BushyLeaves.sprite(Ashes.id("block/torn_wood")), low, high, radius, 0.6F * radius, SIDES);
		TornWood.end(emitter, high, UP, 0.6F * radius, SIDES);
		TornWood.fringe(emitter, low, UP, 0.97F * radius, 2.2F * PIXEL, -0.35F * PIXEL, hash, SIDES);
		TornWood.hinge(emitter, high, UP, 0.45F * radius, 4.0F * PIXEL, hash);
	}

	/** The lower end of one that falls. */
	private static void broken(final QuadEmitter emitter, final TextureAtlasSprite bark, final float radius, final float top, final int hash) {
		float edge = Chopping.NOTCH + 1.2F * PIXEL;
		Vector3f low = new Vector3f(0.5F, Chopping.NOTCH - 0.4F * PIXEL, 0.5F);
		Vector3f high = new Vector3f(0.5F, edge, 0.5F);
		Vector3f down = new Vector3f(UP).negate();
		Limbs.limb(emitter, BushyLeaves.sprite(Ashes.id("block/torn_wood")), low, high, 0.55F * radius, radius, SIDES);
		Limbs.limb(emitter, bark, high, new Vector3f(0.5F, 1.0F, 0.5F), radius, top, SIDES);
		TornWood.end(emitter, low, down, 0.55F * radius, SIDES);
		TornWood.fringe(emitter, high, down, 0.97F * radius, 2.0F * PIXEL, -0.4F * PIXEL, hash, SIDES);
	}

	private static Vector3f leaning(final Strain strain, final int height, final float up) {
		Direction to = strain.leans();
		float lean = to == null ? 0.0F : strain.lean(height);
		return to == null ? new Vector3f(0.5F, up, 0.5F) : new Vector3f(0.5F + lean * to.getStepX(), up, 0.5F + lean * to.getStepZ());
	}

	/** How many blocks of trunk are below this one. */
	private static int height(final BlockAndTintGetter level, final BlockPos pos, final BlockState trunk) {
		int height = 0;
		BlockState at = trunk;
		while (height < TALLEST && !YoungTrunkBlock.standsOnGround(at)) {
			at = level.getBlockState(pos.below(++height));
			if (!at.is(YoungTrees.TRUNK)) {
				break;
			}
		}

		return height;
	}

	/** How far the leaves of a young tree are from their place, while somebody bends it. Null for all others. */
	static @Nullable Vector3f sway(final BlockAndTintGetter level, final BlockPos pos, final BlockState leaves) {
		if (!leaves.hasProperty(LeavesBlock.DISTANCE) || leaves.getValue(LeavesBlock.DISTANCE) > CROWN || YoungTree.of(leaves) == null) {
			return null;
		}

		BlockPos at = pos;
		BlockState state = leaves;
		for (int step = 0; step < CROWN && state.getBlock() instanceof LeavesBlock; step++) {
			at = at.relative(Twigs.from(level, at, state));
			state = level.getBlockState(at);
		}

		if (!state.is(YoungTrees.TRUNK)) {
			return null;
		}

		Strain strain = state.getValue(YoungTrunkBlock.STRAIN);
		Direction to = strain.leans();
		if (to == null) {
			return null;
		}

		float lean = strain.lean(Math.max(0.0F, height(level, at, state) + pos.getY() - at.getY() + 0.5F));
		return new Vector3f(lean * to.getStepX(), 0.0F, lean * to.getStepZ());
	}

	private static float radius(final Part part) {
		return (float) part.width() / 32.0F;
	}

	@Override
	public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		return null;
	}
}
