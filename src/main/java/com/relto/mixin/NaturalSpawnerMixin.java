package com.relto.mixin;

import com.relto.world.AgeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks vanilla NaturalSpawner monster spawning on Relto and on all written Ages.
 * Relto and SANCTUARY Ages remain 100% monster-free; hostile Ages spawn exclusively
 * their world-native ecology via HostilityEcology and dungeon guardians.
 */
@Mixin(NaturalSpawner.class)
public abstract class NaturalSpawnerMixin {
	@Inject(method = "spawnCategoryForChunk", at = @At("HEAD"), cancellable = true)
	private static void relto$blockVanillaMonstersInReltoAndAges(
		MobCategory category,
		ServerLevel level,
		LevelChunk chunk,
		NaturalSpawner.SpawnPredicate predicate,
		NaturalSpawner.AfterSpawnCallback callback,
		CallbackInfo ci
	) {
		if (category == MobCategory.MONSTER
			&& (AgeManager.isRelto(level) || AgeManager.extractAgeId(level.dimension()) > 0)) {
			ci.cancel();
		}
	}
}
