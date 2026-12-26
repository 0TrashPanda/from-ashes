package dev.trashpanda.fromashes.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.AtlatlItem;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Colours a grey item texture with the material of the item, or of one part of a tool.
 *
 * @param loaded not of the item itself but of the spear that lies on this atlatl
 */
public record MaterialTint(Part part, boolean loaded) implements ItemTintSource {
	public static final MapCodec<MaterialTint> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		Part.CODEC.optionalFieldOf("part", Part.WHOLE).forGetter(MaterialTint::part),
		Codec.BOOL.optionalFieldOf("loaded", false).forGetter(MaterialTint::loaded)
	).apply(instance, MaterialTint::new));
	private static final int UNKNOWN = 0xFF9A9A9A;
	private static final int PLAIN_WOOD = 0xFF9C7D48;

	@Override
	public int calculate(final ItemStack stack, final @Nullable ClientLevel level, final @Nullable LivingEntity owner) {
		Holder<Material> material = this.part.find(this.loaded && owner instanceof Player player ? AtlatlItem.findSpear(player) : stack);
		if (material == null) {
			// Nobody knows what another player carries.
			return this.loaded && this.part != Part.HEAD ? PLAIN_WOOD : UNKNOWN;
		}

		return 0xFF000000 | material.value().color();
	}

	@Override
	public MapCodec<MaterialTint> type() {
		return CODEC;
	}

	public enum Part implements StringRepresentable {
		WHOLE,
		HEAD,
		HANDLE,
		BINDING;

		static final Codec<Part> CODEC = StringRepresentable.fromEnum(Part::values);

		private @Nullable Holder<Material> find(final ItemStack stack) {
			if (this == WHOLE) {
				return stack.get(Materials.MATERIAL);
			}

			ToolParts parts = stack.get(ToolItems.PARTS);
			if (parts == null) {
				return null;
			}

			return switch (this) {
				case HANDLE -> parts.handle();
				case BINDING -> parts.binding();
				default -> parts.head();
			};
		}

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}
}
