package dev.trashpanda.fromashes.fire;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.Hints;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Held on a campfire until the tinder catches, or does not. Every failed attempt leaves the wood warmer and the next one likelier. */
public final class FireStarterItem extends Item {
	private static final AttachmentType<Integer> FAILURES = AttachmentRegistry.create(Ashes.id("failed_fires"));
	/** Hunger for each tick of work. Drilling is harder than striking. */
	private static final float DRILLING = 0.008F;
	private static final float STRIKING = 0.002F;
	/** Tinder that catches quickly is worth this many failed attempts. */
	private static final int HEAD_START = 2;
	/** The part of an attempt after which it smokes. */
	private static final float SMOKES = 0.35F;

	private final int ticks;
	private final float chance;
	private final Strokes strokes;

	/**
	 * @param ticks   how long one attempt takes
	 * @param chance  of the first attempt
	 * @param strokes how the hands move
	 */
	public FireStarterItem(final Properties properties, final int ticks, final float chance, final Strokes strokes) {
		super(properties);
		this.ticks = ticks;
		this.chance = chance;
		this.strokes = strokes;
	}

	@Override
	public InteractionResult useOn(final UseOnContext context) {
		Player player = context.getPlayer();
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		if (player == null || !Kindling.canLight(level.getBlockState(pos))) {
			if (!level.getBlockState(pos).getValueOrElse(BlockStateProperties.LIT, false)) {
				Hints.say(player, "fire.nothing_to_light");
			}

			return InteractionResult.PASS;
		}

		Component problem = problem(level, pos, player);
		if (problem != null) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(problem);
			}

			return InteractionResult.FAIL;
		}

		player.startUsingItem(context.getHand());
		return InteractionResult.CONSUME;
	}

	private static @Nullable Component problem(final Level level, final BlockPos pos, final Player player) {
		Component problem = Kindling.problem(level, pos, false);
		return problem == null && !Kindling.hasOwnTinder(level.getBlockState(pos)) && !player.hasInfiniteMaterials() && tinder(player).isEmpty() ? Campfires.message("bring_tinder") : problem;
	}

	private static ItemStack tinder(final Player player) {
		ItemStack found = ItemStack.EMPTY;
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.is(Campfires.QUICK_TINDER)) {
				return stack;
			}

			if (found.isEmpty() && stack.is(Campfires.TINDER)) {
				found = stack;
			}
		}

		return found;
	}

	public Strokes strokes() {
		return this.strokes;
	}

	/** What this player is trying to light. */
	public static @Nullable BlockPos target(final Level level, final Player player) {
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
		return hit.getType() == HitResult.Type.BLOCK && Kindling.canLight(level.getBlockState(hit.getBlockPos())) ? hit.getBlockPos() : null;
	}

	@Override
	public void onUseTick(final Level level, final LivingEntity user, final ItemStack stack, final int ticksRemaining) {
		BlockPos pos = user instanceof Player player ? target(level, player) : null;
		if (pos == null) {
			// How somebody else looks is not known exactly here. When they stop is up to the server.
			if (!level.isClientSide() || user instanceof Player player && player.isLocalPlayer()) {
				user.releaseUsingItem();
			}

			return;
		}

		int elapsed = this.ticks - ticksRemaining + 1;
		if (!(level instanceof ServerLevel server) || !this.strokes.lands(elapsed, this.ticks)) {
			return;
		}

		float progress = elapsed / (float) this.ticks;
		boolean strikes = this.strokes == Strokes.STRIKE;
		((Player) user).causeFoodExhaustion((strikes ? STRIKING : DRILLING) * this.ticks / this.strokes.count());
		if (strikes) {
			server.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.PLAYERS, 0.7F, 0.9F + 0.3F * server.getRandom().nextFloat());
		} else {
			server.playSound(null, pos, SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 0.8F, 0.7F + 0.6F * progress);
		}

		// In their own view the tool stands on the tinder, and for others where the arms reach.
		Vec3 tinder = Vec3.atLowerCornerWithOffset(pos, 0.5, Foot.TINDER, 0.5);
		Vec3 foot = user.position().add(Foot.of((Player) user, user.position(), pos).at());
		for (ServerPlayer viewer : server.players()) {
			Vec3 at = viewer == user ? tinder : foot;
			if (strikes) {
				server.sendParticles(viewer, Fires.SPARK, false, false, at.x, at.y + (viewer == user ? 0.2 : 0.2 + Foot.ABOVE), at.z, 9, 0.02, 0.02, 0.02, 0.07);
			}

			if (progress > SMOKES) {
				server.sendParticles(viewer, Fires.WISP, false, false, at.x, at.y + 0.03, at.z, strikes ? 1 : 1 + (int) (2 * progress), 0.02, 0.01, 0.02, 0.0);
			}
		}
	}

	@Override
	public ItemStack finishUsingItem(final ItemStack stack, final Level level, final LivingEntity user) {
		if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) {
			return stack;
		}

		BlockPos pos = target(level, player);
		if (pos == null) {
			return stack;
		}

		Component problem = problem(level, pos, player);
		if (problem != null) {
			player.sendOverlayMessage(problem);
			return stack;
		}

		int failures = player.getAttachedOrElse(FAILURES, 0);
		boolean laid = Kindling.hasOwnTinder(level.getBlockState(pos));
		boolean quick = laid ? Campfires.hasQuickTinder(level, pos) : tinder(player).is(Campfires.QUICK_TINDER);
		if (server.getRandom().nextFloat() < Campfires.luck(level, pos) * Pile.chanceToLight(this.chance, failures + (quick ? HEAD_START : 0))) {
			player.removeAttached(FAILURES);
			if (!laid) {
				tinder(player).consume(1, player);
			}

			Kindling.light(server, pos, player);
			server.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.4F, 1.3F);
			server.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.45, pos.getZ() + 0.5, 10, 0.15, 0.1, 0.15, 0.02);
		} else {
			player.setAttached(FAILURES, failures + 1);
			player.sendOverlayMessage(Campfires.message(Campfires.luck(level, pos) < 0.6F ? "failed_damp" : failures < 2 ? "failed" : "failed_again"));
			server.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.15F, 1.8F);
		}

		stack.hurtAndBreak(1, player, user.getUsedItemHand().asEquipmentSlot());
		return stack;
	}

	@Override
	public int getUseDuration(final ItemStack stack, final LivingEntity user) {
		return this.ticks;
	}
}
