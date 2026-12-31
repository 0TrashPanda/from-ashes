package dev.trashpanda.fromashes.butchering;

import com.mojang.serialization.Codec;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.food.Spoiling;
import dev.trashpanda.fromashes.wildlife.Ways;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Dead animals stay where they fell until somebody takes them apart, piece by piece, or drags them home. */
public final class Butchering implements AshesModule {
	public static final Item RAW_HIDE = Ashes.item("raw_hide", Item::new, new Item.Properties());
	/** The hide of a large animal in one piece. */
	public static final Item LARGE_RAW_HIDE = Ashes.item("large_raw_hide", Item::new, new Item.Properties());
	/** Whatever does what fat does, for hides and more. Oils and other fats can join. */
	public static final TagKey<Item> WORKS_AS_FAT = Ashes.itemTag("works_as_fat");
	/** Goes bad, unless it is melted in a pot. */
	public static final Item FAT = Ashes.item("fat", Item::new, new Item.Properties());
	public static final Item TENDON = Ashes.item("tendon", Item::new, new Item.Properties());

	private static final AttachmentType<Carcass> CARCASS = AttachmentRegistry.createPersistent(Ashes.id("carcass"), Carcass.CODEC);
	/** Tells the client that this animal is not about to vanish. */
	private static final AttachmentType<Boolean> LIES_DEAD = AttachmentRegistry.create(Ashes.id("lies_dead"),
		builder -> builder.persistent(Codec.BOOL).syncWith(ByteBufCodecs.BOOL.cast(), AttachmentSyncPredicate.all()));
	private static final AttachmentType<Long> NEXT_STROKE = AttachmentRegistry.create(Ashes.id("next_stroke"));

	/** Holding use repeats every four ticks. */
	private static final int STROKE = 4;
	private static final int DECAY_CHECK = 200;
	/** What is left when nobody came for the rest. */
	private static final Set<Item> LASTS = Set.of(Items.BONE, Wildlife.ANTLER, Wildlife.MOOSE_ANTLER, Wildlife.BOAR_TUSK, Wildlife.CLAW);
	private static final DustParticleOptions BLOOD = new DustParticleOptions(0x701A14, 0.8F);

	private static final Set<Mob> LOADED = new HashSet<>();

