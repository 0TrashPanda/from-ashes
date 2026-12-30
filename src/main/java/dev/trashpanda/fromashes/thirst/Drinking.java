package dev.trashpanda.fromashes.thirst;

import dev.trashpanda.fromashes.climate.SnowCover;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Getting water: from cupped hands, or in something that holds it. Rain counts, see {@link Rain}. */
public final class Drinking {
	public static final DataComponentType<WaterQuality> WATER = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("water"),
		new DataComponentType.Builder<WaterQuality>().persistent(WaterQuality.CODEC).networkSynchronized(WaterQuality.STREAM_CODEC).build());
	/** What is left in a container that holds more than one drink. */
	static final DataComponentType<Integer> AMOUNT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("water_amount"),
		new DataComponentType.Builder<Integer>().persistent(ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
	public static final WaterItem WATER_BOWL = Ashes.item("water_bowl", WaterItem::new, new Item.Properties().stacksTo(1)
		.component(WATER, WaterQuality.FRESH)
		.component(DataComponents.CONSUMABLE, Consumable.builder().animation(ItemUseAnimation.DRINK).sound(SoundEvents.GENERIC_DRINK).hasConsumeParticles(false).build()));
	public static final WaterCarrierItem WATERSKIN = carrier("waterskin", 4);
	/** Holds less than a skin, but can stand on a fire. */
	public static final WaterCarrierItem JUG = carrier("jug", 3);
	/** A bowl holds this much, a cupped hand one. */
	static final int BOWL = 6;
	/** Ticks between two handfuls. */
	public static final int SIP = 10;

	private static final AttachmentType<Long> NEXT_SIP = AttachmentRegistry.create(Ashes.id("next_sip"));

	private Drinking() {
	}

	private static WaterCarrierItem carrier(final String name, final int bowls) {
		return Ashes.item(name, properties -> new WaterCarrierItem(properties, bowls), new Item.Properties().stacksTo(1)
			.component(DataComponents.CONSUMABLE, Consumable.builder().animation(ItemUseAnimation.DRINK).sound(SoundEvents.GENERIC_DRINK).hasConsumeParticles(false).build()));
	}

	static void initialize() {
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Ashes.id("boiling"), BoilingRecipe.SERIALIZER);
		PayloadTypeRegistry.serverboundPlay().register(Sip.TYPE, Sip.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Sip.TYPE, (sip, context) -> sip(context.player()));
		UseItemCallback.EVENT.register(Drinking::fillBowl);
		UseBlockCallback.EVENT.register(Drinking::scoopSnow);
	}

	/** The water the player looks at within reach, if nothing is in front of it. */
	public static @Nullable BlockHitResult waterInSight(final Player player) {
		if (player.isUnderWater()) {
			return null;
		}

		Vec3 eyes = player.getEyePosition();
		Vec3 end = eyes.add(player.getLookAngle().scale(player.blockInteractionRange()));
		BlockHitResult hit = player.level().clip(new ClipContext(eyes, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
		return hit.getType() == HitResult.Type.BLOCK && player.level().getFluidState(hit.getBlockPos()).is(FluidTags.WATER) ? hit : null;
	}

	/** Whether the player could drink from their hands now. The client asks before it bothers the server. */
	public static boolean canSip(final Player player) {
		return Thirst.affects(player) && player.getMainHandItem().isEmpty()
			&& Thirst.shown(player) < ThirstMath.FULL && (waterInSight(player) != null || Rain.fallsOn(player));
	}

	/** Ticks between two handfuls here. */
	public static int sipTakes(final Player player) {
		return waterInSight(player) != null ? SIP : Rain.takes(player);
	}

	/** A little early is fine: packets do not arrive evenly. */
	static int early(final int ticks) {
		return ticks - ticks / 5;
	}

	public static void sip(final ServerPlayer player) {
		if (!canSip(player) || player.level().getGameTime() < player.getAttachedOrElse(NEXT_SIP, 0L)) {
			return;
		}

		BlockHitResult hit = waterInSight(player);
		player.setAttached(NEXT_SIP, player.level().getGameTime() + early(sipTakes(player)));
		Vec3 at = hit != null ? hit.getLocation() : player.getEyePosition().add(player.getLookAngle().scale(0.4));
		player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.5F,
			0.9F + 0.2F * player.getRandom().nextFloat());
		player.level().sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.1, at.z, 6, 0.15, 0.0, 0.15, 0.0);
		Thirst.drink(player, hit == null ? WaterQuality.FRESH
			: WaterQuality.at(player.level(), hit.getBlockPos(), player.level().getFluidState(hit.getBlockPos())), 1.0F);
	}

	public static ItemStack bowlOf(final WaterQuality quality) {
		ItemStack bowl = new ItemStack(WATER_BOWL);
		bowl.set(WATER, quality);
		return bowl;
	}

	/** Whether this holds water that can be poured out. */
	public static boolean holdsWater(final ItemStack stack) {
		return stack.is(WATER_BOWL) || stack.getItem() instanceof WaterCarrierItem && WaterCarrierItem.amount(stack) > 0;
	}

	/** Pours one bowl of water out of what the player holds. */
	public static void pourOut(final Player player, final InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (held.getItem() instanceof WaterCarrierItem) {
			WaterCarrierItem.take(held, BOWL);
		} else {
			player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.BOWL)));
		}
	}

	private static InteractionResult fillBowl(final Player player, final Level level, final InteractionHand hand) {
		if (!player.getItemInHand(hand).is(Items.BOWL) || player.isSpectator()) {
			return InteractionResult.PASS;
		}

		BlockHitResult hit = waterInSight(player);
		if (hit == null) {
			return Rain.fallsOn(player) ? catchRain(player, level, hand) : InteractionResult.PASS;
		}

		BlockPos pos = hit.getBlockPos();
		if (!level.isClientSide()) {
			fill(player, hand, WaterQuality.at(level, pos, level.getFluidState(pos)));
			level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.8F, 0.8F);
		}

		return InteractionResult.SUCCESS;
	}

	/** Held up for a while, sip by sip. */
	private static InteractionResult catchRain(final Player player, final Level level, final InteractionHand hand) {
		if (!Rain.gathers(player)) {
			return InteractionResult.FAIL;
		}

		if (!level.isClientSide() && Rain.fillsBowl(player)) {
			fill(player, hand, WaterQuality.FRESH);
			level.playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.8F, 0.8F);
		}

		return InteractionResult.SUCCESS;
	}

	private static InteractionResult scoopSnow(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		int layers = state.is(Blocks.SNOW_BLOCK) ? SnowLayerBlock.MAX_HEIGHT : SnowCover.layers(level, pos, state);
		if (!player.getItemInHand(hand).is(Items.BOWL) || player.isSpectator() || layers == 0) {
			return InteractionResult.PASS;
		}

		if (!level.isClientSide()) {
			fill(player, hand, WaterQuality.SNOW);
			level.levelEvent(null, 2001, pos, Block.getId(Blocks.SNOW.defaultBlockState()));
			SnowCover.lay(level, pos, layers - 1);
		}

		return InteractionResult.SUCCESS;
	}

	private static void fill(final Player player, final InteractionHand hand, final WaterQuality quality) {
		player.setItemInHand(hand, ItemUtils.createFilledResult(player.getItemInHand(hand), player, bowlOf(quality)));
	}

	/** An empty hand does nothing by itself in Minecraft, so the client says when a player wants to drink. */
	public record Sip() implements CustomPacketPayload {
		public static final Type<Sip> TYPE = new Type<>(Ashes.id("sip"));
		static final StreamCodec<RegistryFriendlyByteBuf, Sip> CODEC = StreamCodec.unit(new Sip());

		@Override
		public Type<Sip> type() {
			return TYPE;
		}
	}
}
