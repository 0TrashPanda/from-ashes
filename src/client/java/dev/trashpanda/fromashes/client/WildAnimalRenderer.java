package dev.trashpanda.fromashes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.wildlife.Antlers;
import dev.trashpanda.fromashes.wildlife.Posture;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;

import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** Draws our own animals. They differ in shape and texture only. */
final class WildAnimalRenderer extends MobRenderer<WildAnimal, WildAnimalRenderer.State, WildAnimalModel> {
	private static final float PIXEL = 1.0F / 16.0F;
	/** Parts of its height that are under water when it starts to lift its head, and when it holds it as high as it can. */
	private static final float DRY = 0.3F;
	private static final float DEEP = 0.6F;
	/** The shadow of a dead one, compared to when it stood. */
	private static final float LYING = 0.9F;

	private final WildAnimalModel adult;
	/** Of some kinds the males are built differently. */
	private final WildAnimalModel male;
	private final WildAnimalModel young;
	private final Identifier coat;
	private final Identifier maleCoat;
	private final @Nullable Identifier winterCoat;
	private final Identifier youngCoat;
	/** Spots of tame animals are in one of so many places. */
	private static final int LOOKS = 3;
	/** By how many generations it has lived with people, the first after one, and by look: grown, and young. */
	private final Identifier[][] tameCoats;
	private final Identifier[][] tameYoungCoats;

	private WildAnimalRenderer(final EntityRendererProvider.Context context, final String name, final boolean malesLookDifferent, final boolean winterCoat, final int tameCoats, final float shadow) {
		super(context, model(context, name), shadow);
		this.adult = this.model;
		this.male = AnimalShape.exists(name + "_male") ? model(context, name + "_male") : this.adult;
		this.young = model(context, name + "_young");
		this.coat = texture(name);
		this.maleCoat = malesLookDifferent ? texture(name + "_male") : this.coat;
		this.winterCoat = winterCoat ? texture(name + "_winter") : null;
		this.youngCoat = texture(name + "_young");
		this.tameCoats = new Identifier[tameCoats][LOOKS];
		this.tameYoungCoats = new Identifier[tameCoats][LOOKS];
		for (int generation = 0; generation < tameCoats; generation++) {
			for (int look = 0; look < LOOKS; look++) {
				String ending = "_tame" + (generation + 1) + "_" + (look + 1);
				this.tameCoats[generation][look] = texture(name + ending);
				this.tameYoungCoats[generation][look] = texture(name + "_young" + ending);
			}
		}
	}

	/**
	 * Needs animal_models/name.json and name_young.json, and textures with the same names. Males may have a coat name_male, and a body of their own with
	 * the same name when that file is there. All of them may have a coat name_winter.
	 * Tame coats are called name_tame1_1, name_young_tame1_1 and so on: the generation, then the look.
	 */
	static void register(final String name, final boolean malesLookDifferent, final boolean winterCoat, final int tameCoats, final float shadow) {
		for (String each : new String[] {name, name + "_young", name + "_male"}) {
			if (AnimalShape.exists(each)) {
				ModelLayerRegistry.registerModelLayer(layer(each), () -> AnimalShape.read(each).build());
			}
		}

		EntityRendererProvider<WildAnimal> provider = context -> new WildAnimalRenderer(context, name, malesLookDifferent, winterCoat, tameCoats, shadow);
		Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, Ashes.id(name), provider);
	}

	private static ModelLayerLocation layer(final String name) {
		return new ModelLayerLocation(Ashes.id(name), "main");
	}

	private static WildAnimalModel model(final EntityRendererProvider.Context context, final String name) {
		return new WildAnimalModel(context.bakeLayer(layer(name)), AnimalShape.read(name));
	}

	private static Identifier texture(final String name) {
		return Ashes.id("textures/entity/animal/" + name + ".png");
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(final WildAnimal animal, final State state, final float partialTicks) {
		super.extractRenderState(animal, state, partialTicks);
		state.male = animal.isMale();
		state.winter = animal.hasWinterCoat();
		state.tameness = animal.tameness();
		state.look = Math.floorMod(animal.getUUID().hashCode(), LOOKS);
		state.antlers = animal.antlers();
		state.fallen = state.deathTime <= 0.0F ? 0.0F : Math.min(1.0F, Mth.sqrt((state.deathTime - 1.0F) / 20.0F * 1.6F));
		for (Posture posture : Posture.values()) {
			state.poses.put(posture.pose(), animal.pose(posture, partialTicks) * (1.0F - state.fallen));
		}

		// The deeper the water, the higher it holds its head.
		float deep = (float) animal.getFluidHeight(FluidTags.WATER) / animal.getBbHeight();
		state.poses.put("wade", Math.clamp((deep - DRY) / (DEEP - DRY), 0.0F, 1.0F) * (1.0F - state.fallen));
	}

	@Override
	public void submit(final State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		this.model = state.isBaby ? this.young : state.male ? this.male : this.adult;
		super.submit(state, poseStack, collector, camera);
	}

	/** Vanilla tips a body over its feet, so that half of it is in the ground. This lays it down on its side, where it stood. */
	@Override
	protected void setupRotations(final State state, final PoseStack poseStack, final float bodyRot, final float scale) {
		super.setupRotations(state, poseStack, bodyRot, scale);
		if (state.fallen > 0.0F) {
			float[] lies = this.model.shape().lies();
			float size = this.model.shape().size();
			poseStack.translate(lies[0] * size * PIXEL * state.fallen, -lies[1] * size * PIXEL * state.fallen, 0.0F);
		}
	}

	/** Bodies that tip over their feet have no shadow. Ours lie where they stood, with the trunk in the middle, and seem to float without one. */
	@Override
	protected float getShadowRadius(final State state) {
		return state.fallen < 1.0F ? super.getShadowRadius(state) : LYING * this.shadowRadius * state.scale * state.ageScale;
	}

	@Override
	protected void scale(final State state, final PoseStack poseStack) {
		float size = this.model.shape().size();
		poseStack.scale(size, size, size);
	}

	@Override
	public Identifier getTextureLocation(final State state) {
		if (state.tameness > 0 && this.tameCoats.length > 0) {
			int generation = Math.min(state.tameness, this.tameCoats.length) - 1;
			return state.isBaby ? this.tameYoungCoats[generation][state.look] : this.tameCoats[generation][state.look];
		}

		return state.isBaby ? this.youngCoat : state.winter && this.winterCoat != null ? this.winterCoat : state.male ? this.maleCoat : this.coat;
	}

	static final class State extends LivingEntityRenderState {
		/** How far it is into each pose, by its name. */
		final Map<String, Float> poses = new HashMap<>();
		/** 0 on its feet, 1 on its side. */
		float fallen;
		boolean male;
		boolean winter;
		int tameness;
		int look;
		Antlers antlers = Antlers.NONE;

		float pose(final String name) {
			return this.poses.getOrDefault(name, 0.0F);
		}
	}
}
