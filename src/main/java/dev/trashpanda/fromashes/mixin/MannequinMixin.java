package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.corpse.Resting;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

/** Vanilla gives a lying mannequin a tiny box at its feet, which nobody could click. */
@Mixin(Mannequin.class)
public abstract class MannequinMixin extends Avatar {
	private MannequinMixin(final EntityType<? extends LivingEntity> type, final Level level) {
		super(type, level);
	}

	@Override
	protected AABB makeBoundingBox(final Vec3 position) {
		return this.hasPose(Pose.SLEEPING) ? Resting.box(position, this.getYRot()) : super.makeBoundingBox(position);
	}

	/** Otherwise walking over a body shoves you around. */
	@Override
	public boolean isPushable() {
		return !this.hasPose(Pose.SLEEPING) && super.isPushable();
	}
}
