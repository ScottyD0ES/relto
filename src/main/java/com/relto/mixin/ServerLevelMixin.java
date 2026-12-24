package com.relto.mixin;

import com.relto.world.AgeManager;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Disables vanilla NaturalSpawner monster spawning on Relto (always peaceful sanctuary)
 * and on written Ages (so Sanctuary Ages stay 100% peaceful and hostile Ages spawn ONLY
 * their world-native predators via HostilityEcology instead of random vanilla zombies!).
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@Inject(method = "isSpawningMonsters", at = @At("HEAD"), cancellable = true)
	private void relto$disableVanillaMonsterSpawning(CallbackInfoReturnable<Boolean> cir) {
		ServerLevel self = (ServerLevel) (Object) this;
		if (AgeManager.isRelto(self) || AgeManager.extractAgeId(self.dimension()) > 0) {
			cir.setReturnValue(false);
		}
	}
}
