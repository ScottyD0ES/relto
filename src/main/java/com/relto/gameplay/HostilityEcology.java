package com.relto.gameplay;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgeState;
import com.relto.world.AgeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.Random;

/**
 * Planet-Wide Hostility & Native Ecology Manager:
 * - Relto is always Sanctuary (0 hostile mobs).
 * - Ages obey SANCTUARY / NOCTURNAL / WILD / PERILOUS and spawn world-native predators!
 * - Spawns ambient Age wildlife (Sniffers, Armadillos, Striders, Foxes, Frogs) so planets feel alive.
 * - Spawns eerie rift Endermen / Phantoms during Critical Collapse (<25%) on non-Sanctuary Ages.
 */
public final class HostilityEcology {
	private HostilityEcology() {}

	public static void tickEcology(ServerLevel level, AgeState state) {
		long tick = level.getGameTime();
		if (tick % 120L != 0L) return; // Lightweight every 6 seconds
		if (level.players().isEmpty()) return;

		AgeConfig cfg = state.getConfig();
		Random rand = new Random(tick ^ cfg.seed());

		for (ServerPlayer player : level.players()) {
			AABB area = player.getBoundingBox().inflate(48.0);
			int existingHostiles = level.getEntitiesOfClass(Mob.class, area, m -> m instanceof net.minecraft.world.entity.monster.Enemy && !TribeManager.hasTribeTag(m)).size();
			int existingWildlife = level.getEntitiesOfClass(Mob.class, area, m -> !(m instanceof net.minecraft.world.entity.monster.Enemy) && !TribeManager.hasTribeTag(m)).size();

			// 1. Peaceful Ambient Alien/Native Wildlife (even on Sanctuary Ages!)
			if (existingWildlife < 6 && rand.nextInt(3) == 0) {
				spawnNearPlayer(level, player, pickWildlife(cfg, rand), rand, false);
			}

			// 2. Planet-Wide Hostile Ecology
			if (cfg.hostilityLevel() == HostilityLevel.SANCTUARY) continue;

			boolean marsSurface = (cfg.primaryBiome() == PrimaryBiome.RED_WASTELAND && player.getY() > 44.0);
			// Mars underground caverns stay sheltered from surface Phantoms & dust-storm predators!
			if (cfg.primaryBiome() == PrimaryBiome.RED_WASTELAND && player.getY() <= 44.0) continue;

			long skyTime = state.getEffectiveSkyTime();
			boolean isNight = skyTime >= 12800L && skyTime <= 23200L;
			boolean isWinter = state.getCurrentSeason() == Season.WINTER;
			boolean isCritical = state.getCollapseStage() == CollapseStage.CRITICAL;

			int cap = switch (cfg.hostilityLevel()) {
				case SANCTUARY -> 0;
				case NOCTURNAL -> (isNight || marsSurface) ? (isWinter ? 8 : 5) : 0;
				case WILD -> (isNight || marsSurface) ? 9 : 3;
				case PERILOUS -> (isNight || marsSurface) ? 13 : 7;
			};
			if (isCritical) cap += 3;

			if (existingHostiles < cap) {
				EntityType<? extends Mob> predator;
				if (marsSurface && rand.nextInt(10) < 6) {
					predator = EntityTypes.PHANTOM; // Spooky patrolling Phantoms swooping across the red Martian sky!
				} else if (isCritical && rand.nextInt(3) == 0) {
					predator = rand.nextBoolean() ? EntityTypes.ENDERMAN : EntityTypes.PHANTOM;
				} else {
					predator = pickNativePredator(cfg, rand);
				}
				spawnNearPlayer(level, player, predator, rand, true);
			}
		}
	}

