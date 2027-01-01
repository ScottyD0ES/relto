package com.relto.client.mixin;

import com.relto.client.ClientAgeTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dynamically overrides grass, foliage, dry foliage, and water tint colors on Relto (cobalt-blue meadow!)
 * and per custom Age, Season, and Collapse!
 * Delegates to thread-safe ClientAgeTracker live ARGB getters (paired with BiomeMixin & BiomeColorsMixin).
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	@Inject(method = "getBlockTint", at = @At("HEAD"), cancellable = true)
	private void relto$overrideGetBlockTint(BlockPos pos, ColorResolver resolver, CallbackInfoReturnable<Integer> cir) {
		relto$resolveCustomTint(resolver, cir);
	}

	@Inject(method = "calculateBlockTint", at = @At("HEAD"), cancellable = true)
	private void relto$overrideCalculateBlockTint(BlockPos pos, ColorResolver resolver, CallbackInfoReturnable<Integer> cir) {
		relto$resolveCustomTint(resolver, cir);
	}

	@Unique
	private void relto$resolveCustomTint(ColorResolver resolver, CallbackInfoReturnable<Integer> cir) {
		int c = 0;
		if (resolver == BiomeColors.GRASS_COLOR_RESOLVER) {
			c = ClientAgeTracker.resolveLiveGrassArgb();
		} else if (resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER || resolver == BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER) {
			c = ClientAgeTracker.resolveLiveFoliageArgb();
		} else if (resolver == BiomeColors.WATER_COLOR_RESOLVER) {
			c = ClientAgeTracker.resolveLiveWaterArgb();
		}
		if (c != 0) {
			cir.setReturnValue(c);
		}
	}
}
