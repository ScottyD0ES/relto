package com.relto.client.mixin;

import com.relto.age.AgePalette;
import com.relto.client.ClientAgeTracker;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dynamically overrides fog color and density per Age, Season, Weather, and Collapse Stage!
 */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void relto$applyAgeFog(
		Camera camera, int renderDistance, DeltaTracker deltaTracker, float darkenWorldAmount,
		ClientLevel level, boolean isFoggy, CallbackInfoReturnable<FogData> cir
	) {
		if (!ClientAgeTracker.hasActiveAge()) return;
		AgePalette.VisualColors col = ClientAgeTracker.getActiveColors();
		FogData fog = cir.getReturnValue();
		if (col == null || fog == null) return;

		float dayFrac = (ClientAgeTracker.getEffectiveSkyTime() % 24000L) / 24000.0f;
		float sunElev = (float) Math.cos((dayFrac - 0.25f) * Math.PI * 2.0);
		float bright = Math.max(0.22f, Math.min(1.0f, sunElev * 0.70f + 0.60f));

		float r = (((col.fogRgb() >> 16) & 0xFF) / 255.0f) * bright;
		float g = (((col.fogRgb() >> 8) & 0xFF) / 255.0f) * bright;
		float b = ((col.fogRgb() & 0xFF) / 255.0f) * bright;

		fog.color = new Vector4f(r, g, b, 1.0f);
		float viewDist = Math.max(48.0f, renderDistance * 16.0f);
		fog.environmentalStart = Math.min(fog.environmentalStart, viewDist * col.fogStartFactor());
		fog.environmentalEnd = Math.min(fog.environmentalEnd, viewDist * col.fogEndFactor());
		fog.skyEnd = Math.min(fog.skyEnd, viewDist * Math.min(1.0f, col.fogEndFactor() + 0.15f));
	}
}