	private static EntityType<? extends Mob> pickNativePredator(AgeConfig cfg, Random r) {
		if (cfg.worldStyle() == WorldStyle.NETHER || cfg.primaryBiome() == PrimaryBiome.VOLCANIC_ASH) {
			return switch (r.nextInt(3)) {
				case 0 -> EntityTypes.BLAZE;
				case 1 -> EntityTypes.MAGMA_CUBE;
				default -> EntityTypes.WITHER_SKELETON;
			};
		}
		if (cfg.worldStyle() == WorldStyle.END || cfg.terrainRelief() == TerrainRelief.FLOATING_ISLES) {
			return r.nextInt(3) == 0 ? EntityTypes.PHANTOM : EntityTypes.ENDERMAN;
		}
		return switch (cfg.primaryBiome()) {
			case RED_WASTELAND -> r.nextInt(2) == 0 ? EntityTypes.PHANTOM : (r.nextBoolean() ? EntityTypes.HUSK : EntityTypes.SKELETON);
			case CRIMSON_SAVANNA, GOLDEN_DESERT -> r.nextInt(3) == 0 ? EntityTypes.SPIDER : (r.nextBoolean() ? EntityTypes.HUSK : EntityTypes.SKELETON);
			case GLACIAL_TUNDRA -> r.nextBoolean() ? EntityTypes.STRAY : EntityTypes.SPIDER;
			case AMBER_CANOPY, VIOLET_CANOPY, LUMINOUS_GLADE, SPIRAL_FEN, ROSE_CHASM, KADISH_TITANWOOD, TELEDAHN_LAGOON -> switch (r.nextInt(3)) {
				case 0 -> EntityTypes.BOGGED;
				case 1 -> EntityTypes.ENDERMAN;
				default -> EntityTypes.SPIDER;
			};
			case CRIMSON_SPIRES -> r.nextBoolean() ? EntityTypes.WITHER_SKELETON : EntityTypes.SKELETON;
			default -> switch (r.nextInt(4)) {
				case 0 -> EntityTypes.ZOMBIE;
				case 1 -> EntityTypes.SKELETON;
				case 2 -> EntityTypes.SPIDER;
				default -> EntityTypes.CREEPER;
			};
		};
	}

	private static EntityType<? extends Mob> pickWildlife(AgeConfig cfg, Random r) {
		return switch (cfg.primaryBiome()) {
			case CRIMSON_SAVANNA -> r.nextBoolean() ? EntityTypes.SNIFFER : EntityTypes.ARMADILLO;
			case AMBER_CANOPY, TELEDAHN_LAGOON -> r.nextBoolean() ? EntityTypes.FROG : EntityTypes.MOOSHROOM;
			case LUMINOUS_GLADE, SPIRAL_FEN, KADISH_TITANWOOD -> r.nextBoolean() ? EntityTypes.ALLAY : EntityTypes.FROG;
			case VIOLET_CANOPY, ROSE_CHASM -> r.nextBoolean() ? EntityTypes.MOOSHROOM : EntityTypes.PARROT;
			case RED_WASTELAND, GOLDEN_DESERT -> r.nextBoolean() ? EntityTypes.ARMADILLO : EntityTypes.RABBIT;
			case GLACIAL_TUNDRA -> r.nextBoolean() ? EntityTypes.FOX : EntityTypes.GOAT;
			case VOLCANIC_ASH -> EntityTypes.STRIDER;
			case HIGHLAND_PEAKS, STONY_BARRENS, CRIMSON_SPIRES -> EntityTypes.GOAT;
			case OPEN_MEADOW -> r.nextBoolean() ? EntityTypes.HORSE : EntityTypes.SHEEP;
			default -> r.nextBoolean() ? EntityTypes.SHEEP : EntityTypes.FOX;
		};
	}

	private static void spawnNearPlayer(ServerLevel level, ServerPlayer player, EntityType<? extends Mob> type, Random r, boolean hostile) {
		double angle = r.nextDouble() * Math.PI * 2.0;
		double dist = 22.0 + r.nextDouble() * 18.0;
		int sx = (int) Math.round(player.getX() + Math.cos(angle) * dist);
		int sz = (int) Math.round(player.getZ() + Math.sin(angle) * dist);

		// Never spawn hostiles right on top of the Arrival Dais (0, 0)!
		if (hostile && Math.hypot(sx, sz) < 20.0) return;

		int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
		if (sy <= level.getMinY() + 4) return;
		BlockPos pos = new BlockPos(sx, sy, sz);
		boolean isPhantom = (type == EntityTypes.PHANTOM);
		if (hostile && !isPhantom && level.getMaxLocalRawBrightness(pos) > 10) return; // Well-lit lantern streets stay safe!

		Mob mob = type.create(level, EntitySpawnReason.NATURAL);
		if (mob != null) {
			double spawnY = isPhantom ? (sy + 14.0 + r.nextInt(10)) : sy;
			mob.snapTo(sx + 0.5, spawnY, sz + 0.5, r.nextFloat() * 360.0f, 0.0f);
			level.addFreshEntity(mob);
		}
	}

	/**
	 * Keeps Arrival Daises, Bookstands, and Offering Shrines safe from Creeper/TNT explosions!
	 */
	public static boolean isProtectedFromExplosion(ServerLevel level, BlockPos pos) {
		if (AgeManager.isRelto(level)) return true;
		if (AgeManager.extractAgeId(level.dimension()) > 0 && Math.hypot(pos.getX(), pos.getZ()) <= 14.0) {
			return true;
		}
		var st = level.getBlockState(pos);
		return st.is(com.relto.registry.ReltoBlocks.BOOKSTAND)
			|| st.is(com.relto.registry.ReltoBlocks.OFFERING_SHRINE)
			|| st.is(com.relto.registry.ReltoBlocks.STAR_FISSURE);
	}
}
