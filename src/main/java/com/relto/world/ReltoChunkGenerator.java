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

import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/**
 * Generates the player's permanent, peaceful Relto floating island sanctuary centered at (0, 96, 0):
 * - Large, scenic floating island (radius ~58 blocks)
 * - Generous, completely flat central meadow (radius 28) ready for the player to build their own library & base
 * - Deep, mineral-heavy stone & deepslate belly packed with coal, copper, iron, lapis, redstone, gold, amethyst, emerald, and diamond veins
 * - Natural rolling perimeter hills, spring pond, and outer grove trees framing the build space
 */
public final class ReltoChunkGenerator extends ChunkGenerator {
	public static final int ISLAND_SURFACE_Y = 96;
	public static final MapCodec<ReltoChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
		instance.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource)
		).apply(instance, ReltoChunkGenerator::new)
	);

	private final SimplexNoise noise = new SimplexNoise(0x52454C544FL);
	private final SimplexNoise caveNoise = new SimplexNoise(0x19F4C3A7L);

	public ReltoChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	private double islandRadiusAtAngle(double x, double z) {
		double angle = Math.atan2(z, x);
		return 56.0
			+ noise.noise2(Math.cos(angle) * 1.4, Math.sin(angle) * 1.4) * 10.0
			+ noise.noise2(Math.cos(angle * 2.0) * 2.2, Math.sin(angle * 2.0) * 2.2) * 4.5;
	}

	private int topY(int x, int z) {
		double dist = Math.hypot(x, z);
		double maxR = islandRadiusAtAngle(x, z);
		if (dist > maxR) return Integer.MIN_VALUE;
		// Wide, completely flat buildable central meadow (radius 34 for residence + 4 corner gazebos!)
		if (dist <= 34.0) return ISLAND_SURFACE_Y;
		double t = (dist - 34.0) / Math.max(1.0, maxR - 34.0);
		double smoothT = t * t * (3.0 - 2.0 * t);
		// Gentle scenic rolling outer hills tapering toward cliff edge
		double hill = (noise.fbm2(x * 0.04, z * 0.04, 3) + 0.25) * 5.0 * Math.sin(t * Math.PI);
		double edgeDrop = smoothT * smoothT * 3.5;
		return (int) Math.round(ISLAND_SURFACE_Y + hill - edgeDrop);
	}

	private int bottomY(int x, int z) {
		double dist = Math.hypot(x, z);
		double maxR = islandRadiusAtAngle(x, z);
		if (dist > maxR) return Integer.MAX_VALUE;
		double t = dist / maxR;
		// Deep mineral-rich floating underside extending down ~42 blocks under the center!
		double depth = (1.0 - t * t) * 40.0 + noise.fbm2(x * 0.06 + 40, z * 0.06 - 40, 3) * 8.0;
		return (int) Math.round(ISLAND_SURFACE_Y - Math.max(5.0, depth));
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

		if (Math.abs(minX) > 112 || Math.abs(minZ) > 112) {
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
				if (top == Integer.MIN_VALUE) continue;

				int bot = Math.max(chunk.getMinY() + 8, bottomY(wx, wz));
				// Scenic spring pond tucked cleanly into the outer west ridge (-38, +14)
				double pondDist = Math.hypot(wx + 38, wz - 14);
				boolean inPond = pondDist < 7.0 && top >= ISLAND_SURFACE_Y - 1;

				for (int y = bot; y <= top; y++) {
					pos.set(wx, y, wz);
					// Carve a few accessible mineral grottoes deep inside the island belly (safely below y = 84)
					if (y >= bot + 5 && y <= ISLAND_SURFACE_Y - 11) {
						double cn = caveNoise.noise3(wx * 0.055, y * 0.07, wz * 0.055);
						if (cn > 0.50) continue;
					}

					if (inPond && y >= top - 2) {
						chunk.setBlockState(pos, y == top - 2 ? Blocks.SAND.defaultBlockState() : water);
					} else if (y == top) {
						chunk.setBlockState(pos, grass);
					} else if (y >= top - 3) {
						chunk.setBlockState(pos, dirt);
					} else if (y <= bot + 9) {
						chunk.setBlockState(pos, deepslate);
					} else if (y <= bot + 15) {
						chunk.setBlockState(pos, tuff);
					} else {
						chunk.setBlockState(pos, stone);
					}
				}
			}
		}

		// Pack the island's underground rock with rich, rewarding mineral veins!
		placeMineralVeins(chunk, cp);

		return CompletableFuture.completedFuture(chunk);
	}

	private void placeMineralVeins(ChunkAccess chunk, ChunkPos cp) {
		int minX = cp.getMinBlockX();
		int minZ = cp.getMinBlockZ();
		if (Math.abs(minX) > 80 || Math.abs(minZ) > 80) return;

		Random rand = new Random(0x52454C544FL ^ (cp.x() * 341873128712L + cp.z() * 132897987541L));
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		// 26 mineral veins per chunk across the island's stone/deepslate belly!
		for (int i = 0; i < 26; i++) {
			int ox = minX + rand.nextInt(16);
			int oz = minZ + rand.nextInt(16);
			int oy = 54 + rand.nextInt(38); // y = 54..91 (rich underground!)
			float roll = rand.nextFloat();
			BlockState ore;
			if (oy <= 68 && roll < 0.14f) ore = Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
			else if (oy <= 72 && roll < 0.24f) ore = Blocks.DEEPSLATE_EMERALD_ORE.defaultBlockState();
			else if (roll < 0.36f) ore = Blocks.AMETHYST_BLOCK.defaultBlockState();
			else if (roll < 0.50f) ore = Blocks.GOLD_ORE.defaultBlockState();
			else if (roll < 0.64f) ore = Blocks.LAPIS_ORE.defaultBlockState();
			else if (roll < 0.74f) ore = Blocks.REDSTONE_ORE.defaultBlockState();
			else if (roll < 0.86f) ore = Blocks.IRON_ORE.defaultBlockState();
			else if (roll < 0.94f) ore = Blocks.COPPER_ORE.defaultBlockState();
			else ore = Blocks.COAL_ORE.defaultBlockState();

			int size = 4 + rand.nextInt(5);
			for (int s = 0; s < size; s++) {
				int px = ox + rand.nextInt(3) - 1;
				int py = oy + rand.nextInt(3) - 1;
				int pz = oz + rand.nextInt(3) - 1;
				if (px < minX || px >= minX + 16 || pz < minZ || pz >= minZ + 16) continue;
				pos.set(px, py, pz);
				BlockState cur = chunk.getBlockState(pos);
				if (cur.is(Blocks.STONE) || cur.is(Blocks.TUFF) || cur.is(Blocks.DEEPSLATE)) {
					chunk.setBlockState(pos, ore);
				}
			}
		}
	}

	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
		ChunkPos cp = chunk.getPos();
		int minX = cp.getMinBlockX();
		int minZ = cp.getMinBlockZ();
		if (Math.abs(minX) > 80 || Math.abs(minZ) > 80) return;

		Random rand = new Random(0x52454C54L ^ (cp.x() * 71923L + cp.z() * 39187L));

		// Place tasteful trees ONLY on the outer scenic rim (distance 37..53), keeping the residence & 4 gazebos clear!
		for (int i = 0; i < 4; i++) {
			int tx = minX + 2 + rand.nextInt(12);
			int tz = minZ + 2 + rand.nextInt(12);
			double d = Math.hypot(tx, tz);
			if (d < 37.0 || d > 53.0) continue;
			int ty = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, tx, tz);
			BlockPos p = new BlockPos(tx, ty, tz);
			if (ty > 70 && level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) {
				placeSanctuaryTree(level, p, rand);
			}
		}

		// Subtle wildflowers & short blue grass on the outer hills (leaving central radius 35 clean!)
		for (int lx = 1; lx < 15; lx += 3) {
			for (int lz = 1; lz < 15; lz += 3) {
				int wx = minX + lx, wz = minZ + lz;
				double d = Math.hypot(wx, wz);
				if (d < 35.0 || d > 54.0) continue;
				int ty = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, wx, wz);
				BlockPos p = new BlockPos(wx, ty, wz);
				if (level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK) && level.getBlockState(p).isAir()) {
					int h = Math.floorMod(wx * 73 + wz * 137, 13);
					if (h == 0) level.setBlock(p, Blocks.CORNFLOWER.defaultBlockState(), 2);
					else if (h == 1) level.setBlock(p, Blocks.AZURE_BLUET.defaultBlockState(), 2);
					else if (h <= 4) level.setBlock(p, Blocks.SHORT_GRASS.defaultBlockState(), 2);
				}
			}
		}
	}

	private static void placeSanctuaryTree(WorldGenLevel level, BlockPos base, Random rand) {
		int height = 6 + rand.nextInt(4);
		boolean oak = rand.nextBoolean();
		BlockState log = oak ? Blocks.OAK_LOG.defaultBlockState() : Blocks.DARK_OAK_LOG.defaultBlockState();
		BlockState leaves = oak ? Blocks.OAK_LEAVES.defaultBlockState() : Blocks.DARK_OAK_LEAVES.defaultBlockState();
		for (int y = 0; y < height; y++) {
			level.setBlock(base.above(y), log, 2);
		}
		for (int dy = height - 3; dy <= height + 1; dy++) {
			int r = (dy == height + 1) ? 1 : 2;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.abs(dx) == r && Math.abs(dz) == r && dy != height - 2) continue;
					BlockPos lp = base.offset(dx, dy, dz);
					if (level.getBlockState(lp).isAir()) {
						level.setBlock(lp, leaves, 2);
					}
				}
			}
		}
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {}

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
