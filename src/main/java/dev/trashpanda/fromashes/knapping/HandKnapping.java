package dev.trashpanda.fromashes.knapping;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesCreativeTab;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.MaterialItem;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.equipment.Equippable;
import org.jspecify.annotations.Nullable;

/**
 * Working a shard on your leg: the shard in one hand, something to knock flakes off with in the other. The client shows it close by
 * and says where it hits, the server decides what comes off.
 */
public final class HandKnapping {
	public static final DataComponentType<KnappedShape> SHAPE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("knapped_shape"),
		new DataComponentType.Builder<KnappedShape>().persistent(KnappedShape.CODEC).networkSynchronized(KnappedShape.STREAM_CODEC).cacheEncoding().build());
	public static final MaterialItem ARROW_TIP = Ashes.item("arrow_tip", MaterialItem::new, new Item.Properties().stacksTo(32));
	/** Ticks between two blows. */
	public static final int PAUSE = 5;

	private static final ResourceKey<DamageType> FLAKE = Ashes.key(Registries.DAMAGE_TYPE, "flake");
	private static final AttachmentType<Long> NEXT_BLOW = AttachmentRegistry.create(Ashes.id("next_blow"));
	/** Softer than this it bends or crumbles, and nothing flakes. */
	private static final float FLAKES = 0.6F;
	private static final float STEADIER = 0.4F;
	private static final float CUTS = 0.5F;
	private static final float SCRATCH = 2.0F;
	private static final float LEATHER_WEARS = 0.1F;
	private static final float FLAKER_WEARS = 0.25F;

	private HandKnapping() {
	}

	static void initialize() {
		AshesCreativeTab.variants(ARROW_TIP, registries -> ARROW_TIP.variants(registries, material -> material.sharpness() >= ToolItems.MIN_USEFUL_SHARPNESS && material.hardness() >= FLAKES));
		// A piece of leather over the legs catches the flakes.
		DefaultItemComponentEvents.MODIFY.register(context -> context.modify(Items.LEATHER,
			builder -> builder.set(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.LEGS).setDamageOnHurt(false).build())));
		PayloadTypeRegistry.serverboundPlay().register(Blow.TYPE, Blow.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Stop.TYPE, Stop.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Answer.TYPE, Answer.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Blow.TYPE, (blow, context) -> strike(context.player(), blow));
		ServerPlayNetworking.registerGlobalReceiver(Stop.TYPE, (stop, context) -> stop(context.player()));
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || Flaker.of(player.getMainHandItem()) == null || !canKnap(player.getOffhandItem())) {
				return InteractionResult.PASS;
			}

			if (player instanceof ServerPlayer worker) {
				start(worker);
			}

			return InteractionResult.SUCCESS;
		});
	}

	/** A shard, or a knife blade that should become a spear head. */
	public static boolean canKnap(final ItemStack stack) {
		Holder<Material> material = stack.get(Materials.MATERIAL);
		return material != null && material.value().hardness() >= FLAKES && (stack.is(ToolItems.SHARD) || stack.is(ToolItems.KNIFE_BLADE));
	}

	/** Whether something lies over the legs. */
	public static boolean isCovered(final Player player) {
		return !player.getItemBySlot(EquipmentSlot.LEGS).isEmpty();
	}

	public static void start(final ServerPlayer player) {
		ItemStack held = player.getOffhandItem();
		Holder<Material> material = held.get(Materials.MATERIAL);
		if (material == null || !canKnap(held)) {
			return;
		}

		if (!held.has(SHAPE)) {
			long seed = player.getRandom().nextInt(62_800);
			ItemStack piece = ToolItems.SHARD.of(material, 1);
			piece.set(SHAPE, held.is(ToolItems.KNIFE_BLADE) ? KnappedShape.blade(seed) : KnappedShape.raw(seed));
			ItemStack others = held.copyWithCount(held.getCount() - 1);
			player.setItemInHand(InteractionHand.OFF_HAND, piece);
			give(player, others);
		}

		answer(player, Answer.STARTED);
	}

	public static void strike(final ServerPlayer player, final Blow blow) {
		ItemStack piece = player.getOffhandItem();
		KnappedShape shape = piece.get(SHAPE);
		Holder<Material> material = piece.get(Materials.MATERIAL);
		Flaker flaker = Flaker.of(player.getMainHandItem());
		ServerLevel level = player.level();
		if (shape == null || material == null || flaker == null || !player.isAlive() || player.isSpectator() || level.getGameTime() < player.getAttachedOrElse(NEXT_BLOW, 0L)
			|| !shape.isEdge(blow.x(), blow.y()) || !flaker.reaches(blow.y())) {
			return;
		}

		// A little early is fine: packets do not arrive evenly.
		player.setAttached(NEXT_BLOW, level.getGameTime() + PAUSE - 2);
		RandomSource random = level.getRandom();
		boolean covered = isCovered(player);
		boolean slipped = random.nextFloat() < slips(material.value()) * (covered ? STEADIER : 1.0F);
		double size = flaker.size(Math.clamp(blow.pressure(), 0.0F, 1.0F)) * (0.55 + 0.5 * material.value().sharpness());
		KnappedShape.Struck struck = shape.strike(blow.x(), blow.y(), size, slipped, random.nextInt(KnappedShape.SHADES));

		player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
		level.playSound(null, player.blockPosition(), struck.other() != null ? SoundEvents.TURTLE_EGG_CRACK : SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.PLAYERS, 0.6F,
			(flaker == Flaker.BONE ? 1.7F : 1.3F) + 0.3F * random.nextFloat());
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(ToolItems.SHARD.of(material, 1))),
			player.getX(), player.getY() + 0.7, player.getZ(), slipped ? 6 : 3, 0.2, 0.05, 0.2, 0.03);
		if (player.getMainHandItem().isDamageableItem() && random.nextFloat() < FLAKER_WEARS) {
			player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
		}

		if (struck.shape().made() == KnappedShape.Made.CRUMBS) {
			player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			answer(player, Answer.CRUMBLED);
			return;
		}

		ItemStack worked = piece.copy();
		worked.set(SHAPE, struck.shape());
		player.setItemInHand(InteractionHand.OFF_HAND, worked);
		if (struck.other() != null) {
			ItemStack half = piece.copy();
			half.set(SHAPE, struck.other());
			give(player, half);
		}

		boolean cut = false;
		if (slipped) {
			cut = !covered && random.nextFloat() < CUTS && player.hurtServer(level, level.damageSources().source(FLAKE), SCRATCH);
			if (covered) {
				wearLeather(player, random);
			}
		}

		answer(player, cut ? Answer.CUT : struck.other() != null ? Answer.BROKE : slipped ? Answer.SLIPPED : Answer.FLAKED);
	}

	/** Brittle stone does what it wants. */
	private static float slips(final Material material) {
		return Math.clamp(0.28F - 0.46F * material.toughness(), 0.03F, 0.25F);
	}

	private static void wearLeather(final ServerPlayer player, final RandomSource random) {
		ItemStack cover = player.getItemBySlot(EquipmentSlot.LEGS);
		if (cover.isDamageableItem()) {
			cover.hurtAndBreak(1, player, EquipmentSlot.LEGS);
		} else if (random.nextFloat() < LEATHER_WEARS) {
			cover.consume(1, player);
		}
	}

	/** The piece becomes what it looks like. If that is nothing yet, it stays as it is, to go on later. */
	public static void stop(final ServerPlayer player) {
		ItemStack piece = player.getOffhandItem();
		KnappedShape shape = piece.get(SHAPE);
		Holder<Material> material = piece.get(Materials.MATERIAL);
		if (shape == null || material == null) {
			return;
		}

		MaterialItem item = item(shape.made());
		if (item != null || shape.isUntouched()) {
			player.setItemInHand(InteractionHand.OFF_HAND, (item == null ? ToolItems.SHARD : item).of(material, 1));
		}
	}

	public static @Nullable MaterialItem item(final KnappedShape.Made made) {
		return switch (made) {
			case KNIFE_BLADE -> ToolItems.KNIFE_BLADE;
			case SPEAR_HEAD -> ToolItems.SPEAR_HEAD;
			case ARROW_TIP -> ARROW_TIP;
			case NOTHING, CRUMBS -> null;
		};
	}

	private static void give(final ServerPlayer player, final ItemStack stack) {
		if (!stack.isEmpty()) {
			player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
		}
	}

	private static void answer(final ServerPlayer player, final Answer answer) {
		if (ServerPlayNetworking.canSend(player, Answer.TYPE)) {
			ServerPlayNetworking.send(player, answer);
		}
	}

	/**
	 * @param x        the spot on the edge, in cells of the shape
	 * @param pressure 0 to 1, how long the player pressed
	 */
	public record Blow(int x, int y, float pressure) implements CustomPacketPayload {
		public static final Type<Blow> TYPE = new Type<>(Ashes.id("knapping_blow"));
		static final StreamCodec<ByteBuf, Blow> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Blow::x, ByteBufCodecs.VAR_INT, Blow::y, ByteBufCodecs.FLOAT, Blow::pressure, Blow::new);

		@Override
		public Type<Blow> type() {
			return TYPE;
		}
	}

	/** The player puts the work down. */
	public record Stop() implements CustomPacketPayload {
		public static final Type<Stop> TYPE = new Type<>(Ashes.id("knapping_stop"));
		static final StreamCodec<ByteBuf, Stop> CODEC = StreamCodec.unit(new Stop());

		@Override
		public Type<Stop> type() {
			return TYPE;
		}
	}

	public enum Answer implements CustomPacketPayload {
		STARTED,
		FLAKED,
		SLIPPED,
		CUT,
		BROKE,
		CRUMBLED;

		public static final Type<Answer> TYPE = new Type<>(Ashes.id("knapping_answer"));
		static final StreamCodec<ByteBuf, Answer> CODEC = ByteBufCodecs.VAR_INT.map(index -> values()[Math.clamp(index, 0, values().length - 1)], Answer::ordinal);

		@Override
		public Type<Answer> type() {
			return TYPE;
		}
	}
}
