package com.relto.world;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import com.relto.age.AgeState;
import com.relto.registry.ReltoBlocks;
import com.relto.registry.ReltoItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;
import java.util.Random;

/**
 * Parametric, terrain-conforming procedural builder for:
 * - Relto Sanctuary Library Pavilion
 * - 4 Arrival Dais styles at (0, Y, 0) (including the signature cantilevered overhang pavilion!)
 * - 6 Cohesive Terraced Village Styles across 3 Development Tiers (with staircases, bridges & zero floating doors)
 * - Wild Ancient Ruins (overgrown arches, stepped monoliths, luminous domes, relic vaults)
 */
public final class AgeStructureGenerator {
	private AgeStructureGenerator() {}

	// =========================================================================
	// 1. RELTO FLOATING SANCTUARY PAVILION at (0, 96, 0)
	// =========================================================================

	public static void buildReltoPavilion(ServerLevel level) {
		int y0 = ReltoChunkGenerator.ISLAND_SURFACE_Y;
		BlockState stone = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		BlockState trim = Blocks.QUARTZ_BRICKS.defaultBlockState();
		BlockState pillar = Blocks.QUARTZ_PILLAR.defaultBlockState();
		BlockState slab = Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
		BlockState wood = Blocks.SPRUCE_PLANKS.defaultBlockState();
		BlockState glass = Blocks.STAINED_GLASS_PANE.lightBlue().defaultBlockState();
		BlockState lantern = Blocks.LANTERN.defaultBlockState();

		// Stepped stone courtyard around (0, y0, 0)
		for (int dx = -8; dx <= 8; dx++) {
			for (int dz = -8; dz <= 8; dz++) {
				for (int dy = 1; dy <= 10; dy++) {
					level.setBlock(new BlockPos(dx, y0 + dy, dz), Blocks.AIR.defaultBlockState(), 2);
				}
				boolean edge = Math.abs(dx) == 8 || Math.abs(dz) == 8;
				level.setBlock(new BlockPos(dx, y0, dz), edge ? trim : stone, 2);
				// Subtle grounding beneath rim
				if (level.getBlockState(new BlockPos(dx, y0 - 1, dz)).isAir()) {
					level.setBlock(new BlockPos(dx, y0 - 1, dz), Blocks.STONE.defaultBlockState(), 2);
				}
			}
		}

		// Cozy D'ni Library Gazebo on the north half (z = -7..-1)
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -7; dz <= -1; dz++) {
				level.setBlock(new BlockPos(dx, y0, dz), wood, 2);
				if (Math.abs(dx) == 5 || dz == -7) {
					boolean isPillar = (Math.abs(dx) == 5 && (dz == -7 || dz == -4 || dz == -1)) || (dz == -7 && Math.abs(dx) == 2);
					for (int dy = 1; dy <= 5; dy++) {
						if (isPillar) {
							level.setBlock(new BlockPos(dx, y0 + dy, dz), pillar, 2);
						} else if (dy == 1) {
							level.setBlock(new BlockPos(dx, y0 + dy, dz), trim, 2);
						} else if (dy <= 3) {
							level.setBlock(new BlockPos(dx, y0 + dy, dz), glass, 2);
						} else if (dy == 4) {
							level.setBlock(new BlockPos(dx, y0 + dy, dz), trim, 2);
						}
					}
				}
			}
		}

		// Dramatic cantilevered roof over the Relto Library Gazebo
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -9; dz <= 1; dz++) {
				level.setBlock(new BlockPos(dx, y0 + 6, dz), stone, 2);
				if (Math.abs(dx) <= 4 && dz >= -7 && dz <= -1) {
					level.setBlock(new BlockPos(dx, y0 + 7, dz), slab, 2);
				}
			}
		}

		// Warm hanging lanterns & bookshelf library wall
		level.setBlock(new BlockPos(-4, y0 + 5, -2), lantern, 2);
		level.setBlock(new BlockPos(4, y0 + 5, -2), lantern, 2);
		level.setBlock(new BlockPos(0, y0 + 5, -4), Blocks.SEA_LANTERN.defaultBlockState(), 2);
		for (int dx = -3; dx <= 3; dx++) {
			if (dx == 0) continue;
			level.setBlock(new BlockPos(dx, y0 + 1, -6), Blocks.BOOKSHELF.defaultBlockState(), 2);
			level.setBlock(new BlockPos(dx, y0 + 2, -6), Blocks.BOOKSHELF.defaultBlockState(), 2);
		}

		// Cozy Bed (blue, safe respawn on Relto!), Crafting Table, and Storage Chest
		BlockPos bedFoot = new BlockPos(-4, y0 + 1, -5);
		BlockPos bedHead = bedFoot.north();
		level.setBlock(bedFoot, Blocks.BED.blue().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT), 2);
		level.setBlock(bedHead, Blocks.BED.blue().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD), 2);
		level.setBlock(new BlockPos(4, y0 + 1, -5), Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(4, y0 + 1, -4), Blocks.CHEST.defaultBlockState(), 2);

		// Starter Bookstands: center pedestal holds the Overworld Return Book!
		BlockPos owStandPos = new BlockPos(0, y0 + 1, -4);
		level.setBlock(owStandPos, ReltoBlocks.BOOKSTAND.defaultBlockState()
			.setValue(ReltoBlocks.BookstandBlock.FACING, Direction.SOUTH)
			.setValue(ReltoBlocks.BookstandBlock.HAS_BOOK, true), 3);
		if (level.getBlockEntity(owStandPos) instanceof ReltoBlocks.BookstandBlockEntity be) {
			be.setBook(new ItemStack(ReltoItems.OVERWORLD_BOOK));
		}

		// Two empty Bookstands ready for your first written Ages!
		level.setBlock(new BlockPos(-2, y0 + 1, -2), ReltoBlocks.BOOKSTAND.defaultBlockState()
			.setValue(ReltoBlocks.BookstandBlock.FACING, Direction.SOUTH), 3);
		level.setBlock(new BlockPos(2, y0 + 1, -2), ReltoBlocks.BOOKSTAND.defaultBlockState()
			.setValue(ReltoBlocks.BookstandBlock.FACING, Direction.SOUTH), 3);
	}

	// =========================================================================
	// 2. ARRIVAL DAIS at (0, Y, 0) — 4 ARCHITECTURAL STYLES
	// =========================================================================

	public static int buildArrivalDais(ServerLevel level, AgeState state) {
		AgeConfig cfg = state.getConfig();
		AgePalette.BlockPalette pal = AgePalette.resolveBlocks(cfg);
		int baseY = computeSafeGroundY(level, 0, 0);
		DaisStyle style = cfg.resolvedDaisStyle();

		switch (style) {
			case CANTILEVERED -> buildCantileveredDais(level, baseY, pal, cfg.daisHasPools());
			case ZIGGURAT -> buildZigguratDais(level, baseY, pal);
			case COLONNADE -> buildColonnadeDais(level, baseY, pal);
			case CAVERN_SHRINE -> buildCavernShrineDais(level, baseY, pal, cfg);
		}
		return baseY + 3;
	}

	/**
	 * Signature monumental Arrival Dais inspired directly by the user's screenshots:
	 * stepped pyramid base, optional 4 corner reflecting pools, 4 cardinal staircases,
	 * 4 sturdy pillars, and an ultra-wide cantilevered flat overhang roof with stepped crown.
	 */
	private static void buildCantileveredDais(ServerLevel level, int y0, AgePalette.BlockPalette pal, boolean withPools) {
		BlockState main = pal.buildStone().defaultBlockState();
		BlockState polished = pal.buildPolished().defaultBlockState();
		BlockState pillar = pal.buildPillar().defaultBlockState();
		BlockState slab = pal.buildSlab().defaultBlockState();
		BlockState stair = pal.buildStair().defaultBlockState();
		BlockState fluid = pal.fluidBlock() == Blocks.AIR ? Blocks.WATER.defaultBlockState() : pal.fluidState();
		BlockState light = pal.lightBlock().defaultBlockState();

		// Clear air above dais + ensure solid plinth down into slope
		for (int dx = -12; dx <= 12; dx++) {
			for (int dz = -12; dz <= 12; dz++) {
				for (int dy = 1; dy <= 13; dy++) {
					level.setBlock(new BlockPos(dx, y0 + dy, dz), Blocks.AIR.defaultBlockState(), 2);
				}
				fillFoundationDown(level, dx, y0, dz, pal.primaryStoneState(), 14);
				level.setBlock(new BlockPos(dx, y0, dz), main, 2);
			}
		}

		// Optional 4 symmetrical corner reflecting pools with low stone borders (matching user's screenshots!)
		if (withPools) {
			int[][] signs = {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
			for (int[] s : signs) {
				for (int ix = 4; ix <= 10; ix++) {
					for (int iz = 4; iz <= 10; iz++) {
						int wx = s[0] * ix, wz = s[1] * iz;
						boolean border = (ix == 4 || ix == 10 || iz == 4 || iz == 10);
						if (border) {
							level.setBlock(new BlockPos(wx, y0 + 1, wz), slab, 2);
						} else {
							level.setBlock(new BlockPos(wx, y0, wz), fluid, 2);
							level.setBlock(new BlockPos(wx, y0 - 1, wz), polished, 2);
						}
					}
				}
			}
		}

		// 3-tier stepped pyramid base rising to arrival floor at y0 + 3
		for (int tier = 1; tier <= 3; tier++) {
			int r = 7 - tier; // 6, 5, 4
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					level.setBlock(new BlockPos(dx, y0 + tier, dz), (tier == 3 && (Math.abs(dx) <= 1 && Math.abs(dz) <= 1)) ? polished : main, 2);
				}
			}
		}

		// 4 cardinal staircases ascending smoothly from courtyard to arrival deck
		for (int step = 1; step <= 3; step++) {
			int dist = 7 - step;
			for (int w = -1; w <= 1; w++) {
				level.setBlock(new BlockPos(w, y0 + step, -dist), stair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
				level.setBlock(new BlockPos(w, y0 + step, dist), stair.setValue(StairBlock.FACING, Direction.NORTH), 2);
				level.setBlock(new BlockPos(-dist, y0 + step, w), stair.setValue(StairBlock.FACING, Direction.EAST), 2);
				level.setBlock(new BlockPos(dist, y0 + step, w), stair.setValue(StairBlock.FACING, Direction.WEST), 2);
			}
		}

		// 4 thick corner columns rising from top deck (y0+4 .. y0+8)
		int[][] corners = {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}};
		for (int[] c : corners) {
			for (int dy = 4; dy <= 8; dy++) {
				level.setBlock(new BlockPos(c[0], y0 + dy, c[1]), pillar, 2);
			}
		}

		// Dramatic wide cantilevered flat overhang roof (radius 9!) + recessed coffered ceiling + stepped crown!
		for (int dx = -9; dx <= 9; dx++) {
			for (int dz = -9; dz <= 9; dz++) {
				level.setBlock(new BlockPos(dx, y0 + 9, dz), main, 2);
				if (Math.abs(dx) <= 4 && Math.abs(dz) <= 4 && (Math.abs(dx) == 4 || Math.abs(dz) == 4)) {
					level.setBlock(new BlockPos(dx, y0 + 8, dz), polished, 2);
				}
				if (Math.abs(dx) <= 5 && Math.abs(dz) <= 5) {
					level.setBlock(new BlockPos(dx, y0 + 10, dz), polished, 2);
				}
				if (Math.abs(dx) <= 3 && Math.abs(dz) <= 3) {
					level.setBlock(new BlockPos(dx, y0 + 11, dz), slab, 2);
				}
			}
		}
		// Subtle recessed ceiling glow
		level.setBlock(new BlockPos(0, y0 + 9, 0), light, 2);
		level.setBlock(new BlockPos(0, y0 + 3, 0), polished, 2);
	}

	private static void buildZigguratDais(ServerLevel level, int y0, AgePalette.BlockPalette pal) {
		BlockState main = pal.buildStone().defaultBlockState();
		BlockState polished = pal.buildPolished().defaultBlockState();
		BlockState pillar = pal.buildPillar().defaultBlockState();
		BlockState stair = pal.buildStair().defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();

		for (int dx = -9; dx <= 9; dx++) {
			for (int dz = -9; dz <= 9; dz++) {
				for (int dy = 1; dy <= 14; dy++) level.setBlock(new BlockPos(dx, y0 + dy, dz), Blocks.AIR.defaultBlockState(), 2);
				fillFoundationDown(level, dx, y0, dz, pal.primaryStoneState(), 14);
				level.setBlock(new BlockPos(dx, y0, dz), main, 2);
			}
		}
		for (int tier = 1; tier <= 3; tier++) {
			int r = 8 - tier;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					level.setBlock(new BlockPos(dx, y0 + tier, dz), tier == 3 ? polished : main, 2);
				}
			}
			for (int w = -1; w <= 1; w++) {
				level.setBlock(new BlockPos(w, y0 + tier, -r), stair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
				level.setBlock(new BlockPos(w, y0 + tier, r), stair.setValue(StairBlock.FACING, Direction.NORTH), 2);
				level.setBlock(new BlockPos(-r, y0 + tier, w), stair.setValue(StairBlock.FACING, Direction.EAST), 2);
				level.setBlock(new BlockPos(r, y0 + tier, w), stair.setValue(StairBlock.FACING, Direction.WEST), 2);
			}
		}
		// Twin ceremonial obelisk pylons framing the sky!
		for (int sx : new int[]{-4, 4}) {
			for (int dy = 4; dy <= 11; dy++) {
				level.setBlock(new BlockPos(sx, y0 + dy, -4), pillar, 2);
				level.setBlock(new BlockPos(sx, y0 + dy, 4), pillar, 2);
			}
			level.setBlock(new BlockPos(sx, y0 + 12, -4), light, 2);
			level.setBlock(new BlockPos(sx, y0 + 12, 4), light, 2);
		}
	}

	private static void buildColonnadeDais(ServerLevel level, int y0, AgePalette.BlockPalette pal) {
		BlockState main = pal.buildStone().defaultBlockState();
		BlockState polished = pal.buildPolished().defaultBlockState();
		BlockState pillar = pal.buildPillar().defaultBlockState();
		BlockState slab = pal.buildSlab().defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();

		for (int dx = -8; dx <= 8; dx++) {
			for (int dz = -8; dz <= 8; dz++) {
				if (dx * dx + dz * dz > 68) continue;
				for (int dy = 1; dy <= 10; dy++) level.setBlock(new BlockPos(dx, y0 + dy, dz), Blocks.AIR.defaultBlockState(), 2);
				fillFoundationDown(level, dx, y0, dz, pal.primaryStoneState(), 14);
				level.setBlock(new BlockPos(dx, y0, dz), main, 2);
				if (dx * dx + dz * dz <= 42) level.setBlock(new BlockPos(dx, y0 + 1, dz), main, 2);
				if (dx * dx + dz * dz <= 28) level.setBlock(new BlockPos(dx, y0 + 2, dz), polished, 2);
				if (dx * dx + dz * dz <= 18) level.setBlock(new BlockPos(dx, y0 + 3, dz), polished, 2);
			}
		}
		// 8 ringed columns with luminous arch ring open to the stars
		int[][] ring = {{-4, -2}, {-4, 2}, {4, -2}, {4, 2}, {-2, -4}, {2, -4}, {-2, 4}, {2, 4}};
		for (int[] p : ring) {
			for (int dy = 3; dy <= 8; dy++) {
				level.setBlock(new BlockPos(p[0], y0 + dy, p[1]), pillar, 2);
			}
			level.setBlock(new BlockPos(p[0], y0 + 9, p[1]), light, 2);
		}
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				int d2 = dx * dx + dz * dz;
				if (d2 >= 16 && d2 <= 28) {
					level.setBlock(new BlockPos(dx, y0 + 8, dz), slab, 2);
				}
			}
		}
	}

	private static void buildCavernShrineDais(ServerLevel level, int y0, AgePalette.BlockPalette pal, AgeConfig cfg) {
		buildZigguratDais(level, y0, pal);
		// Carve a grand lantern-lit stone stairwell right next to the Dais (z = +10) descending straight into the Lush Oasis Cavern!
		List<AgeConfig.TribeInfo> tribes = cfg.resolveTribes();
		if (tribes.isEmpty()) return;
		AgeConfig.TribeInfo hub = tribes.get(0);
		int dxTotal = hub.centerX();
		int dzTotal = hub.centerZ();
		int steps = Math.max(24, y0 - 25);
		BlockState stairStone = pal.buildStone().defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();

		for (int i = 0; i <= steps; i++) {
			double t = (double) i / steps;
			int x = (int) Math.round(t * dxTotal * 0.72);
			int z = (int) Math.round(10 + t * (dzTotal - 10) * 0.72);
			int y = y0 - i;
			for (int ox = -2; ox <= 2; ox++) {
				for (int oz = -2; oz <= 2; oz++) {
					level.setBlock(new BlockPos(x + ox, y, z + oz), stairStone, 2);
					for (int cy = 1; cy <= 4; cy++) {
						level.setBlock(new BlockPos(x + ox, y + cy, z + oz), Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
			if (i % 5 == 0) {
				level.setBlock(new BlockPos(x + 2, y + 2, z), light, 2);
			}
		}
	}

	// =========================================================================
	// 3. COHESIVE TERRACED SETTLEMENTS & WILD ANCIENT RUINS
	// =========================================================================

	public static void buildSettlementsAndRuins(ServerLevel level, AgeState state) {
		AgeConfig cfg = state.getConfig();
		AgePalette.BlockPalette pal = AgePalette.resolveBlocks(cfg);
		List<AgeConfig.TribeInfo> tribes = cfg.resolveTribes();
		VillageStyle style = cfg.resolvedVillageStyle();

		for (AgeConfig.TribeInfo tribe : tribes) {
			if (tribe.underground()) {
				buildTerracedSettlement(level, tribe.centerX(), 25, tribe.centerZ(), cfg, pal, tribe, VillageStyle.UNDERGROUND_CAVERN);
			} else if (tribe.treetop() || style == VillageStyle.TREE_FORT) {
				int groundY = computeSafeGroundY(level, tribe.centerX(), tribe.centerZ());
				buildTreeFortSettlement(level, tribe.centerX(), groundY, tribe.centerZ(), cfg, pal, tribe);
			} else {
				int groundY = computeSafeGroundY(level, tribe.centerX(), tribe.centerZ());
				buildTerracedSettlement(level, tribe.centerX(), groundY, tribe.centerZ(), cfg, pal, tribe, style);
			}
		}

		// Scatter 4 biome-appropriate Ancient Ruins around the planet!
		Random r = new Random(cfg.seed() ^ 0x4A91F2E3L);
		boolean allowObservatoryDome = (cfg.primaryBiome() == PrimaryBiome.LUMINOUS_GLADE
			|| cfg.primaryBiome() == PrimaryBiome.VIOLET_CANOPY
			|| cfg.worldStyle() == WorldStyle.END
			|| cfg.landscapeDrift() >= 55);

		for (int i = 0; i < 4; i++) {
			double angle = (i * Math.PI * 0.5) + r.nextDouble() * 0.5;
			int dist = 54 + r.nextInt(72);
			int rx = (int) Math.round(Math.cos(angle) * dist);
			int rz = (int) Math.round(Math.sin(angle) * dist);
			int ry = computeSafeGroundY(level, rx, rz);
			if (ry > AgeChunkGenerator.SEA_LEVEL) {
				switch (i % 4) {
					case 0 -> buildOvergrownArchRuin(level, new BlockPos(rx, ry, rz), pal, r);
					case 1 -> buildSteppedMonolithRuin(level, new BlockPos(rx, ry, rz), pal, cfg, r);
					case 2 -> {
						if (allowObservatoryDome) {
							buildObservatoryDomeRuin(level, new BlockPos(rx, ry, rz), pal, cfg, r);
						} else {
							buildWeatheredWatchtowerRuin(level, new BlockPos(rx, ry, rz), pal, cfg, r);
						}
					}
					case 3 -> buildRelicVaultRuin(level, new BlockPos(rx, ry, rz), pal, cfg, r);
				}
			}
		}
	}

	/**
	 * Terraced Ground / Cliff-Cut / Medieval / Classic / Primitive / Underground Cavern Settlement Planner:
	 * Guarantees flat Shrine Plaza, level paved avenues with real staircases connecting height breaks,
	 * bridges across dips, and every building doorway locked to street elevation!
	 */
	private static void buildTerracedSettlement(
		ServerLevel level, int cx, int cy, int cz,
		AgeConfig cfg, AgePalette.BlockPalette pal, AgeConfig.TribeInfo tribe, VillageStyle style
	) {
		BlockState road = pal.buildStone().defaultBlockState();
		BlockState curb = pal.buildSlab().defaultBlockState();
		BlockState stair = pal.buildStair().defaultBlockState();
		BlockState wall = pal.buildWall().defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();
		BlockState banner = getFactionBanner(tribe.emblem());

		// 1. Flat Central Offering Shrine Plaza (radius 6 at exact height cy)
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				for (int dy = 1; dy <= 8; dy++) level.setBlock(new BlockPos(cx + dx, cy + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				fillFoundationDown(level, cx + dx, cy, cz + dz, pal.primaryStoneState(), 12);
				boolean rim = Math.abs(dx) == 6 || Math.abs(dz) == 6;
				level.setBlock(new BlockPos(cx + dx, cy, cz + dz), rim ? pal.buildPolished().defaultBlockState() : road, 2);
			}
		}

		// Central Offering Shrine + Faction Banners
		BlockPos shrinePos = new BlockPos(cx, cy + 1, cz);
		level.setBlock(shrinePos, ReltoBlocks.OFFERING_SHRINE.defaultBlockState(), 3);
		if (level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity be) {
			be.configureTribe(tribe.tribeId(), tribe.name());
		}
		for (int[] b : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
			level.setBlock(new BlockPos(cx + b[0], cy + 1, cz + b[1]), pal.buildPillar().defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx + b[0], cy + 2, cz + b[1]), light, 2);
			level.setBlock(new BlockPos(cx + b[0], cy + 3, cz + b[1]), banner, 2);
		}

		// 2. Planned Cardinal Terraced Streets + Buildings directly attached to street height!
		int streetLen = switch (cfg.developmentTier()) {
			case TRIBAL -> 14;
			case TOWN -> 22;
			case INDUSTRIAL_CITY -> 28;
		};

		Direction[] dirs = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
		Block[] villagerWorkstations = {
			Blocks.LECTERN, Blocks.BLAST_FURNACE, Blocks.SMITHING_TABLE, Blocks.COMPOSTER, Blocks.LOOM, Blocks.CARTOGRAPHY_TABLE
		};
		int buildingIndex = 0;

		for (Direction dir : dirs) {
			int curY = cy;
			for (int step = 7; step <= streetLen; step++) {
				int sx = cx + dir.getStepX() * step;
				int sz = cz + dir.getStepZ() * step;

				// Check natural slope every 6 blocks to create deliberate, level architectural terraces with stairs!
				int nextY = curY;
				if (style != VillageStyle.UNDERGROUND_CAVERN && step % 6 == 0) {
					int ground = computeSafeGroundY(level, sx, sz);
					if (ground > curY + 1) nextY = curY + 1;
					else if (ground < curY - 1 && curY > AgeChunkGenerator.SEA_LEVEL + 2) nextY = curY - 1;
				}

				Direction perp = dir.getClockWise();
				for (int w = -1; w <= 1; w++) {
					int rx = sx + perp.getStepX() * w;
					int rz = sz + perp.getStepZ() * w;
					for (int dy = 1; dy <= 7; dy++) {
						level.setBlock(new BlockPos(rx, nextY + dy, rz), Blocks.AIR.defaultBlockState(), 2);
					}
					fillFoundationDown(level, rx, nextY, rz, pal.primaryStoneState(), 14);
					if (nextY > curY) {
						level.setBlock(new BlockPos(rx, nextY, rz), stair.setValue(StairBlock.FACING, dir), 2);
					} else if (nextY < curY) {
						level.setBlock(new BlockPos(rx, curY, rz), stair.setValue(StairBlock.FACING, dir.getOpposite()), 2);
					} else {
						level.setBlock(new BlockPos(rx, nextY, rz), road, 2);
					}
				}
				// Street curbs & periodic lantern posts
				for (int side : new int[]{-2, 2}) {
					int lx = sx + perp.getStepX() * side;
					int lz = sz + perp.getStepZ() * side;
					fillFoundationDown(level, lx, nextY, lz, pal.primaryStoneState(), 12);
					level.setBlock(new BlockPos(lx, nextY, lz), pal.buildPolished().defaultBlockState(), 2);
					if (step % 6 == 3) {
						level.setBlock(new BlockPos(lx, nextY + 1, lz), wall, 2);
						level.setBlock(new BlockPos(lx, nextY + 2, lz), wall, 2);
						level.setBlock(new BlockPos(lx, nextY + 3, lz), light, 2);
					} else {
						level.setBlock(new BlockPos(lx, nextY + 1, lz), curb, 2);
					}
				}
				curY = nextY;

				// Attach buildings right alongside flat street terraces with doors locked to curY!
				if (step == 11 || step == 20 || (cfg.developmentTier() == DevelopmentTier.INDUSTRIAL_CITY && step == 26)) {
					for (int side : new int[]{-1, 1}) {
						int bx = sx + perp.getStepX() * (side * 6);
						int bz = sz + perp.getStepZ() * (side * 6);
						Direction doorFacing = (side == 1) ? perp.getOpposite() : perp;
						Block workstation = (cfg.indigenousType() == IndigenousType.VILLAGERS)
							? villagerWorkstations[buildingIndex % villagerWorkstations.length]
							: Blocks.AIR;
						boolean isFoundry = (cfg.developmentTier() == DevelopmentTier.INDUSTRIAL_CITY && buildingIndex % 3 == 0);

						// Connect street directly to building's stepped landing pad!
						for (int link = 2; link <= 3; link++) {
							int px = sx + perp.getStepX() * (side * link);
							int pz = sz + perp.getStepZ() * (side * link);
							fillFoundationDown(level, px, curY, pz, pal.primaryStoneState(), 10);
							level.setBlock(new BlockPos(px, curY, pz), road, 2);
							level.setBlock(new BlockPos(px, curY + 1, pz), Blocks.AIR.defaultBlockState(), 2);
							level.setBlock(new BlockPos(px, curY + 2, pz), Blocks.AIR.defaultBlockState(), 2);
						}

						buildSettlementBuilding(level, bx, curY, bz, doorFacing, pal, style, cfg.developmentTier(), workstation, banner, isFoundry);
						buildingIndex++;
					}
				}
			}
		}
	}

	private static void buildSettlementBuilding(
		ServerLevel level, int cx, int y0, int cz, Direction doorFacing,
		AgePalette.BlockPalette pal, VillageStyle style, DevelopmentTier tier,
		Block workstation, BlockState banner, boolean isFoundry
	) {
		int halfW = (tier == DevelopmentTier.TRIBAL) ? 2 : 3;
		int height = switch (tier) {
			case TRIBAL -> 4;
			case TOWN -> 5;
			case INDUSTRIAL_CITY -> isFoundry ? 8 : 6;
		};

		BlockState wallMat = switch (style) {
			case PRIMITIVE_SHANTY -> pal.plankBlock().defaultBlockState();
			case CLASSIC_VILLAGE -> pal.plankBlock().defaultBlockState();
			case MEDIEVAL_STONE, MOUNTAIN_CUT, UNDERGROUND_CAVERN -> pal.buildStone().defaultBlockState();
			default -> pal.buildStone().defaultBlockState();
		};
		BlockState cornerMat = (style == VillageStyle.CLASSIC_VILLAGE || style == VillageStyle.PRIMITIVE_SHANTY)
			? pal.logBlock().defaultBlockState()
			: pal.buildPillar().defaultBlockState();
		BlockState roofMat = (style == VillageStyle.MEDIEVAL_STONE || style == VillageStyle.MOUNTAIN_CUT)
			? pal.buildPolished().defaultBlockState()
			: pal.buildSlab().defaultBlockState();
		BlockState floorMat = pal.plankBlock().defaultBlockState();

		for (int dx = -halfW; dx <= halfW; dx++) {
			for (int dz = -halfW; dz <= halfW; dz++) {
				// Deep retaining foundation plinth into hillside
				fillFoundationDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 14);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), floorMat, 2);

				boolean isEdgeX = Math.abs(dx) == halfW;
				boolean isEdgeZ = Math.abs(dz) == halfW;
				boolean isCorner = isEdgeX && isEdgeZ;

				for (int dy = 1; dy <= height + 2; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy > height) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
						continue;
					}
					if (dy == height) {
						level.setBlock(p, roofMat, 2);
						if (style == VillageStyle.MEDIEVAL_STONE && (isEdgeX || isEdgeZ) && ((dx + dz) & 1) == 0) {
							level.setBlock(p.above(), pal.buildStone().defaultBlockState(), 2); // Battlements!
						}
					} else if (isCorner) {
						level.setBlock(p, cornerMat, 2);
					} else if (isEdgeX || isEdgeZ) {
						boolean isWindow = (dy == 2 && (dx == 0 || dz == 0));
						level.setBlock(p, isWindow ? pal.glassBlock().defaultBlockState() : wallMat, 2);
					} else {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}

		// Clean doorway facing the adjacent street at exact height y0 + 1!
		int doorX = cx + doorFacing.getStepX() * halfW;
		int doorZ = cz + doorFacing.getStepZ() * halfW;
		level.setBlock(new BlockPos(doorX, y0 + 1, doorZ), Blocks.AIR.defaultBlockState(), 2);
		level.setBlock(new BlockPos(doorX, y0 + 2, doorZ), Blocks.AIR.defaultBlockState(), 2);
		level.setBlock(new BlockPos(doorX, y0 + 3, doorZ), banner, 2);

		// Interior lighting + bed + profession workstation (keeps full vanilla Villager classes!)
		level.setBlock(new BlockPos(cx, y0 + height - 1, cz), pal.lightBlock().defaultBlockState(), 2);
		if (workstation != Blocks.AIR) {
			level.setBlock(new BlockPos(cx - doorFacing.getStepX(), y0 + 1, cz - doorFacing.getStepZ()), workstation.defaultBlockState(), 2);
		}
		if (isFoundry) {
			// Industrial smelter chimney + glowing magma core!
			level.setBlock(new BlockPos(cx, y0 + 1, cz), Blocks.BLAST_FURNACE.defaultBlockState(), 2);
			for (int cy = height; cy <= height + 4; cy++) {
				level.setBlock(new BlockPos(cx, y0 + cy, cz), pal.buildPillar().defaultBlockState(), 2);
			}
			level.setBlock(new BlockPos(cx, y0 + height + 5, cz), Blocks.CAMPFIRE.defaultBlockState(), 2);
		}
	}

	/**
	 * Channelwood-style Tree-Fort Canopy Settlement:
	 * Giant anchor trees around a central Great Tree Shrine, railed lantern sky-bridges,
	 * stepped staircases between canopy heights, and a wrap-around spiral trunk staircase to the ground!
	 */
	private static void buildTreeFortSettlement(
		ServerLevel level, int cx, int groundY, int cz,
		AgeConfig cfg, AgePalette.BlockPalette pal, AgeConfig.TribeInfo tribe
	) {
		int canopyY = Math.max(groundY + 11, AgeChunkGenerator.SEA_LEVEL + 12);
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState leaves = pal.leavesBlock().defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();
		BlockState banner = getFactionBanner(tribe.emblem());

		// 1. Central Great Anchor Tree (3x3 trunk from groundY-2 up to canopyY+8)
		for (int y = groundY - 3; y <= canopyY + 7; y++) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					level.setBlock(new BlockPos(cx + dx, y, cz + dz), log, 2);
				}
			}
		}
		// Spiral staircase wrapping cleanly around the Great Tree trunk from ground up to canopy deck!
		int stairH = canopyY - groundY;
		for (int i = 0; i <= stairH; i++) {
			int side = i % 4;
			int sx = cx + (side == 0 ? 2 : (side == 2 ? -2 : 0));
			int sz = cz + (side == 1 ? 2 : (side == 3 ? -2 : 0));
			level.setBlock(new BlockPos(sx, groundY + i, sz), plank, 2);
			level.setBlock(new BlockPos(sx + (side == 0 ? 1 : (side == 2 ? -1 : 0)), groundY + i, sz + (side == 1 ? 1 : (side == 3 ? -1 : 0))), plank, 2);
			for (int clear = 1; clear <= 3; clear++) {
				level.setBlock(new BlockPos(sx, groundY + i + clear, sz), Blocks.AIR.defaultBlockState(), 2);
			}
		}

		// Central Treetop Shrine Deck (radius 5)
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				if (dx * dx + dz * dz > 28) continue;
				level.setBlock(new BlockPos(cx + dx, canopyY, cz + dz), plank, 2);
				for (int dy = 1; dy <= 5; dy++) {
					if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) continue;
					level.setBlock(new BlockPos(cx + dx, canopyY + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
				if (dx * dx + dz * dz >= 20) {
					level.setBlock(new BlockPos(cx + dx, canopyY + 1, cz + dz), fence, 2);
				}
			}
		}
		// Place Offering Shrine & banners on central treetop deck
		BlockPos shrinePos = new BlockPos(cx + 3, canopyY + 1, cz);
		level.setBlock(shrinePos, ReltoBlocks.OFFERING_SHRINE.defaultBlockState(), 3);
		if (level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity be) {
			be.configureTribe(tribe.tribeId(), tribe.name());
		}
		level.setBlock(new BlockPos(cx + 3, canopyY + 2, cz + 2), banner, 2);
		level.setBlock(new BlockPos(cx + 3, canopyY + 3, cz - 2), light, 2);

		// 2. 4 Surrounding Canopy Treehouses linked by fenced lantern sky-bridges!
		int[][] offsets = {{14, 0}, {-14, 0}, {0, 14}, {0, -14}};
		Block[] stations = {Blocks.LECTERN, Blocks.FLETCHING_TABLE, Blocks.LOOM, Blocks.CARTOGRAPHY_TABLE};
		for (int i = 0; i < offsets.length; i++) {
			int tx = cx + offsets[i][0];
			int tz = cz + offsets[i][1];
			int ty = canopyY + (i % 2 == 0 ? 0 : 2); // Deliberate multi-tier canopy heights!

			// Anchor 2x2 tree trunk down to earth
			for (int y = groundY - 4; y <= ty + 6; y++) {
				for (int dx = 0; dx <= 1; dx++) {
					for (int dz = 0; dz <= 1; dz++) {
						level.setBlock(new BlockPos(tx + dx, y, tz + dz), log, 2);
					}
				}
			}
			// Canopy foliage crown above treehouse
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					if (dx * dx + dz * dz <= 18) {
						level.setBlock(new BlockPos(tx + dx, ty + 6, tz + dz), leaves, 2);
					}
				}
			}
			// Treehouse platform & hut
			Direction towardCenter = (offsets[i][0] > 0) ? Direction.WEST : (offsets[i][0] < 0 ? Direction.EAST : (offsets[i][1] > 0 ? Direction.NORTH : Direction.SOUTH));
			Block ws = (cfg.indigenousType() == IndigenousType.VILLAGERS) ? stations[i] : Blocks.AIR;
			buildSettlementBuilding(level, tx, ty, tz, towardCenter, pal, VillageStyle.CLASSIC_VILLAGE, DevelopmentTier.TOWN, ws, banner, false);

			// Fenced lantern sky-bridge connecting central shrine deck to this treehouse!
			int steps = 14;
			for (int s = 4; s <= steps - 3; s++) {
				double t = (double) (s - 4) / (steps - 7);
				int bx = cx + (int) Math.round(offsets[i][0] * (s / (double) steps));
				int bz = cz + (int) Math.round(offsets[i][1] * (s / (double) steps));
				int by = canopyY + (int) Math.round(t * (ty - canopyY));
				boolean alongX = offsets[i][0] != 0;
				for (int w = -1; w <= 1; w++) {
					int rx = bx + (alongX ? 0 : w);
					int rz = bz + (alongX ? w : 0);
					level.setBlock(new BlockPos(rx, by, rz), plank, 2);
					level.setBlock(new BlockPos(rx, by + 1, rz), Math.abs(w) == 1 ? fence : Blocks.AIR.defaultBlockState(), 2);
					level.setBlock(new BlockPos(rx, by + 2, rz), Blocks.AIR.defaultBlockState(), 2);
				}
				if (s == 9) {
					level.setBlock(new BlockPos(bx + (alongX ? 0 : 1), by + 2, bz + (alongX ? 1 : 0)), light, 2);
				}
			}
		}
	}

	// =========================================================================
	// 4. WILD ANCIENT RUINS
	// =========================================================================

	private static void buildOvergrownArchRuin(ServerLevel level, BlockPos base, AgePalette.BlockPalette pal, Random r) {
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				fillFoundationDown(level, base.getX() + dx, base.getY(), base.getZ() + dz, pal.primaryStoneState(), 10);
				level.setBlock(base.offset(dx, 0, dz), stone, 2);
				for (int dy = 1; dy <= 10; dy++) level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		for (int h = 1; h <= 9; h++) {
			if (r.nextInt(8) != 0) level.setBlock(base.offset(-4, h, 0), stone, 2);
			if (r.nextInt(8) != 0) level.setBlock(base.offset(4, h, 0), stone, 2);
		}
		for (int x = -4; x <= 4; x++) {
			int y = 9 + (4 - Math.abs(x)) / 2;
			if (r.nextInt(7) != 0) level.setBlock(base.offset(x, y, 0), r.nextInt(3) == 0 ? moss : stone, 2);
		}
	}

	private static void buildSteppedMonolithRuin(ServerLevel level, BlockPos base, AgePalette.BlockPalette pal, AgeConfig cfg, Random r) {
		// Stepped stone pyramid temple with flat foundation & glowing relic altar inside
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState polished = pal.buildPolished().defaultBlockState();
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				fillFoundationDown(level, base.getX() + dx, base.getY(), base.getZ() + dz, pal.primaryStoneState(), 12);
			}
		}
		for (int tier = 0; tier <= 6; tier++) {
			int rad = 7 - tier;
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					boolean shell = Math.abs(dx) == rad || Math.abs(dz) == rad || tier == 0 || tier == 6;
					if (shell) {
						level.setBlock(base.offset(dx, tier, dz), tier == 6 ? polished : stone, 2);
					} else {
						level.setBlock(base.offset(dx, tier, dz), Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		// Portal doorway facing south
		for (int dy = 1; dy <= 3; dy++) {
			level.setBlock(base.offset(0, dy, 7), Blocks.AIR.defaultBlockState(), 2);
			level.setBlock(base.offset(0, dy, 6), Blocks.AIR.defaultBlockState(), 2);
		}
		level.setBlock(base.offset(0, 1, 0), pal.lightBlock().defaultBlockState(), 2);
		placeRuinLootChest(level, base.offset(0, 1, -2), cfg, r);
	}

	private static void buildWeatheredWatchtowerRuin(ServerLevel level, BlockPos base, AgePalette.BlockPalette pal, AgeConfig cfg, Random r) {
		// Grounded weathered stone watchtower for Overworld / Forest / Highland / Mars / Glacial worlds
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState polished = pal.buildPolished().defaultBlockState();
		BlockState pillar = pal.buildPillar().defaultBlockState();
		int towerH = 10 + r.nextInt(4);

		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				fillFoundationDown(level, base.getX() + dx, base.getY(), base.getZ() + dz, pal.primaryStoneState(), 12);
				level.setBlock(base.offset(dx, 0, dz), polished, 2);
				boolean wall = Math.abs(dx) == 3 || Math.abs(dz) == 3;
				boolean corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
				for (int dy = 1; dy <= towerH + 1; dy++) {
					if (!wall) {
						level.setBlock(base.offset(dx, dy, dz), (dy == 5) ? pal.plankBlock().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
					} else if (dy == towerH + 1) {
						if (corner || ((dx + dz) & 1) == 0) level.setBlock(base.offset(dx, dy, dz), stone, 2);
					} else if (dy == 1 || dy == 2) {
						if (dx == 0 && dz == 3) level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
						else level.setBlock(base.offset(dx, dy, dz), corner ? pillar : stone, 2);
					} else if (r.nextInt(14) != 0 || dy < towerH - 2) {
						level.setBlock(base.offset(dx, dy, dz), corner ? pillar : stone, 2);
					} else {
						level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		level.setBlock(base.offset(0, towerH, 0), pal.lightBlock().defaultBlockState(), 2);
		placeRuinLootChest(level, base.offset(0, 1, -1), cfg, r);
	}

	private static void buildObservatoryDomeRuin(ServerLevel level, BlockPos base, AgePalette.BlockPalette pal, AgeConfig cfg, Random r) {
		// Alien Star Observatory Dome (only on Luminous Glade, Violet Canopy, End, or High-Drift Ages!)
		// Built on a flat circular foundation plinth with a glowing central Orrery pillar & Observatory Loot Chest
		BlockState stone = pal.buildPolished().defaultBlockState();
		BlockState glass = pal.glassBlock().defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();
		int rad = 5;

		for (int dx = -rad; dx <= rad; dx++) {
			for (int dz = -rad; dz <= rad; dz++) {
				if (dx * dx + dz * dz > rad * rad + 2) continue;
				fillFoundationDown(level, base.getX() + dx, base.getY(), base.getZ() + dz, pal.primaryStoneState(), 12);
				level.setBlock(base.offset(dx, 0, dz), stone, 2);
				for (int dy = 1; dy <= rad + 1; dy++) {
					level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		for (int dx = -rad; dx <= rad; dx++) {
			for (int dy = 1; dy <= rad; dy++) {
				for (int dz = -rad; dz <= rad; dz++) {
					double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
					if (d >= rad - 0.55 && d <= rad + 0.45) {
						if (dy <= 2 && Math.abs(dx) <= 1 && dz > 0) continue; // Wide clean entrance archway
						boolean rib = (dx == 0 || dz == 0 || dy == 1);
						level.setBlock(base.offset(dx, dy, dz), rib ? stone : glass, 2);
					}
				}
			}
		}
		// Central glowing Star Orrery pedestal + treasure chest!
		level.setBlock(base.offset(0, 1, 0), pal.buildPillar().defaultBlockState(), 2);
		level.setBlock(base.offset(0, 2, 0), light, 2);
		placeRuinLootChest(level, base.offset(0, 1, -2), cfg, r);
	}

	private static void buildRelicVaultRuin(ServerLevel level, BlockPos base, AgePalette.BlockPalette pal, AgeConfig cfg, Random r) {
		BlockState stone = pal.buildStone().defaultBlockState();
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				fillFoundationDown(level, base.getX() + dx, base.getY(), base.getZ() + dz, pal.primaryStoneState(), 10);
				level.setBlock(base.offset(dx, 0, dz), stone, 2);
				for (int dy = 1; dy <= 5; dy++) level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
				if (Math.abs(dx) == 3 || Math.abs(dz) == 3) {
					int h = 2 + r.nextInt(3);
					for (int dy = 1; dy <= h; dy++) level.setBlock(base.offset(dx, dy, dz), stone, 2);
				}
			}
		}
		placeRuinLootChest(level, base.above(), cfg, r);
	}

	private static void placeRuinLootChest(ServerLevel level, BlockPos chestPos, AgeConfig cfg, Random r) {
		level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
			chest.setItem(0, new ItemStack(Items.LAPIS_LAZULI, 4 + r.nextInt(6)));
			chest.setItem(1, new ItemStack(Items.GOLD_INGOT, 2 + r.nextInt(4)));
			chest.setItem(2, new ItemStack(ReltoItems.BLANK_LINKING_BOOK, 1));
			if (cfg.resourceAbundance() >= 55) {
				chest.setItem(3, new ItemStack(Items.AMETHYST_SHARD, 3 + r.nextInt(5)));
				chest.setItem(4, new ItemStack(Items.DIAMOND, 1 + r.nextInt(2)));
			}
		}
	}

	// =========================================================================
	// HELPERS
	// =========================================================================

	public static int computeSafeGroundY(ServerLevel level, int x, int z) {
		if (level.getChunkSource().getGenerator() instanceof AgeChunkGenerator gen) {
			return Math.max(AgeChunkGenerator.SEA_LEVEL + 2, gen.computeSurfaceY(x, z));
		}
		int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		return Math.max(AgeChunkGenerator.SEA_LEVEL + 2, h);
	}

	private static void fillFoundationDown(ServerLevel level, int x, int topY, int z, BlockState fill, int maxDepth) {
		for (int dy = 1; dy <= maxDepth; dy++) {
			BlockPos p = new BlockPos(x, topY - dy, z);
			BlockState cur = level.getBlockState(p);
			if (cur.isSolidRender() && !cur.is(Blocks.WATER) && !cur.is(Blocks.LAVA)) break;
			level.setBlock(p, fill, 2);
		}
	}

	public static BlockState getFactionBanner(TribeEmblem emblem) {
		return Blocks.BANNER.pick(emblem.dyeColor).defaultBlockState();
	}
}
