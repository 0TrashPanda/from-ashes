package dev.trashpanda.fromashes.corpse;

import com.mojang.serialization.Codec;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** When you die, your body stays behind with everything you carried, until somebody takes it. */
public final class Corpses implements AshesModule {
	private static final AttachmentType<Belongings> BELONGINGS = AttachmentRegistry.createPersistent(Ashes.id("belongings"), Belongings.CODEC);
	/** Tells the client that using this mannequin does something. */
	private static final AttachmentType<Boolean> BODY = AttachmentRegistry.create(Ashes.id("is_corpse"),
		builder -> builder.persistent(Codec.BOOL).syncWith(ByteBufCodecs.BOOL.cast(), AttachmentSyncPredicate.all()));

	private static final int SETTLED_CHECK = 10;
	private static final double FALL = 0.06;
	private static final double FASTEST_FALL = 1.5;
	private static final double RISE = 0.05;
	private static final double FLOATS_AT = 0.25;

	/** Loaded bodies, so nobody has to search for them. */
	private static final Set<Mannequin> LOADED = new HashSet<>();

	@Override
	public void initialize() {
		Waking.initialize();
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> use(player, hand, entity));
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (isBody(entity)) {
				LOADED.add((Mannequin) entity);
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> LOADED.remove(entity));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOADED.clear());
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			for (Mannequin body : List.copyOf(LOADED)) {
				if (body.level() == level && !body.isRemoved() && level.isPositionEntityTicking(body.blockPosition())) {
					tick(body);
				}
			}
		});
		// Nothing in survival gets here, but a command should not delete somebody's things.
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (isBody(entity)) {
				Containers.dropContents(entity.level(), entity, entity.getAttached(BELONGINGS));
			}
		});
	}

	public static boolean isBody(final Entity entity) {
		return entity instanceof Mannequin && entity.hasAttached(BODY);
	}

	public static Belongings belongings(final Mannequin body) {
		return body.getAttached(BELONGINGS);
	}

	public static @Nullable Mannequin nearestWithFood(final Entity to, final double range) {
		return LOADED.stream().filter(body -> body.level() == to.level() && body.distanceToSqr(to) < range * range && hasFood(body))
			.min(Comparator.comparingDouble(body -> body.distanceToSqr(to))).orElse(null);
	}

	public static boolean hasFood(final Mannequin body) {
		return belongings(body).hasAnyMatching(Corpses::isFood);
	}

	/** Takes one piece of food away and returns it. */
	public static ItemStack eatFrom(final Mannequin body) {
		Belongings belongings = belongings(body);
		for (int slot = 0; slot < belongings.getContainerSize(); slot++) {
			if (isFood(belongings.getItem(slot))) {
				ItemStack eaten = belongings.removeItem(slot, 1);
				crumbleIfEmpty(body);
				return eaten;
			}
		}

		return ItemStack.EMPTY;
	}

	private static boolean isFood(final ItemStack stack) {
		return stack.has(DataComponents.FOOD);
	}

	/** Moves everything a dying player carries into a new body. Returns false when vanilla should drop it. */
	public static boolean leaveBody(final ServerPlayer player) {
		ServerLevel level = player.level();
		if (!AshesConfig.get().corpses || player.getY() < level.getMinY()) {
			return false;
		}

		Belongings belongings = Belongings.takeFrom(player, player.getExperienceReward(level, null));
		if (belongings.isEmpty()) {
			return true;
		}

		Mannequin body = shape(level, player);
		body.setAttached(BELONGINGS, belongings);
		body.setAttached(BODY, true);
		dress(body, belongings);
		if (!level.addFreshEntity(body)) {
			Containers.dropContents(level, player, belongings);
			return true;
		}

		player.skipDropExperience();
		Waking.remember(player, GlobalPos.of(level.dimension(), body.blockPosition()));
		return true;
	}

	static void crumbleIfEmpty(final Mannequin body) {
		if (body.isRemoved() || !belongings(body).isEmpty() || !(body.level() instanceof ServerLevel level)) {
			return;
		}

		Vec3 middle = body.getBoundingBox().getCenter();
		AABB box = body.getBoundingBox();
		level.sendParticles(ParticleTypes.ASH, middle.x, middle.y + 0.2, middle.z, 120, box.getXsize() / 3.0, 0.15, box.getZsize() / 3.0, 0.0);
		level.sendParticles(ParticleTypes.SMOKE, middle.x, middle.y, middle.z, 25, box.getXsize() / 4.0, 0.1, box.getZsize() / 4.0, 0.01);
		level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.BRUSH_SAND_COMPLETED, SoundSource.NEUTRAL, 0.8F, 0.7F);
		body.discard();
	}

	private static InteractionResult use(final Player player, final InteractionHand hand, final Entity entity) {
		if (!isBody(entity) || player.isSpectator() || !entity.isAlive()) {
			return InteractionResult.PASS;
		}

		if (player instanceof ServerPlayer looter && hand == InteractionHand.MAIN_HAND) {
			Mannequin body = (Mannequin) entity;
			Belongings belongings = belongings(body);
			int experience = belongings.takeExperience();
			if (experience > 0) {
				looter.giveExperiencePoints(experience);
			}

			if (looter.isSecondaryUseActive()) {
				belongings.giveTo(looter);
				looter.level().playSound(null, body.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, 0.9F);
				if (!belongings.isEmpty()) {
					dress(body, belongings);
					looter.sendOverlayMessage(Component.translatable("message.from-ashes.corpse.full"));
				}

				crumbleIfEmpty(body);
			} else {
				looter.openMenu(new SimpleMenuProvider((id, inventory, opener) -> new CorpseMenu(id, inventory, body, belongings), body.getDisplayName()));
			}
		}

		return InteractionResult.SUCCESS;
	}

	private static Mannequin shape(final ServerLevel level, final ServerPlayer player) {
		Mannequin body = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.EVENT);
		CompoundTag look = new CompoundTag();
		look.store("profile", ResolvableProfile.CODEC, ResolvableProfile.createResolved(player.getGameProfile()));
		look.store("pose", Mannequin.POSE_CODEC, Pose.SLEEPING);
		look.store("hidden_layers", PlayerModelPart.CODEC.listOf(), Arrays.stream(PlayerModelPart.values()).filter(part -> !player.isModelPartShown(part)).toList());
		// It does not move by itself and cannot be pushed; tick() takes care of falling.
		look.putBoolean("immovable", true);
		look.putBoolean("hide_description", true);
		body.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), look));
		body.setCustomName(Component.translatable("entity.from-ashes.corpse", player.getGameProfile().name()));
		body.setPermanentlyInvulnerable(true);
		layDown(level, player, body);
		return body;
	}

	/** Falls the way the player looked, unless there is a wall. */
	private static void layDown(final ServerLevel level, final ServerPlayer player, final Mannequin body) {
		Direction ahead = player.getDirection();
		Vec3 spot = player.position();
		for (Direction head : List.of(ahead, ahead.getClockWise(), ahead.getCounterClockWise(), ahead.getOpposite())) {
			for (Vec3 feet : List.of(Resting.feet(spot, head), spot)) {
				if (level.noCollision(body, Resting.box(feet, Resting.yaw(head)).deflate(1.0E-4))) {
					place(body, feet, head);
					return;
				}
			}
		}

		place(body, Resting.feet(spot, ahead), ahead);
	}

	private static void place(final Mannequin body, final Vec3 feet, final Direction head) {
		float yaw = Resting.yaw(head);
		body.snapTo(feet.x, feet.y, feet.z, yaw, 0.0F);
		body.setYBodyRot(yaw);
		body.setYHeadRot(yaw);
	}

	private static void tick(final Mannequin body) {
		if (body.tickCount % SETTLED_CHECK == 0) {
			dress(body, belongings(body));
			body.clearFire();
		}

		double fluid = Math.max(body.getFluidHeight(FluidTags.WATER), body.getFluidHeight(FluidTags.LAVA));
		double speed = 0.0;
		if (fluid > FLOATS_AT) {
			speed = Math.min(RISE, fluid - FLOATS_AT);
		} else if (fluid == 0.0 && (!body.onGround() || body.tickCount % SETTLED_CHECK == 0)) {
			speed = Math.max(Math.min(0.0, body.getDeltaMovement().y) - FALL, -FASTEST_FALL);
		}

		if (speed != 0.0) {
			body.move(MoverType.SELF, new Vec3(0.0, speed, 0.0));
		}

		body.setDeltaMovement(0.0, speed < 0.0 && !body.onGround() ? speed : 0.0, 0.0);
	}

	/** The body wears copies; the real ones are in its belongings. */
	private static void dress(final Mannequin body, final Belongings belongings) {
		for (var entry : Inventory.EQUIPMENT_SLOT_MAPPING.int2ObjectEntrySet()) {
			EquipmentSlot slot = entry.getValue();
			ItemStack real = belongings.getItem(entry.getIntKey());
			if (slot.isArmor() && !ItemStack.isSameItemSameComponents(body.getItemBySlot(slot), real)) {
				body.setItemSlot(slot, real.copy());
			}
		}
	}
}
