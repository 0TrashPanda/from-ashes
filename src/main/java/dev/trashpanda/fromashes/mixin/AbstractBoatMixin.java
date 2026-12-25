package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.trashpanda.fromashes.rivers.Currents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Who rows up a river gets over its small steps. Adapted from Rivers and Streams (MIT, LegendarySpy), see THIRD_PARTY.md. */
@Mixin(AbstractBoat.class)
public abstract class AbstractBoatMixin {
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
	private void fromAshes$climbStep(final AbstractBoat boat, final MoverType type, final Vec3 motion, final Operation<Void> move) {
		Vec3 from = boat.position();
		move.call(boat, type, motion);
		if (!boat.horizontalCollision || !boat.isInWater() || !(boat.getControllingPassenger() instanceof Player)) {
			return;
		}

		Vec3 left = new Vec3(from.x + motion.x - boat.getX(), 0.0, from.z + motion.z - boat.getZ());
		double rise = Math.floor(boat.getY()) + 1.001 - boat.getY();
		AABB above = boat.getBoundingBox().move(0.0, rise, 0.0);
		if (left.lengthSqr() < 1.0E-6 || !fromAshes$isRiver(boat, above.expandTowards(left.normalize().scale(0.5))) || !boat.level().noCollision(boat, above.expandTowards(left))) {
			return;
		}

		boat.setPos(boat.getX() + left.x, boat.getY() + rise, boat.getZ() + left.z);
		boat.setDeltaMovement(motion.x, 0.0, motion.z);
	}

	@Unique
	private static boolean fromAshes$isRiver(final AbstractBoat boat, final AABB box) {
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.minY, box.maxZ))) {
			if (Currents.speed(boat.level(), pos) > 0 || Currents.speed(boat.level(), pos.below()) > 0) {
				return true;
			}
		}

		return false;
	}
}
