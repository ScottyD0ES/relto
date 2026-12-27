package com.relto.gameplay;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgeState;
import com.relto.age.ReltoSavedData;
import com.relto.registry.ReltoBlocks;
import com.relto.world.AgeManager;
import com.relto.world.ReltoChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Real-Time Riven Sustainability, Planetary Season, Weather, and Star Fissure Collapse Engine.
 */
public final class CollapseEngine {
	private static final class ActiveFissure {
		final ServerLevel level;
		final int startX, startZ;
		final double dirX, dirZ;
		final int length;
		int progress = 0;

		ActiveFissure(ServerLevel level, int startX, int startZ, double angle, int length) {
			this.level = level;
			this.startX = startX;
			this.startZ = startZ;
			this.dirX = Math.cos(angle);
			this.dirZ = Math.sin(angle);
			this.length = length;
		}
	}

	private static final List<ActiveFissure> ACTIVE_FISSURES = new ArrayList<>();

	private CollapseEngine() {}

	/**
	 * Tracks resource stripping when a player mines blocks inside an Age.
	 */
	public static void onBlockBroken(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
		Optional<AgeState> opt = AgeManager.getAgeForLevel(level);
		if (opt.isEmpty()) return;
		AgeState age = opt.get();
		if (age.isCollapsed()) return;

		float drain = getExtractionDrain(state.getBlock());
		int resCat = getResourceCategory(state.getBlock());
		if (resCat >= 0) {
			age.recordMinedResource(resCat, 1);
		}
		if (drain <= 0.0f) return;
		if (age.getConfig().lostAgePreset() == LostAgePreset.EVERBLOOM_SANCTUARY) return;
		if (age.getConfig().lostAgePreset().isOreCavern()) {
			drain *= 1.45f; // Rich diamond hollows are still noticeably more fragile — fair Riven risk/reward!
		}

		CollapseStage before = age.getCollapseStage();
		age.drainStability(drain);
		CollapseStage after = age.getCollapseStage();
		ReltoSavedData.get(level.getServer()).setDirty();

		if (drain >= 0.16f && age.getConfig().hasLivingInhabitants()) {
			TribeManager.onStripMineUnrest(level, age, player, pos);
		}

		if (after != before) {
			announceStageShift(level, age, after);
		}
		if (age.isCollapsed()) {
			AgeManager.collapseAndPurgeAge(level.getServer(), age);
		}
	}

	private static int getResourceCategory(Block b) {
		if (b == Blocks.COAL_ORE || b == Blocks.DEEPSLATE_COAL_ORE || b == Blocks.IRON_ORE || b == Blocks.DEEPSLATE_IRON_ORE) return 0;
		if (b == Blocks.COPPER_ORE || b == Blocks.DEEPSLATE_COPPER_ORE || b == Blocks.REDSTONE_ORE || b == Blocks.DEEPSLATE_REDSTONE_ORE) return 1;
		if (b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE || b == Blocks.NETHER_GOLD_ORE || b == Blocks.RAW_GOLD_BLOCK
			|| b == Blocks.LAPIS_ORE || b == Blocks.DEEPSLATE_LAPIS_ORE || b == Blocks.AMETHYST_BLOCK) return 2;
		if (b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE || b == Blocks.EMERALD_ORE || b == Blocks.DEEPSLATE_EMERALD_ORE
			|| b == Blocks.ANCIENT_DEBRIS) return 3;
		if (b == Blocks.OAK_LOG || b == Blocks.SPRUCE_LOG || b == Blocks.DARK_OAK_LOG || b == Blocks.BIRCH_LOG
			|| b == Blocks.ACACIA_LOG || b == Blocks.JUNGLE_LOG || b == Blocks.CHERRY_LOG || b == Blocks.MANGROVE_LOG
			|| b == Blocks.PALE_OAK_LOG || b == Blocks.WARPED_STEM || b == Blocks.CRIMSON_STEM) return 4;
		return -1;
	}

