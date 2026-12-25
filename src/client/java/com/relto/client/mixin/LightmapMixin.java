package com.relto.client.mixin;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums;
import com.relto.client.ClientAgeTracker;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Overrides world terrain & entity skylight brightness (skyFactor & skyLightColor) inside written Ages
 * so Eternal Day stays 100% sunlit forever (never darkening when the Overworld clock hits night!),
 * Eternal Dusk stays warm golden-hour, Eternal Night stays moonlit, and custom day speeds stay synced.
 */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapMixin {
	@Inject(method = "extract", at = @At("TAIL"))
	private void relto$overrideAgeSkylight(LightmapRenderState state, float partialTick, CallbackInfo ci) {
		if (!state.needsUpdate) return;
		if (ClientAgeTracker.isInRelto()) {
			if (ClientAgeTracker.isReltoPageEnabled(AgeEnums.ReltoPageType.PAGE_OF_ETERNAL_SUN)) {
				state.skyFactor = 1.0f;
				state.skyLightColor = new Vector3f(1.0f, 0.96f, 0.88f);
			}
			return;
		}
		if (!ClientAgeTracker.hasActiveAge()) return;
		AgeConfig cfg = ClientAgeTracker.getActiveConfig();
		if (cfg == null) return;

		AgeEnums.DayLength dl = cfg.dayLength();
		if (dl == AgeEnums.DayLength.ETERNAL_DAY) {
			state.skyFactor = 1.0f;
			state.skyLightColor = new Vector3f(1.0f, 1.0f, 1.0f);
			return;
		}
		if (dl == AgeEnums.DayLength.ETERNAL_DUSK) {
			state.skyFactor = 0.72f;
			state.skyLightColor = new Vector3f(1.0f, 0.85f, 0.68f);
			return;
		}
		if (dl == AgeEnums.DayLength.ETERNAL_NIGHT) {
			state.skyFactor = 0.24f;
			state.skyLightColor = new Vector3f(0.55f, 0.66f, 0.90f);
			return;
		}

		// Dynamic Ages (Normal, Rapid, Long): drive terrain brightness from the Age's OWN custom clock!
		float dayFrac = (ClientAgeTracker.getEffectiveSkyTime() % 24000L) / 24000.0f;
		float sunElev = (float) Math.cos((dayFrac - 0.25f) * Math.PI * 2.0);
		float factor = Math.max(0.20f, Math.min(1.0f, sunElev * 0.78f + 0.62f));
		if (cfg.worldStyle() == AgeEnums.WorldStyle.END) {
			factor = Math.max(factor, 0.62f);
		}
		state.skyFactor = factor;
		state.skyLightColor = new Vector3f(
			0.62f + 0.38f * factor,
			0.70f + 0.30f * factor,
			0.86f + 0.14f * factor
		);
	}
}
