package com.relto.client.mixin;

import com.relto.age.AgePalette;
import com.relto.client.ClientAgeTracker;
import com.relto.world.AgeManager;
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
 * Returns full opaque ARGB (0xFF000000 | rgb) as required by Minecraft 26.4.1 tint pipeline.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	@Unique
	private static final int RELTO_GRASS_ARGB = 0xFF1652CC;
	@Unique
	private static final int RELTO_FOLIAGE_ARGB = 0xFF1F65E0;
	@Unique
	private static final int RELTO_WATER_ARGB = 0xFF2E7CE8;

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
		ClientLevel self = (ClientLevel) (Object) this;
		if (ClientAgeTracker.isInRelto() || self.dimension().equals(AgeManager.RELTO_DIM)) {
			if (resolver == BiomeColors.GRASS_COLOR_RESOLVER) {
				cir.setReturnValue(RELTO_GRASS_ARGB);
			} else if (resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER || resolver == BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER) {
				cir.setReturnValue(RELTO_FOLIAGE_ARGB);
			} else if (resolver == BiomeColors.WATER_COLOR_RESOLVER) {
				cir.setReturnValue(RELTO_WATER_ARGB);
			}
			return;
		}

		if (!ClientAgeTracker.hasActiveAge()) return;
		AgePalette.VisualColors col = ClientAgeTracker.getActiveColors();
		if (col == null) return;

		if (resolver == BiomeColors.GRASS_COLOR_RESOLVER) {
			cir.setReturnValue(0xFF000000 | (col.grassRgb() & 0xFFFFFF));
		} else if (resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER || resolver == BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER) {
			cir.setReturnValue(0xFF000000 | (col.foliageRgb() & 0xFFFFFF));
		} else if (resolver == BiomeColors.WATER_COLOR_RESOLVER) {
			cir.setReturnValue(0xFF000000 | (col.waterRgb() & 0xFFFFFF));
		}
	}
}