	private static float getExtractionDrain(Block b) {
		// Real heavy resource extraction drains stability gradually; casual dirt/grass/coral/flowers/decor drain ZERO!
		if (b == Blocks.ANCIENT_DEBRIS) return 0.65f;
		if (b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE || b == Blocks.EMERALD_ORE || b == Blocks.DEEPSLATE_EMERALD_ORE) return 0.35f;
		if (b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE || b == Blocks.NETHER_GOLD_ORE || b == Blocks.RAW_GOLD_BLOCK || b == Blocks.AMETHYST_BLOCK) return 0.16f;
		if (b == Blocks.IRON_ORE || b == Blocks.DEEPSLATE_IRON_ORE || b == Blocks.LAPIS_ORE || b == Blocks.DEEPSLATE_LAPIS_ORE
			|| b == Blocks.REDSTONE_ORE || b == Blocks.DEEPSLATE_REDSTONE_ORE || b == Blocks.COPPER_ORE || b == Blocks.DEEPSLATE_COPPER_ORE
			|| b == Blocks.COAL_ORE || b == Blocks.DEEPSLATE_COAL_ORE || b == Blocks.NETHER_QUARTZ_ORE) return 0.08f;
		if (b == Blocks.OAK_LOG || b == Blocks.SPRUCE_LOG || b == Blocks.DARK_OAK_LOG || b == Blocks.BIRCH_LOG
			|| b == Blocks.ACACIA_LOG || b == Blocks.JUNGLE_LOG || b == Blocks.CHERRY_LOG || b == Blocks.MANGROVE_LOG
			|| b == Blocks.PALE_OAK_LOG || b == Blocks.WARPED_STEM || b == Blocks.CRIMSON_STEM) return 0.035f;
		if (b == Blocks.STONE || b == Blocks.DEEPSLATE || b == Blocks.RED_SANDSTONE || b == Blocks.BASALT
			|| b == Blocks.BLACKSTONE || b == Blocks.TERRACOTTA || b == Blocks.TUFF) return 0.008f;
		return 0.0f;
	}

	/**
	 * Living-world offline catch-up when revisiting an Age or checking its book panel.
	 * Pauses degradation at 5.0% Critical Collapse so you always get to witness the finale firsthand!
	 */
	public static void applyOfflineCatchup(AgeState age, long currentGameTime) {
		if (age.isCollapsed()) return;
		long elapsed = Math.max(0L, currentGameTime - age.getLastVisitedGameTime());
		if (elapsed < 200L) return;

		// Cap catch-up to 4 full days so Seasons advance smoothly
		long simTicks = Math.min(elapsed, 96_000L);
		age.advanceTime(simTicks);

		AgeConfig cfg = age.getConfig();
		// Industrial Cities or high-resource Ages gently lose stability while you're away
		float offlineDrain = 0.0f;
		if (cfg.indigenousType() != IndigenousType.NONE && cfg.developmentTier() == DevelopmentTier.INDUSTRIAL_CITY) {
			offlineDrain += (simTicks / 24000.0f) * 3.5f;
		}
		if (age.getStability() < 25.0f) {
			// Past the Riven tipping point, decay continues slowly toward the 5% brink
			offlineDrain += (simTicks / 24000.0f) * 6.0f;
		}
		if (offlineDrain > 0.0f && age.getStability() > 5.0f) {
			float next = Math.max(5.0f, age.getStability() - offlineDrain);
			age.setStability(next);
		}
		age.setLastVisitedGameTime(currentGameTime);
	}