	@Override
	public void initialize() {
		Dragging.initialize();
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> use(player, hand, entity));
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (isCarcass(entity)) {
				LOADED.add((Mob) entity);
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> LOADED.remove(entity));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOADED.clear());
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.getGameTime() % DECAY_CHECK == 0) {
				List.copyOf(LOADED).stream().filter(mob -> mob.level() == level && mob.getAttached(CARCASS).fallenApart(level.getOverworldClockTime()))
					.forEach(mob -> fallApart(level, mob));
			}
		});
	}

	public static boolean isCarcass(final Entity entity) {
		return entity instanceof Mob && entity.hasAttached(LIES_DEAD);
	}

	/** Called when an animal would drop its loot. Returns whether its body stays instead. */
	public static boolean leaveCarcass(final LivingEntity entity) {
		if (!AshesConfig.get().butchering || !(entity instanceof Mob mob) || !Cuts.has(mob.getType()) || !(mob.level() instanceof ServerLevel level)) {
			return false;
		}

		mob.setAttached(CARCASS, new Carcass(level.getOverworldClockTime(), List.of(), 0));
		mob.setAttached(LIES_DEAD, true);
		mob.setPersistenceRequired();
		LOADED.add(mob);
		return true;
	}

	/** The nearest dead animal with meat on it, for those that like it raw. */
	public static @Nullable Mob nearestWithMeat(final Entity to, final double range) {
		return withMeat(to, range).findFirst().orElse(null);
	}

	/** The same, without those that lie behind a fence. */
	public static @Nullable Mob nearestToEat(final Mob eater, final double range) {
		return withMeat(eater, range).limit(3).filter(mob -> Ways.canGetTo(eater, mob)).findFirst().orElse(null);
	}

	private static Stream<Mob> withMeat(final Entity to, final double range) {
		return LOADED.stream().filter(mob -> mob != to && mob.level() == to.level() && mob.distanceToSqr(to) < range * range && meat(mob) >= 0)
			.sorted(Comparator.comparingDouble(mob -> mob.distanceToSqr(to)));
	}

	public static boolean hasMeat(final Mob mob) {
		return !mob.isRemoved() && meat(mob) >= 0;
	}

	/** Takes some meat away and returns it. */
	public static ItemStack eatFrom(final Mob mob) {
		int part = meat(mob);
		if (part < 0) {
			return ItemStack.EMPTY;
		}

		ItemStack eaten = stack(mob, part);
		remove(mob, part);
		return eaten;
	}

	private static int meat(final Mob mob) {
		Carcass carcass = mob.getAttached(CARCASS);
		List<Cuts.Cut> parts = Cuts.of(mob).parts();
		for (int part = 0; part < parts.size(); part++) {
			if (!carcass.gone().contains(part) && Spoiling.life(new ItemStack(parts.get(part).item())) > 0) {
				return part;
			}
		}

		return -1;
	}

	private static InteractionResult use(final Player player, final InteractionHand hand, final Entity entity) {
		if (!isCarcass(entity) || player.isSpectator()) {
			return InteractionResult.PASS;
		}

		if (!(player instanceof ServerPlayer worker) || hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.SUCCESS;
		}

		Mob mob = (Mob) entity;
		ItemStack tool = player.getMainHandItem();
		if (player.isSecondaryUseActive()) {
			Dragging.toggle(worker, mob, Cuts.of(mob).drag());
		} else if (tool.is(CuttingTools.TAG)) {
			cut(worker, mob, tool);
		} else {
			worker.sendOverlayMessage(Component.translatable("message.from-ashes.butchering.how"));
		}

		return InteractionResult.SUCCESS;
	}

	private static void cut(final ServerPlayer player, final Mob mob, final ItemStack tool) {
		ServerLevel level = player.level();
		if (level.getGameTime() < player.getAttachedOrElse(NEXT_STROKE, 0L)) {
			return;
		}

		player.setAttached(NEXT_STROKE, level.getGameTime() + STROKE - 1);
		List<Cuts.Cut> parts = Cuts.of(mob).parts();
		Carcass carcass = mob.getAttached(CARCASS).stroke();
		mob.setAttached(CARCASS, carcass);
		Vec3 middle = mob.getBoundingBox().getCenter();
		if (carcass.work() % 2 == 0) {
			level.playSound(null, mob.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.5F, 0.6F + 0.2F * level.getRandom().nextFloat());
			level.sendParticles(BLOOD, middle.x, mob.getY() + 0.3, middle.z, 2, 0.2, 0.1, 0.2, 0.0);
		}

		if (carcass.work() < Carcass.STROKES) {
			return;
		}

		int part = carcass.next(parts.size());
		give(player, mob, stack(mob, part));
		player.sendOverlayMessage(Component.translatable("message.from-ashes.butchering.progress", carcass.gone().size() + 1, parts.size()));
		CuttingTools.wear(tool, player);
		remove(mob, part);
	}

	private static ItemStack stack(final Mob mob, final int part) {
		Cuts.Cut cut = Cuts.of(mob).parts().get(part);
		ItemStack stack = new ItemStack(cut.item(), cut.count());
		Spoiling.dateFrom(stack, mob.getAttached(CARCASS).died());
		return stack;
	}

	private static void give(final ServerPlayer player, final Mob mob, final ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			mob.spawnAtLocation(player.level(), stack);
		}

		player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, 1.2F);
	}

	private static void remove(final Mob mob, final int part) {
		Carcass left = mob.getAttached(CARCASS).without(part);
		mob.setAttached(CARCASS, left);
		if (left.next(Cuts.of(mob).parts().size()) < 0) {
			vanish((ServerLevel) mob.level(), mob);
		}
	}

	private static void fallApart(final ServerLevel level, final Mob mob) {
		List<Cuts.Cut> parts = Cuts.of(mob).parts();
		for (int part = 0; part < parts.size(); part++) {
			Cuts.Cut cut = parts.get(part);
			if (LASTS.contains(cut.item()) && !mob.getAttached(CARCASS).gone().contains(part)) {
				mob.spawnAtLocation(level, new ItemStack(cut.item(), cut.count()));
			}
		}

		vanish(level, mob);
	}

	private static void vanish(final ServerLevel level, final Mob mob) {
		Vec3 middle = mob.getBoundingBox().getCenter();
		level.sendParticles(ParticleTypes.POOF, middle.x, mob.getY() + 0.2, middle.z, 8, 0.3, 0.1, 0.3, 0.01);
		mob.remove(Entity.RemovalReason.KILLED);
	}
}
