package com.relto.client.mixin;

import com.relto.age.AgePalette;
import com.relto.client.ClientAgeTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dynamically overrides grass, foliage, dry foliage, and water tint colors per Age, Season, and Collapse!
 * Enables blue cobalt grass, crimson savanna grass, amber vine-canopies, violet rainforests, and smooth seasonal turns!
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	@Inject(method = "getBlockTint", at = @At("HEAD"), cancellable = true)
	private void relto$overrideAgeBlockTint(BlockPos pos, ColorResolver resolver, CallbackInfoReturnable<Integer> cir) {
		if (!ClientAgeTracker.hasActiveAge()) return;
		AgePalette.VisualColors col = ClientAgeTracker.getActiveColors();
		if (col == null) return;

		if (resolver == BiomeColors.GRASS_COLOR_RESOLVER) {
			cir.setReturnValue(col.grassRgb());
		} else if (resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER || resolver == BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER) {
			cir.setReturnValue(col.foliageRgb());
		} else if (resolver == BiomeColors.WATER_COLOR_RESOLVER) {
			cir.setReturnValue(col.waterRgb());
		}
	}
}
