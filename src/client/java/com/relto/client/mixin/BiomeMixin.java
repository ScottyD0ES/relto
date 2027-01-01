package com.relto.client.mixin;

import com.relto.client.ClientAgeTracker;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-only Biome color intercept:
 * Overrides grass, foliage, dry-foliage, and water colors directly on Biome so BOTH
 * Vanilla Minecraft AND Sodium/Iris/Embeddium (whose BiomeColorCache bypasses ClientLevel.getBlockTint)
 * render Relto's cobalt-blue meadow and every custom Age's exact tinted foliage & grass!
 */
@Mixin(Biome.class)
public abstract class BiomeMixin {
	@Inject(method = "getGrassColor", at = @At("HEAD"), cancellable = true)
	private void relto$overrideGrassColor(double x, double z, CallbackInfoReturnable<Integer> cir) {
		int c = ClientAgeTracker.resolveLiveGrassArgb();
		if (c != 0) cir.setReturnValue(c);
	}

	@Inject(method = "getFoliageColor", at = @At("HEAD"), cancellable = true)
	private void relto$overrideFoliageColor(CallbackInfoReturnable<Integer> cir) {
		int c = ClientAgeTracker.resolveLiveFoliageArgb();
		if (c != 0) cir.setReturnValue(c);
	}

	@Inject(method = "getDryFoliageColor", at = @At("HEAD"), cancellable = true)
	private void relto$overrideDryFoliageColor(CallbackInfoReturnable<Integer> cir) {
		int c = ClientAgeTracker.resolveLiveFoliageArgb();
		if (c != 0) cir.setReturnValue(c);
	}

	@Inject(method = "getWaterColor", at = @At("HEAD"), cancellable = true)
	private void relto$overrideWaterColor(CallbackInfoReturnable<Integer> cir) {
		int c = ClientAgeTracker.resolveLiveWaterArgb();
		if (c != 0) cir.setReturnValue(c);
	}
}
