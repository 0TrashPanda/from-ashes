package dev.trashpanda.fromashes.woods;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import org.jspecify.annotations.Nullable;

/** The best bow there is without iron: yew is stiff inside and springy outside, so its arrows fly faster and further. */
final class YewBowItem extends BowItem {
	private static final float STRONGER = 1.25F;

	YewBowItem(final Properties properties) {
		super(properties);
	}

	@Override
	protected void shootProjectile(final LivingEntity shooter, final Projectile projectile, final int index, final float power, final float uncertainty, final float angle, final @Nullable LivingEntity target) {
		super.shootProjectile(shooter, projectile, index, power * STRONGER, uncertainty, angle, target);
	}
}
