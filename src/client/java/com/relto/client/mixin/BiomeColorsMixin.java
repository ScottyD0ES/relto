package com.relto.client.mixin;

import com.relto.client.ClientAgeTracker;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Intercepts BiomeColors.getAverage*Color directly so any custom BlockAndTintGetter
 * (including Sodium LevelSlice and fluid/particle renderers) receives Relto & custom Age tints!
 */
@Mixin(BiomeColors.class)
public abstract class BiomeColorsMixin {
	@Inject(method = "getAverageGrassColor", at = @At("HEAD"), cancellable = true)
	private static void relto$overrideAverageGrass(BlockAndTintGetter getter, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		int c = ClientAgeTracker.resolveLiveGrassArgb();
		if (c != 0) cir.setReturnValue(c);
	}

	@Inject(method = "getAverageFoliageColor", at = @At("HEAD"), cancellable = true)
	private static void relto$overrideAverageFoliage(BlockAndTintGetter getter, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		int c = ClientAgeTracker.resolveLiveFoliageArgb();
		if (c != 0) cir.setReturnValue(c);
	}

	@Inject(method = "getAverageDryFoliageColor", at = @At("HEAD"), cancellable = true)
	private static void relto$overrideAverageDryFoliage(BlockAndTintGetter getter, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		int c = ClientAgeTracker.resolveLiveFoliageArgb();
		if (c != 0) cir.setReturnValue(c);
	}

	@Inject(method = "getAverageWaterColor", at = @At("HEAD"), cancellable = true)
	private static void relto$overrideAverageWater(BlockAndTintGetter getter, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		int c = ClientAgeTracker.resolveLiveWaterArgb();
		if (c != 0) cir.setReturnValue(c);
	}
}
