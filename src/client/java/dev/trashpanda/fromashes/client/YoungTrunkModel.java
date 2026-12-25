package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.youngtrees.Part;
import dev.trashpanda.fromashes.youngtrees.YoungTrunkBlock;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** The bark of the grown tree on a thin trunk, so that no kind of tree needs a model of its own. */
final class YoungTrunkModel extends WrapperBlockStateModel {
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
		Material.Baked bark = this.particleMaterial();
		float edge = (float) (0.5 - this.part.width() / 32.0);
		float height = (float) this.part.height() / 16.0F;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			emitter.square(side, edge, 0.0F, 1.0F - edge, height, edge);
			emitter.materialBake(bark, MutableQuadView.BAKE_LOCK_UV);
			emitter.color(-1, -1, -1, -1);
			emitter.cullFace(null);
			emitter.emit();
		}

		if (!level.getBlockState(pos.above()).is(state.getBlock())) {
			emitter.square(Direction.UP, edge, edge, 1.0F - edge, 1.0F - edge, 1.0F - height);
			emitter.materialBake(new Material.Baked(BushyLeaves.sprite(Ashes.id("block/pole_end")), false), MutableQuadView.BAKE_LOCK_UV);
			emitter.color(-1, -1, -1, -1);
			emitter.cullFace(null);
			emitter.emit();
		}
	}

	@Override
	public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		return null;
	}
}
