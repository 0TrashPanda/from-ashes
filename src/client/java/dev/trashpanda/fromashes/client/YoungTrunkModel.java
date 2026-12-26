package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.youngtrees.Part;
import dev.trashpanda.fromashes.youngtrees.YoungTrunkBlock;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** The bark of the grown tree on a thin trunk, so that no kind of tree needs a model of its own. */
final class YoungTrunkModel extends WrapperBlockStateModel {
	private static final int SIDES = 6;

	private final BlockState log;
	private final Part part;

	YoungTrunkModel(final BlockStateModel model, final BlockState trunk) {
		super(model);
		this.log = trunk.getValue(YoungTrunkBlock.KIND).log().defaultBlockState();
		this.part = trunk.getValue(YoungTrunkBlock.PART);
	}

	@Override
	public Material.Baked particleMaterial() {
		return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(this.log).particleMaterial();
	}

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
		BlockState above = level.getBlockState(pos.above());
		float radius = radius(this.part);
		float foot = YoungTrunkBlock.standsOnGround(state) ? radius * Limbs.FLARE : radius;
		float height = (float) this.part.height() / 16.0F;
		float top = above.is(state.getBlock()) ? radius(above.getValue(YoungTrunkBlock.PART)) : above.getBlock() instanceof LeavesBlock && this.part != Part.STUMP ? Limbs.TIP : radius;
		Limbs.limb(emitter, this.particleMaterial().sprite(), new Vector3f(0.5F, 0.0F, 0.5F), new Vector3f(0.5F, height, 0.5F), foot, top, SIDES);
		if (YoungTrunkBlock.standsOnGround(state)) {
			Limbs.snow(emitter, level, pos);
		}

		if (top == radius && !above.is(state.getBlock())) {
			Limbs.cut(emitter, BushyLeaves.sprite(Ashes.id("block/pole_end")), height, top, SIDES, true);
		}
	}

	private static float radius(final Part part) {
		return (float) part.width() / 32.0F;
	}

	@Override
	public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		return null;
	}
}
