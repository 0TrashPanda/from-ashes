package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.climate.Climate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugEntryPosition;
import net.minecraft.client.gui.components.debug.DebugGroups;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The F3 screen says which season it is and how cold the land is. Only in creative and for spectators: in survival you have to look around. */
@Mixin(DebugEntryPosition.class)
public abstract class DebugEntryPositionMixin {
	@Inject(method = "display", at = @At("TAIL"))
	private void fromAshes$climate(final DebugScreenDisplayer displayer, final @Nullable Level level, final @Nullable LevelChunk client, final @Nullable LevelChunk server, final CallbackInfo info) {
		Minecraft minecraft = Minecraft.getInstance();
		Entity camera = minecraft.getCameraEntity();
		if (camera != null && minecraft.level != null && minecraft.level.dimension() == Level.OVERWORLD && minecraft.player != null && (minecraft.player.isCreative() || minecraft.player.isSpectator())) {
			displayer.addToGroup(DebugGroups.POSITION, Climate.describe(minecraft.level, camera.blockPosition()));
		}
	}
}
