package com.relto.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/**
 * Generates the player's permanent, peaceful Relto floating island sanctuary centered at (0, 96, 0).
 */
public final class ReltoChunkGenerator extends ChunkGenerator {
	public static final int ISLAND_SURFACE_Y = 96;
	public static final MapCodec<ReltoChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
		instance.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource)
		).apply(instance, ReltoChunkGenerator::new)
	);

	private final SimplexNoise noise = new SimplexNoise(0x52454C544FL);

	public ReltoChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	private double islandRadiusAtAngle(double x, double z) {
		double angle = Math.atan2(z, x);
		return 34.0 + noise.noise2(Math.cos(angle) * 1.6, Math.sin(angle) * 1.6) * 8.0;
	}

	private int topY(int x, int z) {
		double dist = Math.hypot(x, z);
		double maxR = islandRadiusAtAngle(x, z);
		if (dist > maxR) return Integer.MIN_VALUE;
		if (dist < 14.0) return ISLAND_SURFACE_Y;
		double t = (dist - 14.0) / Math.max(1.0, maxR - 14.0);
		double undulation = noise.fbm2(x * 0.045, z * 0.045, 3) * 3.5;
		// Gentle meadow mound tapering slightly at cliff edges
		double edgeDrop = t * t * 3.0;
		return (int) Math.round(ISLAND_SURFACE_Y + undulation * (1.0 - t * 0.5) - edgeDrop);
	}

	private int bottomY(int x, int z) {
		double dist = Math.hypot(x, z);
		double maxR = islandRadiusAtAngle(x, z);
		if (dist > maxR) return Integer.MAX_VALUE;
		double t = dist / maxR;
		double depth = (1.0 - t * t) * 26.0 + (noise.fbm2(x * 0.08 + 50, z * 0.08 - 50, 3) * 7.0);
		return (int) Math.round(ISLAND_SURFACE_Y - Math.max(3.0, depth));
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
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		// Only generate the main Relto floating island + two tiny scenic satellite islets
		if (Math.abs(minX) > 96 || Math.abs(minZ) > 96) {
			return CompletableFuture.completedFuture(chunk);
		}

		BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
		BlockState dirt = Blocks.DIRT.defaultBlockState();
		BlockState stone = Blocks.STONE.defaultBlockState();
		BlockState tuff = Blocks.TUFF.defaultBlockState();
		BlockState deepslate = Blocks.DEEPSLATE.defaultBlockState();
		BlockState water = Blocks.WATER.defaultBlockState();

		for (int lx = 0; lx < 16; lx++) {
			int wx = minX + lx;
			for (int lz = 0; lz < 16; lz++) {
				int wz = minZ + lz;
				int top = topY(wx, wz);
				if (top == Integer.MIN_VALUE) {
					// Tiny floating lantern islet at (+48, -28)
					double satDist = Math.hypot(wx - 48, wz + 28);
					if (satDist <= 7.5) {
						int sTop = ISLAND_SURFACE_Y + 4;
						int sBot = sTop - (int) Math.round((1.0 - (satDist / 7.5) * (satDist / 7.5)) * 10.0) - 2;
						for (int y = sBot; y <= sTop; y++) {
							pos.set(wx, y, wz);
							chunk.setBlockState(pos, y == sTop ? grass : (y >= sTop - 2 ? dirt : stone));
						}
					}
					continue;
				}

				int bot = Math.max(chunk.getMinY() + 4, bottomY(wx, wz));
				// Peaceful mountain pond on the west side of Relto (-18, +12)
				double pondDist = Math.hypot(wx + 18, wz - 12);
				boolean inPond = pondDist < 6.2 && top >= ISLAND_SURFACE_Y - 1;

				for (int y = bot; y <= top; y++) {
					pos.set(wx, y, wz);
					if (inPond && y >= top - 2) {
						chunk.setBlockState(pos, y == top - 2 ? Blocks.SAND.defaultBlockState() : water);
					} else if (y == top) {
						chunk.setBlockState(pos, grass);
					} else if (y >= top - 3) {
						chunk.setBlockState(pos, dirt);
					} else if (y <= bot + 3) {
						chunk.setBlockState(pos, deepslate);
					} else if (y <= bot + 8) {
						chunk.setBlockState(pos, tuff);
					} else {
						chunk.setBlockState(pos, stone);
					}
				}
			}
		}

		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
		ChunkPos cp = chunk.getPos();
		int minX = cp.getMinBlockX();
		int minZ = cp.getMinBlockZ();
		if (Math.abs(minX) > 64 || Math.abs(minZ) > 64) return;

		// Scatter graceful sanctuary trees & wildflowers on outer Relto meadow (never inside the central pavilion area)
		int[][] treeSpots = {
			{-24, -18}, {-28, 2}, {22, -20}, {26, 8}, {14, 24}, {-8, -26}, {-22, 24}, {20, -4}, {48, -28}
		};
		for (int[] spot : treeSpots) {
			int tx = spot[0], tz = spot[1];
			if (tx >= minX && tx < minX + 16 && tz >= minZ && tz < minZ + 16) {
				int ty = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, tx, tz);
				if (ty > 70 && level.getBlockState(new BlockPos(tx, ty - 1, tz)).is(Blocks.GRASS_BLOCK)) {
					placeSanctuaryTree(level, new BlockPos(tx, ty, tz));
				}
			}
		}

		// Gentle flowers & grass tufts
		for (int lx = 1; lx < 15; lx += 3) {
			for (int lz = 1; lz < 15; lz += 3) {
				int wx = minX + lx, wz = minZ + lz;
				double d = Math.hypot(wx, wz);
				if (d < 15.0 || d > 32.0) continue;
				int ty = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, wx, wz);
				BlockPos p = new BlockPos(wx, ty, wz);
				if (level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK) && level.getBlockState(p).isAir()) {
					int h = Math.floorMod(wx * 73 + wz * 137, 11);
					if (h == 0) level.setBlock(p, Blocks.CORNFLOWER.defaultBlockState(), 2);
					else if (h == 1) level.setBlock(p, Blocks.AZURE_BLUET.defaultBlockState(), 2);
					else if (h <= 4) level.setBlock(p, Blocks.SHORT_GRASS.defaultBlockState(), 2);
				}
			}
		}
	}

	private static void placeSanctuaryTree(WorldGenLevel level, BlockPos base) {
		int height = 6 + Math.floorMod(base.getX() * 17 + base.getZ() * 31, 4);
		for (int y = 0; y < height; y++) {
			level.setBlock(base.above(y), Blocks.SPRUCE_LOG.defaultBlockState(), 2);
		}
		for (int dy = height - 3; dy <= height + 1; dy++) {
			int r = (dy == height + 1) ? 1 : (dy == height ? 2 : 2);
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.abs(dx) == r && Math.abs(dz) == r && dy != height - 2) continue;
					BlockPos lp = base.offset(dx, dy, dz);
					if (level.getBlockState(lp).isAir()) {
						level.setBlock(lp, Blocks.AZALEA_LEAVES.defaultBlockState(), 2);
					}
				}
			}
		}
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
		// Relto is a permanent peaceful sanctuary — zero hostile spawns!
	}

	@Override
	public int getGenDepth() { return 384; }

	@Override
	public int getSeaLevel() { return 63; }

	@Override
	public int getMinY() { return -64; }

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState randomState) {
		NoiseColumn col = new NoiseColumn(level.getMinY(), level.getHeight());
		int top = topY(x, z);
		int bot = bottomY(x, z);
		if (top != Integer.MIN_VALUE && bot < top) {
			for (int y = Math.max(level.getMinY(), bot); y <= Math.min(level.getMaxY() - 1, top); y++) {
				col.setSolid(y - level.getMinY());
			}
		}
		return col;
	}

	@Override
	public int getFirstFreeHeight(int x, int z, Heightmap.Types types, LevelHeightAccessor level, RandomState randomState) {
		int top = topY(x, z);
		return top == Integer.MIN_VALUE ? level.getMinY() : top + 1;
	}

	@Override
	public int getFirstOccupiedHeight(int x, int z, Heightmap.Types types, LevelHeightAccessor level, RandomState randomState) {
		int top = topY(x, z);
		return top == Integer.MIN_VALUE ? level.getMinY() : top;
	}

	@Override
	public void addDebugScreenInfo(BiConsumer<String, String> info, RandomState randomState, BlockPos pos, SamplerContext ctx) {
		info.accept("Relto", "Sanctuary Floating Island");
	}
}
