package dev.trashpanda.fromashes.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** Colours a grey item texture with the material of the item, or of one part of a tool. */
public record MaterialTint(Part part) implements ItemTintSource {
	public static final MapCodec<MaterialTint> CODEC = Part.CODEC.optionalFieldOf("part", Part.WHOLE).xmap(MaterialTint::new, MaterialTint::part);
	private static final int UNKNOWN = 0xFF9A9A9A;

	@Override
	public int calculate(final ItemStack stack, final @Nullable ClientLevel level, final @Nullable LivingEntity owner) {
		Holder<Material> material = this.part.find(stack);
		return material == null ? UNKNOWN : 0xFF000000 | material.value().color();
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
