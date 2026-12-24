package dev.trashpanda.fromashes.material;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * What something is made of. Materials are data ({@code data/<namespace>/from-ashes/material}), so later ages and other mods
 * can add them without code. The properties are independent on purpose: a sharp material can be a fragile one.
 *
 * @param hardness  0 to 1, how well it resists wear and how slowly it can be ground
 * @param toughness 0 to 1, how well it survives blows without breaking
 * @param sharpness 0 to 1, how keen an edge it takes, and how well it flakes
 * @param color     RGB used to tint items
 */
public record Material(float hardness, float toughness, float sharpness, int color) {
	private static final Codec<Float> FRACTION = Codec.floatRange(0.0F, 1.0F);
	private static final Codec<Integer> HEX_COLOR = Codec.STRING.comapFlatMap(Material::parseColor, color -> String.format("#%06x", color));

	public static final Codec<Material> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		FRACTION.fieldOf("hardness").forGetter(Material::hardness),
		FRACTION.fieldOf("toughness").forGetter(Material::toughness),
		FRACTION.fieldOf("sharpness").forGetter(Material::sharpness),
		HEX_COLOR.fieldOf("color").forGetter(Material::color)
	).apply(instance, Material::new));

	public static Component name(final Holder<Material> material) {
		return material.unwrapKey()
			.map(key -> Component.translatable(Util.makeDescriptionId("material", key.identifier())))
			.orElseGet(() -> Component.translatable("material.from-ashes.unknown"));
	}

	private static DataResult<Integer> parseColor(final String text) {
		try {
			if (text.length() == 7 && text.charAt(0) == '#') {
				return DataResult.success(Integer.parseInt(text.substring(1), 16));
			}
		} catch (NumberFormatException e) {
			// reported below
		}

		return DataResult.error(() -> "Expected a color like #a0b1c2, got " + text);
	}
}
