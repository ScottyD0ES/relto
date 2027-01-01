package com.relto.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/**
 * Full procedural Age ChunkGenerator supporting:
 * - Land/Water ratio slider, Single Island / Single-Biome / Climate-Locked Multi-Biome Planet
 * - 5 Terrain Reliefs (Rolling, Mountain Spires + Benthusi Arches, Floating Isles, Canyons & Mesas, Hollow Caverns)
 * - Smooth Dais (0,0) and Settlement terrace sculpting (never broken vanilla cliffs!)
 * - Subterranean Layers including Hidden Lush Oasis Caverns beneath barren deserts
 * - All signature flora archetypes from the user's reference art
 */
public final class AgeChunkGenerator extends ChunkGenerator {
	public static final int SEA_LEVEL = 64;

	public static final MapCodec<AgeChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
		instance.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
			AgeConfig.CODEC.fieldOf("age_config").forGetter(AgeChunkGenerator::getAgeConfig)
		).apply(instance, AgeChunkGenerator::new)
	);

	private final AgeConfig config;
	private final AgePalette.BlockPalette palette;
	private final SimplexNoise continentNoise;
	private final SimplexNoise detailNoise;
	private final SimplexNoise caveNoise;
	private final SimplexNoise subBiomeNoise;
	private final List<AgeConfig.TribeInfo> tribes;
	private final List<AgeConfig.SecretFarIsland> secretFarIslands;
	private final SubterraneanType resolvedSub;
	private final AgeConfig.DiscoverySite discoverySite;

	public AgeChunkGenerator(BiomeSource biomeSource, AgeConfig config) {
		super(biomeSource);
		this.config = config;
		this.palette = AgePalette.resolveBlocks(config);
		this.continentNoise = new SimplexNoise(config.seed());
		this.detailNoise = new SimplexNoise(config.seed() ^ 0x6A09E667F3BCC908L);
		this.caveNoise = new SimplexNoise(config.seed() ^ 0xBB67AE8584CAA73BL);
		this.subBiomeNoise = new SimplexNoise(config.seed() ^ 0x3C6EF372FE94F82BL);
		this.tribes = config.resolveTribes();
		this.secretFarIslands = config.resolveSecretFarIslands();
		this.resolvedSub = config.resolvedSubterranean();
		this.discoverySite = config.resolveMajorDiscovery();
	}

	public AgeConfig getAgeConfig() { return config; }
	public AgePalette.BlockPalette getPalette() { return palette; }

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	/**
	 * Computes deterministic sub-biome variant (0..3) strictly locked inside the planet's ClimateFamily.
	 */
	public int getSubBiomeVariant(int x, int z) {
		if (config.worldScope() != WorldScope.MULTI_BIOME_PLANET) return 0;
		double d = Math.hypot(x, z);
		if (d < 90.0) return 0; // Primary biome dominates arrival area
		double n = subBiomeNoise.fbm2(x * 0.0045, z * 0.0045, 3);
		if (n < -0.22) return 1;
		if (n > 0.28) return 2;
		if (n > 0.05) return 3;
		return 0;
	}

	/**
	 * Raw height before settlement flattening, useful for determining settlement anchor elevation.
	 */
	public int computeRawSurfaceY(int x, int z) {
		// Land/Water slider: 0 => sea-heavy (-26 offset), 50 => balanced, 100 => dry land (+22 offset)
		double landBias = ((config.landWaterRatio() - 50.0) / 50.0) * 24.0;
		// Smooth broad macro-terrain frequencies (half previous noise frequency -> wide walkable valleys & spaced hills!)
		double cont = continentNoise.fbm2(x * 0.0024, z * 0.0024, 4);
		double hills = detailNoise.fbm2(x * 0.0085, z * 0.0085, 3);
		double ridges = detailNoise.ridged2(x * 0.0046, z * 0.0046, 4);

		double h = SEA_LEVEL + landBias + cont * 19.0;

		switch (config.terrainRelief()) {
			case ROLLING_VALLEYS -> h += hills * 8.5;
			case MOUNTAIN_SPIRES -> {
				// Thresholded ridge curve: broad walkable valleys (~60%) rising cleanly into spaced dramatic peaks!
				double peak = Math.pow(Math.max(0.0, (ridges - 0.34) / 0.66), 1.75);
				h += peak * 54.0 + hills * 6.0;
			}
			case FLOATING_ISLES -> h = 90.0 + cont * 14.0 + hills * 5.0;
			case CANYONS_MESAS -> {
				double plateau = Math.floor((cont * 2.4 + hills * 1.1) * 2.2) * 5.5;
				double canyonCut = Math.abs(detailNoise.noise2(x * 0.0085 + 40, z * 0.0085 - 20));
				if (canyonCut < 0.085) {
					plateau -= (0.085 - canyonCut) * 185.0;
				}
				h = SEA_LEVEL + 9.0 + landBias * 0.42 + plateau;
			}
			case HOLLOW_CAVERNS -> h = SEA_LEVEL + 22.0 + hills * 8.0;
			case FLAT_EXPANSE -> h = SEA_LEVEL + 5.5 + landBias * 0.22 + hills * 1.4;
		}

		// Biome-signature macro sculpting
		if (config.lostAgePreset().isOreCavern()) {
			return 42 + (int) Math.round(hills * 2.0);
		}
		if (config.primaryBiome() == PrimaryBiome.RED_WASTELAND && config.terrainRelief() != TerrainRelief.FLOATING_ISLES) {
			double gentleMesa = (cont > 0.48) ? Math.min(7.0, (cont - 0.48) * 18.0) : 0.0;
			h = SEA_LEVEL + 5.5 + cont * 4.0 + hills * 1.8 + gentleMesa;
		} else if (config.terrainRelief() != TerrainRelief.FLAT_EXPANSE && config.terrainRelief() != TerrainRelief.FLOATING_ISLES) {
			if (config.primaryBiome() == PrimaryBiome.CRIMSON_SPIRES) {
				// Dramatic spaced-out alpine spires rising cleanly out of broad walkable crimson valleys!
				double rVal = detailNoise.ridged2(x * 0.0052, z * 0.0052, 3);
				double sharp = Math.pow(Math.max(0.0, (rVal - 0.36) / 0.64), 1.85);
				double valleyFloor = SEA_LEVEL + 6.5 + landBias * 0.30 + hills * 3.5;
				h = valleyFloor + sharp * 68.0;
			} else if (config.primaryBiome() == PrimaryBiome.STONY_BARRENS) {
				// Dramatic Basalt Delta crags, terraced volcanic shelves & sunken magma basins!
				double bRidge = Math.pow(Math.max(0.0, (ridges - 0.24) / 0.76), 1.45);
				double shelf = Math.floor(bRidge * 7.0) * 5.2;
				double basin = detailNoise.fbm2(x * 0.016 - 12, z * 0.016 + 19, 2);
				double pit = (basin < -0.26) ? (basin + 0.26) * 24.0 : 0.0;
				h = SEA_LEVEL + 6.0 + landBias * 0.25 + shelf + hills * 4.0 + pit;
			} else if (config.primaryBiome() == PrimaryBiome.HIGHLAND_PEAKS) {
				// Gentle rolling alpine heather valleys + spaced sculpted snow-calcite mountain peaks (less noise!)
				double mPeak = Math.pow(Math.max(0.0, (ridges - 0.38) / 0.62), 1.70);
				h = SEA_LEVEL + 7.5 + landBias * 0.28 + hills * 5.5 + mPeak * 44.0;
			} else if (config.primaryBiome() == PrimaryBiome.ROSE_CHASM) {
				double ledge = Math.floor((cont * 2.1 + hills * 0.8) * 2.0) * 6.0;
				double chasm = Math.abs(detailNoise.fbm2(x * 0.008 - 18, z * 0.008 + 31, 2));
				double cut = chasm < 0.10 ? (0.10 - chasm) * 195.0 : 0.0;
				h = SEA_LEVEL + 18.0 + landBias * 0.32 + ledge - cut;
			} else if (config.primaryBiome() == PrimaryBiome.SPIRAL_FEN) {
				h = SEA_LEVEL + 4.5 + landBias * 0.30 + cont * 9.0 + hills * 4.0;
			} else if (config.primaryBiome() == PrimaryBiome.KADISH_TITANWOOD) {
				h = SEA_LEVEL + 7.5 + landBias * 0.22 + cont * 6.5 + hills * 3.0;
			} else if (config.primaryBiome() == PrimaryBiome.TELEDAHN_LAGOON) {
				h = SEA_LEVEL - 1.0 + landBias * 0.20 + cont * 6.5 + hills * 2.5;
			}
		}

		// Floating Islands: sit high above the cloud layer (cloud_height = 56.33) at y = 90..94!
		if (config.terrainRelief() == TerrainRelief.FLOATING_ISLES) {
			h = 91.0 + hills * 2.6;
		}

		// Myst Island & Multi-Biome Continent radial coastlines + Secret Far Islands across the sea!
		if ((config.worldScope() == WorldScope.SINGLE_ISLAND || config.worldScope() == WorldScope.MULTI_BIOME_CONTINENT)
			&& config.primaryBiome() != PrimaryBiome.RED_WASTELAND && config.terrainRelief() != TerrainRelief.FLOATING_ISLES) {
			double dist = Math.hypot(x, z);
			double baseR = (config.worldScope() == WorldScope.MULTI_BIOME_CONTINENT)
				? (265.0 + (config.landWaterRatio() * 0.65))
				: (config.isLostAge() ? 90.0 : (190.0 + (config.landWaterRatio() * 0.65)));
			double islandR = baseR + continentNoise.noise2(Math.atan2(z, x) * 2.0, 1.5) * 22.0;
			if (dist > islandR * 0.68) {
				double t = Math.min(1.0, (dist - islandR * 0.68) / (islandR * 0.42));
				double drop = t * t * 56.0;
				h -= drop;
			}
			for (AgeConfig.SecretFarIsland far : config.resolveSecretFarIslands()) {
				double df = Math.hypot(x - far.x(), z - far.z());
				if (df < far.radius() + 18.0) {
					double blend = Math.max(0.0, 1.0 - (df / (far.radius() + 18.0)));
					double s = blend * blend * (3.0 - 2.0 * blend);
					double farH = SEA_LEVEL + 10.0 + hills * 4.0;
					h = Math.max(h, h * (1.0 - s) + farH * s);
				}
			}
		}

		// Always guarantee habitable arrival landmass around (0, 0) (compact basalt crag on Sea Citadel!)
		double spawnDist = Math.hypot(x, z);
		boolean seaCitadel = (config.resolvedVillageStyle() == VillageStyle.SEA_CITADEL);
		double arrivalRad = seaCitadel ? 24.0 : 68.0;
		int minArrivalY = (config.terrainRelief() == TerrainRelief.FLOATING_ISLES) ? 91 : SEA_LEVEL + 6;
		if (spawnDist < arrivalRad) {
			double blend = Math.max(0.0, 1.0 - (spawnDist / arrivalRad));
			double smooth = blend * blend * (3.0 - 2.0 * blend);
			if (h < minArrivalY) {
				h = h * (1.0 - smooth) + (minArrivalY + hills * 2.0) * smooth;
			}
		}

		return (int) Math.max(-40, Math.min(230, Math.round(h)));
	}

	/**
	 * Final surface height with seamless Dais (0,0), ZERO-BERM Settlement Plateaus,
	 * Purpose-Engineered Myst Set-Piece Basins (Sea Citadel, Organic Canyon Gorge, Swamp World),
	 * and Major Discovery Citadel pads!
	 */
	public int computeSurfaceY(int x, int z) {
		if (config.lostAgePreset().isOreCavern()) {
			double d = Math.hypot(x, z);
			if (d <= 16.0) return 42;
			return computeRawSurfaceY(x, z);
		}
		int raw = computeRawSurfaceY(x, z);
		VillageStyle vStyle = config.resolvedVillageStyle();

		// 1. Purpose-Engineered Myst Terrain Archetype Sculpting!
		if (vStyle == VillageStyle.SEA_CITADEL) {
			double dSpawn = Math.hypot(x, z);
			if (dSpawn <= 15.0) return SEA_LEVEL + 5;
			if (dSpawn < 24.0) {
				double t = (dSpawn - 15.0) / 9.0;
				double s = t * t * (3.0 - 2.0 * t);
				return (int) Math.round((SEA_LEVEL + 5) * (1.0 - s) + (SEA_LEVEL - 14) * s);
			}
			double dCitadel = Math.hypot(x, z - 48.0);
			if (dCitadel < 56.0) {
				return SEA_LEVEL - 14;
			}
			return Math.min(raw, SEA_LEVEL - 8);
		}

		if (vStyle == VillageStyle.CHANNELWOOD_BOG) {
			// True Swamp World: endless shallow (1-3 block) wetland bog dotted organically with mossy dry hummocks!
			double dSpawn = Math.hypot(x, z);
			if (dSpawn <= 14.0) return SEA_LEVEL + 1;
			if (dSpawn < 21.0) {
				double t = (dSpawn - 14.0) / 7.0;
				double s = t * t * (3.0 - 2.0 * t);
				return (int) Math.round((SEA_LEVEL + 1) * (1.0 - s) + (SEA_LEVEL - 2) * s);
			}
			boolean clearWalkZone = (Math.abs(x) < 11 && z > 10 && z < 104) || (Math.abs(z - 56) < 11 && Math.abs(x) < 48);
			double hummock = detailNoise.fbm2(x * 0.032, z * 0.032, 3);
			if (!clearWalkZone && hummock > 0.24) {
				int bump = (hummock > 0.56) ? 2 : 1;
				return SEA_LEVEL + bump; // Organic scattered swamp dry hummocks & mossy islets!
			}
			return (hummock < -0.20) ? (SEA_LEVEL - 3) : (SEA_LEVEL - 2);
		}

		if (vStyle == VillageStyle.CANYON_SANCTUARY) {
			double dSpawn = Math.hypot(x, z);
			int daisY = SEA_LEVEL + 9;
			if (dSpawn <= 16.0) return daisY;
			// Organic noise-sculpted meandering canyon gorge (ZERO sheer flat rectangular canal walls!)
			double dSanct = Math.hypot(x, z - 62.0);
			if (dSanct < 78.0) {
				double riverCenterX = Math.sin((z - 62.0) * 0.042) * 5.0 + detailNoise.noise2(z * 0.03, 4.0) * 2.4;
				double distRiver = Math.abs(x - riverCenterX);
				double bankNoise = detailNoise.fbm2(x * 0.055, z * 0.055, 2) * 2.8;
				double effectiveDist = distRiver + bankNoise;

				double canyonY;
				if (z < 24) {
					// Rocky north headwater bluff smoothly transitioning from Dais (daisY) toward river plunge
					double t = Math.max(0.0, Math.min(1.0, (z - 16.0) / 8.0));
					canyonY = daisY + (1.0 - t) * 1.0 + bankNoise * 0.6;
				} else if (effectiveDist <= 7.5) {
					double u = effectiveDist / 7.5;
					canyonY = (SEA_LEVEL - 5.0) + u * u * 3.5; // Natural curving river bed!
				} else if (effectiveDist <= 15.0) {
					double t = (effectiveDist - 7.5) / 7.5;
					double s = t * t * (3.0 - 2.0 * t);
					canyonY = (SEA_LEVEL - 1.5) * (1.0 - s) + (SEA_LEVEL + 1.5) * s; // Gentle curved riverbank promenade
				} else if (x > riverCenterX && effectiveDist <= 31.0) {
					double t = Math.min(1.0, (effectiveDist - 15.0) / 10.0);
					double s = t * t * (3.0 - 2.0 * t);
					canyonY = (SEA_LEVEL + 1.5) * (1.0 - s) + (SEA_LEVEL + 9.0) * s + bankNoise * 0.35; // Smooth East Terrace slope
				} else if (x < riverCenterX && effectiveDist <= 33.0) {
					double t = Math.min(1.0, (effectiveDist - 15.0) / 12.0);
					double s = t * t * (3.0 - 2.0 * t);
					canyonY = (SEA_LEVEL + 1.5) * (1.0 - s) + (SEA_LEVEL + 15.0) * s + bankNoise * 0.45; // Smooth West Observatory cliff
				} else {
					double t = Math.min(1.0, (effectiveDist - 31.0) / 14.0);
					double s = t * t * (3.0 - 2.0 * t);
					double baseEdge = (x > riverCenterX) ? (SEA_LEVEL + 9.0) : (SEA_LEVEL + 15.0);
					canyonY = baseEdge * (1.0 - s) + (SEA_LEVEL + 20.0 + bankNoise) * s;
				}
				if (dSanct <= 54.0) return (int) Math.round(canyonY);
				double t = (dSanct - 54.0) / 24.0;
				double s = t * t * (3.0 - 2.0 * t);
				return (int) Math.round(canyonY * (1.0 - s) + raw * s);
			}
		}

		// 2. Smooth contoured Arrival Dais plateau around (0, 0) (compact on Giant Timber Forest so trees hug the Dais!)
		int daisY = Math.max(SEA_LEVEL + 4, computeRawSurfaceY(0, 0));
		double dSpawn = Math.hypot(x, z);
		boolean giantForest = (config.primaryBiome() == PrimaryBiome.KADISH_TITANWOOD);
		double daisFlatR = giantForest ? 14.0 : 20.0;
		double daisBlendR = giantForest ? 24.0 : 42.0;
		if (dSpawn <= daisFlatR) return daisY;
		if (dSpawn < daisBlendR) {
			double t = (dSpawn - daisFlatR) / (daisBlendR - daisFlatR);
			double s = t * t * (3.0 - 2.0 * t);
			return (int) Math.round(daisY * (1.0 - s) + raw * s);
		}

		// 3. Smoothly flatten plateau under a rare Major Discovery (Castle / Ziggurat / Vault) so it sits grounded!
		if (discoverySite != null && discoverySite.type() != MajorDiscoveryType.SEA_BASTION) {
			double dd = Math.hypot(x - discoverySite.x(), z - discoverySite.z());
			if (dd < 42.0) {
				int siteY = Math.max(SEA_LEVEL + 5, computeRawSurfaceY(discoverySite.x(), discoverySite.z()));
				if (dd <= 22.0) return siteY;
				double t = (dd - 22.0) / 20.0;
				double s = t * t * (3.0 - 2.0 * t);
				return (int) Math.round(siteY * (1.0 - s) + raw * s);
			}
		}

		// 4. SEAMLESS ZERO-BERM Settlement Plateaus: flat core pad smoothly blending outward with ZERO circular cliff!
		for (AgeConfig.TribeInfo tribe : tribes) {
			if (tribe.underground()) continue;
			double dt = Math.hypot(x - tribe.centerX(), z - tribe.centerZ());
			double padR = (vStyle == VillageStyle.WALLED_COMPOUND) ? 54.0 : (giantForest ? 32.0 : 50.0);
			double blendW = 32.0;
			if (dt < padR + blendW) {
				int anchorY = Math.max(SEA_LEVEL + 5, computeRawSurfaceY(tribe.centerX(), tribe.centerZ()));
				if (dt <= padR) {
					return anchorY;
				}
				double t = (dt - padR) / blendW;
				double s = t * t * (3.0 - 2.0 * t);
				return (int) Math.round(anchorY * (1.0 - s) + raw * s);
			}
		}

		return raw;
	}

	public int getArrivalDaisY() {
		if (config.lostAgePreset().isOreCavern()) return 42;
		if (config.resolvedVillageStyle() == VillageStyle.SEA_CITADEL) return SEA_LEVEL + 5;
		if (config.resolvedVillageStyle() == VillageStyle.CHANNELWOOD_BOG) return SEA_LEVEL + 2;
		return Math.max(SEA_LEVEL + 4, computeRawSurfaceY(0, 0));
	}

	/**
	 * Floating Islands Architecture:
	 * - Scenic Arrival Dais Sky-Island at (0, 0) [radius 24]
	 * - BIGGER Central Sky-Island at (0, 72) [radius 52] holding the town comfortably with zero dangling stilts!
	 * - 3 Surrounding Offshoot Sky-Islands at East (72, 72), West (-72, 72), South (0, 144) [radius 22-24]
	 *   connected via Cardinal Sky-Bridges!
	 */
	public double floatingIslandDensity(int x, int z) {
		double best = 0.0;
		// 1. Arrival Dais Sky-Island at (0, 0)
		double dSpawn = Math.hypot(x, z);
		if (dSpawn < 24.0) {
			best = Math.max(best, 1.0 - (dSpawn / 24.0));
		}
		// 2. Bigger Central Sky-Island at (0, 72)
		double dCentral = Math.hypot(x, z - 72.0);
		if (dCentral < 52.0) {
			best = Math.max(best, 1.0 - (dCentral / 52.0));
		}
		// 3. Three Surrounding Offshoot Sky-Islands around the Bigger Central Island!
		int[][] offshoots = {{72, 72, 23}, {-72, 72, 23}, {0, 144, 24}};
		for (int[] off : offshoots) {
			double dOff = Math.hypot(x - off[0], z - off[1]);
			if (dOff < off[2]) {
				best = Math.max(best, 1.0 - (dOff / off[2]));
			}
		}
		// 4. Rare Major Discovery Sky-Island
		if (discoverySite != null) {
			double dd = Math.hypot(x - discoverySite.x(), z - discoverySite.z());
			if (dd < 28.0) best = Math.max(best, 1.0 - (dd / 28.0));
		}
		// 5. Additional Settlement Island (if any beyond primary)
		for (AgeConfig.TribeInfo tribe : tribes) {
			double dt = Math.hypot(x - tribe.centerX(), z - tribe.centerZ());
			double tr = (tribe.tribeId() == 0) ? 52.0 : 38.0;
			if (dt < tr) best = Math.max(best, 1.0 - (dt / tr));
		}
		// 6. Distant scenic sky-archipelago islands beyond the core cluster
		if (config.worldScope() != WorldScope.SINGLE_ISLAND && Math.hypot(x, z - 72.0) > 96.0) {
			double threshold = 0.48 - (config.landWaterRatio() / 100.0) * 0.30;
			double n = continentNoise.fbm2(x * 0.0068, z * 0.0068, 2);
			if (n > threshold) {
				best = Math.max(best, Math.min(1.0, (n - threshold) / 0.45));
			}
		}
		return best;
	}

	public boolean isFloatingWorld() {
		if (config.lostAgePreset().isOreCavern()) return false;
		return config.terrainRelief() == TerrainRelief.FLOATING_ISLES || config.worldStyle() == WorldStyle.END;
	}

	public boolean hasSolidGroundAt(int x, int z) {
		if (!isFloatingWorld()) return true;
		return floatingIslandDensity(x, z) > 0.30;
	}

	private BlockState pickSurfaceBlock(int x, int z, int topY, int subBiome) {
		// 1. Monumental signature strata overrides!
		if (config.primaryBiome() == PrimaryBiome.CRIMSON_SPIRES) {
			int slope = Math.max(
				Math.abs(computeRawSurfaceY(x + 2, z) - topY),
				Math.abs(computeRawSurfaceY(x, z + 2) - topY)
			);
			if (topY >= SEA_LEVEL + 26 || slope >= 4) {
				int band = Math.floorMod(topY / 5, 3);
				if (band == 0) return Blocks.DEEPSLATE.defaultBlockState();
				if (band == 1) return Blocks.BASALT.defaultBlockState();
				return Blocks.TUFF.defaultBlockState();
			}
			return Blocks.CRIMSON_NYLIUM.defaultBlockState();
		}

		if (config.primaryBiome() == PrimaryBiome.HIGHLAND_PEAKS) {
			// Non-green misty alpine palette: snow/calcite summits, amber podzol & pale moss mid-slopes, periwinkle-tinted grass valleys!
			double patch = detailNoise.fbm2(x * 0.045, z * 0.045, 2);
			if (topY >= SEA_LEVEL + 28) return (patch > 0.15) ? Blocks.SNOW_BLOCK.defaultBlockState() : Blocks.CALCITE.defaultBlockState();
			if (topY >= SEA_LEVEL + 18) return (patch > 0.20) ? Blocks.CALCITE.defaultBlockState() : Blocks.PODZOL.defaultBlockState();
			if (patch > 0.35) return Blocks.PODZOL.defaultBlockState();
			if (patch < -0.35) return Blocks.PALE_MOSS_BLOCK.defaultBlockState();
			return Blocks.GRASS_BLOCK.defaultBlockState();
		}

		if (config.primaryBiome() == PrimaryBiome.SPIRAL_FEN) {
			double n = detailNoise.fbm2(x * 0.045, z * 0.045, 2);
			if (n > 0.36) return Blocks.SCULK.defaultBlockState();
			if (n < -0.34) return Blocks.DYED_TERRACOTTA.cyan().defaultBlockState();
			if (subBiome == 2) return Blocks.MOSS_BLOCK.defaultBlockState();
			return Blocks.WARPED_NYLIUM.defaultBlockState();
		}

		if (config.primaryBiome() == PrimaryBiome.ROSE_CHASM) {
			int band = Math.floorMod(topY / 4, 4);
			return switch (band) {
				case 0 -> Blocks.DYED_TERRACOTTA.pink().defaultBlockState();
				case 1 -> Blocks.DYED_TERRACOTTA.magenta().defaultBlockState();
				case 2 -> Blocks.TERRACOTTA.defaultBlockState();
				default -> Blocks.RED_NETHER_BRICKS.defaultBlockState();
			};
		}

		if (config.primaryBiome() == PrimaryBiome.KADISH_TITANWOOD) {
			double n = detailNoise.fbm2(x * 0.055, z * 0.055, 2);
			if (n > 0.34) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
			if (n < -0.32) return Blocks.PODZOL.defaultBlockState();
			if (n > 0.12) return Blocks.ROOTED_DIRT.defaultBlockState();
			return Blocks.MOSS_BLOCK.defaultBlockState();
		}

		if (config.primaryBiome() == PrimaryBiome.TELEDAHN_LAGOON) {
			double n = detailNoise.fbm2(x * 0.05, z * 0.05, 2);
			if (topY <= SEA_LEVEL) return n > 0.15 ? Blocks.CLAY.defaultBlockState() : Blocks.MUD.defaultBlockState();
			if (n > 0.25) return Blocks.MOSS_BLOCK.defaultBlockState();
			if (n < -0.25) return Blocks.PODZOL.defaultBlockState();
			return Blocks.MUD.defaultBlockState();
		}

		if (config.primaryBiome() == PrimaryBiome.RED_WASTELAND) {
			double river = Math.abs(detailNoise.fbm2(x * 0.011 + 17, z * 0.011 - 29, 2));
			if (river < 0.042 && topY <= SEA_LEVEL + 18) {
				return (river < 0.020) ? Blocks.SMOOTH_SANDSTONE.defaultBlockState() : Blocks.SANDSTONE.defaultBlockState();
			}
			if (topY >= SEA_LEVEL + 20) {
				int band = Math.floorMod(topY / 3, 4);
				return switch (band) {
					case 0 -> Blocks.DYED_TERRACOTTA.orange().defaultBlockState();
					case 1 -> Blocks.RED_SANDSTONE.defaultBlockState();
					case 2 -> Blocks.TERRACOTTA.defaultBlockState();
					default -> Blocks.DYED_TERRACOTTA.red().defaultBlockState();
				};
			}
		}

		if (config.worldStyle() == WorldStyle.OVERWORLD && !isFloatingWorld()) {
			double beachEdge = SEA_LEVEL + 1.5 + detailNoise.noise2(x * 0.04, z * 0.04) * 1.4;
			if (topY <= beachEdge && config.primaryBiome() != PrimaryBiome.GLACIAL_TUNDRA
				&& config.primaryBiome() != PrimaryBiome.VOLCANIC_ASH && config.primaryBiome() != PrimaryBiome.STONY_BARRENS) {
				if (config.primaryBiome() == PrimaryBiome.RED_WASTELAND) return Blocks.RED_SAND.defaultBlockState();
				if (topY <= SEA_LEVEL - 4) return Blocks.GRAVEL.defaultBlockState();
				return (detailNoise.noise2(x * 0.08, z * 0.08) > 0.45) ? Blocks.GRAVEL.defaultBlockState() : Blocks.SAND.defaultBlockState();
			}
		}
		if (config.primaryBiome() == PrimaryBiome.GOLDEN_DESERT) {
			return switch (subBiome) {
				case 1 -> Blocks.SMOOTH_SANDSTONE.defaultBlockState();
				case 2 -> Blocks.SANDSTONE.defaultBlockState();
				default -> Blocks.SAND.defaultBlockState();
			};
		}
		if (config.primaryBiome() == PrimaryBiome.STONY_BARRENS) {
			// Dramatic Basalt Delta strata: smooth basalt, dark blackstone shelves, and glowing magma rims near low basins!
			double bN = detailNoise.fbm2(x * 0.07, z * 0.07, 2);
			if (topY <= SEA_LEVEL + 3 && bN < -0.22) return Blocks.MAGMA_BLOCK.defaultBlockState();
			if (bN > 0.25) return Blocks.BASALT.defaultBlockState();
			if (bN < -0.15) return Blocks.BLACKSTONE.defaultBlockState();
			return Blocks.SMOOTH_BASALT.defaultBlockState();
		}
		// Climate-locked sub-biome surface differentiation!
		return switch (config.primaryBiome().climate) {
			case ARID_HOT -> switch (subBiome) {
				case 1 -> Blocks.TERRACOTTA.defaultBlockState();            // Rocky Mesa / Badlands
				case 2 -> Blocks.CALCITE.defaultBlockState();               // Cracked Salt Flats
				case 3 -> Blocks.RED_SANDSTONE.defaultBlockState();         // Exposed Martian Ridge
				default -> palette.surfaceTopState();
			};
			case FROZEN -> switch (subBiome) {
				case 1 -> Blocks.PACKED_ICE.defaultBlockState();
				case 2 -> Blocks.POWDER_SNOW.defaultBlockState();
				case 3 -> Blocks.BLUE_ICE.defaultBlockState();
				default -> palette.surfaceTopState();
			};
			case VOLCANIC -> switch (subBiome) {
				case 1 -> Blocks.SMOOTH_BASALT.defaultBlockState();
				case 2 -> Blocks.OBSIDIAN.defaultBlockState();
				case 3 -> Blocks.TUFF.defaultBlockState();
				default -> palette.surfaceTopState();
			};
			case EXOTIC_MIST -> switch (subBiome) {
				case 1 -> Blocks.MOSS_BLOCK.defaultBlockState();
				case 2 -> Blocks.MYCELIUM.defaultBlockState();
				case 3 -> Blocks.MUD.defaultBlockState();
				default -> palette.surfaceTopState();
			};
			case TEMPERATE -> switch (subBiome) {
				case 1 -> Blocks.PODZOL.defaultBlockState();
				case 2 -> Blocks.MOSS_BLOCK.defaultBlockState();
				case 3 -> Blocks.COARSE_DIRT.defaultBlockState();
				default -> palette.surfaceTopState();
			};
		};
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(
		ChunkAccess chunk,
		Blender blender,
		RandomState randomState,
		StructureManager structureManager,
		WorldGenRegion region,
		Set<Holder<Biome>> biomes
	) {
		ChunkPos cp = chunk.getPos();
		int minX = cp.getMinBlockX();
		int minZ = cp.getMinBlockZ();
		int minY = chunk.getMinY();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		boolean floating = isFloatingWorld();
		boolean oreCavern = config.lostAgePreset().isOreCavern();
		boolean hasFluidSea = !floating && !oreCavern && config.primaryBiome() != PrimaryBiome.RED_WASTELAND
			&& config.landWaterRatio() < 95 && config.worldStyle() != WorldStyle.END;
		BlockState fluid = palette.fluidState();
		BlockState stone = palette.primaryStoneState();
		BlockState deep = palette.deepStoneState();
		BlockState sub = palette.subsurfaceState();
		BlockState bedrock = Blocks.BEDROCK.defaultBlockState();
		BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();

		for (int lx = 0; lx < 16; lx++) {
			int wx = minX + lx;
			for (int lz = 0; lz < 16; lz++) {
				int wz = minZ + lz;
				int subBiome = getSubBiomeVariant(wx, wz);

				// UNIFIED BIOLUMINESCENT ORE-CAVERN LOST AGE ("The Glittering Hollows"):
				// Intimate, stylish lower vaulted crystal grotto (~18-26 blocks overhead) with curved ribs, dripstone & amethyst geodes!
				if (oreCavern) {
					double dist = Math.hypot(wx, wz);
					double radNoise = continentNoise.noise2(wx * 0.025, wz * 0.025) * 14.0;
					double cavernR = 92.0 + radNoise;
					double norm = Math.min(1.0, dist / Math.max(24.0, cavernR));
					double dome = Math.sqrt(Math.max(0.0, 1.0 - norm * norm));

					int floorY = (dist <= 16.0)
						? 42
						: (int) Math.round(41.0 + detailNoise.fbm2(wx * 0.035, wz * 0.035, 3) * 3.8 + (norm > 0.74 ? (norm - 0.74) * 22.0 : 0.0));
					// Stylish lower vaulted ceiling (~18-26 blocks above floor) with arched masonry/stone ceiling ribs!
					double ribWave = Math.abs(Math.sin((wx + wz) * 0.14)) * Math.abs(Math.sin((wx - wz) * 0.14));
					int ribDrop = (dist > 14.0 && ribWave < 0.06) ? 2 : 0;
					int ceilY = (int) Math.round(48.0 + dome * 21.0 + detailNoise.fbm2(wx * 0.045, wz * 0.045, 2) * 3.5) - ribDrop;
					double pillarN = detailNoise.ridged2(wx * 0.044 + 11.0, wz * 0.044 - 7.0, 2);
					boolean isPillar = dist > 20.0 && dist < cavernR - 8.0 && pillarN > 0.80;
					int stalactiteDrop = (dist > 16.0 && pillarN > 0.54) ? (int) Math.round((pillarN - 0.54) * 18.0) : 0;

					for (int y = minY; y <= 84; y++) {
						pos.set(wx, y, wz);
						if (y <= minY + 1 || y >= 83) {
							chunk.setBlockState(pos, bedrock);
							continue;
						}
						boolean inCavernVoid = !isPillar && dist < cavernR && y > floorY && y < (ceilY - stalactiteDrop);
						if (inCavernVoid) {
							if (dist > 18.0 && y <= 41) {
								chunk.setBlockState(pos, Blocks.WATER.defaultBlockState());
							}
							continue;
						}
						if (y == floorY && dist > 18.0 && floorY <= 40) {
							chunk.setBlockState(pos, ((wx + wz) & 3) == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState());
						} else if (y == floorY && dist <= 16.0) {
							chunk.setBlockState(pos, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
						} else if (y == ceilY - stalactiteDrop && stalactiteDrop >= 3) {
							chunk.setBlockState(pos, Blocks.DRIPSTONE_BLOCK.defaultBlockState());
						} else if (y == ceilY - stalactiteDrop && ribDrop > 0) {
							chunk.setBlockState(pos, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
						} else if (y == floorY || y == ceilY - stalactiteDrop) {
							double g = detailNoise.noise2(wx * 0.14 + y * 0.09, wz * 0.14);
							if (g > 0.56) chunk.setBlockState(pos, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
							else if (g > 0.36) chunk.setBlockState(pos, Blocks.AMETHYST_BLOCK.defaultBlockState());
							else if (g > 0.28) chunk.setBlockState(pos, Blocks.CALCITE.defaultBlockState());
							else if (g < -0.50) chunk.setBlockState(pos, Blocks.VERDANT_FROGLIGHT.defaultBlockState());
							else chunk.setBlockState(pos, Blocks.DEEPSLATE.defaultBlockState());
						} else {
							chunk.setBlockState(pos, (y < 48) ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.TUFF.defaultBlockState());
						}
					}
					continue;
				}

				if (floating) {
					double dens = floatingIslandDensity(wx, wz);
					if (dens <= 0.08) continue; // Clean cutoff eliminates tiny floating crumbs!
					int top = computeSurfaceY(wx, wz);
					double rimTaper = Math.sqrt((dens - 0.08) / 0.92);
					double thickness = 3.0 + rimTaper * (22.0 + Math.abs(detailNoise.fbm2(wx * 0.03, wz * 0.03, 2)) * 8.0);
					int bot = Math.max(minY + 14, top - (int) Math.round(thickness));
					BlockState topBlock = pickSurfaceBlock(wx, wz, top, subBiome);
					for (int y = bot; y <= top; y++) {
						pos.set(wx, y, wz);
						if (y == top) chunk.setBlockState(pos, topBlock);
						else if (y >= top - 3) chunk.setBlockState(pos, sub);
						else if (y <= bot + 2) chunk.setBlockState(pos, deep);
						else chunk.setBlockState(pos, stone);
					}
					continue;
				}

				int top = computeSurfaceY(wx, wz);
				BlockState topBlock = pickSurfaceBlock(wx, wz, top, subBiome);

				// Check if inside a guaranteed Hidden Lush Oasis Cavern beneath an underground tribe
				boolean inOasisHub = false;
				int oasisFloor = 24;
				int oasisCeiling = 46;
				if (resolvedSub == SubterraneanType.LUSH_OASIS) {
					for (AgeConfig.TribeInfo t : tribes) {
						if (t.underground()) {
							double d = Math.hypot(wx - t.centerX(), wz - t.centerZ());
							if (d < 36.0) {
								inOasisHub = true;
								double dome = Math.sqrt(Math.max(0.0, 1.0 - (d / 36.0) * (d / 36.0)));
								oasisCeiling = (int) Math.round(28 + dome * 20);
								break;
							}
						}
					}
				}

				// Stormy Stony Barrens inland volcanic basins hold shallow glowing lava pools (ocean remains water!)
				boolean stonyLavaBasin = (config.primaryBiome() == PrimaryBiome.STONY_BARRENS
					&& Math.hypot(wx, wz) > 34.0 && Math.hypot(wx, wz) < 160.0
					&& top <= SEA_LEVEL - 1);

				for (int y = minY; y <= Math.max(top, hasFluidSea ? SEA_LEVEL : top); y++) {
					pos.set(wx, y, wz);
					if (y <= minY + 1) {
						chunk.setBlockState(pos, bedrock);
						continue;
					}

					if (y > top) {
						if (stonyLavaBasin && y <= SEA_LEVEL) {
							chunk.setBlockState(pos, Blocks.LAVA.defaultBlockState());
						} else if (hasFluidSea && y <= SEA_LEVEL) {
							chunk.setBlockState(pos, fluid);
						}
						continue;
					}

					// Subterranean Cavern Carving (strictly below surface crust!)
					boolean carved = false;
					if (inOasisHub && y > oasisFloor && y < Math.min(oasisCeiling, top - 8)) {
						carved = true;
					} else if (y > minY + 8 && y < top - 10) {
						double cScale = (resolvedSub == SubterraneanType.LUSH_OASIS || config.terrainRelief() == TerrainRelief.HOLLOW_CAVERNS)
							? 0.032 : 0.048;
						double cn = caveNoise.noise3(wx * cScale, y * 0.055, wz * cScale);
						double threshold = (config.terrainRelief() == TerrainRelief.HOLLOW_CAVERNS) ? 0.34
							: (resolvedSub == SubterraneanType.LUSH_OASIS ? 0.42 : 0.56);
						if (cn > threshold) {
							carved = true;
						}
					}

					if (carved) {
						if (inOasisHub && y <= oasisFloor + 2 && config.primaryBiome() != PrimaryBiome.RED_WASTELAND) {
							double dCenter = tribes.isEmpty() ? 99 : Math.hypot(wx - tribes.get(0).centerX(), wz - tribes.get(0).centerZ());
							if (dCenter > 15.0 && dCenter < 27.0) {
								chunk.setBlockState(pos, Blocks.WATER.defaultBlockState());
							}
						}
						continue;
					}

					// Oasis cavern floor & ceiling moss/glow accent
					if (inOasisHub && y == oasisFloor) {
						chunk.setBlockState(pos, moss);
						continue;
					}

					if (y == top) {
						chunk.setBlockState(pos, topBlock);
					} else if (y >= top - 3) {
						chunk.setBlockState(pos, sub);
					} else if (y < 8) {
						chunk.setBlockState(pos, deep);
					} else {
						chunk.setBlockState(pos, stone);
					}
				}

				// Hollow Caverns / Nether Style roof canopy
				if (config.terrainRelief() == TerrainRelief.HOLLOW_CAVERNS || config.worldStyle() == WorldStyle.NETHER) {
					int roofBot = 148 + (int) Math.round(detailNoise.fbm2(wx * 0.03, wz * 0.03, 2) * 14.0);
					for (int y = roofBot; y <= 164; y++) {
						pos.set(wx, y, wz);
						chunk.setBlockState(pos, y >= 163 ? bedrock : deep);
					}
				}
			}
		}

		// World-Aware Resource & Ore Veins scaled by Resource Abundance slider!
		placeOres(chunk, cp);

		return CompletableFuture.completedFuture(chunk);
	}

	private void placeOres(ChunkAccess chunk, ChunkPos cp) {
		int minX = cp.getMinBlockX();
		int minZ = cp.getMinBlockZ();
		Random rand = new Random(config.seed() ^ (cp.x() * 341873128712L + cp.z() * 132897987541L));
		boolean oreCavern = config.lostAgePreset().isOreCavern();
		int veins;
		if (oreCavern) {
			veins = 88; // Super-dense sparkling treasure cavern dump!
		} else {
			int base = 5 + (config.resourceAbundance() / 6);
			if (config.resourceFocus() != ResourceFocus.AUTO && config.resourceFocus() != ResourceFocus.TIMBER_HARVEST) {
				base += 8;
			}
			veins = base;
		}

		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = 0; i < veins; i++) {
			int ox = minX + rand.nextInt(16);
			int oz = minZ + rand.nextInt(16);
			int oy = oreCavern
				? (26 + rand.nextInt(68))
				: (-48 + rand.nextInt(135));
			BlockState ore = pickOreForWorld(oy, rand);
			if (ore == null) continue;
			int size = oreCavern
				? (7 + rand.nextInt(8))
				: (3 + rand.nextInt(3 + config.resourceAbundance() / 28));
			for (int s = 0; s < size; s++) {
				int px = ox + rand.nextInt(3) - 1;
				int py = oy + rand.nextInt(3) - 1;
				int pz = oz + rand.nextInt(3) - 1;
				if (px < minX || px >= minX + 16 || pz < minZ || pz >= minZ + 16) continue;
				if (py <= chunk.getMinY() + 2 || py >= chunk.getMaxY() - 2) continue;
				if (oreCavern && Math.hypot(px, pz) < 16.0 && py >= 47) continue; // Keep Dais floor crisp!
				pos.set(px, py, pz);
				BlockState existing = chunk.getBlockState(pos);
				boolean replaceable = existing.is(palette.primaryStone()) || existing.is(palette.deepStone()) || existing.is(palette.subsurface());
				if (oreCavern && !existing.isAir() && !existing.is(Blocks.BEDROCK) && !existing.is(Blocks.WATER) && !existing.is(Blocks.LAVA) && !existing.is(Blocks.POLISHED_DEEPSLATE)) {
					replaceable = true;
				}
				if (replaceable) {
					chunk.setBlockState(pos, ore);
				}
			}
		}
	}

	private BlockState pickOreForWorld(int y, Random rand) {
		int rich = config.resourceAbundance();
		float roll = rand.nextFloat();

		// 1. Unified Bioluminescent Multi-Ore Cavern Dump ("The Glittering Hollows"): EVERY valuable real ore & crystal!
		if (config.lostAgePreset().isOreCavern()) {
			if (roll < 0.28f) return Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
			if (roll < 0.46f) return Blocks.DEEPSLATE_EMERALD_ORE.defaultBlockState();
			if (roll < 0.62f) return (rand.nextBoolean() ? Blocks.DEEPSLATE_GOLD_ORE : Blocks.RAW_GOLD_BLOCK).defaultBlockState();
			if (roll < 0.72f) return Blocks.ANCIENT_DEBRIS.defaultBlockState();
			if (roll < 0.84f) return Blocks.DEEPSLATE_LAPIS_ORE.defaultBlockState();
			if (roll < 0.93f) return Blocks.AMETHYST_BLOCK.defaultBlockState();
			return (rand.nextBoolean() ? Blocks.SEA_LANTERN : Blocks.PEARLESCENT_FROGLIGHT).defaultBlockState();
		}

		// 2. Player-chosen Resource Focus (real usable Minecraft ores; rare choices destabilize the Age!)
		switch (config.resourceFocus()) {
			case DIAMOND_RICH -> {
				if (roll < 0.36f && y < 44) return (y < 12 ? Blocks.DEEPSLATE_DIAMOND_ORE : Blocks.DIAMOND_ORE).defaultBlockState();
				if (roll < 0.55f) return Blocks.LAPIS_ORE.defaultBlockState();
				if (roll < 0.75f) return Blocks.IRON_ORE.defaultBlockState();
				if (roll < 0.90f) return Blocks.COAL_ORE.defaultBlockState();
				return Blocks.REDSTONE_ORE.defaultBlockState();
			}
			case GOLD_EMERALD -> {
				if (roll < 0.38f) return (y < 12 ? Blocks.DEEPSLATE_GOLD_ORE : Blocks.GOLD_ORE).defaultBlockState();
				if (roll < 0.60f) return (y < 12 ? Blocks.DEEPSLATE_EMERALD_ORE : Blocks.EMERALD_ORE).defaultBlockState();
				if (roll < 0.78f) return Blocks.IRON_ORE.defaultBlockState();
				return Blocks.COPPER_ORE.defaultBlockState();
			}
			case ANCIENT_DEBRIS -> {
				if (roll < 0.16f && y < 38) return Blocks.ANCIENT_DEBRIS.defaultBlockState();
				if (roll < 0.52f) return Blocks.NETHER_GOLD_ORE.defaultBlockState();
				if (roll < 0.78f) return Blocks.NETHER_QUARTZ_ORE.defaultBlockState();
				return Blocks.GILDED_BLACKSTONE.defaultBlockState();
			}
			case CRYSTAL_LAPIS -> {
				if (roll < 0.30f) return Blocks.AMETHYST_BLOCK.defaultBlockState();
				if (roll < 0.56f) return Blocks.LAPIS_ORE.defaultBlockState();
				if (roll < 0.76f) return Blocks.NETHER_QUARTZ_ORE.defaultBlockState();
				if (roll < 0.90f) return Blocks.EMERALD_ORE.defaultBlockState();
				return Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
			}
			case IRON_COAL -> {
				if (roll < 0.42f) return Blocks.IRON_ORE.defaultBlockState();
				if (roll < 0.70f) return Blocks.COAL_ORE.defaultBlockState();
				if (roll < 0.88f) return Blocks.COPPER_ORE.defaultBlockState();
				return Blocks.REDSTONE_ORE.defaultBlockState();
			}
			default -> {}
		}

		// 3. Natural Biome Ore Mix
		if (config.worldStyle() == WorldStyle.NETHER || config.primaryBiome() == PrimaryBiome.VOLCANIC_ASH) {
			if (rich >= 70 && y < 12 && roll < 0.08f) return Blocks.ANCIENT_DEBRIS.defaultBlockState();
			if (roll < 0.35f) return Blocks.NETHER_QUARTZ_ORE.defaultBlockState();
			if (roll < 0.70f) return Blocks.NETHER_GOLD_ORE.defaultBlockState();
			return Blocks.GILDED_BLACKSTONE.defaultBlockState();
		}
		if (config.worldStyle() == WorldStyle.END || config.primaryBiome() == PrimaryBiome.VIOLET_CANOPY
			|| config.primaryBiome() == PrimaryBiome.LUMINOUS_GLADE || config.primaryBiome() == PrimaryBiome.SPIRAL_FEN
			|| config.primaryBiome() == PrimaryBiome.ROSE_CHASM) {
			if (rich >= 60 && y < 20 && roll < 0.14f) return Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
			if (roll < 0.45f) return Blocks.AMETHYST_BLOCK.defaultBlockState();
			if (roll < 0.75f) return Blocks.LAPIS_ORE.defaultBlockState();
			return Blocks.GOLD_ORE.defaultBlockState();
		}
		// Overworld / Mars / Glacial / Kadish / Teledahn
		if (y < 10 && roll < (0.04f + rich * 0.0018f)) return Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
		if (y < 32 && roll < (0.14f + rich * 0.0018f)) return Blocks.GOLD_ORE.defaultBlockState();
		if (roll < 0.35f) return Blocks.IRON_ORE.defaultBlockState();
		if (roll < 0.55f) return Blocks.COPPER_ORE.defaultBlockState();
		if (roll < 0.72f) return Blocks.COAL_ORE.defaultBlockState();
		if (roll < 0.86f) return Blocks.REDSTONE_ORE.defaultBlockState();
		return (rich >= 65 && rand.nextBoolean()) ? Blocks.EMERALD_ORE.defaultBlockState() : Blocks.LAPIS_ORE.defaultBlockState();
	}

	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
		ChunkPos cp = chunk.getPos();
		int minX = cp.getMinBlockX();
		int minZ = cp.getMinBlockZ();
		Random rand = new Random(config.seed() ^ (cp.x() * 918273L + cp.z() * 482917L));

		// Bioluminescent Ore-Cavern Lost Age: hang sparkling Glow Berry vines, Froglight clusters & ore crystals!
		if (config.lostAgePreset().isOreCavern()) {
			decorateBioluminescentOreCavern(level, minX, minZ, rand);
			return;
		}

		// Keep Arrival Dais (0,0) clean of stray wild trees & monoliths (tighter on Giant Timber Forest so trees embrace the Dais!)
		double daisGuard = (config.primaryBiome() == PrimaryBiome.KADISH_TITANWOOD) ? 14.0 : 24.0;
		if (Math.hypot(minX + 8, minZ + 8) < daisGuard) return;

		int cx = minX + 8, cz = minZ + 8;
		boolean centerFree = !isNearSettlementOrDais(cx, cz) && hasSolidGroundAt(cx, cz);
		VillageStyle vStyle = config.resolvedVillageStyle();
		FloraTheme flora = config.resolvedFloraTheme();
		GeologyFeature geo = config.resolvedGeologyFeature();

		// Detect if this chunk sits on one of the world's Secret Far Islands (beyond the main continent horizon!)
		AgeConfig.SecretFarIsland farIsland = findSecretFarIslandAt(cx, cz);

		// 1. Monumental Planetary Landmarks, Decoupled Geology Features & URU Colossal Flora!
		if (!isFloatingWorld() && centerFree) {
			int cy = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, cx, cz);
			int oceanFloor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, cx, cz);

			if (farIsland != null) {
				if (cy > SEA_LEVEL + 1 && cy < 175 && rand.nextInt(3) == 0) {
					switch (farIsland.contrastBiome()) {
						case TELEDAHN_LAGOON -> placeTeledahnGiantToadstool(level, new BlockPos(cx, cy - 1, cz), rand);
						case KADISH_TITANWOOD -> placeKadishTitanTree(level, new BlockPos(cx, cy, cz), rand);
						case ROSE_CHASM -> placeColossalCoralTendril(level, new BlockPos(cx, cy - 2, cz), rand);
						case SPIRAL_FEN -> placeGiantSpiralFern(level, new BlockPos(cx, cy - 1, cz), rand);
						default -> placeCrystalOutcrop(level, new BlockPos(cx, cy, cz), rand);
					}
				}
			} else if (config.primaryBiome() == PrimaryBiome.STONY_BARRENS && cy > SEA_LEVEL && cy < 175) {
				// Dramatic Basalt Delta vertical basalt columns!
				for (int b = 0; b < 3; b++) {
					int bx = minX + 2 + rand.nextInt(12);
					int bz = minZ + 2 + rand.nextInt(12);
					if (isNearSettlementOrDais(bx, bz)) continue;
					int by = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, bx, bz);
					if (by > SEA_LEVEL + 1 && by < 165) {
						int colH = 3 + rand.nextInt(7);
						for (int dy = 0; dy < colH; dy++) {
							safeSetBlock(level, new BlockPos(bx, by + dy, bz),
								(dy == colH - 1) ? Blocks.POLISHED_BASALT.defaultBlockState() : Blocks.BASALT.defaultBlockState());
						}
					}
				}
			} else if (flora == FloraTheme.GIANT_TOADSTOOLS && config.primaryBiome() == PrimaryBiome.TELEDAHN_LAGOON && rand.nextInt(3) == 0) {
				int baseY = Math.max(SEA_LEVEL - 5, Math.min(cy, oceanFloor));
				if (baseY < 160) {
					placeTeledahnGiantToadstool(level, new BlockPos(cx, baseY - 1, cz), rand);
				}
			} else if (flora == FloraTheme.KADISH_TITANWOOD && cy > SEA_LEVEL + 1 && cy < 165) {
				if (rand.nextInt(3) != 0) {
					placeKadishTitanTree(level, new BlockPos(cx, cy, cz), rand);
				} else if (rand.nextInt(4) == 0 && config.civilizationEra() != CivilizationEra.UNINHABITED) {
					placeKadishRingArch(level, new BlockPos(cx, cy, cz), rand);
				}
			} else if (flora == FloraTheme.SPIRAL_FERNS && cy > SEA_LEVEL + 2 && cy < 180 && rand.nextInt(4) == 0) {
				placeGiantSpiralFern(level, new BlockPos(cx, cy - 1, cz), rand);
			} else if (cy > SEA_LEVEL + 2 && cy < 185) {
				switch (geo) {
					case STONE_ARCHES -> {
						if (rand.nextInt(10) == 0) placeBenthusiArch(level, new BlockPos(cx, cy - 3, cz), rand);
					}
					case HOODOO_SPIRES, CANYON_MESAS -> {
						if (rand.nextInt(6) == 0) placeTieredHoodooSpire(level, new BlockPos(cx, cy - 2, cz), rand);
					}
					case CORAL_TENDRILS -> {
						if (rand.nextInt(5) == 0) placeColossalCoralTendril(level, new BlockPos(cx, cy - 3, cz), rand);
					}
					case CRYSTAL_OUTCROPS -> {
						if (rand.nextInt(5) == 0) placeCrystalOutcrop(level, new BlockPos(cx, cy, cz), rand);
					}
					case ALPINE_BRIDGES -> {
						if (cy <= SEA_LEVEL + 26 && rand.nextInt(11) == 0) placeStoneValleyBridge(level, new BlockPos(cx, cy - 1, cz), rand);
					}
					default -> {}
				}
			}
		}

		// 2. Decoupled Signature & Vanilla-Style Mega-Flora (ALL using real tintable Minecraft leaf blocks!)
		int timberBonus = (config.resourceFocus() == ResourceFocus.TIMBER_HARVEST) ? 2 : 0;
		int treeAttempts;
		if (farIsland != null) {
			treeAttempts = 3;
		} else if (config.primaryBiome() == PrimaryBiome.GOLDEN_DESERT) {
			// True desert: ~88% fewer trees — wide open sun-baked sand dunes with rare isolated oasis groves!
			treeAttempts = (rand.nextInt(8) == 0) ? 1 : 0;
		} else if (config.primaryBiome() == PrimaryBiome.STONY_BARRENS) {
			treeAttempts = 0;
		} else if (vStyle == VillageStyle.CHANNELWOOD_BOG) {
			// True Swamp World: scattered gnarled swamp trees on dry mossy hummocks across the whole wetland!
			treeAttempts = 2;
		} else {
			treeAttempts = switch (flora) {
				case NONE, WILDFLOWER_MEADOW -> 0;
				case CLASSIC_FOREST -> 3 + (config.resourceAbundance() / 35) + timberBonus;
				case BIOLUMINESCENT_ARCADIA -> 3 + (config.resourceAbundance() / 40) + timberBonus;
				case SWOOPING_SAVANNA, CRIMSON_SPIRES, SPIRAL_FERNS -> 2 + timberBonus / 2;
				case GIANT_TOADSTOOLS -> 2;
				case KADISH_TITANWOOD -> 4;
				default -> 2;
			};
		}

		for (int i = 0; i < treeAttempts; i++) {
			int tx = minX + 3 + rand.nextInt(10);
			int tz = minZ + 3 + rand.nextInt(10);
			if (isNearSettlementOrDais(tx, tz)) continue;
			if (!hasSolidGroundAt(tx, tz)) continue;
			int ty = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, tx, tz);
			if (ty <= SEA_LEVEL || ty > 200) continue;
			BlockPos base = new BlockPos(tx, ty, tz);
			BlockState ground = level.getBlockState(base.below());
			if (ground.isAir() || ground.is(Blocks.WATER) || ground.is(Blocks.LAVA)) continue;

			if (config.lostAgePreset() == LostAgePreset.EVERBLOOM_SANCTUARY) {
				placeClassicTree(level, base, Blocks.CHERRY_LOG, rand.nextBoolean() ? Blocks.CHERRY_LEAVES : Blocks.FLOWERING_AZALEA_LEAVES, rand);
				continue;
			}

			if (farIsland != null) {
				switch (farIsland.contrastBiome()) {
					case LUMINOUS_GLADE -> placeLuminousOrbTree(level, base, rand);
					case VIOLET_CANOPY -> placeVioletMegaTree(level, base, rand);
					case TELEDAHN_LAGOON -> placeGiantMushroom(level, base, rand.nextBoolean(), rand);
					case ROSE_CHASM -> placeUmbrellaPalm(level, base, rand);
					case CRIMSON_SAVANNA -> placeSwoopingSavannaAcacia(level, base, true, rand);
					case GLACIAL_TUNDRA -> placePineTree(level, base, rand);
					default -> placeClassicTree(level, base, palette.logBlock(), palette.leavesBlock(), rand);
				}
				continue;
			}

			if (vStyle == VillageStyle.CHANNELWOOD_BOG) {
				placeAmberUmbrellaTree(level, base, rand);
				continue;
			}

			int subBiome = getSubBiomeVariant(tx, tz);
			switch (flora) {
				case SWOOPING_SAVANNA -> {
					if (rand.nextInt(3) != 0) placeSwoopingSavannaAcacia(level, base, true, rand);
					else placeCrimsonAcacia(level, base, rand);
				}
				case BIOLUMINESCENT_ARCADIA -> {
					int roll = rand.nextInt(5);
					if (roll == 0) placeGiantMushroom(level, base, false, rand);
					else if (roll <= 2) placeLuminousOrbTree(level, base, rand);
					else placeVioletMegaTree(level, base, rand);
				}
				case KADISH_TITANWOOD -> {
					if (rand.nextInt(4) == 0) placeGiantMushroom(level, base, rand.nextBoolean(), rand);
					else placeMega2x2Tree(level, base, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_LEAVES, true, rand);
				}
				case GIANT_TOADSTOOLS -> {
					if (rand.nextInt(3) != 0) placeGiantMushroom(level, base, rand.nextBoolean(), rand);
					else placeLayeredUmbrellaBonsai(level, base, rand);
				}
				case CRIMSON_SPIRES -> {
					placeCrimsonSpireTree(level, base, rand);
				}
				case SPIRAL_FERNS -> {
					int roll = rand.nextInt(5);
					if (roll == 0) placeGiantMushroom(level, base, false, rand);
					else if (roll == 1) placeIndigoShrubMound(level, base, rand);
					else placeLanternReed(level, base, rand);
				}
				case CLASSIC_FOREST -> {
					if (config.primaryBiome() == PrimaryBiome.AMBER_CANOPY) {
						if (rand.nextInt(4) == 0) placeGiantMushroom(level, base, rand.nextBoolean(), rand);
						else if (rand.nextInt(4) == 0) placeLayeredUmbrellaBonsai(level, base, rand);
						else {
							placeAmberUmbrellaTree(level, base, rand);
							placeReedCluster(level, base.offset(rand.nextInt(5) - 2, 0, rand.nextInt(5) - 2), rand);
						}
					} else if (config.primaryBiome() == PrimaryBiome.ROSE_CHASM) {
						placeUmbrellaPalm(level, base, rand);
					} else if (config.primaryBiome() == PrimaryBiome.HIGHLAND_PEAKS || config.primaryBiome() == PrimaryBiome.GLACIAL_TUNDRA) {
						if (rand.nextInt(4) == 0) placeMega2x2Tree(level, base, palette.logBlock(), palette.leavesBlock(), false, rand);
						else placeClassicTree(level, base, palette.logBlock(), palette.leavesBlock(), rand);
					} else if (subBiome == 1 && rand.nextInt(3) == 0) {
						placeGiantMushroom(level, base, rand.nextBoolean(), rand);
					} else if (subBiome == 2 && rand.nextInt(3) == 0) {
						placeMega2x2Tree(level, base, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_LEAVES, true, rand);
					} else if (subBiome == 3 && rand.nextInt(3) == 0) {
						placeSwoopingSavannaAcacia(level, base, false, rand);
					} else if (rand.nextInt(5) == 0) {
						placeLayeredUmbrellaBonsai(level, base, rand);
					} else if (config.landscapeDrift() >= 55) {
						placeCobaltColumnarTree(level, base, rand);
					} else if (rand.nextInt(5) == 0) {
						placeMega2x2Tree(level, base, palette.logBlock(), palette.leavesBlock(), false, rand);
					} else {
						placeClassicTree(level, base, palette.logBlock(), palette.leavesBlock(), rand);
					}
				}
				default -> {}
			}
		}

		// 3. Ground undergrowth (tall savanna grass, amber reeds, violet glow stalks, crimson/warped roots, fallen red leaves)
		decorateUndergrowth(level, minX, minZ, rand);

		// 4. Hidden Lush Oasis Cavern ceiling glow-berries & azalea flora!
		if (resolvedSub == SubterraneanType.LUSH_OASIS) {
			decorateLushCavern(level, minX, minZ, rand);
		}
	}

	private AgeConfig.SecretFarIsland findSecretFarIslandAt(int x, int z) {
		for (AgeConfig.SecretFarIsland far : secretFarIslands) {
			if (Math.hypot(x - far.x(), z - far.z()) <= far.radius() - 3) {
				return far;
			}
		}
		return null;
	}

	private void placeCrystalOutcrop(WorldGenLevel level, BlockPos base, Random rand) {
		BlockState crystal = switch (rand.nextInt(3)) {
			case 0 -> Blocks.AMETHYST_BLOCK.defaultBlockState();
			case 1 -> Blocks.SEA_LANTERN.defaultBlockState();
			default -> Blocks.QUARTZ_BLOCK.defaultBlockState();
		};
		BlockState glass = switch (rand.nextInt(3)) {
			case 0 -> Blocks.STAINED_GLASS.purple().defaultBlockState();
			case 1 -> Blocks.STAINED_GLASS.cyan().defaultBlockState();
			default -> Blocks.STAINED_GLASS.lightBlue().defaultBlockState();
		};
		int spires = 3 + rand.nextInt(3);
		for (int s = 0; s < spires; s++) {
			int ox = rand.nextInt(5) - 2;
			int oz = rand.nextInt(5) - 2;
			int h = 5 + rand.nextInt(9);
			int leanX = rand.nextInt(3) - 1;
			int leanZ = rand.nextInt(3) - 1;
			for (int y = -1; y < h; y++) {
				int px = ox + (y * leanX) / 4;
				int pz = oz + (y * leanZ) / 4;
				safeSetBlock(level, base.offset(px, y, pz), (y == h - 1 || y % 3 == 0) ? glass : crystal);
				if (y < h / 2) {
					safeSetBlock(level, base.offset(px + 1, y, pz), crystal);
				}
			}
		}
	}

	private void safeSetBlock(WorldGenLevel level, BlockPos pos, BlockState state) {
		if (pos.getY() > level.getMinY() + 1 && pos.getY() < level.getMaxY() - 1 && level.ensureCanWrite(pos)) {
			level.setBlock(pos, state, 2);
		}
	}

	private void safeSetIfAir(WorldGenLevel level, BlockPos pos, BlockState state) {
		if (pos.getY() > level.getMinY() + 1 && pos.getY() < level.getMaxY() - 1
			&& level.ensureCanWrite(pos) && level.getBlockState(pos).isAir()) {
			level.setBlock(pos, state, 2);
		}
	}

	private boolean isNearSettlementOrDais(int x, int z) {
		boolean giantForest = (config.primaryBiome() == PrimaryBiome.KADISH_TITANWOOD);
		double daisClear = giantForest ? 15.0 : 26.0;
		if (Math.hypot(x, z) < daisClear) return true;
		VillageStyle vStyle = config.resolvedVillageStyle();
		if (vStyle == VillageStyle.SEA_CITADEL && Math.hypot(x, z - 48) < 44.0) return true;
		if (vStyle == VillageStyle.CANYON_SANCTUARY && Math.hypot(x, z - 62) < 56.0) return true;
		if (vStyle == VillageStyle.CHANNELWOOD_BOG && Math.hypot(x, z - 56) < 48.0) return true;
		if (discoverySite != null && Math.hypot(x - discoverySite.x(), z - discoverySite.z()) < 28.0) return true;
		double tribeClear = giantForest ? 26.0 : 56.0;
		for (AgeConfig.TribeInfo t : tribes) {
			if (!t.underground() && Math.hypot(x - t.centerX(), z - t.centerZ()) < tribeClear) return true;
		}
		for (AgeConfig.SecretFarIsland far : secretFarIslands) {
			if (Math.hypot(x - far.x(), z - far.z()) < 14.0) return true;
		}
		return false;
	}

	private void placeCobaltColumnarTree(WorldGenLevel level, BlockPos base, Random rand) {
		int h = 8 + rand.nextInt(5);
		for (int y = 0; y < h; y++) {
			level.setBlock(base.above(y), Blocks.DARK_OAK_LOG.defaultBlockState(), 2);
		}
		BlockState leaves = palette.leavesBlock().defaultBlockState();
		for (int y = 2; y <= h + 1; y++) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (dx == 0 && dz == 0 && y < h) continue;
					BlockPos p = base.offset(dx, y, dz);
					if (level.getBlockState(p).isAir()) {
						level.setBlock(p, leaves, 2);
					}
				}
			}
		}
	}

	private void placeAmberUmbrellaTree(WorldGenLevel level, BlockPos base, Random rand) {
		int h = 11 + rand.nextInt(6);
		for (int y = 0; y < h; y++) {
			level.setBlock(base.above(y), Blocks.DARK_OAK_LOG.defaultBlockState(), 2);
			if (y < 3) {
				level.setBlock(base.offset(1, y, 0), Blocks.DARK_OAK_LOG.defaultBlockState(), 2);
			}
		}
		// Wide layered flat umbrella canopy with hanging vines
		int rad = 4;
		for (int dy = -1; dy <= 1; dy++) {
			int r = (dy == 0) ? rad : rad - 1;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (dx * dx + dz * dz > r * r + 1) continue;
					BlockPos p = base.offset(dx, h + dy, dz);
					if (level.getBlockState(p).isAir()) {
						level.setBlock(p, Blocks.OAK_LEAVES.defaultBlockState(), 2);
					}
					if (dy == -1 && (Math.abs(dx) >= r - 1 || Math.abs(dz) >= r - 1) && rand.nextInt(4) == 0 && level.ensureCanWrite(p)) {
						level.setBlock(p, Blocks.MOSS_BLOCK.defaultBlockState(), 2);
						placeHangingVineColumn(level, p, 2 + rand.nextInt(4), Blocks.WEEPING_VINES_PLANT, Blocks.WEEPING_VINES, false);
					}
				}
			}
		}
	}

	private void placeReedCluster(WorldGenLevel level, BlockPos origin, Random rand) {
		for (int i = 0; i < 6; i++) {
			int rx = origin.getX() + rand.nextInt(5) - 2;
			int rz = origin.getZ() + rand.nextInt(5) - 2;
			int ry = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, rx, rz);
			if (ry <= SEA_LEVEL) continue;
			int stalkH = 5 + rand.nextInt(7);
			for (int y = 0; y < stalkH; y++) {
				BlockPos p = new BlockPos(rx, ry + y, rz);
				if (level.getBlockState(p).isAir()) {
					level.setBlock(p, Blocks.BAMBOO.defaultBlockState(), 2);
				}
			}
		}
	}

	private void placeCrimsonAcacia(WorldGenLevel level, BlockPos base, Random rand) {
		int h = 6 + rand.nextInt(3);
		int leanX = rand.nextBoolean() ? 1 : -1;
		int leanZ = rand.nextBoolean() ? 1 : -1;
		// Deep teal warped trunk branching into flat maroon canopy (matching user's binary-sun savanna photo!)
		for (int y = 0; y < h; y++) {
			int ox = y >= 3 ? leanX : 0;
			int oz = y >= 4 ? leanZ : 0;
			level.setBlock(base.offset(ox, y, oz), Blocks.WARPED_STEM.defaultBlockState(), 2);
		}
		BlockPos crown = base.offset(leanX, h, leanZ);
		for (int dy = 0; dy <= 1; dy++) {
			int r = (dy == 0) ? 4 : 2;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (dx * dx + dz * dz > r * r + 1) continue;
					BlockPos p = crown.offset(dx, dy, dz);
					if (level.getBlockState(p).isAir()) {
						level.setBlock(p, Blocks.ACACIA_LEAVES.defaultBlockState(), 2);
					}
				}
			}
		}
	}

	private void placeLuminousOrbTree(WorldGenLevel level, BlockPos base, Random rand) {
		int h = 10 + rand.nextInt(6);
		BlockState bark = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
		BlockState orbLight = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
		BlockState orbGlass = Blocks.STAINED_GLASS.white().defaultBlockState();
		// Dark trunk rising up
		for (int y = 0; y < h; y++) {
			level.setBlock(base.above(y), bark, 2);
		}
		// 4 upward-curving dark tendrils cradling a glowing spherical orb! (from user's misty orb-forest photo!)
		int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		for (int[] d : dirs) {
			for (int step = 1; step <= 5; step++) {
				int dist = (step <= 3) ? step : 3;
				int by = h - 2 + step;
				level.setBlock(base.offset(d[0] * dist, by, d[1] * dist), bark, 2);
				if (step == 5) {
					level.setBlock(base.offset(d[0] * dist, by + 1, d[1] * dist), Blocks.SEA_LANTERN.defaultBlockState(), 2);
				}
			}
		}
		// Glowing lantern orb nestled in the center of the tendrils
		BlockPos center = base.above(h + 2);
		for (int dx = -2; dx <= 2; dx++) {
			for (int dy = -2; dy <= 2; dy++) {
				for (int dz = -2; dz <= 2; dz++) {
					int d2 = dx * dx + dy * dy + dz * dz;
					if (d2 <= 4) {
						boolean rib = (dx == 0 || dz == 0 || dy == 0);
						level.setBlock(center.offset(dx, dy, dz), rib ? orbLight : orbGlass, 2);
					}
				}
			}
		}
	}

	private void placeVioletMegaTree(WorldGenLevel level, BlockPos base, Random rand) {
		// Cathedral-scale 24–34 block 2x2 mossy trunk with buttress roots & dense hanging vine curtains (Photo 3!)
		int h = 22 + rand.nextInt(12);
		BlockState bark = Blocks.DARK_OAK_LOG.defaultBlockState();
		BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();

		// Flared buttress roots at ground level
		for (int[] r : new int[][]{{-1, 0}, {-1, 1}, {2, 0}, {2, 1}, {0, -1}, {1, -1}, {0, 2}, {1, 2}}) {
			int rootH = 2 + rand.nextInt(3);
			for (int ry = -2; ry < rootH; ry++) {
				safeSetBlock(level, base.offset(r[0], ry, r[1]), (ry == rootH - 1 && rand.nextBoolean()) ? moss : bark);
			}
		}

		// Towering 2x2 mossy dark trunk
		for (int y = -2; y < h; y++) {
			for (int dx = 0; dx <= 1; dx++) {
				for (int dz = 0; dz <= 1; dz++) {
					boolean mossy = y < h - 5 && rand.nextInt(7) == 0;
					safeSetBlock(level, base.offset(dx, y, dz), mossy ? moss : bark);
				}
			}
		}

		// 3 dense layered magenta/violet canopies with glowing amethyst specks & 6–14 block weeping vine curtains!
		int[] tiers = {h - 8, h - 4, h};
		for (int ti = 0; ti < tiers.length; ti++) {
			int ty = tiers[ti];
			int r = (ti == 1) ? 6 : (ti == 2 ? 5 : 4);
			for (int dy = 0; dy <= 1; dy++) {
				int tr = (dy == 1) ? Math.max(2, r - 1) : r;
				for (int dx = -tr; dx <= tr + 1; dx++) {
					for (int dz = -tr; dz <= tr + 1; dz++) {
						double dist = Math.hypot(dx - 0.5, dz - 0.5);
						if (dist > tr + 0.3) continue;
						if (dist > tr - 0.4 && rand.nextInt(3) == 0) continue;
						BlockPos p = base.offset(dx, ty + dy, dz);
						BlockState leaf = (dy == 0 && rand.nextInt(16) == 0)
							? Blocks.AMETHYST_BLOCK.defaultBlockState()
							: Blocks.DARK_OAK_LEAVES.defaultBlockState();
						safeSetIfAir(level, p, leaf);

						// Long dramatic hanging curtains of weeping vines (anchored to sturdy moss nodes + proper tip!)
						if (dy == 0 && dist >= tr - 2.0 && rand.nextInt(5) == 0 && level.ensureCanWrite(p)) {
							safeSetBlock(level, p, Blocks.MOSS_BLOCK.defaultBlockState());
							placeHangingVineColumn(level, p, 4 + rand.nextInt(6), Blocks.WEEPING_VINES_PLANT, Blocks.WEEPING_VINES, false);
						}
					}
				}
			}
		}
	}

	private void placeBenthusiArch(WorldGenLevel level, BlockPos base, Random rand) {
		// Colossal 32–52 block twisting stone monolith & sweeping curving tendril (Photo 1!)
		BlockState rock = (config.primaryBiome() == PrimaryBiome.RED_WASTELAND)
			? Blocks.DYED_TERRACOTTA.brown().defaultBlockState() : palette.primaryStoneState();
		BlockState trim = (config.primaryBiome() == PrimaryBiome.RED_WASTELAND)
			? Blocks.TERRACOTTA.defaultBlockState() : palette.deepStoneState();
		BlockState accent = (config.primaryBiome() == PrimaryBiome.RED_WASTELAND)
			? Blocks.DYED_TERRACOTTA.red().defaultBlockState() : palette.buildStone().defaultBlockState();

		double angle = rand.nextDouble() * Math.PI * 2.0;
		double cos = Math.cos(angle), sin = Math.sin(angle);
		int spireH = 34 + rand.nextInt(18);
		double curlDir = rand.nextBoolean() ? 1.0 : -1.0;

		// Primary colossal sweeping monolith horn curving skyward & bending over at peak
		for (int s = 0; s <= 56; s++) {
			double t = s / 56.0;
			double along = Math.sin(t * Math.PI * 0.92) * 8.5 * curlDir + Math.pow(t, 2.2) * 3.5;
			double twist = Math.sin(t * Math.PI * 1.8) * 3.0;
			double height = t * spireH;
			int px = base.getX() + (int) Math.round(along * cos - twist * sin);
			int pz = base.getZ() + (int) Math.round(along * sin + twist * cos);
			int py = base.getY() + (int) Math.round(height);
			int rad = t < 0.18 ? 3 : (t < 0.58 ? 2 : (t < 0.88 ? 1 : 0));
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -rad; dz <= rad; dz++) {
						if (dx * dx + dz * dz <= rad * rad + 1) {
							BlockPos bp = new BlockPos(px + dx, py + dy, pz + dz);
							BlockState st = ((py + dx) % 5 == 0) ? accent : (((dx + dy + dz) & 3) == 0 ? trim : rock);
							safeSetBlock(level, bp, st);
						}
					}
				}
			}
		}

		// Secondary companion curving rib for unmistakable alien silhouette!
		if (rand.nextBoolean()) {
			int ribH = spireH * 2 / 3;
			for (int s = 0; s <= 36; s++) {
				double t = s / 36.0;
				double along = -Math.sin(t * Math.PI * 0.85) * 6.5 * curlDir;
				double height = t * ribH;
				int px = base.getX() + (int) Math.round(along * cos);
				int pz = base.getZ() + (int) Math.round(along * sin);
				int py = base.getY() + (int) Math.round(height);
				int rad = t < 0.35 ? 2 : 1;
				for (int dx = -rad; dx <= rad; dx++) {
					for (int dz = -rad; dz <= rad; dz++) {
						if (dx * dx + dz * dz <= rad * rad) {
							safeSetBlock(level, new BlockPos(px + dx, py, pz + dz), ((py & 3) == 0) ? trim : rock);
						}
					}
				}
			}
		}
	}

	private void placeTieredHoodooSpire(WorldGenLevel level, BlockPos base, Random rand) {
		// Sculpted 18–32 block tiered badlands hoodoo spire with optional glowing cyan alien cliff-runes (Photo 2!)
		int h = 18 + rand.nextInt(15);
		int capY = h - 4 - rand.nextInt(3);
		int leanX = rand.nextInt(3) - 1;
		int leanZ = rand.nextInt(3) - 1;

		for (int y = -2; y <= h; y++) {
			double t = Math.max(0.0, y / (double) h);
			int rad;
			if (y < 4) rad = 4;
			else if (y < 9) rad = 3;
			else if (y >= capY - 1 && y <= capY + 2) rad = 4; // Sculpted overhanging flat hoodoo caprock!
			else if (y > capY + 2) rad = Math.max(1, 3 - (y - capY - 2));
			else rad = 2; // Narrow wind-eroded waist!

			int ox = (y > h / 2) ? leanX : 0;
			int oz = (y > h / 2) ? leanZ : 0;
			BlockState layer = switch (Math.floorMod(y / 3, 4)) {
				case 0 -> Blocks.DYED_TERRACOTTA.orange().defaultBlockState();
				case 1 -> Blocks.RED_SANDSTONE.defaultBlockState();
				case 2 -> Blocks.TERRACOTTA.defaultBlockState();
				default -> Blocks.DYED_TERRACOTTA.red().defaultBlockState();
			};
			if (y == capY + 1 || y == capY + 2) {
				layer = Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState();
			}

			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					double d = Math.hypot(dx, dz);
					if (d > rad + 0.25) continue;
					if (d > rad - 0.35 && ((dx * 17 + dz * 31 + y * 7) & 3) == 0) continue;
					safeSetBlock(level, base.offset(ox + dx, y, oz + dz), layer);
				}
			}
		}

		// 45% chance: Glowing cyan 3-dot alien cliffside rune formation embedded into the hoodoo face (Photo 2!)
		if (rand.nextInt(10) < 5) {
			int runeY = Math.min(capY - 2, 8 + rand.nextInt(6));
			int face = rand.nextInt(4);
			int fx = (face == 0) ? 2 : (face == 1 ? -2 : 0);
			int fz = (face == 2) ? 2 : (face == 3 ? -2 : 0);
			int sx = (fx == 0) ? 1 : 0;
			int sz = (fz == 0) ? 1 : 0;
			// Frame + 3 glowing cyan Sea-Lantern constellation dots!
			BlockPos c = base.offset(fx, runeY, fz);
			safeSetBlock(level, c.above(2), Blocks.SEA_LANTERN.defaultBlockState());
			safeSetBlock(level, c.offset(-sx, 0, -sz), Blocks.SEA_LANTERN.defaultBlockState());
			safeSetBlock(level, c.offset(sx, 0, sz), Blocks.SEA_LANTERN.defaultBlockState());
			safeSetBlock(level, c.above(1), Blocks.CUT_RED_SANDSTONE.defaultBlockState());
		}
	}

	private void placeGiantSpiralFern(WorldGenLevel level, BlockPos base, Random rand) {
		// Parametric 3D curling Giant Spiral Fiddlehead Fern wrapping around glowing orange SHROOMLIGHT core (Photo 5!)
		double yaw = rand.nextDouble() * Math.PI * 2.0;
		double cos = Math.cos(yaw), sin = Math.sin(yaw);
		int stemH = 11 + rand.nextInt(7);
		double spiralR0 = 5.2 + rand.nextDouble() * 1.8;

		BlockState stemDark = Blocks.DARK_PRISMARINE.defaultBlockState();
		BlockState stemMid = Blocks.WARPED_HYPHAE.defaultBlockState();
		BlockState frond = Blocks.MOSS_BLOCK.defaultBlockState();
		BlockState coreA = Blocks.SHROOMLIGHT.defaultBlockState();
		BlockState coreB = Blocks.OCHRE_FROGLIGHT.defaultBlockState();

		// 1. Wide root flare & gently curving rising stalk
		for (int y = -2; y <= stemH; y++) {
			double t = Math.max(0.0, y / (double) stemH);
			double sweep = Math.sin(t * Math.PI * 0.5) * 3.0;
			int px = base.getX() + (int) Math.round(sweep * cos);
			int pz = base.getZ() + (int) Math.round(sweep * sin);
			int py = base.getY() + y;
			int rad = (y <= 1) ? 2 : 1;
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					if (dx * dx + dz * dz <= rad * rad) {
						safeSetBlock(level, new BlockPos(px + dx, py, pz + dz), ((y + dx) & 2) == 0 ? stemDark : stemMid);
					}
				}
			}
		}

		// 2. Spiral center sits ahead of the rising stalk peak
		double centerAlong = 3.0 + spiralR0 * 0.62;
		double centerY = stemH + spiralR0 * 0.52;

		// Place radiant glowing orange lantern-bulb core right inside the spiral eye!
		int bulbX = base.getX() + (int) Math.round(centerAlong * cos);
		int bulbZ = base.getZ() + (int) Math.round(centerAlong * sin);
		int bulbY = base.getY() + (int) Math.round(centerY);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (dx * dx + dy * dy + dz * dz <= 2) {
						safeSetBlock(level, new BlockPos(bulbX + dx, bulbY + dy, bulbZ + dz),
							((dx + dy + dz) & 1) == 0 ? coreA : coreB);
					}
				}
			}
		}

		// 3. Coiling 1.75-turn 3D Fiddlehead Spiral wrapping around the glowing orange core!
		int steps = 68;
		for (int s = 0; s <= steps; s++) {
			double t = s / (double) steps;
			double theta = Math.PI + t * (Math.PI * 3.15); // Starts cleanly attached to top of rising stem and coils inward!
			double r = spiralR0 * (1.0 - t * 0.72);
			double along = centerAlong + Math.cos(theta) * r;
			double height = centerY + Math.sin(theta) * r;
			int px = base.getX() + (int) Math.round(along * cos);
			int pz = base.getZ() + (int) Math.round(along * sin);
			int py = base.getY() + (int) Math.round(height);
			int thick = (t < 0.55) ? 1 : 0;

			for (int dx = -thick; dx <= thick; dx++) {
				for (int dy = -thick; dy <= thick; dy++) {
					for (int dz = -thick; dz <= thick; dz++) {
						if (dx * dx + dy * dy + dz * dz <= thick * thick + 1) {
							BlockPos bp = new BlockPos(px + dx, py + dy, pz + dz);
							BlockState st = (s % 4 == 0 && (dy > 0 || thick == 0)) ? frond : ((s & 1) == 0 ? stemDark : stemMid);
							safeSetBlock(level, bp, st);
						}
					}
				}
			}
		}
	}

	private void placeLanternReed(WorldGenLevel level, BlockPos base, Random rand) {
		// Slender 6–13 block dark-teal reed stalks tipped with glowing white Sea-Lantern buds (Photo 5!)
		int stalks = 2 + rand.nextInt(3);
		for (int s = 0; s < stalks; s++) {
			int rx = base.getX() + rand.nextInt(5) - 2;
			int rz = base.getZ() + rand.nextInt(5) - 2;
			int ry = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, rx, rz);
			if (ry <= SEA_LEVEL) continue;
			int h = 6 + rand.nextInt(8);
			for (int y = 0; y < h; y++) {
				safeSetIfAir(level, new BlockPos(rx, ry + y, rz),
					(y == 0) ? Blocks.DARK_PRISMARINE.defaultBlockState() : Blocks.PRISMARINE_WALL.defaultBlockState());
			}
			safeSetBlock(level, new BlockPos(rx, ry + h, rz), Blocks.SEA_LANTERN.defaultBlockState());
		}
	}

	private void placeIndigoShrubMound(WorldGenLevel level, BlockPos base, Random rand) {
		// Alien rounded purple-indigo shrub mounds dotting the Spiral-Fen floor (Photo 5!)
		int r = 1 + rand.nextInt(2);
		BlockState purple = Blocks.DYED_TERRACOTTA.purple().defaultBlockState();
		BlockState crystal = Blocks.AMETHYST_BLOCK.defaultBlockState();
		BlockState warp = Blocks.WARPED_WART_BLOCK.defaultBlockState();
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz > r * r + 1) continue;
				int mh = (dx == 0 && dz == 0) ? 2 : 1;
				for (int dy = 0; dy < mh; dy++) {
					BlockState st = rand.nextInt(5) == 0 ? crystal : (rand.nextInt(3) == 0 ? warp : purple);
					safeSetBlock(level, base.offset(dx, dy, dz), st);
				}
				if (rand.nextBoolean()) {
					safeSetIfAir(level, base.offset(dx, mh, dz), Blocks.WARPED_ROOTS.defaultBlockState());
				}
			}
		}
	}

	private void placeColossalCoralTendril(WorldGenLevel level, BlockPos base, Random rand) {
		// Colossal 30–50 block tall branching pink/maroon coral-rock tendrils rising through rose mist (Photo 6!)
		BlockState deep = Blocks.RED_NETHER_BRICKS.defaultBlockState();
		BlockState pink = Blocks.DYED_TERRACOTTA.pink().defaultBlockState();
		BlockState magenta = Blocks.DYED_TERRACOTTA.magenta().defaultBlockState();
		BlockState terra = Blocks.TERRACOTTA.defaultBlockState();

		int totalH = 32 + rand.nextInt(20);
		double yaw = rand.nextDouble() * Math.PI * 2.0;
		double cos = Math.cos(yaw), sin = Math.sin(yaw);
		double waveDir = rand.nextBoolean() ? 1.0 : -1.0;

		// Main sweeping S-curve coral pillar
		int forkX = base.getX(), forkY = base.getY() + (totalH * 55 / 100), forkZ = base.getZ();
		for (int y = 0; y <= totalH; y++) {
			double t = y / (double) totalH;
			double sway = Math.sin(t * Math.PI * 1.4) * 5.0 * waveDir;
			double drift = Math.cos(t * Math.PI * 0.9) * 2.2;
			int px = base.getX() + (int) Math.round(sway * cos - drift * sin);
			int pz = base.getZ() + (int) Math.round(sway * sin + drift * cos);
			int py = base.getY() + y;
			if (y == totalH * 55 / 100) {
				forkX = px; forkY = py; forkZ = pz;
			}
			int rad = t < 0.16 ? 3 : (t < 0.55 ? 2 : (t < 0.88 ? 1 : 0));
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					if (dx * dx + dz * dz <= rad * rad + 1) {
						BlockState st = switch (Math.floorMod(y / 3 + dx, 4)) {
							case 0 -> pink;
							case 1 -> magenta;
							case 2 -> deep;
							default -> terra;
						};
						safeSetBlock(level, new BlockPos(px + dx, py, pz + dz), st);
					}
				}
			}
		}

		// 2 organic sweeping coral forks branching outward from mid-height!
		int branches = 2 + rand.nextInt(2);
		for (int b = 0; b < branches; b++) {
			double bYaw = yaw + (b * 2.1 + 1.1);
			double bCos = Math.cos(bYaw), bSin = Math.sin(bYaw);
			int bLen = 12 + rand.nextInt(10);
			for (int s = 0; s <= bLen; s++) {
				double bt = s / (double) bLen;
				double out = Math.sin(bt * Math.PI * 0.65) * 6.5;
				int px = forkX + (int) Math.round(out * bCos);
				int pz = forkZ + (int) Math.round(out * bSin);
				int py = forkY + s;
				int rad = (bt < 0.6) ? 1 : 0;
				for (int dx = -rad; dx <= rad; dx++) {
					for (int dz = -rad; dz <= rad; dz++) {
						if (dx * dx + dz * dz <= rad * rad) {
							safeSetBlock(level, new BlockPos(px + dx, py, pz + dz), (s % 3 == 0) ? deep : ((s & 1) == 0 ? pink : magenta));
						}
					}
				}
			}
		}
	}

	private void placeUmbrellaPalm(WorldGenLevel level, BlockPos base, Random rand) {
		// Delicate pale-stem emerald umbrella palms perched on rose-chasm canyon ledges (Photo 6!)
		int h = 5 + rand.nextInt(4);
		safeSetBlock(level, base, Blocks.PALE_OAK_LOG.defaultBlockState());
		for (int y = 1; y < h; y++) {
			safeSetIfAir(level, base.above(y), Blocks.PALE_OAK_FENCE.defaultBlockState());
		}
		BlockPos crown = base.above(h);
		safeSetBlock(level, crown, Blocks.MOSS_BLOCK.defaultBlockState());
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
				if (dx == 0 && dz == 0) continue;
				safeSetIfAir(level, crown.offset(dx, 0, dz), Blocks.OAK_LEAVES.defaultBlockState());
			}
		}
	}

	private void placeCrimsonSpireTree(WorldGenLevel level, BlockPos base, Random rand) {
		// Stark white pale-oak branching trunks crowned with real scarlet-tinted OAK_LEAVES (zero wart blocks!)
		int h = 7 + rand.nextInt(6);
		BlockState trunk = Blocks.PALE_OAK_LOG.defaultBlockState();
		BlockState crown = Blocks.OAK_LEAVES.defaultBlockState();

		// Exposed pale roots
		for (int[] r : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
			if (rand.nextBoolean()) {
				safeSetBlock(level, base.offset(r[0], 0, r[1]), trunk);
			}
		}
		int cx = 0, cz = 0;
		for (int y = 0; y < h; y++) {
			if (y == h / 2 && rand.nextBoolean()) {
				cx += rand.nextBoolean() ? 1 : -1;
			}
			safeSetBlock(level, base.offset(cx, y, cz), trunk);
		}
		// 2–3 spreading white limbs + blazing scarlet dome canopy
		int[][] limbs = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}};
		for (int[] limb : limbs) {
			if (rand.nextInt(3) != 0) {
				safeSetBlock(level, base.offset(cx + limb[0] / 2, h - 2, cz + limb[1] / 2), trunk);
				safeSetBlock(level, base.offset(cx + limb[0], h - 1, cz + limb[1]), trunk);
			}
		}
		int rad = 3 + rand.nextInt(2);
		for (int dy = h - 2; dy <= h + 2; dy++) {
			int r = (dy == h + 2) ? 1 : (dy == h + 1 ? rad - 1 : rad);
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					double d = Math.hypot(dx, dz);
					if (d > r + 0.3 || (d > r - 0.35 && rand.nextInt(3) == 0)) continue;
					BlockPos lp = base.offset(cx + dx, dy, cz + dz);
					safeSetIfAir(level, lp, crown);
					if (dy == h - 2 && d >= r - 1.0 && rand.nextInt(6) == 0) {
						placeHangingVineColumn(level, lp, 1 + rand.nextInt(3), Blocks.WEEPING_VINES_PLANT, Blocks.WEEPING_VINES, false);
					}
				}
			}
		}
	}

	private void placeStoneValleyBridge(WorldGenLevel level, BlockPos base, Random rand) {
		// Natural dark charcoal alpine stone arch spanning a Crimson Spires valley (Photo 4!)
		BlockState stone = Blocks.DEEPSLATE.defaultBlockState();
		BlockState trim = Blocks.BASALT.defaultBlockState();
		boolean alongX = rand.nextBoolean();
		int halfSpan = 8;
		int archH = 7 + rand.nextInt(5);
		for (int s = -halfSpan; s <= halfSpan; s++) {
			double t = (s + halfSpan) / (double) (halfSpan * 2);
			int yOff = (int) Math.round(Math.sin(t * Math.PI) * archH);
			int thick = (Math.abs(s) >= halfSpan - 2) ? 3 : 2;
			for (int w = -1; w <= 1; w++) {
				for (int dy = 0; dy < thick; dy++) {
					BlockPos p = alongX ? base.offset(s, yOff - dy, w) : base.offset(w, yOff - dy, s);
					safeSetBlock(level, p, ((s + dy) & 2) == 0 ? stone : trim);
				}
			}
			// Ground arch piers cleanly down into valley floor
			if (Math.abs(s) >= halfSpan - 1) {
				for (int dy = 1; dy <= 8; dy++) {
					for (int w = -1; w <= 1; w++) {
						BlockPos pier = alongX ? base.offset(s, yOff - thick - dy, w) : base.offset(w, yOff - thick - dy, s);
						safeSetBlock(level, pier, stone);
					}
				}
			}
		}
	}

	private void placeKadishTitanTree(WorldGenLevel level, BlockPos base, Random rand) {
		// URU Kadish Tolesa: Colossal 5–7 block diameter ancient trunk soaring 46–64 blocks into violet mist (Photos 6 & 7!)
		int trunkR = 2 + rand.nextInt(2); // radius 2..3 (5..7 blocks wide!)
		int totalH = 44 + rand.nextInt(20);
		BlockState bark = Blocks.DARK_OAK_LOG.defaultBlockState();
		BlockState barkAlt = Blocks.SPRUCE_LOG.defaultBlockState();
		BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();
		BlockState leaves = Blocks.DARK_OAK_LEAVES.defaultBlockState();

		// 1. Massive flared buttress roots + walkable hollow root archways at ground level (Photo 7!)
		for (int y = -3; y <= totalH; y++) {
			double flare = (y < 9) ? (1.0 + ((9 - Math.max(0, y)) / 9.0) * 0.72) : 1.0;
			double rNow = trunkR * flare;
			int ri = (int) Math.ceil(rNow);
			for (int dx = -ri; dx <= ri; dx++) {
				for (int dz = -ri; dz <= ri; dz++) {
					double d = Math.hypot(dx, dz);
					if (d > rNow + 0.35) continue;
					// Carve dramatic vertical root flutes / hollow arch alcoves at base (y = 0..6)!
					if (y >= 0 && y <= 6 && d >= trunkR - 0.3 && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1)) {
						if (y <= 4 && d <= rNow - 0.35) continue; // Hollow root tunnel arch!
					}
					boolean mossyRoot = (y <= 3 && d >= rNow - 0.8 && rand.nextInt(3) == 0);
					BlockState st = mossyRoot ? moss : (((y + dx + dz) % 7 == 0) ? barkAlt : bark);
					safeSetBlock(level, base.offset(dx, y, dz), st);
				}
			}
		}

		// 2. Multi-layered spreading cathedral branches & natural organic dark-oak crown (zero flat floating leaf slabs!)
		int[][] boughs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, 1}, {1, -1}, {-1, -1}};
		for (int bi = 0; bi < boughs.length; bi++) {
			int by = totalH - 12 + (bi % 4) * 3;
			int reach = 5 + rand.nextInt(4);
			int bx = 0, bz = 0;
			for (int step = 1; step <= reach; step++) {
				bx = boughs[bi][0] * step;
				bz = boughs[bi][1] * step;
				int curY = by + (step / 2);
				safeSetBlock(level, base.offset(bx, curY, bz), bark);
				if (step >= reach - 2) {
					int cr = (step == reach) ? 3 : 4;
					for (int dy = -1; dy <= 2; dy++) {
						int rNow = (dy == 2) ? cr - 2 : (dy == 1 ? cr - 1 : cr);
						for (int dx = -rNow; dx <= rNow; dx++) {
							for (int dz = -rNow; dz <= rNow; dz++) {
								if (Math.hypot(dx, dz) <= rNow + 0.25) {
									safeSetIfAir(level, base.offset(bx + dx, curY + dy, bz + dz), leaves);
								}
							}
						}
					}
				}
			}
		}
		for (int dy = totalH - 3; dy <= totalH + 4; dy++) {
			int cr = (dy >= totalH + 3) ? 3 : (dy >= totalH + 1 ? 5 : 7);
			for (int dx = -cr; dx <= cr; dx++) {
				for (int dz = -cr; dz <= cr; dz++) {
					double d = Math.hypot(dx, dz);
					if (d > cr + 0.3 || (d > cr - 0.6 && rand.nextInt(3) == 0)) continue;
					safeSetIfAir(level, base.offset(dx, dy, dz), leaves);
				}
			}
		}

		// 3. 38% chance (when not pristine wild): Mysterious D'ni stone arch wedged right into the giant bark with warm lantern (Photo 7!)
		if (config.civilizationEra() != CivilizationEra.UNINHABITED && rand.nextInt(10) < 4) {
			int side = rand.nextBoolean() ? 1 : -1;
			int ax = trunkR + 2;
			BlockState stone = Blocks.TUFF_BRICKS.defaultBlockState();
			BlockState trim = Blocks.POLISHED_TUFF.defaultBlockState();
			for (int y = 0; y <= 6; y++) {
				safeSetBlock(level, base.offset(side * (ax + 2), y, 0), y == 6 ? trim : stone);
				if (y == 4) {
					safeSetBlock(level, base.offset(side * (ax + 2), y, 1), Blocks.LANTERN.defaultBlockState());
				}
			}
			for (int dx = 0; dx <= 3; dx++) {
				int ay = (dx == 1 || dx == 2) ? 7 : 6;
				safeSetBlock(level, base.offset(side * (ax + dx - 1), ay, 0), trim);
			}
			safeSetIfAir(level, base.offset(side * (ax + 1), 6, 0), Blocks.LANTERN.defaultBlockState());
		}
	}

	private void placeKadishRingArch(WorldGenLevel level, BlockPos base, Random rand) {
		// URU Kadish Tolesa: Iconic giant circular D'ni stone ring-archway with hanging warm spotlights (Photo 5!)
		BlockState stone = Blocks.TUFF_BRICKS.defaultBlockState();
		BlockState trim = Blocks.POLISHED_TUFF.defaultBlockState();
		BlockState accent = Blocks.CHISELED_TUFF_BRICKS.defaultBlockState();
		boolean broken = config.isRuinedCivilization() || rand.nextBoolean();
		boolean alongX = rand.nextBoolean();
		int rad = 6;
		int centerY = rad + 1;

		for (int a = 0; a < 48; a++) {
			double ang = (a / 48.0) * Math.PI * 2.0;
			// If broken/weathered, leave a dramatic jagged gap near the top-right curve like Photo 5!
			if (broken && ang > 0.65 && ang < 1.55) continue;
			int ox = (int) Math.round(Math.cos(ang) * rad);
			int oy = centerY + (int) Math.round(Math.sin(ang) * rad);
			if (oy < 0) continue;
			for (int thick = -1; thick <= 1; thick++) {
				BlockPos p = alongX ? base.offset(ox, oy, thick) : base.offset(thick, oy, ox);
				safeSetBlock(level, p, (a % 4 == 0) ? accent : (thick == 0 ? trim : stone));
			}
		}
		// Ground piers & warm hanging lanterns inside the stone ring curve!
		for (int s : new int[]{-rad, rad}) {
			for (int dy = -3; dy <= 3; dy++) {
				BlockPos p = alongX ? base.offset(s, dy, 0) : base.offset(0, dy, s);
				safeSetBlock(level, p, stone);
			}
		}
		BlockPos lampL = alongX ? base.offset(-rad + 2, centerY + 3, 0) : base.offset(0, centerY + 3, -rad + 2);
		BlockPos lampR = alongX ? base.offset(rad - 2, centerY + 3, 0) : base.offset(0, centerY + 3, rad - 2);
		safeSetBlock(level, lampL, Blocks.LANTERN.defaultBlockState());
		if (!broken) safeSetBlock(level, lampR, Blocks.LANTERN.defaultBlockState());
	}

	private void placeTeledahnGiantToadstool(WorldGenLevel level, BlockPos base, Random rand) {
		// URU Teledahn: Colossal 18–30 block giant speckled mushroom rising out of the lagoon with suspended cyan-lantern catwalk (Photo 1!)
		int stemH = 14 + rand.nextInt(12);
		int stemR = 2;
		int capR = 6 + rand.nextInt(3);
		BlockState stem = Blocks.MUSHROOM_STEM.defaultBlockState();
		BlockState stemRib = Blocks.STRIPPED_OAK_LOG.defaultBlockState();
		BlockState cap = Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState();
		BlockState speckle = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
		BlockState gill = Blocks.DARK_OAK_PLANKS.defaultBlockState();

		// 1. Thick ribbed fungal trunk rising straight out of water/mud
		for (int y = -3; y <= stemH; y++) {
			int r = (y <= 3) ? stemR + 1 : stemR;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (dx * dx + dz * dz > r * r + 1) continue;
					safeSetBlock(level, base.offset(dx, y, dz), ((dx + dz + y) % 5 == 0) ? stemRib : stem);
				}
			}
		}

		// 2. Massive conical speckled mushroom cap with dark radial underside gills!
		for (int dy = 0; dy <= capR; dy++) {
			double t = dy / (double) capR;
			int r = Math.max(1, (int) Math.round(capR * Math.pow(1.0 - t, 0.72)));
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					double d = Math.hypot(dx, dz);
					if (d > r + 0.35) continue;
					if (dy == 0 && d < r - 1.2) {
						safeSetBlock(level, base.offset(dx, stemH + dy, dz), gill); // Underside gills!
					} else if (dy == 0 || d >= r - 1.3 || dy >= capR - 1) {
						boolean spot = ((dx * 13 + dz * 29 + dy * 7) & 7) == 0;
						safeSetBlock(level, base.offset(dx, stemH + dy, dz), spot ? speckle : cap);
					}
				}
			}
		}

		// 3. Elevated wooden ring balcony & glowing cyan-lantern Teledahn catwalk stub (when inhabited/post-civ!)
		if (config.civilizationEra() != CivilizationEra.UNINHABITED && rand.nextInt(3) != 0) {
			int deckY = Math.max(SEA_LEVEL + 4, base.getY() + stemH - 4);
			int deckOffY = deckY - base.getY();
			BlockState plank = Blocks.SPRUCE_PLANKS.defaultBlockState();
			BlockState rail = Blocks.SPRUCE_FENCE.defaultBlockState();
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					double d = Math.hypot(dx, dz);
					if (d >= 2.6 && d <= 4.3) {
						safeSetBlock(level, base.offset(dx, deckOffY, dz), plank);
						if (d >= 3.5) {
							safeSetIfAir(level, base.offset(dx, deckOffY + 1, dz), rail);
						}
					}
				}
			}
			// Glowing cyan Soul Lanterns along the Teledahn ring walkway!
			for (int[] lp : new int[][]{{4, 0}, {-4, 0}, {0, 4}, {0, -4}}) {
				safeSetBlock(level, base.offset(lp[0], deckOffY + 2, lp[1]), Blocks.SOUL_LANTERN.defaultBlockState());
			}
		}
	}

	private void placeGiantMushroom(WorldGenLevel level, BlockPos base, boolean red, Random rand) {
		// Classic Minecraft Giant Red & Brown Mushrooms (6–11 blocks tall) so worlds actually feature huge mushrooms!
		int h = 6 + rand.nextInt(5);
		BlockState stem = Blocks.MUSHROOM_STEM.defaultBlockState();
		BlockState cap = (red ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK).defaultBlockState();
		for (int y = 0; y < h; y++) {
			safeSetBlock(level, base.above(y), stem);
		}
		if (red) {
			// Classic rounded red dome cap with overhanging lip
			for (int dy = -2; dy <= 1; dy++) {
				int r = (dy == 1) ? 1 : 2;
				for (int dx = -r; dx <= r; dx++) {
					for (int dz = -r; dz <= r; dz++) {
						if (dy < 1 && Math.abs(dx) == r && Math.abs(dz) == r) continue;
						if (dy < 0 && Math.abs(dx) < r && Math.abs(dz) < r) continue;
						safeSetIfAir(level, base.offset(dx, h + dy, dz), cap);
					}
				}
			}
		} else {
			// Classic wide flat brown parasol mushroom cap (radius 3)
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					if (Math.abs(dx) == 3 && Math.abs(dz) == 3) continue;
					safeSetIfAir(level, base.offset(dx, h, dz), cap);
				}
			}
		}
	}

	private void placeMega2x2Tree(WorldGenLevel level, BlockPos base, Block log, Block leaves, boolean broadDarkOak, Random rand) {
		// Towering 16–24 block 2x2 Mega Spruce / Dark Oak trees!
		int h = broadDarkOak ? (11 + rand.nextInt(6)) : (16 + rand.nextInt(9));
		BlockState logSt = log.defaultBlockState();
		BlockState leafSt = leaves.defaultBlockState();

		for (int y = -1; y < h; y++) {
			for (int dx = 0; dx <= 1; dx++) {
				for (int dz = 0; dz <= 1; dz++) {
					safeSetBlock(level, base.offset(dx, y, dz), logSt);
				}
			}
		}

		if (broadDarkOak) {
			// Thick spreading Dark Oak crown with overhanging branches
			for (int dy = h - 3; dy <= h + 2; dy++) {
				int r = (dy == h + 2) ? 2 : (dy == h + 1 ? 3 : 4);
				for (int dx = -r; dx <= r + 1; dx++) {
					for (int dz = -r; dz <= r + 1; dz++) {
						double d = Math.hypot(dx - 0.5, dz - 0.5);
						if (d > r + 0.35 || (d > r - 0.4 && rand.nextInt(3) == 0)) continue;
						safeSetIfAir(level, base.offset(dx, dy, dz), leafSt);
					}
				}
			}
		} else {
			// Layered tapering Mega Spruce tiers
			for (int dy = 4; dy <= h + 2; dy++) {
				int fromTop = (h + 2) - dy;
				int r = (dy == h + 2) ? 0 : Math.min(4, 1 + (fromTop / 3) + ((fromTop % 3 == 1) ? 1 : 0));
				for (int dx = -r; dx <= r + 1; dx++) {
					for (int dz = -r; dz <= r + 1; dz++) {
						double d = Math.hypot(dx - 0.5, dz - 0.5);
						if (d > r + 0.35) continue;
						safeSetIfAir(level, base.offset(dx, dy, dz), leafSt);
					}
				}
			}
		}
	}

	private void placeSwoopingSavannaAcacia(WorldGenLevel level, BlockPos base, boolean crimsonTint, Random rand) {
		// Iconic gnarled, diagonally swooping Savanna Acacia splitting into 2–3 wide flat canopies!
		BlockState log = crimsonTint ? Blocks.WARPED_STEM.defaultBlockState() : Blocks.ACACIA_LOG.defaultBlockState();
		BlockState leaves = Blocks.ACACIA_LEAVES.defaultBlockState();
		int dirX = rand.nextBoolean() ? 1 : -1;
		int dirZ = rand.nextBoolean() ? 1 : -1;
		int h = 7 + rand.nextInt(4);

		int cx = 0, cz = 0;
		for (int y = 0; y < h; y++) {
			if (y >= 2 && y % 2 == 0) {
				cx += dirX;
				if (rand.nextBoolean()) cz += dirZ;
			}
			safeSetBlock(level, base.offset(cx, y, cz), log);
		}
		placeFlatCanopyPlate(level, base.offset(cx, h, cz), 3, leaves, rand);

		// Sweeping opposite secondary branch for the unmistakable savanna silhouette!
		int bx = cx - dirX, bz = cz;
		int by = h - 3;
		for (int s = 1; s <= 3; s++) {
			bx -= dirX;
			bz -= dirZ;
			by++;
			safeSetBlock(level, base.offset(bx, by, bz), log);
		}
		placeFlatCanopyPlate(level, base.offset(bx, by + 1, bz), 2, leaves, rand);
	}

	private void placeLayeredUmbrellaBonsai(WorldGenLevel level, BlockPos base, Random rand) {
		// URU Eder Gira: Sculptural multi-stem flat-topped moss/leaf umbrella bonsai trees (Photo 2!)
		BlockState log = Blocks.OAK_LOG.defaultBlockState();
		BlockState pad = Blocks.AZALEA_LEAVES.defaultBlockState();
		int stems = 2 + rand.nextInt(2);
		for (int i = 0; i < stems; i++) {
			int dx = (i == 0) ? 0 : (rand.nextBoolean() ? 1 : -1);
			int dz = (i == 0) ? 0 : (rand.nextBoolean() ? 1 : -1);
			int h = 4 + i * 2 + rand.nextInt(2);
			int cx = dx, cz = dz;
			for (int y = 0; y < h; y++) {
				if (y == h / 2 && i > 0) { cx += dx; cz += dz; }
				safeSetBlock(level, base.offset(cx, y, cz), log);
			}
			placeFlatCanopyPlate(level, base.offset(cx, h, cz), (i == 0) ? 3 : 2, pad, rand);
		}
	}

	private void placeFlatCanopyPlate(WorldGenLevel level, BlockPos center, int rad, BlockState leaves, Random rand) {
		for (int dy = 0; dy <= 1; dy++) {
			int r = (dy == 0) ? rad : Math.max(1, rad - 1);
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					double d = Math.hypot(dx, dz);
					if (d > r + 0.35 || (d > r - 0.25 && rand.nextInt(3) == 0)) continue;
					safeSetIfAir(level, center.offset(dx, dy, dz), leaves);
				}
			}
		}
	}

	private void placeClassicTree(WorldGenLevel level, BlockPos base, Block log, Block leaves, Random rand) {
		int h = 5 + rand.nextInt(4);
		int leanX = (h >= 7 && rand.nextInt(3) == 0) ? (rand.nextBoolean() ? 1 : -1) : 0;
		int leanZ = (h >= 7 && leanX == 0 && rand.nextInt(3) == 0) ? (rand.nextBoolean() ? 1 : -1) : 0;

		// Exposed root flare on taller trees
		if (h >= 7) {
			for (int[] r : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				if (rand.nextBoolean() && level.getBlockState(base.offset(r[0], -1, r[1])).isSolidRender()) {
					level.setBlock(base.offset(r[0], 0, r[1]), log.defaultBlockState(), 2);
				}
			}
		}

		int cx = 0, cz = 0;
		for (int y = 0; y < h; y++) {
			if (y == h / 2) { cx += leanX; cz += leanZ; }
			level.setBlock(base.offset(cx, y, cz), log.defaultBlockState(), 2);
		}
		// Organic rounded irregular canopy!
		int rad = (h >= 7) ? 3 : 2;
		for (int dy = h - 2; dy <= h + 1; dy++) {
			int r = (dy == h + 1) ? 1 : (dy == h ? Math.max(1, rad - 1) : rad);
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					double d = Math.hypot(dx, dz);
					if (d > r + 0.35 || (d > r - 0.25 && rand.nextInt(3) == 0)) continue;
					BlockPos lp = base.offset(cx + dx, dy, cz + dz);
					if (level.getBlockState(lp).isAir()) level.setBlock(lp, leaves.defaultBlockState(), 2);
				}
			}
		}
	}

	private void placePineTree(WorldGenLevel level, BlockPos base, Random rand) {
		int h = 7 + rand.nextInt(5);
		for (int y = 0; y < h; y++) level.setBlock(base.above(y), Blocks.SPRUCE_LOG.defaultBlockState(), 2);
		for (int dy = 2; dy <= h + 1; dy++) {
			int tier = (dy - 2);
			int r = (dy == h + 1) ? 0 : Math.max(1, 2 - tier / 3 + ((tier % 2 == 0 && dy < h - 1) ? 1 : 0));
			if (r > 3) r = 3;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (r > 0 && Math.abs(dx) == r && Math.abs(dz) == r) continue;
					if (r >= 2 && Math.hypot(dx, dz) > r + 0.2 && rand.nextBoolean()) continue;
					BlockPos lp = base.offset(dx, dy, dz);
					if (level.getBlockState(lp).isAir()) level.setBlock(lp, Blocks.SPRUCE_LEAVES.defaultBlockState(), 2);
				}
			}
		}
	}

	private void decorateUndergrowth(WorldGenLevel level, int minX, int minZ, Random rand) {
		// 1. Living Underwater Ecosystems (swaying seagrass, tall kelp forests, and sunlit coral reefs!)
		if (config.worldStyle() == WorldStyle.OVERWORLD && !isFloatingWorld() && config.landWaterRatio() < 92) {
			decorateUnderwaterChunk(level, minX, minZ, rand);
		}

		// 2. Natural Mossy Boulders & Fallen Mossy Logs (handcrafted terrain micro-detail!)
		if (!isFloatingWorld() && rand.nextInt(4) == 0) {
			int bx = minX + 4 + rand.nextInt(8);
			int bz = minZ + 4 + rand.nextInt(8);
			if (!isNearSettlementOrDais(bx, bz)) {
				int by = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, bx, bz);
				if (by > SEA_LEVEL + 1 && by < 190) {
					if (config.primaryBiome() == PrimaryBiome.LUSH_FOREST || config.primaryBiome() == PrimaryBiome.AMBER_CANOPY || config.primaryBiome() == PrimaryBiome.KADISH_TITANWOOD) {
						placeFallenMossyLog(level, new BlockPos(bx, by, bz), rand);
					} else if (config.primaryBiome() == PrimaryBiome.OPEN_MEADOW || config.primaryBiome() == PrimaryBiome.HIGHLAND_PEAKS || config.primaryBiome() == PrimaryBiome.STONY_BARRENS) {
						placeMossyBoulder(level, new BlockPos(bx, by, bz), rand);
					}
				}
			}
		}

		// 3. Clustered Wildflower Meadows & Native Alien Ground Cover
		int count = switch (config.primaryBiome()) {
			case CRIMSON_SAVANNA, AMBER_CANOPY, LUSH_FOREST, VIOLET_CANOPY, KADISH_TITANWOOD -> 16;
			case OPEN_MEADOW, CRIMSON_SPIRES, SPIRAL_FEN, TELEDAHN_LAGOON -> 14;
			case LUMINOUS_GLADE, HIGHLAND_PEAKS, ROSE_CHASM -> 6;
			case STONY_BARRENS -> 0;
			default -> 2;
		};
		for (int i = 0; i < count; i++) {
			int gx = minX + 1 + rand.nextInt(14);
			int gz = minZ + 1 + rand.nextInt(14);
			if (isNearSettlementOrDais(gx, gz)) continue;
			if (!hasSolidGroundAt(gx, gz)) continue;
			int gy = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, gx, gz);
			if (gy <= SEA_LEVEL) continue;
			BlockPos p = new BlockPos(gx, gy, gz);
			if (!level.getBlockState(p).isAir()) continue;
			BlockState below = level.getBlockState(p.below());

			if (config.primaryBiome() == PrimaryBiome.KADISH_TITANWOOD) {
				if (below.isSolidRender()) {
					int roll = rand.nextInt(6);
					if (roll == 0) level.setBlock(p, Blocks.RED_MUSHROOM.defaultBlockState(), 2);
					else if (roll == 1) level.setBlock(p, Blocks.BROWN_MUSHROOM.defaultBlockState(), 2);
					else if (roll == 2) level.setBlock(p, Blocks.MOSS_CARPET.defaultBlockState(), 2);
					else if (roll == 3) level.setBlock(p, Blocks.FERN.defaultBlockState(), 2);
				}
			} else if (config.primaryBiome() == PrimaryBiome.TELEDAHN_LAGOON) {
				if (below.isSolidRender()) {
					level.setBlock(p, rand.nextBoolean() ? Blocks.BROWN_MUSHROOM.defaultBlockState() : Blocks.RED_MUSHROOM.defaultBlockState(), 2);
				}
			} else if (config.primaryBiome() == PrimaryBiome.VIOLET_CANOPY) {
				if (rand.nextInt(5) == 0) {
					int sh = 2 + rand.nextInt(4);
					for (int y = 0; y < sh; y++) {
						safeSetIfAir(level, p.above(y), y >= sh - 2 ? Blocks.END_ROD.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState());
					}
				} else if (below.is(Blocks.MOSS_BLOCK) || below.is(Blocks.GRASS_BLOCK)) {
					level.setBlock(p, rand.nextInt(3) == 0 ? Blocks.CRIMSON_ROOTS.defaultBlockState() : Blocks.SHORT_GRASS.defaultBlockState(), 2);
				}
			} else if (config.primaryBiome() == PrimaryBiome.CRIMSON_SPIRES) {
				if (below.is(Blocks.CRIMSON_NYLIUM) || below.is(Blocks.NETHER_WART_BLOCK)) {
					BlockState plant = rand.nextInt(5) == 0 ? Blocks.CRIMSON_FUNGUS.defaultBlockState() : Blocks.CRIMSON_ROOTS.defaultBlockState();
					if (plant.canSurvive(level, p)) level.setBlock(p, plant, 2);
				}
			} else if (config.primaryBiome() == PrimaryBiome.SPIRAL_FEN) {
				if (below.is(Blocks.WARPED_NYLIUM) || below.is(Blocks.MOSS_BLOCK) || below.is(Blocks.SCULK)) {
					BlockState plant = switch (rand.nextInt(4)) {
						case 0 -> Blocks.TWISTING_VINES.defaultBlockState();
						case 1 -> Blocks.NETHER_SPROUTS.defaultBlockState();
						default -> Blocks.WARPED_ROOTS.defaultBlockState();
					};
					if (plant.canSurvive(level, p)) level.setBlock(p, plant, 2);
				}
			} else if (config.primaryBiome() == PrimaryBiome.ROSE_CHASM) {
				if (rand.nextInt(3) == 0 && Blocks.CRIMSON_ROOTS.defaultBlockState().canSurvive(level, p)) {
					level.setBlock(p, Blocks.CRIMSON_ROOTS.defaultBlockState(), 2);
				}
			} else if ((config.primaryBiome() == PrimaryBiome.OPEN_MEADOW || config.lostAgePreset() == LostAgePreset.EVERBLOOM_SANCTUARY)
				&& below.is(Blocks.GRASS_BLOCK)) {
				BlockState flower = switch (rand.nextInt(7)) {
					case 0 -> Blocks.DANDELION.defaultBlockState();
					case 1 -> Blocks.POPPY.defaultBlockState();
					case 2 -> Blocks.CORNFLOWER.defaultBlockState();
					case 3 -> Blocks.AZURE_BLUET.defaultBlockState();
					case 4 -> Blocks.OXEYE_DAISY.defaultBlockState();
					default -> Blocks.SHORT_GRASS.defaultBlockState();
				};
				level.setBlock(p, flower, 2);
				if (flower != Blocks.SHORT_GRASS.defaultBlockState() && rand.nextInt(2) == 0) {
					BlockPos near = p.offset(rand.nextInt(3) - 1, 0, rand.nextInt(3) - 1);
					if (level.getBlockState(near).isAir() && level.getBlockState(near.below()).is(Blocks.GRASS_BLOCK)) {
						level.setBlock(near, flower, 2);
					}
				}
			} else if (below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.MOSS_BLOCK) || below.is(Blocks.MUD)) {
				BlockState plant = (config.primaryBiome() == PrimaryBiome.AMBER_CANOPY && rand.nextBoolean())
					? Blocks.FERN.defaultBlockState()
					: Blocks.SHORT_GRASS.defaultBlockState();
				level.setBlock(p, plant, 2);
			} else if ((below.is(Blocks.RED_SAND) || below.is(Blocks.SAND)) && rand.nextInt(5) == 0) {
				level.setBlock(p, Blocks.DEAD_BUSH.defaultBlockState(), 2);
			}
		}
	}

	private void decorateUnderwaterChunk(WorldGenLevel level, int minX, int minZ, Random rand) {
		// Sunlit coral patch on warm/luminous shallows
		if ((config.lostAgePreset() == LostAgePreset.SUNKEN_TREASURY || config.primaryBiome() == PrimaryBiome.LUMINOUS_GLADE
			|| config.primaryBiome() == PrimaryBiome.LUSH_FOREST || config.primaryBiome() == PrimaryBiome.OPEN_MEADOW)
			&& rand.nextInt(5) == 0) {
			int cx = minX + 4 + rand.nextInt(8);
			int cz = minZ + 4 + rand.nextInt(8);
			int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, cx, cz);
			if (floorY >= SEA_LEVEL - 10 && floorY <= SEA_LEVEL - 3) {
				BlockState coral = switch (rand.nextInt(3)) {
					case 0 -> Blocks.TUBE_CORAL_BLOCK.defaultBlockState();
					case 1 -> Blocks.BRAIN_CORAL_BLOCK.defaultBlockState();
					default -> Blocks.HORN_CORAL_BLOCK.defaultBlockState();
				};
				for (int dx = -1; dx <= 1; dx++) {
					for (int dz = -1; dz <= 1; dz++) {
						if (rand.nextBoolean()) {
							BlockPos cp = new BlockPos(cx + dx, floorY, cz + dz);
							if (level.getBlockState(cp).is(Blocks.WATER)) {
								level.setBlock(cp, coral, 2);
								if (rand.nextInt(3) == 0 && level.getBlockState(cp.above()).is(Blocks.WATER)) {
									level.setBlock(cp.above(), Blocks.SEA_PICKLE.defaultBlockState(), 2);
								}
							}
						}
					}
				}
			}
		}
		// Swaying seagrass & kelp columns
		for (int i = 0; i < 8; i++) {
			int wx = minX + 1 + rand.nextInt(14);
			int wz = minZ + 1 + rand.nextInt(14);
			int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, wx, wz);
			if (floorY < SEA_LEVEL - 18 || floorY > SEA_LEVEL - 2) continue;
			BlockPos p = new BlockPos(wx, floorY, wz);
			if (!level.getBlockState(p).is(Blocks.WATER)) continue;
			if (rand.nextInt(3) == 0 && floorY <= SEA_LEVEL - 4) {
				int kH = Math.min(SEA_LEVEL - floorY - 1, 2 + rand.nextInt(5));
				for (int k = 0; k < kH; k++) {
					BlockPos kp = p.above(k);
					if (!level.getBlockState(kp).is(Blocks.WATER)) break;
					level.setBlock(kp, (k == kH - 1) ? Blocks.KELP.defaultBlockState() : Blocks.KELP_PLANT.defaultBlockState(), 2);
				}
			} else {
				level.setBlock(p, Blocks.SEAGRASS.defaultBlockState(), 2);
			}
		}
	}

	private void placeMossyBoulder(WorldGenLevel level, BlockPos base, Random rand) {
		BlockState s1 = (config.primaryBiome() == PrimaryBiome.STONY_BARRENS) ? Blocks.ANDESITE.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		BlockState s2 = Blocks.COBBLESTONE.defaultBlockState();
		for (int dx = 0; dx <= 1; dx++) {
			for (int dz = 0; dz <= 1; dz++) {
				BlockPos p = base.offset(dx, 0, dz);
				if (level.getBlockState(p.below()).isSolidRender()) {
					level.setBlock(p, rand.nextBoolean() ? s1 : s2, 2);
					if (dx == 0 && dz == 0 && rand.nextBoolean()) {
						level.setBlock(p.above(), s1, 2);
					}
				}
			}
		}
	}

	private void placeFallenMossyLog(WorldGenLevel level, BlockPos base, Random rand) {
		int len = 3 + rand.nextInt(2);
		boolean alongX = rand.nextBoolean();
		BlockState log = palette.logBlock().defaultBlockState();
		for (int i = 0; i < len; i++) {
			BlockPos p = alongX ? base.offset(i, 0, 0) : base.offset(0, 0, i);
			if (level.getBlockState(p).isAir() && level.getBlockState(p.below()).isSolidRender()) {
				level.setBlock(p, log, 2);
				if (rand.nextInt(3) == 0 && level.getBlockState(p.above()).isAir()) {
					level.setBlock(p.above(), Blocks.MOSS_CARPET.defaultBlockState(), 2);
				}
			}
		}
	}

	private void decorateLushCavern(WorldGenLevel level, int minX, int minZ, Random rand) {
		for (int i = 0; i < 8; i++) {
			int cx = minX + 2 + rand.nextInt(12);
			int cz = minZ + 2 + rand.nextInt(12);
			for (int y = 24; y < 52; y++) {
				BlockPos p = new BlockPos(cx, y, cz);
				if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isFaceSturdy(level, p.above(), Direction.DOWN)) {
					// Hang glow berries or spore blossoms from cavern ceiling!
					if (rand.nextInt(4) == 0) {
						level.setBlock(p, Blocks.SPORE_BLOSSOM.defaultBlockState(), 2);
					} else {
						placeHangingVineColumn(level, p.above(), 2 + rand.nextInt(4), Blocks.CAVE_VINES_PLANT, Blocks.CAVE_VINES, true);
					}
					break;
				}
			}
		}
	}

	private void decorateBioluminescentOreCavern(WorldGenLevel level, int minX, int minZ, Random rand) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		// 1. Hang glowing Glow Berry vines & pointed Dripstone stalactites from the lower vaulted ceiling!
		for (int i = 0; i < 18; i++) {
			int wx = minX + rand.nextInt(16);
			int wz = minZ + rand.nextInt(16);
			if (Math.hypot(wx, wz) < 15.0) continue;
			for (int y = 76; y >= 48; y--) {
				p.set(wx, y, wz);
				BlockPos ceilingPos = p.above();
				if (level.getBlockState(p).isAir() && level.getBlockState(ceilingPos).isFaceSturdy(level, ceilingPos, Direction.DOWN)) {
					if (rand.nextInt(3) == 0) {
						// Sculpted pointed dripstone stalactite
						int len = 2 + rand.nextInt(4);
						for (int k = 0; k < len; k++) {
							BlockPos dp = ceilingPos.below(k + 1);
							if (!level.getBlockState(dp).isAir()) break;
							level.setBlock(dp, Blocks.POINTED_DRIPSTONE.defaultBlockState()
								.setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN), 2);
						}
					} else {
						placeHangingVineColumn(level, ceilingPos, 3 + rand.nextInt(7), Blocks.CAVE_VINES_PLANT, Blocks.CAVE_VINES, true);
					}
					break;
				}
			}
		}

		// 2. Place sparkling exposed ore crystal spires, amethyst clusters & dripstone stalagmites rising from the cavern floor!
		for (int i = 0; i < 6; i++) {
			int wx = minX + rand.nextInt(16);
			int wz = minZ + rand.nextInt(16);
			if (Math.hypot(wx, wz) < 19.0) continue;
			for (int y = 40; y <= 58; y++) {
				p.set(wx, y, wz);
				if (level.getBlockState(p).isAir() && level.getBlockState(p.below()).isSolidRender()) {
					if (rand.nextInt(4) == 0) {
						int stH = 2 + rand.nextInt(3);
						for (int dy = 0; dy < stH; dy++) {
							if (!level.getBlockState(new BlockPos(wx, y + dy, wz)).isAir()) break;
							level.setBlock(new BlockPos(wx, y + dy, wz), Blocks.POINTED_DRIPSTONE.defaultBlockState()
								.setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, Direction.UP), 2);
						}
						break;
					}
					BlockState core = switch (rand.nextInt(5)) {
						case 0 -> Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
						case 1 -> Blocks.DEEPSLATE_EMERALD_ORE.defaultBlockState();
						case 2 -> Blocks.RAW_GOLD_BLOCK.defaultBlockState();
						case 3 -> Blocks.AMETHYST_BLOCK.defaultBlockState();
						default -> Blocks.ANCIENT_DEBRIS.defaultBlockState();
					};
					int spireH = 2 + rand.nextInt(4);
					for (int dy = 0; dy < spireH; dy++) {
						level.setBlock(new BlockPos(wx, y + dy, wz), core, 2);
					}
					BlockState cap = rand.nextBoolean() ? Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState() : Blocks.AMETHYST_CLUSTER.defaultBlockState();
					level.setBlock(new BlockPos(wx, y + spireH, wz), cap, 2);
					break;
				}
			}
		}
	}

	/**
	 * Safely places a hanging vine column (Weeping Vines or Glow Berry Cave Vines) strictly underneath a verified
	 * sturdy full-face block, pre-measuring contiguous air and ALWAYS terminating with the proper Head/Tip block!
	 * Eliminates dropped vine item lag across Crimson Spires, Violet Canopy, Spiral Fen, and Ore Caverns!
	 */
	private static void placeHangingVineColumn(
		WorldGenLevel level, BlockPos anchorPos, int maxLen,
		Block bodyBlock, Block headBlock, boolean glowBerries
	) {
		if (maxLen <= 0 || !level.ensureCanWrite(anchorPos)) return;
		BlockState anchor = level.getBlockState(anchorPos);
		// Must hang from a genuinely sturdy full bottom face (NEVER leaves, slabs, glass, or air!)
		if (!anchor.isFaceSturdy(level, anchorPos, Direction.DOWN)) return;
		BlockPos firstPos = anchorPos.below();
		if (!level.ensureCanWrite(firstPos) || !level.getBlockState(firstPos).isAir()) return;
		if (!headBlock.defaultBlockState().canSurvive(level, firstPos)) return;

		// Measure exact contiguous air column FIRST (stopping 1 block clear of floor/water so vines never clip!)
		int actualLen = 0;
		for (int v = 1; v <= maxLen; v++) {
			BlockPos vp = anchorPos.below(v);
			if (!level.ensureCanWrite(vp) || !level.getBlockState(vp).isAir()) break;
			if (v > 1 && !level.getBlockState(vp.below()).isAir()) break;
			actualLen = v;
		}
		if (actualLen <= 0) return;

		for (int v = 1; v <= actualLen; v++) {
			BlockPos vp = anchorPos.below(v);
			boolean tip = (v == actualLen);
			BlockState state = tip ? headBlock.defaultBlockState() : bodyBlock.defaultBlockState();
			if (glowBerries && state.hasProperty(CaveVines.BERRIES)) {
				state = state.setValue(CaveVines.BERRIES, tip || (v % 2 == 0));
			}
			level.setBlock(vp, state, 2);
		}
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
		// Wildlife & Indigenous spawning handled cleanly by HostilityEcology & TribeManager!
	}

	@Override
	public int getGenDepth() { return 384; }

	@Override
	public int getSeaLevel() { return SEA_LEVEL; }

	@Override
	public int getMinY() { return -64; }

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState randomState) {
		NoiseColumn col = new NoiseColumn(level.getMinY(), level.getHeight());
		int top = computeSurfaceY(x, z);
		int limit = Math.min(level.getMaxY() - 1, top);
		for (int y = level.getMinY(); y <= limit; y++) {
			col.setSolid(y - level.getMinY());
		}
		return col;
	}

	@Override
	public int getFirstFreeHeight(int x, int z, Heightmap.Types types, LevelHeightAccessor level, RandomState randomState) {
		return computeSurfaceY(x, z) + 1;
	}

	@Override
	public int getFirstOccupiedHeight(int x, int z, Heightmap.Types types, LevelHeightAccessor level, RandomState randomState) {
		return computeSurfaceY(x, z);
	}

	@Override
	public void addDebugScreenInfo(BiConsumer<String, String> info, RandomState randomState, BlockPos pos, SamplerContext ctx) {
		info.accept("Relto Age", config.name() + " (" + config.primaryBiome().displayName + ")");
	}
}
