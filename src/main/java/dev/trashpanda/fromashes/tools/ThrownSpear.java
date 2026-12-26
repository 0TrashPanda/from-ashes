package dev.trashpanda.fromashes.tools;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

/** A spear in the air, or stuck where it landed until someone takes it back. Every hit wears its point. */
public final class ThrownSpear extends AbstractArrow {
	private static final EntityDataAccessor<ItemStack> SPEAR = SynchedEntityData.defineId(ThrownSpear.class, EntityDataSerializers.ITEM_STACK);
	private static final float DAMAGE = 6.0F;
	/** What the sharpest head adds. */
	private static final float SHARP_DAMAGE = 4.0F;
	private static final int WEAR_ON_BODY = 2;
	private static final int WEAR_ON_ROCK = 4;
	private static final int WEAR_ON_GROUND = 1;
	/** Arrows are gone after a minute. A spear is worth looking for. */
	private static final int LASTS_LONGER = 5;

	/** It is slowed down by the hit and only falls after that. */
	private boolean spent;

	public ThrownSpear(final EntityType<? extends ThrownSpear> type, final Level level) {
		super(type, level);
	}

	ThrownSpear(final Level level, final LivingEntity owner, final ItemStack spear) {
		super(ToolItems.THROWN_SPEAR, owner, level, spear, null);
		this.entityData.set(SPEAR, spear.copy());
	}

	/** Known on both sides. */
	public ItemStack spear() {
		return this.entityData.get(SPEAR);
	}

	@Override
	protected void defineSynchedData(final SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(SPEAR, ItemStack.EMPTY);
	}

	@Override
	public void tick() {
		if (this.inGroundTime > 4) {
			this.spent = true;
		}

		super.tick();
	}

	@Override
	protected @Nullable EntityHitResult findHitEntity(final Vec3 from, final Vec3 to) {
		return this.spent ? null : super.findHitEntity(from, to);
	}

	@Override
	protected Collection<EntityHitResult> findHitEntities(final Vec3 from, final Vec3 to) {
		EntityHitResult hit = this.findHitEntity(from, to);
		return hit == null ? List.of() : List.of(hit);
	}

	@Override
	protected void onHitEntity(final EntityHitResult hit) {
		Entity target = hit.getEntity();
		Entity owner = this.getOwner();
		DamageSource source = this.damageSources().trident(this, owner == null ? this : owner);
		float force = Math.min(1.0F, (float) this.getDeltaMovement().length() / AtlatlItem.FULL_SPEED);
		this.spent = true;
		if (owner instanceof LivingEntity thrower) {
			thrower.setLastHurtMob(target);
		}

		boolean hurt = target.hurtOrSimulate(source, damage(this.getPickupItemStackOrigin()) * force);
		if (hurt && target instanceof LivingEntity body) {
			this.doKnockback(body, source);
		}

		if (target.projectileReceivesSideEffectsOnHit(hurt)) {
			this.playSound(SoundEvents.SPEAR_HIT.value(), 1.0F, 1.0F);
			this.deflect(ProjectileDeflection.REVERSE, target, this.owner, false, new Vec3(0.02, 0.2, 0.02));
			this.wear(WEAR_ON_BODY);
		}
	}

	private static float damage(final ItemStack spear) {
		ToolParts parts = spear.get(ToolItems.PARTS);
		return DAMAGE + SHARP_DAMAGE * (parts == null ? 0.0F : parts.head().value().sharpness());
	}

	@Override
	protected void onHitBlock(final BlockHitResult hit) {
		super.onHitBlock(hit);
		// One that falls down after a hit has no speed left to hurt itself.
		if (!this.spent) {
			this.wear(this.level().getBlockState(hit.getBlockPos()).is(BlockTags.MINEABLE_WITH_PICKAXE) ? WEAR_ON_ROCK : WEAR_ON_GROUND);
		}
	}

	private void wear(final int amount) {
		if (this.pickup == Pickup.ALLOWED && this.level() instanceof ServerLevel level) {
			this.getPickupItemStackOrigin().hurtAndBreak(amount, level, this.getOwner() instanceof ServerPlayer player ? player : null, broken -> {
				this.playSound(SoundEvents.ITEM_BREAK.value(), 0.8F, 0.9F);
				this.spawnAtLocation(level, Items.STICK);
				this.discard();
			});
		}
	}

	@Override
	protected ItemStack getDefaultPickupItem() {
		return new ItemStack(ToolItems.SPEAR);
	}

	@Override
	protected SoundEvent getDefaultHitGroundSoundEvent() {
		return SoundEvents.ARROW_HIT;
	}

	@Override
	protected void tickDespawn() {
		if (this.tickCount % LASTS_LONGER == 0) {
			super.tickDespawn();
		}
	}

	/** Heavy and thin, so it reaches a fish where an arrow would stop. */
	@Override
	protected float getWaterInertia() {
		return 0.92F;
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
		super.readAdditionalSaveData(input);
		this.spent = input.getBooleanOr("spent", false);
		this.entityData.set(SPEAR, this.getPickupItemStackOrigin().copy());
	}

	@Override
	protected void addAdditionalSaveData(final ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("spent", this.spent);
	}
}
