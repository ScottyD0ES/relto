package com.relto.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import net.minecraft.core.BlockPos;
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
		// Land/Water slider: 0 => sea-heavy (-28 offset), 50 => balanced, 100 => dry land (+24 offset)
		double landBias = ((config.landWaterRatio() - 50.0) / 50.0) * 26.0;
		double cont = continentNoise.fbm2(x * 0.0038, z * 0.0038, 4);
		double hills = detailNoise.fbm2(x * 0.015, z * 0.015, 3);
		double ridges = detailNoise.ridged2(x * 0.008, z * 0.008, 4);

		double h = SEA_LEVEL + landBias + cont * 28.0;

		switch (config.terrainRelief()) {
			case ROLLING_VALLEYS -> h += hills * 14.0;
			case MOUNTAIN_SPIRES -> h += ridges * 58.0 - 12.0 + hills * 10.0;
			case FLOATING_ISLES -> h = 88.0 + cont * 26.0 + hills * 12.0;
			case CANYONS_MESAS -> {
				double plateau = Math.floor((cont * 3.0 + hills * 1.4) * 2.5) * 6.5;
				double canyonCut = Math.abs(detailNoise.noise2(x * 0.012 + 40, z * 0.012 - 20));
				if (canyonCut < 0.09) {
					plateau -= (0.09 - canyonCut) * 240.0;
				}
				h = SEA_LEVEL + 10.0 + landBias * 0.45 + plateau;
			}
			case HOLLOW_CAVERNS -> h = SEA_LEVEL + 26.0 + hills * 12.0;
			case FLAT_EXPANSE -> h = SEA_LEVEL + 6.0 + landBias * 0.25 + hills * 1.6;
		}

		// Singular Island radial falloff (classic Myst Island surrounded by infinite ocean/lava/sky!)
		if (config.worldScope() == WorldScope.SINGLE_ISLAND) {
			double dist = Math.hypot(x, z);
			double islandR = 190.0 + (config.landWaterRatio() * 0.75)
				+ continentNoise.noise2(Math.atan2(z, x) * 2.0, 1.5) * 24.0;
			if (dist > islandR * 0.65) {
				double t = Math.min(1.0, (dist - islandR * 0.65) / (islandR * 0.45));
				double drop = t * t * 56.0;
				h -= drop;
			}
		}

		// Always guarantee habitable arrival landmass around (0, 0) even on 0% Water World!
		double spawnDist = Math.hypot(x, z);
		int minArrivalY = (config.terrainRelief() == TerrainRelief.FLOATING_ISLES) ? 92 : SEA_LEVEL + 6;
		if (spawnDist < 68.0) {
			double blend = Math.max(0.0, 1.0 - (spawnDist / 68.0));
			double smooth = blend * blend * (3.0 - 2.0 * blend);
			if (h < minArrivalY) {
				h = h * (1.0 - smooth) + (minArrivalY + hills * 3.0) * smooth;
			}
		}

		return (int) Math.max(-40, Math.min(230, Math.round(h)));
	}

	/**
	 * Final surface height with Dais (0,0), Settlement terraces, and Major Discovery Citadel plateau sculpting!
	 */
	public int computeSurfaceY(int x, int z) {
		int raw = computeRawSurfaceY(x, z);

		// Flatten Arrival Dais footprint smoothly at (0, 0)
		int daisY = Math.max(SEA_LEVEL + 4, computeRawSurfaceY(0, 0));
		double dSpawn = Math.hypot(x, z);
		if (dSpawn <= 14.0) return daisY;
		if (dSpawn < 28.0) {
			double t = (dSpawn - 14.0) / 14.0;
			double s = t * t * (3.0 - 2.0 * t);
			return (int) Math.round(daisY * (1.0 - s) + raw * s);
		}

		// Smoothly flatten plateau under a rare Major Discovery (Castle / Ziggurat / Vault) so it sits grounded!
		if (discoverySite != null && discoverySite.type() != MajorDiscoveryType.SEA_BASTION) {
			double dd = Math.hypot(x - discoverySite.x(), z - discoverySite.z());
			if (dd < 36.0) {
				int siteY = Math.max(SEA_LEVEL + 5, computeRawSurfaceY(discoverySite.x(), discoverySite.z()));
				if (dd <= 21.0) return siteY;
				double t = (dd - 21.0) / 15.0;
				double s = t * t * (3.0 - 2.0 * t);
				return (int) Math.round(siteY * (1.0 - s) + raw * s);
			}
		}

		// Smoothly sculpt gentle habitable terraces around every expansive surface Settlement center
		for (AgeConfig.TribeInfo tribe : tribes) {
			if (tribe.underground()) continue;
			double dt = Math.hypot(x - tribe.centerX(), z - tribe.centerZ());
			if (dt < 68.0) {
				int anchorY = Math.max(SEA_LEVEL + 5, computeRawSurfaceY(tribe.centerX(), tribe.centerZ()));
				if (dt <= 42.0) {
					// Step gently into clean 2-block terraces across the expansive village hillside
					int delta = Math.max(-6, Math.min(6, (raw - anchorY) / 3));
					int terraced = anchorY + (delta / 2) * 2;
					return Math.max(SEA_LEVEL + 3, terraced);
				} else {
					double t = (dt - 42.0) / 26.0;
					double s = t * t * (3.0 - 2.0 * t);
					return (int) Math.round(anchorY * (1.0 - s) + raw * s);
				}
			}
		}

		return raw;
	}

	public int getArrivalDaisY() {
		return Math.max(SEA_LEVEL + 4, computeRawSurfaceY(0, 0));
	}

	/**
	 * Continuous floating-island density (0..1) using low-frequency smooth blobs & tapered island radii
	 * so floating islands have clean inverted-cone undersides with ZERO stray 1-block floating crumbs!
	 */
	public double floatingIslandDensity(int x, int z) {
		double best = 0.0;
		double dSpawn = Math.hypot(x, z);
		if (dSpawn < 46.0) {
			best = Math.max(best, 1.0 - (dSpawn / 46.0));
		}
		if (discoverySite != null) {
			double dd = Math.hypot(x - discoverySite.x(), z - discoverySite.z());
			if (dd < 26.0) best = Math.max(best, 1.0 - (dd / 26.0));
		}
		for (AgeConfig.TribeInfo tribe : tribes) {
			double dt = Math.hypot(x - tribe.centerX(), z - tribe.centerZ());
			if (dt < 38.0) best = Math.max(best, 1.0 - (dt / 38.0));
		}
		if (config.worldScope() != WorldScope.SINGLE_ISLAND) {
			double threshold = 0.44 - (config.landWaterRatio() / 100.0) * 0.36;
			double n = continentNoise.fbm2(x * 0.0062, z * 0.0062, 2);
			if (n > threshold) {
				best = Math.max(best, Math.min(1.0, (n - threshold) / 0.45));
			}
		}
		return best;
	}

	public boolean isFloatingWorld() {
		return config.terrainRelief() == TerrainRelief.FLOATING_ISLES || config.worldStyle() == WorldStyle.END;
	}

	public boolean hasSolidGroundAt(int x, int z) {
		if (!isFloatingWorld()) return true;
		return floatingIslandDensity(x, z) > 0.36;
	}

	private BlockState pickSurfaceBlock(int x, int z, int topY, int subBiome) {
		if (config.worldStyle() == WorldStyle.OVERWORLD && !isFloatingWorld()) {
			double beachEdge = SEA_LEVEL + 1.5 + detailNoise.noise2(x * 0.04, z * 0.04) * 1.4;
			if (topY <= beachEdge && config.primaryBiome() != PrimaryBiome.GLACIAL_TUNDRA && config.primaryBiome() != PrimaryBiome.VOLCANIC_ASH) {
				if (config.primaryBiome() == PrimaryBiome.RED_WASTELAND) return Blocks.RED_SAND.defaultBlockState();
				if (config.primaryBiome() == PrimaryBiome.STONY_BARRENS || topY <= SEA_LEVEL - 4) return Blocks.GRAVEL.defaultBlockState();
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
			return switch (subBiome) {
				case 1 -> Blocks.ANDESITE.defaultBlockState();
				case 2 -> Blocks.GRAVEL.defaultBlockState();
				case 3 -> Blocks.COBBLESTONE.defaultBlockState();
				default -> Blocks.STONE.defaultBlockState();
			};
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
		boolean hasFluidSea = !floating && config.landWaterRatio() < 95 && config.worldStyle() != WorldStyle.END;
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

				if (floating) {
					double dens = floatingIslandDensity(wx, wz);
					if (dens <= 0.08) continue; // Clean cutoff eliminates tiny floating crumbs!
					int top = computeSurfaceY(wx, wz);
					double rimTaper = Math.sqrt((dens - 0.08) / 0.92);
					double thickness = 3.0 + rimTaper * (20.0 + Math.abs(detailNoise.fbm2(wx * 0.03, wz * 0.03, 2)) * 8.0);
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
							if (d < 34.0) {
								inOasisHub = true;
								double dome = Math.sqrt(Math.max(0.0, 1.0 - (d / 34.0) * (d / 34.0)));
								oasisCeiling = (int) Math.round(28 + dome * 20);
								break;
							}
						}
					}
				}

				for (int y = minY; y <= Math.max(top, hasFluidSea ? SEA_LEVEL : top); y++) {
					pos.set(wx, y, wz);
					if (y <= minY + 1) {
						chunk.setBlockState(pos, bedrock);
						continue;
					}

					if (y > top) {
						if (hasFluidSea && y <= SEA_LEVEL) {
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
						if (inOasisHub && y <= oasisFloor + 2) {
							// Shallow crystal underground lake around oasis perimeter!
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
		int veins = switch (config.lostAgePreset()) {
			case DIAMOND_HOLLOWS -> 38;
			case GILDED_REACH -> 32;
			case ASTRAL_FORGE -> 28;
			case SUNKEN_TREASURY -> 26;
			default -> 4 + (config.resourceAbundance() / 6); // 4..20 veins per chunk!
		};

		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = 0; i < veins; i++) {
			int ox = minX + rand.nextInt(16);
			int oz = minZ + rand.nextInt(16);
			int oy = (config.lostAgePreset() == LostAgePreset.ASTRAL_FORGE)
				? (60 + rand.nextInt(60))
				: (-48 + rand.nextInt(135));
			BlockState ore = pickOreForWorld(oy, rand);
			if (ore == null) continue;
			int size = config.isLostAge()
				? (5 + rand.nextInt(5))
				: (3 + rand.nextInt(3 + config.resourceAbundance() / 30));
			for (int s = 0; s < size; s++) {
				int px = ox + rand.nextInt(3) - 1;
				int py = oy + rand.nextInt(3) - 1;
				int pz = oz + rand.nextInt(3) - 1;
				if (px < minX || px >= minX + 16 || pz < minZ || pz >= minZ + 16) continue;
				if (py <= chunk.getMinY() + 2 || py >= chunk.getMaxY() - 2) continue;
				pos.set(px, py, pz);
				BlockState existing = chunk.getBlockState(pos);
				if (existing.is(palette.primaryStone()) || existing.is(palette.deepStone()) || existing.is(palette.subsurface())) {
					chunk.setBlockState(pos, ore);
				}
			}
		}
	}

	private BlockState pickOreForWorld(int y, Random rand) {
		int rich = config.resourceAbundance();
		float roll = rand.nextFloat();

		// Bespoke Treasure Veins for Pre-Defined Mythic Lost Ages!
		switch (config.lostAgePreset()) {
			case DIAMOND_HOLLOWS -> {
				if (roll < 0.42f) return (y < 16 ? Blocks.DEEPSLATE_DIAMOND_ORE : Blocks.DIAMOND_ORE).defaultBlockState();
				if (roll < 0.65f) return Blocks.AMETHYST_BLOCK.defaultBlockState();
				if (roll < 0.80f) return Blocks.LAPIS_ORE.defaultBlockState();
				if (roll < 0.92f) return Blocks.EMERALD_ORE.defaultBlockState();
				return Blocks.SEA_LANTERN.defaultBlockState();
			}
			case GILDED_REACH -> {
				if (roll < 0.45f) return Blocks.GOLD_ORE.defaultBlockState();
				if (roll < 0.68f) return Blocks.GILDED_BLACKSTONE.defaultBlockState();
				if (roll < 0.84f) return Blocks.RAW_GOLD_BLOCK.defaultBlockState();
				return Blocks.GOLD_BLOCK.defaultBlockState();
			}
			case ASTRAL_FORGE -> {
				if (roll < 0.24f) return Blocks.ANCIENT_DEBRIS.defaultBlockState();
				if (roll < 0.56f) return Blocks.NETHER_GOLD_ORE.defaultBlockState();
				if (roll < 0.80f) return Blocks.GILDED_BLACKSTONE.defaultBlockState();
				return Blocks.CRYING_OBSIDIAN.defaultBlockState();
			}
			case SUNKEN_TREASURY -> {
				if (roll < 0.36f) return Blocks.EMERALD_ORE.defaultBlockState();
				if (roll < 0.60f) return Blocks.DIAMOND_ORE.defaultBlockState();
				if (roll < 0.82f) return Blocks.PRISMARINE_BRICKS.defaultBlockState();
				return Blocks.SEA_LANTERN.defaultBlockState();
			}
			default -> {}
		}

		if (config.worldStyle() == WorldStyle.NETHER || config.primaryBiome() == PrimaryBiome.VOLCANIC_ASH) {
			if (rich >= 70 && y < 12 && roll < 0.08f) return Blocks.ANCIENT_DEBRIS.defaultBlockState();
			if (roll < 0.35f) return Blocks.NETHER_QUARTZ_ORE.defaultBlockState();
			if (roll < 0.70f) return Blocks.NETHER_GOLD_ORE.defaultBlockState();
			return Blocks.GILDED_BLACKSTONE.defaultBlockState();
		}
		if (config.worldStyle() == WorldStyle.END || config.primaryBiome() == PrimaryBiome.VIOLET_CANOPY || config.primaryBiome() == PrimaryBiome.LUMINOUS_GLADE) {
			if (rich >= 60 && y < 20 && roll < 0.14f) return Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
			if (roll < 0.45f) return Blocks.AMETHYST_BLOCK.defaultBlockState();
			if (roll < 0.75f) return Blocks.LAPIS_ORE.defaultBlockState();
			return Blocks.GOLD_ORE.defaultBlockState();
		}
		// Overworld / Mars / Glacial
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

		// Keep Arrival Dais (0,0) and settlement centers clean of stray wild trees
		if (Math.hypot(minX + 8, minZ + 8) < 22.0) return;

		// 1. Benthusi Colossal Curved Stone Arches (only on solid planets, NEVER hovering over Floating Isles void!)
		if (!isFloatingWorld()
			&& (config.terrainRelief() == TerrainRelief.MOUNTAIN_SPIRES || config.landscapeDrift() >= 68)
			&& (config.primaryBiome() == PrimaryBiome.RED_WASTELAND || config.primaryBiome() == PrimaryBiome.VOLCANIC_ASH || config.landscapeDrift() >= 78)
			&& rand.nextInt(14) == 0) {
			int ax = minX + 8, az = minZ + 8;
			int ay = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, ax, az);
			if (ay > SEA_LEVEL + 2) {
				placeBenthusiArch(level, new BlockPos(ax, ay - 2, az), rand);
			}
		}

		// 2. Signature Biome Flora (OPEN_MEADOW, GOLDEN_DESERT, STONY_BARRENS stay cleanly treeless!)
		int treeAttempts = switch (config.primaryBiome()) {
			case LUSH_FOREST, AMBER_CANOPY, VIOLET_CANOPY -> 3 + (config.resourceAbundance() / 35);
			case LUMINOUS_GLADE -> 2;
			case CRIMSON_SAVANNA, HIGHLAND_PEAKS -> 2;
			case GLACIAL_TUNDRA -> 1;
			case RED_WASTELAND, VOLCANIC_ASH, OPEN_MEADOW, GOLDEN_DESERT, STONY_BARRENS -> 0;
		};

		for (int i = 0; i < treeAttempts; i++) {
			int tx = minX + 3 + rand.nextInt(10);
			int tz = minZ + 3 + rand.nextInt(10);
			if (isNearSettlementOrDais(tx, tz)) continue;
			if (!hasSolidGroundAt(tx, tz)) continue; // Never hang trees off a floating island edge!
			int ty = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, tx, tz);
			if (ty <= SEA_LEVEL + 1 || ty > 200) continue;
			BlockPos base = new BlockPos(tx, ty, tz);
			BlockState ground = level.getBlockState(base.below());
			if (ground.isAir() || ground.is(Blocks.WATER) || ground.is(Blocks.LAVA)) continue;

			if (config.lostAgePreset() == LostAgePreset.EVERBLOOM_SANCTUARY) {
				placeClassicTree(level, base, Blocks.CHERRY_LOG, rand.nextBoolean() ? Blocks.CHERRY_LEAVES : Blocks.FLOWERING_AZALEA_LEAVES, rand);
				continue;
			}

			switch (config.primaryBiome()) {
				case AMBER_CANOPY -> {
					placeAmberUmbrellaTree(level, base, rand);
					placeReedCluster(level, base.offset(rand.nextInt(5) - 2, 0, rand.nextInt(5) - 2), rand);
				}
				case CRIMSON_SAVANNA -> placeCrimsonAcacia(level, base, rand);
				case LUMINOUS_GLADE -> placeLuminousOrbTree(level, base, rand);
				case VIOLET_CANOPY -> placeVioletMegaTree(level, base, rand);
				case LUSH_FOREST -> {
					if (config.landscapeDrift() >= 55) {
						placeCobaltColumnarTree(level, base, rand); // User's iconic blue columnar cypress!
					} else {
						placeClassicTree(level, base, palette.logBlock(), palette.leavesBlock(), rand);
					}
				}
				case HIGHLAND_PEAKS, GLACIAL_TUNDRA -> placePineTree(level, base, rand);
				default -> {}
			}
		}

		// 3. Ground undergrowth (tall savanna grass, amber reeds, violet glow stalks)
		decorateUndergrowth(level, minX, minZ, rand);

		// 4. Hidden Lush Oasis Cavern ceiling glow-berries & azalea flora!
		if (resolvedSub == SubterraneanType.LUSH_OASIS) {
			decorateLushCavern(level, minX, minZ, rand);
		}
	}

	private boolean isNearSettlementOrDais(int x, int z) {
		if (Math.hypot(x, z) < 24.0) return true;
		if (discoverySite != null && Math.hypot(x - discoverySite.x(), z - discoverySite.z()) < 26.0) return true;
		for (AgeConfig.TribeInfo t : tribes) {
			if (!t.underground() && Math.hypot(x - t.centerX(), z - t.centerZ()) < 46.0) return true;
		}
		return false;
	}

	private void placeCobaltColumnarTree(WorldGenLevel level, BlockPos base, Random rand) {
		int h = 8 + rand.nextInt(5);
		for (int y = 0; y < h; y++) {
			level.setBlock(base.above(y), Blocks.DARK_OAK_LOG.defaultBlockState(), 2);
		}
		// Sleek tall narrow 3x3 columnar foliage crown (matching user's Dais reference!)
		for (int y = 2; y <= h + 1; y++) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (dx == 0 && dz == 0 && y < h) continue;
					BlockPos p = base.offset(dx, y, dz);
					if (level.getBlockState(p).isAir()) {
						level.setBlock(p, Blocks.AZALEA_LEAVES.defaultBlockState(), 2);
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
					if (dy == -1 && (Math.abs(dx) >= r - 1 || Math.abs(dz) >= r - 1) && rand.nextInt(3) == 0) {
						int vLen = 3 + rand.nextInt(5);
						for (int v = 1; v <= vLen; v++) {
							BlockPos vp = p.below(v);
							if (level.getBlockState(vp).isAir()) {
								level.setBlock(vp, Blocks.WEEPING_VINES_PLANT.defaultBlockState(), 2);
							} else break;
						}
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
		int h = 16 + rand.nextInt(8);
		// Towering 2x2 dark mossy trunk (matching user's violet mega-canopy photo!)
		for (int y = 0; y < h; y++) {
			for (int dx = 0; dx <= 1; dx++) {
				for (int dz = 0; dz <= 1; dz++) {
					level.setBlock(base.offset(dx, y, dz), Blocks.DARK_OAK_LOG.defaultBlockState(), 2);
				}
			}
		}
		// Layered magenta canopies with cascading hanging vines
		int[] tiers = {h - 4, h};
		for (int ty : tiers) {
			int r = (ty == h) ? 5 : 4;
			for (int dx = -r; dx <= r + 1; dx++) {
				for (int dz = -r; dz <= r + 1; dz++) {
					if ((dx - 0.5) * (dx - 0.5) + (dz - 0.5) * (dz - 0.5) > r * r) continue;
					BlockPos p = base.offset(dx, ty, dz);
					if (level.getBlockState(p).isAir()) {
						level.setBlock(p, Blocks.CHERRY_LEAVES.defaultBlockState(), 2);
					}
					if (rand.nextInt(7) == 0) {
						int vLen = 3 + rand.nextInt(6);
						for (int v = 1; v <= vLen; v++) {
							BlockPos vp = p.below(v);
							if (level.getBlockState(vp).isAir()) {
								level.setBlock(vp, Blocks.WEEPING_VINES_PLANT.defaultBlockState(), 2);
							} else break;
						}
					}
				}
			}
		}
	}

	private void placeBenthusiArch(WorldGenLevel level, BlockPos base, Random rand) {
		// Sweeping colossal 3D curved stone rib/arch (from user's Benthusi exoplanet photo!)
		BlockState rock = palette.primaryStoneState();
		BlockState trim = palette.deepStoneState();
		double angle = rand.nextDouble() * Math.PI;
		double cos = Math.cos(angle), sin = Math.sin(angle);
		int span = 12 + rand.nextInt(8);
		int archH = 18 + rand.nextInt(14);
		for (int s = 0; s <= 28; s++) {
			double t = s / 28.0;
			double along = (t - 0.5) * span;
			double height = Math.sin(t * Math.PI) * archH;
			double curveSide = Math.sin(t * Math.PI * 1.5) * 4.0;
			int px = base.getX() + (int) Math.round(along * cos - curveSide * sin);
			int pz = base.getZ() + (int) Math.round(along * sin + curveSide * cos);
			int py = base.getY() + (int) Math.round(height);
			int rad = (t < 0.2 || t > 0.8) ? 2 : 1;
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dy = -rad; dy <= rad; dy++) {
					for (int dz = -rad; dz <= rad; dz++) {
						if (dx * dx + dy * dy + dz * dz <= rad * rad + 1) {
							BlockPos bp = new BlockPos(px + dx, py + dy, pz + dz);
							level.setBlock(bp, ((dx + dy + dz) & 3) == 0 ? trim : rock, 2);
						}
					}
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
					if (config.primaryBiome() == PrimaryBiome.LUSH_FOREST || config.primaryBiome() == PrimaryBiome.AMBER_CANOPY) {
						placeFallenMossyLog(level, new BlockPos(bx, by, bz), rand);
					} else if (config.primaryBiome() == PrimaryBiome.OPEN_MEADOW || config.primaryBiome() == PrimaryBiome.HIGHLAND_PEAKS || config.primaryBiome() == PrimaryBiome.STONY_BARRENS) {
						placeMossyBoulder(level, new BlockPos(bx, by, bz), rand);
					}
				}
			}
		}

		// 3. Clustered Wildflower Meadows & Native Ground Cover
		int count = switch (config.primaryBiome()) {
			case CRIMSON_SAVANNA, AMBER_CANOPY, LUSH_FOREST, VIOLET_CANOPY -> 14;
			case OPEN_MEADOW -> 14;
			case LUMINOUS_GLADE, HIGHLAND_PEAKS -> 6;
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

			if (config.primaryBiome() == PrimaryBiome.VIOLET_CANOPY && rand.nextInt(5) == 0) {
				int sh = 2 + rand.nextInt(3);
				for (int y = 0; y < sh; y++) {
					if (level.getBlockState(p.above(y)).isAir()) {
						level.setBlock(p.above(y), y == sh - 1 ? Blocks.END_ROD.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState(), 2);
					}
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
				// Natural 2-3 blossom mini-cluster!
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
				if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isSolidRender()) {
					// Hang glow berries or spore blossoms from cavern ceiling!
					if (rand.nextInt(4) == 0) {
						level.setBlock(p, Blocks.SPORE_BLOSSOM.defaultBlockState(), 2);
					} else {
						int len = 2 + rand.nextInt(4);
						for (int v = 0; v < len; v++) {
							BlockPos vp = p.below(v);
							if (level.getBlockState(vp).isAir()) {
								level.setBlock(vp, Blocks.CAVE_VINES.defaultBlockState(), 2);
							} else break;
						}
					}
					break;
				}
			}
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
