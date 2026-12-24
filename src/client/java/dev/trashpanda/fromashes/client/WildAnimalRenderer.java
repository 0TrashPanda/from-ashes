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
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/** Draws our own animals. They differ in shape and texture only. */
final class WildAnimalRenderer extends MobRenderer<WildAnimal, WildAnimalRenderer.State, WildAnimalModel> {
	private static final float PIXEL = 1.0F / 16.0F;

	private final WildAnimalModel adult;
	private final WildAnimalModel young;
	private final Identifier coat;
	private final Identifier maleCoat;
	private final Identifier youngCoat;

	private WildAnimalRenderer(final EntityRendererProvider.Context context, final String name, final boolean malesLookDifferent, final float shadow) {
		super(context, model(context, name), shadow);
		this.adult = this.model;
		this.young = model(context, name + "_young");
		this.coat = texture(name);
		this.maleCoat = malesLookDifferent ? texture(name + "_male") : this.coat;
		this.youngCoat = texture(name + "_young");
	}

	/** Needs animal_models/name.json and name_young.json, and textures with the same names. */
	static void register(final String name, final boolean malesLookDifferent, final float shadow) {
		for (String each : new String[] {name, name + "_young"}) {
			ModelLayerRegistry.registerModelLayer(layer(each), () -> AnimalShape.read(each).build());
		}

		EntityRendererProvider<WildAnimal> provider = context -> new WildAnimalRenderer(context, name, malesLookDifferent, shadow);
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
		state.antlers = animal.antlers();
		state.fallen = state.deathTime <= 0.0F ? 0.0F : Math.min(1.0F, Mth.sqrt((state.deathTime - 1.0F) / 20.0F * 1.6F));
		for (Posture posture : Posture.values()) {
			state.poses.put(posture.pose(), animal.pose(posture, partialTicks) * (1.0F - state.fallen));
		}
	}

	@Override
	public void submit(final State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		this.model = state.isBaby ? this.young : this.adult;
		super.submit(state, poseStack, collector, camera);
	}

	/** Vanilla tips a body over its feet, so that half of it is in the ground. This lays it down on its side, where it stood. */
	@Override
	protected void setupRotations(final State state, final PoseStack poseStack, final float bodyRot, final float scale) {
		super.setupRotations(state, poseStack, bodyRot, scale);
		if (state.fallen > 0.0F) {
			float[] lies = this.model.shape().lies();
			poseStack.translate(lies[0] * PIXEL * state.fallen, -lies[1] * PIXEL * state.fallen, 0.0F);
		}
	}

	@Override
	public Identifier getTextureLocation(final State state) {
		return state.isBaby ? this.youngCoat : state.male ? this.maleCoat : this.coat;
	}

	static final class State extends LivingEntityRenderState {
		/** How far it is into each pose, by its name. */
		final Map<String, Float> poses = new HashMap<>();
		/** 0 on its feet, 1 on its side. */
		float fallen;
		boolean male;
		Antlers antlers = Antlers.NONE;

		float pose(final String name) {
			return this.poses.getOrDefault(name, 0.0F);
		}
	}
}
