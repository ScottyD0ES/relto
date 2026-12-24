package com.relto.mixin;

import com.relto.age.AgeState;
import com.relto.age.ReltoSavedData;
import com.relto.gameplay.HostilityEcology;
import com.relto.world.AgeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;

@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {
	@Shadow @Final private ServerLevel level;

	@Inject(method = "interactWithBlocks", at = @At("HEAD"))
	private void relto$protectSanctuariesAndTrackBlast(List<BlockPos> positions, CallbackInfo ci) {
		positions.removeIf(pos -> HostilityEcology.isProtectedFromExplosion(this.level, pos));

		// TNT / Creeper blasts inside an Age also drain Age sustainability!
		if (!positions.isEmpty()) {
			Optional<AgeState> opt = AgeManager.getAgeForLevel(this.level);
			if (opt.isPresent() && !opt.get().isCollapsed()) {
				AgeState st = opt.get();
				st.drainStability(Math.min(4.0f, positions.size() * 0.08f));
				ReltoSavedData.get(this.level.getServer()).setDirty();
				if (st.isCollapsed()) {
					AgeManager.collapseAndPurgeAge(this.level.getServer(), st);
				}
			}
		}
	}
}