	/**
	 * Main server tick handler for Relto safety net and every active Age dimension.
	 */
	public static void onServerTick(MinecraftServer server) {
		long gameTime = server.overworld().getGameTime();

		// 1. Relto Sanctuary Cliff Fall-Off Safety Net + Hostile-Free Guarantee + Aurora Star-Motes
		ServerLevel relto = server.getLevel(AgeManager.RELTO_DIM);
		ReltoSavedData reltoData = ReltoSavedData.get(server);
		if (relto != null && !relto.players().isEmpty()) {
			boolean aurorasOn = reltoData.isReltoPageEnabled(ReltoPageType.PAGE_OF_AURORAS);
			for (ServerPlayer sp : List.copyOf(relto.players())) {
				if (sp.getY() < 52.0) {
					sp.setDeltaMovement(Vec3.ZERO);
					sp.resetFallDistance();
					sp.teleportTo(0.5, ReltoChunkGenerator.ISLAND_SURFACE_Y + 1.0, 2.5);
					relto.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.3f);
				}
				if (aurorasOn && gameTime % 15L == 0L) {
					double ax = sp.getX() + (relto.getRandom().nextDouble() - 0.5) * 28.0;
					double az = sp.getZ() + (relto.getRandom().nextDouble() - 0.5) * 28.0;
					relto.sendParticles(ParticleTypes.END_ROD, ax, sp.getY() + 6.0 + relto.getRandom().nextDouble() * 8.0, az, 2, 1.5, 0.6, 1.5, 0.01);
				}
				if (gameTime % 40L == 0L) {
					AgeManager.syncAgeToPlayer(sp, relto, 0.0f);
					// Silently clear any stray hostile mobs (including any from earlier saves)
					for (var hostile : relto.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(96.0), m -> m instanceof net.minecraft.world.entity.monster.Enemy)) {
						hostile.discard();
					}
				}
			}
		}

		// 2. Step active real-time block-by-block Star Fissure carving!
		stepActiveFissures(gameTime);

		// 3. Tick all loaded player Ages that currently have players inside
		ReltoSavedData data = reltoData;
		for (AgeState age : List.copyOf(data.getAllAges())) {
			if (age.isCollapsed()) continue;
			ServerLevel level = server.getLevel(AgeManager.ageKey(age.getAgeId()));
			if (level == null || level.players().isEmpty()) continue;

			age.advanceTime(1L);
			age.setLastVisitedGameTime(gameTime);

			// Cycle 3-slot Weather Mix (#1 Primary ~65%, #2 ~22%, #3 ~13%)
			int wt = age.getWeatherTimer() - 1;
			if (wt <= 0) {
				Random wr = new Random(gameTime ^ age.getConfig().seed());
				float roll = wr.nextFloat();
				int nextSlot = roll < 0.65f ? 0 : (roll < 0.87f ? 1 : 2);
				age.setActiveWeatherSlot(nextSlot);
				age.setWeatherTimer(4800 + wr.nextInt(4800));
				data.setDirty();
			} else {
				age.setWeatherTimer(wt);
			}

			// Void fall safety -> Star Fissure return!
			for (ServerPlayer sp : List.copyOf(level.players())) {
				if (sp.getY() < level.getMinY() - 10) {
					AgeManager.castThroughStarFissure(sp);
				}
			}

			// Tribe AI, Ecology, Discovery Sighting Banner & Ambient Soundscape (once per second)
			if (gameTime % 20L == 0L) {
				TribeManager.tickAgeTribes(level, age);
				HostilityEcology.tickEcology(level, age);
				tickSeasonalBlocks(level, age, gameTime);
				tickWeatherParticles(level, age, gameTime);

				// First-Sighting Major Discovery Banner when approaching a hidden Castle / Ziggurat / Vault!
				if (!age.isDiscoveryFound()) {
					AgeConfig.DiscoverySite disc = age.getConfig().resolveMajorDiscovery();
					if (disc != null) {
						for (ServerPlayer sp : level.players()) {
							if (Math.hypot(sp.getX() - disc.x(), sp.getZ() - disc.z()) <= 52.0) {
								age.setDiscoveryFound(true);
								data.setDirty();
								level.playSound(null, sp.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.75f, 1.0f);
								net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(sp,
									new com.relto.registry.ReltoNetworking.BannerPayload(
										"✦ DISCOVERED: " + disc.type().displayName.toUpperCase(),
										"A forgotten stronghold guards a Lost Age relic within...",
										0xFFD65A, false
									));
								break;
							}
						}
					}
				}
			}

			// Gentle Ambient Age Soundscape (every ~24 seconds so worlds feel evocative, never noisy!)
			if (gameTime % 480L == 0L) {
				AgeConfig cfg = age.getConfig();
				for (ServerPlayer sp : level.players()) {
					if (cfg.lostAgePreset() == LostAgePreset.DIAMOND_HOLLOWS || cfg.primaryBiome() == PrimaryBiome.LUMINOUS_GLADE) {
						level.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 0.45f, 0.85f);
					} else if (cfg.worldStyle() == WorldStyle.END || cfg.terrainRelief() == TerrainRelief.FLOATING_ISLES) {
						level.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.AMBIENT, 0.35f, 0.75f);
					} else if (cfg.worldStyle() == WorldStyle.NETHER || cfg.primaryBiome() == PrimaryBiome.VOLCANIC_ASH) {
						level.playSound(null, sp.blockPosition(), SoundEvents.LAVA_AMBIENT, SoundSource.AMBIENT, 0.40f, 0.7f);
					}
				}
			}

			// Guarantee SANCTUARY (Peaceful) Ages stay 100% free of nighttime monsters (clears any strays from earlier saves too!)
			if (age.getConfig().hostilityLevel() == HostilityLevel.SANCTUARY && gameTime % 40L == 0L) {
				for (ServerPlayer sp : level.players()) {
					for (var hostile : level.getEntitiesOfClass(
						net.minecraft.world.entity.Mob.class,
						sp.getBoundingBox().inflate(96.0),
						m -> m instanceof net.minecraft.world.entity.monster.Enemy && !TribeManager.hasTribeTag(m)
					)) {
						hostile.discard();
					}
				}
			}

			// Riven Collapse Engine!
			float tremor = tickCollapseStage(level, age, gameTime);

			// Sync atmospheric state + tremors to clients smoothly
			if (gameTime % 20L == 0L || tremor > 0.0f) {
				for (ServerPlayer sp : level.players()) {
					AgeManager.syncAgeToPlayer(sp, level, tremor);
				}
			}

			if (age.isCollapsed()) {
				AgeManager.collapseAndPurgeAge(server, age);
			}
		}
	}

	private static float tickCollapseStage(ServerLevel level, AgeState age, long gameTime) {
		CollapseStage stage = age.getCollapseStage();
		if (stage == CollapseStage.STABLE) return 0.0f;

		Random rand = new Random(gameTime * 31L ^ age.getConfig().seed());
		float tremor = 0.0f;

		// Past the 25% Riven tipping point, collapse accelerates irreversibly!
		if (stage == CollapseStage.CRITICAL && gameTime % 40L == 0L) {
			age.drainStability(0.35f);
			ReltoSavedData.get(level.getServer()).setDirty();
		}

		// Localized surface withering & crumbling (tiny block budget per second = 60fps on Steam Deck!)
		int decayInterval = switch (stage) {
			case STRAINED -> 100;
			case FRACTURING -> 45;
			case CRITICAL -> 20;
			default -> 200;
		};

		if (gameTime % decayInterval == 0L) {
			for (ServerPlayer sp : level.players()) {
				// Subtle surface withering nearby
				for (int i = 0; i < (stage == CollapseStage.CRITICAL ? 4 : 2); i++) {
					int rx = sp.getBlockX() + rand.nextInt(32) - 16;
					int rz = sp.getBlockZ() + rand.nextInt(32) - 16;
					if (Math.hypot(rx, rz) < 10.0 && stage != CollapseStage.CRITICAL) continue;
					int ry = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rx, rz) - 1;
					BlockPos p = new BlockPos(rx, ry, rz);
					BlockState st = level.getBlockState(p);
					if (st.is(Blocks.GRASS_BLOCK)) {
						level.setBlock(p, Blocks.COARSE_DIRT.defaultBlockState(), 2);
					} else if (st.is(Blocks.STONE) || st.is(Blocks.STONE_BRICKS)) {
						level.setBlock(p, Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 2);
					} else if (st.is(Blocks.WATER) && stage != CollapseStage.STRAINED) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
						level.sendParticles(ParticleTypes.CLOUD, rx + 0.5, ry + 1.0, rz + 0.5, 4, 0.3, 0.3, 0.3, 0.02);
					}
				}
			}
		}

		// Tremors + Real-Time Star Fissures tearing open right in front of the player!
		int fissureChance = switch (stage) {
			case STRAINED -> 0;
			case FRACTURING -> 240; // ~once every 12s on average
			case CRITICAL -> 90;    // ~once every 4.5s!
			default -> 0;
		};
		int tremorInterval = switch (stage) {
			case STRAINED -> 260;
			case FRACTURING -> 140;
			case CRITICAL -> 55;
			default -> 9999;
		};

		if (gameTime % tremorInterval == 0L) {
			tremor = (stage == CollapseStage.CRITICAL) ? 1.0f : (stage == CollapseStage.FRACTURING ? 0.6f : 0.3f);
			for (ServerPlayer sp : level.players()) {
				level.playSound(null, sp.blockPosition(), SoundEvents.WARDEN_NEARBY_CLOSER, SoundSource.AMBIENT, 0.6f + tremor * 0.4f, 0.55f);
			}
		}

		if (fissureChance > 0 && rand.nextInt(fissureChance) == 0 && ACTIVE_FISSURES.size() < 4) {
			ServerPlayer target = level.players().get(rand.nextInt(level.players().size()));
			spawnFissureInFrontOf(level, target, stage == CollapseStage.CRITICAL ? 18 : 11);
			tremor = Math.max(tremor, 0.85f);
		}

		return tremor;
	}

	/**
	 * Opens a dramatic real-time Star Fissure right in front of the player!
	 */
	public static void spawnFissureInFrontOf(ServerLevel level, ServerPlayer player, int length) {
		Vec3 look = player.getLookAngle();
		double baseAngle = Math.atan2(look.z, look.x);
		int sx = (int) Math.round(player.getX() + Math.cos(baseAngle) * 10.0);
		int sz = (int) Math.round(player.getZ() + Math.sin(baseAngle) * 10.0);
		double crackAngle = baseAngle + (level.getRandom().nextDouble() - 0.5) * 1.1;

		ACTIVE_FISSURES.add(new ActiveFissure(level, sx, sz, crackAngle, length));
		level.playSound(null, new BlockPos(sx, player.getBlockY(), sz), SoundEvents.END_PORTAL_SPAWN, SoundSource.AMBIENT, 0.55f, 0.6f);
	}

	private static void stepActiveFissures(long gameTime) {
		if (gameTime % 3L != 0L || ACTIVE_FISSURES.isEmpty()) return;
		Iterator<ActiveFissure> it = ACTIVE_FISSURES.iterator();
		while (it.hasNext()) {
			ActiveFissure f = it.next();
			if (f.progress >= f.length) {
				it.remove();
				continue;
			}
			int cx = f.startX + (int) Math.round(f.dirX * f.progress + Math.sin(f.progress * 0.7) * 1.2);
			int cz = f.startZ + (int) Math.round(f.dirZ * f.progress + Math.cos(f.progress * 0.7) * 1.2);
			int topY = f.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
			int minY = f.level.getMinY() + 2;
			int fissureFloor = Math.max(minY, topY - 14);

			for (int w = -1; w <= 1; w++) {
				int px = cx + (int) Math.round(-f.dirZ * w);
				int pz = cz + (int) Math.round(f.dirX * w);
				// Never tear through a Bookstand or Offering Shrine
				if (HostilityEcology.isProtectedFromExplosion(f.level, new BlockPos(px, topY - 1, pz))) continue;
				for (int y = topY + 1; y >= fissureFloor; y--) {
					BlockPos bp = new BlockPos(px, y, pz);
					if (y == fissureFloor) {
						f.level.setBlock(bp, ReltoBlocks.STAR_FISSURE.defaultBlockState(), 3);
					} else if (!f.level.getBlockState(bp).isAir()) {
						f.level.setBlock(bp, Blocks.AIR.defaultBlockState(), 3);
					}
				}
			}
			f.level.sendParticles(ParticleTypes.END_ROD, cx + 0.5, topY + 0.5, cz + 0.5, 10, 1.0, 1.5, 1.0, 0.05);
			f.level.playSound(null, new BlockPos(cx, topY, cz), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0f, 0.55f);
			f.progress++;
		}
	}

	private static void tickSeasonalBlocks(ServerLevel level, AgeState age, long gameTime) {
		Season s = age.getCurrentSeason();
		if (s != Season.WINTER && s != Season.SPRING) return;
		if (age.getConfig().worldStyle() == WorldStyle.NETHER) return;

		Random r = new Random(gameTime ^ 0x5EA50A1L);
		for (ServerPlayer sp : level.players()) {
			for (int i = 0; i < 3; i++) {
				int x = sp.getBlockX() + r.nextInt(40) - 20;
				int z = sp.getBlockZ() + r.nextInt(40) - 20;
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				BlockPos p = new BlockPos(x, y, z);
				BlockState below = level.getBlockState(p.below());
				if (s == Season.WINTER) {
					if (below.is(Blocks.WATER)) {
						level.setBlock(p.below(), Blocks.ICE.defaultBlockState(), 2);
					} else if (level.getBlockState(p).isAir() && below.isSolidRender() && !below.is(Blocks.ICE)) {
						level.setBlock(p, Blocks.SNOW.defaultBlockState(), 2);
					}
				} else if (s == Season.SPRING) {
					if (level.getBlockState(p).is(Blocks.SNOW)) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (below.is(Blocks.ICE) && age.getConfig().primaryBiome() != PrimaryBiome.GLACIAL_TUNDRA) {
						level.setBlock(p.below(), Blocks.WATER.defaultBlockState(), 2);
					}
				}
			}
		}
	}

	private static void tickWeatherParticles(ServerLevel level, AgeState age, long gameTime) {
		WeatherType w = age.getActiveWeather();
		boolean mars = (age.getConfig().primaryBiome() == PrimaryBiome.RED_WASTELAND);
		if (w == WeatherType.CLEAR && !mars) return;
		Random wr = new Random(gameTime * 17L ^ age.getConfig().seed());

		for (ServerPlayer sp : level.players()) {
			// Skip outdoor storm particles when safely sheltered inside an underground Martian cavern!
			if (mars && sp.getY() < 54.0) continue;

			if (mars && (w == WeatherType.DUST_ASH || w == WeatherType.THUNDERSTORM)) {
				// Heavy Martian red dust storm billows + distant dry lightning strikes!
				level.sendParticles(ParticleTypes.CRIMSON_SPORE, sp.getX(), sp.getY() + 4.0, sp.getZ(), 36, 16.0, 5.0, 16.0, 0.04);
				level.sendParticles(ParticleTypes.ASH, sp.getX(), sp.getY() + 5.0, sp.getZ(), 28, 16.0, 5.0, 16.0, 0.06);
				if (wr.nextInt(w == WeatherType.THUNDERSTORM ? 5 : 10) == 0) {
					double ang = wr.nextDouble() * Math.PI * 2.0;
					double dist = 28.0 + wr.nextDouble() * 34.0;
					int lx = (int) Math.round(sp.getX() + Math.cos(ang) * dist);
					int lz = (int) Math.round(sp.getZ() + Math.sin(ang) * dist);
					int ly = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lx, lz);
					var bolt = net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
					if (bolt != null) {
						bolt.snapTo(lx + 0.5, ly, lz + 0.5, 0.0f, 0.0f);
						bolt.setVisualOnly(true); // Dramatic red-storm lightning without burning player gear!
						level.addFreshEntity(bolt);
					}
				}
				continue;
			}

			var particle = switch (w) {
				case DUST_ASH -> ParticleTypes.WHITE_ASH;
				case STARFALL -> ParticleTypes.END_ROD;
				case SNOWFALL -> ParticleTypes.SNOWFLAKE;
				case RAIN, THUNDERSTORM -> ParticleTypes.RAIN;
				case THICK_FOG -> ParticleTypes.MYCELIUM;
				default -> null;
			};
			if (particle != null) {
				level.sendParticles(particle, sp.getX(), sp.getY() + 6.0, sp.getZ(), 18, 14.0, 5.0, 14.0, 0.02);
			}
		}
	}

	private static void announceStageShift(ServerLevel level, AgeState age, CollapseStage stage) {
		String msg = switch (stage) {
			case STRAINED -> "§e✦ A low tremor rolls beneath " + age.getConfig().name() + " — the Age feels strained.";
			case FRACTURING -> "§6✦ Deep cracks echo across the land! " + age.getConfig().name() + " is fracturing!";
			case CRITICAL -> "§c§l✦ CRITICAL COLLAPSE! Star Fissures are tearing " + age.getConfig().name() + " apart — reach your Linking Book!";
			default -> null;
		};
		if (msg != null) {
			for (ServerPlayer sp : level.players()) {
				sp.sendSystemMessage(Component.literal(msg));
			}
		}
	}
}
