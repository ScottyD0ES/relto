package com.relto.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums;
import com.relto.age.AgePalette;
import com.relto.client.ClientAgeTracker;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.MoonPhase;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drives dynamic alien sky colors, custom planetary day/night speed, seasonal day lengths,
 * and 0-3 real Suns & 0-3 real Moons rendered in the sky of every Age!
 */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
	@Shadow
	private void renderSun(RenderPass pass, float alpha, PoseStack poseStack) {}

	@Shadow
	private void renderMoon(RenderPass pass, MoonPhase phase, float alpha, PoseStack poseStack) {}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void relto$overrideSkyState(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
		// Uru Relto Page sky upgrades on the Relto Sanctuary island!
		if (ClientAgeTracker.isInRelto()) {
			if (ClientAgeTracker.isReltoPageEnabled(AgeEnums.ReltoPageType.PAGE_OF_ETERNAL_SUN)) {
				state.sunAngle = 0.22f; // Warm golden afternoon sun
				state.moonAngle = 0.22f + (float) Math.PI;
				state.skyColor = new Vector3f(0.48f, 0.72f, 0.98f);
				state.sunriseAndSunsetColor = new Vector4f(1.0f, 0.84f, 0.56f, 0.48f);
				state.starBrightness = 0.0f;
				return;
			}
			if (ClientAgeTracker.isReltoPageEnabled(AgeEnums.ReltoPageType.PAGE_OF_AURORAS)) {
				double wave = Math.sin(ClientAgeTracker.getAnimTicks() * 0.025);
				float ar = (float) (0.14 + 0.14 * (wave * 0.5 + 0.5));
				float ag = (float) (0.62 + 0.22 * (1.0 - (wave * 0.5 + 0.5)));
				float ab = (float) (0.76 + 0.16 * (wave * 0.5 + 0.5));
				state.sunriseAndSunsetColor = new Vector4f(ar, ag, ab, 0.78f);
				state.starBrightness = Math.max(state.starBrightness, 0.85f);
				return;
			}
			return;
		}
		if (!ClientAgeTracker.hasActiveAge()) return;
		AgeConfig cfg = ClientAgeTracker.getActiveConfig();
		AgePalette.VisualColors col = ClientAgeTracker.getActiveColors();
		if (cfg == null || col == null) return;

		// Compute smooth celestial angle from the Age's own custom day/night clock (0..24000)
		long skyTime = cfg.dayLength().fixed ? cfg.dayLength().fixedTime : (ClientAgeTracker.getEffectiveSkyTime() % 24000L);
		float dayFrac = skyTime / 24000.0f;
		float radAngle = (dayFrac - 0.25f) * (float) (Math.PI * 2.0);
		state.sunAngle = radAngle;
		state.moonAngle = radAngle + (float) Math.PI;
		state.starAngle = radAngle;

		// Daylight brightness factor (Eternal Day stays 100% sunlit noon forever!)
		float sunElev = (float) Math.cos(radAngle);
		float dayBright;
		if (cfg.dayLength() == AgeEnums.DayLength.ETERNAL_DAY) {
			dayBright = 1.0f;
		} else if (cfg.dayLength() == AgeEnums.DayLength.ETERNAL_DUSK) {
			dayBright = 0.72f;
		} else if (cfg.dayLength() == AgeEnums.DayLength.ETERNAL_NIGHT) {
			dayBright = 0.18f;
		} else {
			dayBright = Math.max(0.16f, Math.min(1.0f, sunElev * 0.75f + 0.58f));
		}
		if (cfg.worldStyle() == AgeEnums.WorldStyle.END) {
			dayBright = Math.max(dayBright, 0.65f);
		}

		float sr = (((col.skyRgb() >> 16) & 0xFF) / 255.0f) * dayBright;
		float sg = (((col.skyRgb() >> 8) & 0xFF) / 255.0f) * dayBright;
		float sb = ((col.skyRgb() & 0xFF) / 255.0f) * dayBright;
		state.skyColor = new Vector3f(sr, sg, sb);

		// Vibrant horizon glow (Mars orange-red, Crimson Savanna peach, Benthusi coral-pink!)
		float hr = ((col.horizonRgb() >> 16) & 0xFF) / 255.0f;
		float hg = ((col.horizonRgb() >> 8) & 0xFF) / 255.0f;
		float hb = (col.horizonRgb() & 0xFF) / 255.0f;
		float horizonAlpha = (cfg.primaryBiome() == AgeEnums.PrimaryBiome.CRIMSON_SAVANNA
			|| cfg.primaryBiome() == AgeEnums.PrimaryBiome.RED_WASTELAND
			|| cfg.dayLength() == AgeEnums.DayLength.ETERNAL_DUSK) ? 0.72f : 0.35f;
		state.sunriseAndSunsetColor = new Vector4f(hr, hg, hb, horizonAlpha);

		// Stars shine vividly at night, on End worlds, on Starfall weather, or on high Cosmos Drift (never during Eternal Day unless Starfall!)
		float baseStars = (cfg.dayLength() == AgeEnums.DayLength.ETERNAL_DAY)
			? 0.0f
			: Math.max(0.0f, (0.35f - sunElev) * 1.4f);
		if (cfg.worldStyle() == AgeEnums.WorldStyle.END
			|| ClientAgeTracker.getActiveWeather() == AgeEnums.WeatherType.STARFALL
			|| (cfg.cosmosDrift() >= 65 && cfg.dayLength() != AgeEnums.DayLength.ETERNAL_DAY)) {
			baseStars = Math.max(baseStars, 0.75f);
		}
		state.starBrightness = Math.min(1.0f, baseStars);
	}

	@Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
	private void relto$renderExtraSunsAndMoons(
		RenderPass pass, PoseStack poseStack, float sunAngle, float moonAngle, float starAngle,
		MoonPhase moonPhase, float rainBrightness, float starBrightness, CallbackInfo ci
	) {
		if (!ClientAgeTracker.hasActiveAge()) return;
		AgeConfig cfg = ClientAgeTracker.getActiveConfig();
		if (cfg == null) return;

		int suns = cfg.resolvedSuns();
		int moons = cfg.resolvedMoons();
		float alpha = Math.max(0.25f, 1.0f - rainBrightness * 0.7f);

		// Extra Suns (2nd and 3rd suns at offset tilted orbits & varied sizes!)
		for (int i = 1; i < suns; i++) {
			poseStack.pushPose();
			poseStack.rotateDegrees(Axis.YP, -90.0f + i * 28.0f);
			poseStack.rotate(Axis.XP, sunAngle + i * 0.42f);
			poseStack.rotateDegrees(Axis.ZP, i * 14.0f);
			float scale = (i == 1) ? 0.62f : 1.35f;
			poseStack.scale(scale, 1.0f, scale);
			renderSun(pass, alpha, poseStack);
			poseStack.popPose();
		}

		// Extra Moons (2nd and 3rd moons at tilted orbits & varied phases/sizes!)
		MoonPhase[] phases = MoonPhase.values();
		for (int i = 1; i < moons; i++) {
			poseStack.pushPose();
			poseStack.rotateDegrees(Axis.YP, -90.0f - i * 34.0f);
			poseStack.rotate(Axis.XP, moonAngle - i * 0.55f);
			poseStack.rotateDegrees(Axis.ZP, -i * 18.0f);
			float scale = (i == 1) ? 1.45f : 0.75f;
			poseStack.scale(scale, 1.0f, scale);
			MoonPhase altPhase = phases[(moonPhase.ordinal() + i * 3) % phases.length];
			renderMoon(pass, altPhase, alpha, poseStack);
			poseStack.popPose();
		}
	}
}
