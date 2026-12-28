package com.relto.world;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import com.relto.registry.BookDataHelper;
import com.relto.registry.ReltoBlocks;
import com.relto.registry.ReltoItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;

import java.util.List;
import java.util.Random;

/**
 * Purpose-Engineered Architectural Master-Plan & Myst Set-Piece Generator (Relto v1.0.11):
 * 1. WALLED_COMPOUND — Crisp fortified master-planned village (5-block pillar + stone + fence-slit walls,
 *    4 cardinal arched gateways, continuous stone cross-avenues, 2-story Town Hall, Blacksmith strip,
 *    plank-framed irrigated crop fields, animal pen, interior tree orchard & timber-framed cottages).
 * 2. SEA_CITADEL — Mechanical-Age monumental octagonal copper-and-stone Sea Fortress encircled by a
 *    raised circular ring-track over deep ocean, railed arrival causeway & 2 satellite pier outposts.
 * 3. CANYON_SANCTUARY — Tomahna-style turquoise canyon river promenade, arched stone river bridge,
 *    East mid-cliff covered pavilions, West upper cliffside glass-ribbed domed Observatory & direct stairs.
 * 4. CHANNELWOOD_BOG — Misty flooded bog with 12 colossal flared-root swamp trees, low stilted boardwalks
 *    with water-pipe rails & T-junction decks, silhouetted Windmill Tower & spiral-stair canopy cabins.
 * 5. Secret Far Island Shrines & Dormant Calibration Shrines (storyline-ready spawn-radius POIs).
 */
public final class MystSetPieceGenerator {
	private MystSetPieceGenerator() {}

	// =========================================================================
	// 1. WALLED MASTER-PLAN COMPOUND (Standardized Fortified Village!)
	// =========================================================================

	public static void buildWalledMasterPlanVillage(
		ServerLevel level, int cx, int y0, int cz,
		AgeConfig cfg, AgePalette.BlockPalette pal, AgeConfig.TribeInfo tribe,
		StructureNodeGraph.WorldLayout layout, Random rand
	) {
		boolean floating = (cfg.terrainRelief() == TerrainRelief.FLOATING_ISLES || cfg.worldStyle() == WorldStyle.END);
		boolean ruined = cfg.isRuinedCivilization();
		int half = floating ? 22 : switch (cfg.developmentTier()) {
			case TRIBAL -> 24;          // 49x49 compound
			case TOWN -> 30;            // 61x61 compound with catwalk & corner turrets
			case INDUSTRIAL_CITY -> 35; // 71x71 grand walled citadel
		};
		boolean hasCatwalk = !floating && cfg.developmentTier() != DevelopmentTier.TRIBAL;

		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState polished = pal.buildPolished().defaultBlockState();
		BlockState slab = pal.buildSlab().defaultBlockState();
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState woodSlab = pal.buildSlab().defaultBlockState();
		BlockState woodStair = pal.woodStairBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();
		BlockState yard = resolveNaturalGround(cfg, pal);

		// 1. Level entire compound pad & natural outer 3-block apron (zero abrupt cliffs!)
		for (int dx = -half - 3; dx <= half + 3; dx++) {
			for (int dz = -half - 3; dz <= half + 3; dz++) {
				int wx = cx + dx;
				int wz = cz + dz;
				boolean inside = Math.abs(dx) <= half && Math.abs(dz) <= half;
				if (inside) {
					if (floating) {
						int edge = Math.min(half - Math.abs(dx), half - Math.abs(dz));
						int depth = Math.min(8, 2 + edge / 2);
						for (int dy = 1; dy <= depth; dy++) {
							level.setBlock(new BlockPos(wx, y0 - dy, wz), dy == depth ? pal.deepStoneState() : pal.primaryStoneState(), 2);
						}
					} else {
						AgeStructureGenerator.fillFoundationDown(level, wx, y0, wz, pal.primaryStoneState(), 14);
					}
					level.setBlock(new BlockPos(wx, y0, wz), yard, 2);
					for (int dy = 1; dy <= 22; dy++) {
						level.setBlock(new BlockPos(wx, y0 + dy, wz), Blocks.AIR.defaultBlockState(), 2);
					}
				} else if (!floating) {
					// Smooth natural apron outside the wall (no rigid stone box!)
					int extY = AgeStructureGenerator.computeSafeGroundY(level, wx, wz);
					if (extY > y0 + 1) {
						for (int y = y0 + 2; y <= Math.max(extY + 5, y0 + 9); y++) {
							level.setBlock(new BlockPos(wx, y, wz), Blocks.AIR.defaultBlockState(), 2);
						}
						level.setBlock(new BlockPos(wx, y0 + 1, wz), yard, 2);
					} else if (extY < y0 - 1) {
						AgeStructureGenerator.fillFoundationDown(level, wx, y0 - 1, wz, pal.primaryStoneState(), 10);
						level.setBlock(new BlockPos(wx, y0 - 1, wz), yard, 2);
					}
				}
			}
		}

		// 2. Signature 5-Block Repeating Perimeter Wall: Pillar -> Stone -> Horizontal Fence-Slit -> Stone Coping!
		for (int i = -half; i <= half; i++) {
			placeWallSegment(level, cx + i, y0, cz - half, i, half, true, stone, slab, log, plank, fence, light, ruined, rand);
			placeWallSegment(level, cx + i, y0, cz + half, i, half, true, stone, slab, log, plank, fence, light, ruined, rand);
			placeWallSegment(level, cx - half, y0, cz + i, i, half, false, stone, slab, log, plank, fence, light, ruined, rand);
			placeWallSegment(level, cx + half, y0, cz + i, i, half, false, stone, slab, log, plank, fence, light, ruined, rand);
		}

		// 2b. Interior Walkable Patrol Catwalk + Corner Turrets on Town & City tiers!
		if (hasCatwalk) {
			for (int i = -(half - 1); i <= half - 1; i++) {
				boolean gateSkip = Math.abs(i) <= 2;
				if (!gateSkip) {
					level.setBlock(new BlockPos(cx + i, y0 + 3, cz - (half - 1)), plank, 2);
					level.setBlock(new BlockPos(cx + i, y0 + 3, cz + (half - 1)), plank, 2);
					level.setBlock(new BlockPos(cx - (half - 1), y0 + 3, cz + i), plank, 2);
					level.setBlock(new BlockPos(cx + (half - 1), y0 + 3, cz + i), plank, 2);
				}
			}
			for (int sx : new int[]{-1, 1}) {
				for (int sz : new int[]{-1, 1}) {
					buildCornerTurret(level, cx + sx * (half - 1), y0, cz + sz * (half - 1), stone, log, plank, woodSlab, fence, light);
				}
			}
			// Access ladders up to the patrol catwalk beside North & South gates!
			for (int dy = 1; dy <= 3; dy++) {
				level.setBlock(new BlockPos(cx + 4, y0 + dy, cz - (half - 2)), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), 2);
				level.setBlock(new BlockPos(cx - 4, y0 + dy, cz + (half - 2)), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH), 2);
			}
		}

		// 3. Four Crisp 2-Block-Wide Arched Cardinal Gateways with Real Double Doors (keeps hostile mobs OUT!)
		for (Direction dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
			buildCardinalGateway(level, cx, y0, cz, half, dir, stone, polished, slab, log, pal.doorBlock(), light);
		}

		// 4. Continuous Paved Stone Cross-Avenues (3-wide) + Interior Perimeter Ring Lane (2-wide) + Central Plaza!
		for (int i = -(half + 2); i <= half + 2; i++) {
			for (int w = -1; w <= 1; w++) {
				BlockState pave = (w == 0) ? polished : stone;
				level.setBlock(new BlockPos(cx + i, y0, cz + w), pave, 2);
				level.setBlock(new BlockPos(cx + w, y0, cz + i), pave, 2);
			}
		}
		int laneR = half - 2;
		for (int i = -laneR; i <= laneR; i++) {
			for (int k = 0; k < 2; k++) {
				int rOff = laneR - k;
				level.setBlock(new BlockPos(cx + i, y0, cz - rOff), stone, 2);
				level.setBlock(new BlockPos(cx + i, y0, cz + rOff), stone, 2);
				level.setBlock(new BlockPos(cx - rOff, y0, cz + i), stone, 2);
				level.setBlock(new BlockPos(cx + rOff, y0, cz + i), stone, 2);
			}
		}
		// Central Paved Square (-5..5)
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				boolean rim = Math.abs(dx) == 5 || Math.abs(dz) == 5;
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), rim ? polished : stone, 2);
			}
		}
		// Offering Shrine at exact center (cx, y0 + 1, cz) + Village Resource Stockpile Chest + Well + Bell!
		BlockPos shrinePos = new BlockPos(cx, y0 + 1, cz);
		level.setBlock(shrinePos, ReltoBlocks.OFFERING_SHRINE.defaultBlockState(), 3);
		if (level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity be) {
			be.configureTribe(tribe.tribeId(), tribe.name());
		}
		com.relto.gameplay.VillagerJobEngine.placeVillageStockpileChest(level, new BlockPos(cx - 2, y0 + 1, cz + 2), cfg, pal, rand);
		buildCleanWell(level, cx + 3, y0, cz + 3, stone, pal.buildWall().defaultBlockState(), fence, woodSlab);
		level.setBlock(new BlockPos(cx - 3, y0 + 1, cz - 3), pal.buildPillar().defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 3, y0 + 2, cz - 3), Blocks.BELL.defaultBlockState(), 2);
		for (int[] lp : new int[][]{{-4, 4}, {4, -4}, {-4, -4}, {4, 4}}) {
			level.setBlock(new BlockPos(cx + lp[0], y0 + 1, cz + lp[1]), fence, 2);
			level.setBlock(new BlockPos(cx + lp[0], y0 + 2, cz + lp[1]), fence, 2);
			level.setBlock(new BlockPos(cx + lp[0], y0 + 3, cz + lp[1]), light, 2);
		}

		// 5. Four Master-Planned Functional Quadrants — Timber-Framed Architecture with Zero Overlap!
		// NW Quadrant (-x, -z): 2-Story Timber Town Hall facing South onto West Avenue!
		buildTimberTownHall(level, cx - 10, y0, cz - 10, Direction.SOUTH, pal, rand);
		if (half >= 30) {
			buildTimberHouse(level, cx - 21, y0, cz - 10, 4, 4, true, Direction.SOUTH, pal, rand);
			buildTimberHouse(level, cx - 10, y0, cz - 21, 4, 3, false, Direction.EAST, pal, rand);
		}

		// NE Quadrant (+x, -z): Blacksmith + Exterior Street-Front Workbench/Furnace Strip + Townhouse!
		buildBlacksmithYard(level, cx + 10, y0, cz - 9, Direction.SOUTH, pal, rand);
		buildTimberHouse(level, cx + 10, y0, cz - 18, 4, 3, false, Direction.WEST, pal, rand);
		if (half >= 30) {
			buildTimberHouse(level, cx + 21, y0, cz - 10, 4, 4, true, Direction.SOUTH, pal, rand);
			buildTimberHouse(level, cx + 21, y0, cz - 21, 3, 3, false, Direction.WEST, pal, rand);
		}

		// SW Quadrant (-x, +z): Plank-Framed Irrigated Crop Fields (flush waterlogged slabs!) + Animal Pen!
		buildPlankFramedFarm(level, cx - 11, y0, cz + 10, 5, 4, plank, woodSlab, true);
		buildWalledAnimalPen(level, cx - 11, y0, cz + 19, 5, 3, fence, pal.plankBlock(), Direction.EAST, ruined, rand);
		if (half >= 30) {
			buildPlankFramedFarm(level, cx - 22, y0, cz + 10, 4, 4, plank, woodSlab, false);
			buildTimberHouse(level, cx - 22, y0, cz + 21, 4, 3, false, Direction.NORTH, pal, rand);
		}

		// SE Quadrant (+x, +z): Residential Timber Homes + Tucked-In Interior Tree Orchard!
		buildTimberHouse(level, cx + 9, y0, cz + 10, 4, 4, true, Direction.NORTH, pal, rand);
		buildTimberHouse(level, cx + 18, y0, cz + 10, 3, 3, false, Direction.NORTH, pal, rand);
		buildInteriorOrchard(level, cx + 11, y0, cz + 19, 6, 3, pal, stone, rand);
		if (half >= 30) {
			buildTimberHouse(level, cx + 22, y0, cz + 21, 4, 4, true, Direction.WEST, pal, rand);
		}

		// City-Tier Extra Grand Library & Foundry along outer avenues
		if (half >= 35) {
			buildTimberHouse(level, cx - 27, y0, cz - 22, 4, 4, true, Direction.EAST, pal, rand);
			buildPlankFramedFarm(level, cx - 27, y0, cz + 22, 4, 4, plank, woodSlab, true);
			buildTimberHouse(level, cx + 27, y0, cz - 22, 4, 4, true, Direction.WEST, pal, rand);
			buildTimberHouse(level, cx + 27, y0, cz + 10, 4, 4, false, Direction.WEST, pal, rand);
		}

		// 6. Register ALL 4 Exterior Cardinal Gate Nodes (at half + 4, safely outside double doors!) + sealed wall footprint!
		Direction towardDais = directionToward(cx, cz, 0, 0);
		if (layout != null) {
			layout.registerBuilding(new StructureNodeGraph.PlotFootprint(
				cx - half - 1, cx + half + 1, cz - half - 1, cz + half + 1, y0, y0 + 18, 1, "walled_compound_" + tribe.tribeId()
			));
			for (Direction dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
				int gx = cx + dir.getStepX() * (half + 4);
				int gz = cz + dir.getStepZ() * (half + 4);
				StructureNodeGraph.ConnectionNode gNode = new StructureNodeGraph.ConnectionNode(
					gx, y0, gz, dir, StructureNodeGraph.NodeKind.PLAZA_HUB, tribe.tribeId()
				);
				layout.registerTribeGate(tribe.tribeId(), gNode);
				layout.registerNode(gNode);
				if (dir == towardDais) {
					layout.tribeHubNodes.put(tribe.tribeId(), gNode);
				}
				// Pave a crisp 3x3 exterior stone stoop bridging the gate double-door threshold (half+1) out to gNode (half+4)!
				Direction side = dir.getClockWise();
				for (int step = half + 1; step <= half + 4; step++) {
					for (int w = -1; w <= 1; w++) {
						int sx = cx + dir.getStepX() * step + side.getStepX() * w;
						int sz = cz + dir.getStepZ() * step + side.getStepZ() * w;
						if (!floating) AgeStructureGenerator.fillFoundationDown(level, sx, y0, sz, pal.primaryStoneState(), 14);
						level.setBlock(new BlockPos(sx, y0, sz), w == 0 ? polished : stone, 2);
						for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(sx, y0 + dy, sz), Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
			layout.noteTribeElevation(tribe.tribeId(), y0);
		}
	}

	private static void placeWallSegment(
		ServerLevel level, int x, int y0, int z, int alongIdx, int half, boolean alongX,
		BlockState stone, BlockState slab, BlockState log, BlockState plank, BlockState fence, BlockState light,
		boolean ruined, Random rand
	) {
		// Build 100% continuous sealed perimeter wall — buildCardinalGateway carves exact 2-block double-door gates cleanly!
		boolean isPillar = Math.abs(alongIdx) == half || (Math.floorMod(alongIdx, 5) == 0);
		if (isPillar) {
			for (int dy = 1; dy <= 5; dy++) {
				level.setBlock(new BlockPos(x, y0 + dy, z), log, 2);
			}
			level.setBlock(new BlockPos(x, y0 + 6, z), slab, 2);
			if (!ruined && (Math.abs(alongIdx) == half || Math.floorMod(alongIdx, 10) == 0)) {
				level.setBlock(new BlockPos(x, y0 + 6, z), light, 2);
			}
		} else {
			level.setBlock(new BlockPos(x, y0 + 1, z), stone, 2);
			level.setBlock(new BlockPos(x, y0 + 2, z), stone, 2);
			// Signature horizontal timber-fence viewing slit (mob-proof solid seal!)
			level.setBlock(new BlockPos(x, y0 + 3, z), fence, 2);
			level.setBlock(new BlockPos(x, y0 + 4, z), stone, 2);
			level.setBlock(new BlockPos(x, y0 + 5, z), slab, 2);
		}
	}

	private static void buildCornerTurret(
		ServerLevel level, int tx, int y0, int tz,
		BlockState stone, BlockState log, BlockState plank, BlockState woodSlab, BlockState fence, BlockState light
	) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				level.setBlock(new BlockPos(tx + dx, y0 + 4, tz + dz), plank, 2);
				boolean edge = Math.abs(dx) == 1 || Math.abs(dz) == 1;
				boolean corner = Math.abs(dx) == 1 && Math.abs(dz) == 1;
				if (corner) {
					level.setBlock(new BlockPos(tx + dx, y0 + 5, tz + dz), log, 2);
					level.setBlock(new BlockPos(tx + dx, y0 + 6, tz + dz), log, 2);
					level.setBlock(new BlockPos(tx + dx, y0 + 7, tz + dz), woodSlab, 2);
				} else if (edge) {
					level.setBlock(new BlockPos(tx + dx, y0 + 5, tz + dz), fence, 2);
					level.setBlock(new BlockPos(tx + dx, y0 + 7, tz + dz), woodSlab, 2);
				} else {
					level.setBlock(new BlockPos(tx + dx, y0 + 7, tz + dz), stone, 2);
					level.setBlock(new BlockPos(tx + dx, y0 + 8, tz + dz), light, 2);
				}
			}
		}
	}

	private static void buildCardinalGateway(
		ServerLevel level, int cx, int y0, int cz, int half, Direction outDir,
		BlockState stone, BlockState polished, BlockState slab, BlockState log, Block doorBlock, BlockState light
	) {
		Direction doorFacing = outDir.getOpposite(); // Points inward from outside
		Direction side = doorFacing.getClockWise();  // Matches AgeStructureGenerator.placeDoubleDoor right-door direction!
		int gx = cx + outDir.getStepX() * half;
		int gz = cz + outDir.getStepZ() * half;

		// Exact 2-block-wide doorway at w = 0 and w = 1, flanked tightly by sturdy gate piers at w = -1 and w = 2!
		for (int w = -1; w <= 2; w++) {
			int px = gx + side.getStepX() * w;
			int pz = gz + side.getStepZ() * w;
			level.setBlock(new BlockPos(px, y0, pz), (w == 0 || w == 1) ? polished : stone, 2);
			if (w == -1 || w == 2) {
				// Sturdy sealed timber-and-stone gate piers flanking the double door
				for (int dy = 1; dy <= 6; dy++) {
					level.setBlock(new BlockPos(px, y0 + dy, pz), dy <= 2 ? stone : log, 2);
				}
				level.setBlock(new BlockPos(px, y0 + 7, pz), light, 2);
			} else {
				// Clear exact 2-high doorway for the Double Doors, and seal tightly above (y0+3..y0+6) so zero mobs slip in!
				level.setBlock(new BlockPos(px, y0 + 1, pz), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(px, y0 + 2, pz), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(px, y0 + 3, pz), stone, 2);
				level.setBlock(new BlockPos(px, y0 + 4, pz), polished, 2);
				level.setBlock(new BlockPos(px, y0 + 5, pz), stone, 2);
				level.setBlock(new BlockPos(px, y0 + 6, pz), slab, 2);
				// Clear approach tiles inside & outside the double door so nothing blocks opening!
				for (int step : new int[]{-1, 1}) {
					int ax = px + outDir.getStepX() * step;
					int az = pz + outDir.getStepZ() * step;
					level.setBlock(new BlockPos(ax, y0, az), polished, 2);
					level.setBlock(new BlockPos(ax, y0 + 1, az), Blocks.AIR.defaultBlockState(), 2);
					level.setBlock(new BlockPos(ax, y0 + 2, az), Blocks.AIR.defaultBlockState(), 2);
					level.setBlock(new BlockPos(ax, y0 + 3, az), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
		// Place proper Double Door (LEFT + RIGHT hinges) sealing the exact 2-block-wide gateway!
		AgeStructureGenerator.placeDoubleDoor(level, new BlockPos(gx, y0 + 1, gz), doorFacing, doorBlock);
	}

	private static void buildTimberTownHall(
		ServerLevel level, int cx, int y0, int cz, Direction doorFacing, AgePalette.BlockPalette pal, Random rand
	) {
		int hw = 5, hd = 4;
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState stucco = Blocks.DYED_TERRACOTTA.white().defaultBlockState();
		BlockState glass = Blocks.GLASS_PANE.defaultBlockState();
		BlockState roofStair = pal.woodStairBlock().defaultBlockState();
		BlockState roofSlab = pal.buildSlab().defaultBlockState();

		for (int dx = -hw; dx <= hw; dx++) {
			for (int dz = -hd; dz <= hd; dz++) {
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), stone, 2);
				boolean wallX = Math.abs(dx) == hw;
				boolean wallZ = Math.abs(dz) == hd;
				boolean wall = wallX || wallZ;
				boolean corner = wallX && wallZ;
				for (int dy = 1; dy <= 8; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == 4 && !wall) {
						level.setBlock(p, plank, 2); // 2nd-story floor
					} else if (dy == 8 && !wall) {
						level.setBlock(p, plank, 2); // ceiling
					} else if (!wall) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (corner) {
						level.setBlock(p, log, 2);
					} else if (dy == 1) {
						level.setBlock(p, stone, 2);
					} else if (dy == 4 || dy == 8) {
						level.setBlock(p, log, 2); // crisp horizontal timber beam
					} else if ((dy == 2 || dy == 6) && ((Math.abs(dx) == 2 && wallZ) || (Math.abs(dz) == 1 && wallX))) {
						level.setBlock(p, glass, 2);
					} else {
						level.setBlock(p, dy <= 3 ? plank : stucco, 2);
					}
				}
			}
		}
		// Pitched overhanging roof with gable end timbers!
		for (int step = 0; step <= hd + 1; step++) {
			int ry = y0 + 8 + step;
			for (int dx = -(hw + 1); dx <= hw + 1; dx++) {
				int zN = cz - (hd + 1) + step;
				int zS = cz + (hd + 1) - step;
				if (zN < zS) {
					level.setBlock(new BlockPos(cx + dx, ry, zN), roofStair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
					level.setBlock(new BlockPos(cx + dx, ry, zS), roofStair.setValue(StairBlock.FACING, Direction.NORTH), 2);
					if (Math.abs(dx) == hw && step > 0) {
						for (int fz = zN + 1; fz <= zS - 1; fz++) {
							level.setBlock(new BlockPos(cx + dx, ry, fz), stucco, 2);
						}
					}
				} else if (zN == zS) {
					level.setBlock(new BlockPos(cx + dx, ry, zN), roofSlab, 2);
				}
			}
		}
		// Proper Double Door (LEFT + RIGHT hinges!) + paved step onto avenue!
		int doorZ = cz + (doorFacing == Direction.SOUTH ? hd : -hd);
		AgeStructureGenerator.placeDoubleDoor(level, new BlockPos(cx - 1, y0 + 1, doorZ), doorFacing.getOpposite(), pal.doorBlock());
		// Clean interior stairs to 2nd floor + Council table + Lectern + Chest + Lanterns!
		for (int s = 0; s < 4; s++) {
			level.setBlock(new BlockPos(cx + hw - 1, y0 + 1 + s, cz - 2 + s), roofStair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
			level.setBlock(new BlockPos(cx + hw - 1, y0 + 4, cz - 1 + s), Blocks.AIR.defaultBlockState(), 2);
		}
		level.setBlock(new BlockPos(cx - 2, y0 + 1, cz - 1), Blocks.LECTERN.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 3, y0 + 1, cz - 2), Blocks.BOOKSHELF.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 2, y0 + 1, cz - 2), Blocks.BOOKSHELF.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx, y0 + 3, cz), Blocks.LANTERN.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx, y0 + 7, cz), Blocks.LANTERN.defaultBlockState(), 2);
		BlockPos chestPos = new BlockPos(cx - 3, y0 + 5, cz - 2);
		level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity c) {
			c.setItem(0, new ItemStack(Items.EMERALD, 5 + rand.nextInt(5)));
			c.setItem(1, new ItemStack(Items.BOOK, 4));
			c.setItem(2, new ItemStack(Items.BREAD, 8));
			c.setItem(3, new ItemStack(Items.MAP, 1));
		}
	}

	private static void buildTimberHouse(
		ServerLevel level, int cx, int y0, int cz, int hw, int hd, boolean twoStory,
		Direction doorFacing, AgePalette.BlockPalette pal, Random rand
	) {
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState stucco = Blocks.DYED_TERRACOTTA.white().defaultBlockState();
		BlockState glass = Blocks.GLASS_PANE.defaultBlockState();
		BlockState roofStair = pal.woodStairBlock().defaultBlockState();
		BlockState roofSlab = pal.buildSlab().defaultBlockState();
		int wallH = twoStory ? 7 : 4;

		for (int dx = -hw; dx <= hw; dx++) {
			for (int dz = -hd; dz <= hd; dz++) {
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), plank, 2);
				boolean wallX = Math.abs(dx) == hw;
				boolean wallZ = Math.abs(dz) == hd;
				boolean wall = wallX || wallZ;
				boolean corner = wallX && wallZ;
				for (int dy = 1; dy <= wallH; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (twoStory && dy == 4 && !wall) {
						level.setBlock(p, plank, 2);
					} else if (!wall) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (corner) {
						level.setBlock(p, log, 2);
					} else if (dy == 1) {
						level.setBlock(p, stone, 2);
					} else if (dy == wallH || (twoStory && dy == 4)) {
						level.setBlock(p, log, 2);
					} else if ((dy == 2 || (twoStory && dy == 5)) && ((dx == 0 && wallZ) || (dz == 0 && wallX))) {
						level.setBlock(p, glass, 2);
					} else {
						level.setBlock(p, (twoStory && dy > 4) ? stucco : plank, 2);
					}
				}
			}
		}

		// Pitched overhanging roof with gable walls
		for (int step = 0; step <= hd + 1; step++) {
			int ry = y0 + wallH + step;
			for (int dx = -(hw + 1); dx <= hw + 1; dx++) {
				int zN = cz - (hd + 1) + step;
				int zS = cz + (hd + 1) - step;
				if (zN < zS) {
					level.setBlock(new BlockPos(cx + dx, ry, zN), roofStair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
					level.setBlock(new BlockPos(cx + dx, ry, zS), roofStair.setValue(StairBlock.FACING, Direction.NORTH), 2);
					if (Math.abs(dx) == hw && step > 0) {
						for (int fz = zN + 1; fz <= zS - 1; fz++) {
							level.setBlock(new BlockPos(cx + dx, ry, fz), twoStory ? stucco : plank, 2);
						}
					}
				} else if (zN == zS) {
					level.setBlock(new BlockPos(cx + dx, ry, zN), roofSlab, 2);
				}
			}
		}

		// Real Doorway facing the adjacent stone avenue + stone stoop!
		int doorX = cx + doorFacing.getStepX() * (doorFacing.getAxis() == Direction.Axis.X ? hw : 0);
		int doorZ = cz + doorFacing.getStepZ() * (doorFacing.getAxis() == Direction.Axis.Z ? hd : 0);
		AgeStructureGenerator.placeDoor(level, new BlockPos(doorX, y0 + 1, doorZ), doorFacing.getOpposite(), pal.doorBlock());
		// Clear interior & exterior doorway tiles so furniture NEVER blocks entry!
		for (int dy = 1; dy <= 3; dy++) {
			level.setBlock(new BlockPos(doorX + doorFacing.getStepX(), y0 + dy, doorZ + doorFacing.getStepZ()), Blocks.AIR.defaultBlockState(), 2);
			level.setBlock(new BlockPos(doorX - doorFacing.getStepX(), y0 + dy, doorZ - doorFacing.getStepZ()), Blocks.AIR.defaultBlockState(), 2);
		}
		// Connect stoop straight to street with stone slabs/blocks
		for (int step = 1; step <= 3; step++) {
			level.setBlock(new BlockPos(doorX + doorFacing.getStepX() * step, y0, doorZ + doorFacing.getStepZ() * step), stone, 2);
		}

		// Cozy lived-in interior (opposite doorway): Bed, Crafting Table, Barrel, Lantern + Ladder if 2-story!
		int ix = cx - doorFacing.getStepX() * Math.max(1, hw - 1);
		int iz = cz - doorFacing.getStepZ() * Math.max(1, hd - 1);
		placeBedSafe(level, ix, y0 + 1, iz, Direction.NORTH);
		level.setBlock(new BlockPos(cx, y0 + 3, cz), Blocks.LANTERN.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + (doorFacing == Direction.EAST ? -1 : 1), y0 + 1, cz + (doorFacing == Direction.SOUTH ? -1 : 1)), Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
		if (twoStory) {
			int lx = cx + hw - 1;
			int lz = cz - hd + 1;
			if (lx == doorX && lz == doorZ) lx = cx - hw + 1;
			for (int dy = 1; dy <= 4; dy++) {
				level.setBlock(new BlockPos(lx, y0 + dy, lz), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST), 2);
			}
			placeBedSafe(level, cx - 1, y0 + 5, cz, Direction.EAST);
			level.setBlock(new BlockPos(cx, y0 + 6, cz), Blocks.LANTERN.defaultBlockState(), 2);
		}
	}

	private static void buildBlacksmithYard(
		ServerLevel level, int cx, int y0, int cz, Direction facing, AgePalette.BlockPalette pal, Random rand
	) {
		// Cozy timber workshop + iconic open-air exterior craft/forge strip facing the street!
		buildTimberHouse(level, cx, y0, cz - 1, 4, 3, false, facing, pal, rand);
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState slab = pal.buildSlab().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		// Exterior covered workbench/furnace strip along z = cz + 3
		for (int dx = -3; dx <= 3; dx++) {
			level.setBlock(new BlockPos(cx + dx, y0, cz + 3), stone, 2);
			level.setBlock(new BlockPos(cx + dx, y0 + 3, cz + 3), slab, 2);
			if (Math.abs(dx) == 3) {
				level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + 3), fence, 2);
				level.setBlock(new BlockPos(cx + dx, y0 + 2, cz + 3), fence, 2);
			}
		}
		level.setBlock(new BlockPos(cx - 2, y0 + 1, cz + 3), Blocks.BLAST_FURNACE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 1, y0 + 1, cz + 3), Blocks.ANVIL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx, y0 + 1, cz + 3), Blocks.SMITHING_TABLE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 1, y0 + 1, cz + 3), Blocks.GRINDSTONE.defaultBlockState(), 2);
		BlockPos chestPos = new BlockPos(cx + 2, y0 + 1, cz + 3);
		level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity c) {
			c.setItem(0, new ItemStack(Items.IRON_INGOT, 6 + rand.nextInt(6)));
			c.setItem(1, new ItemStack(Items.COAL, 12 + rand.nextInt(8)));
			c.setItem(2, new ItemStack(Items.COPPER_INGOT, 8));
			c.setItem(3, new ItemStack(Items.IRON_PICKAXE, 1));
		}
	}

	private static void buildPlankFramedFarm(
		ServerLevel level, int cx, int y0, int cz, int hw, int hd, BlockState plank, BlockState woodSlab, boolean wheat
	) {
		for (int dx = -hw; dx <= hw; dx++) {
			for (int dz = -hd; dz <= hd; dz++) {
				boolean border = Math.abs(dx) == hw || Math.abs(dz) == hd;
				boolean centerCanal = (dx == 0 && Math.abs(dz) < hd);
				if (border) {
					level.setBlock(new BlockPos(cx + dx, y0, cz + dz), plank, 2);
				} else if (centerCanal) {
					// Flush waterlogged top slab hydrates every crop while staying 100% flat & walkable for villagers!
					level.setBlock(new BlockPos(cx + dx, y0, cz + dz),
						Blocks.OAK_SLAB.defaultBlockState()
							.setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP)
							.setValue(net.minecraft.world.level.block.SlabBlock.WATERLOGGED, true), 2);
				} else {
					level.setBlock(new BlockPos(cx + dx, y0, cz + dz), Blocks.FARMLAND.defaultBlockState(), 2);
					level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz),
						(wheat ? Blocks.WHEAT : Blocks.CARROTS).defaultBlockState(), 2);
				}
			}
		}
		level.setBlock(new BlockPos(cx - hw, y0 + 1, cz - hd), Blocks.COMPOSTER.defaultBlockState(), 2);
	}

	private static void buildWalledAnimalPen(
		ServerLevel level, int cx, int y0, int cz, int hw, int hd,
		BlockState fence, Block plank, Direction gateDir, boolean ruined, Random rand
	) {
		for (int dx = -hw; dx <= hw; dx++) {
			for (int dz = -hd; dz <= hd; dz++) {
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
				boolean edge = Math.abs(dx) == hw || Math.abs(dz) == hd;
				if (edge) {
					boolean isGate = (gateDir == Direction.EAST && dx == hw && dz == 0)
						|| (gateDir == Direction.NORTH && dz == -hd && dx == 0);
					if (isGate) {
						level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz),
							Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, gateDir), 2);
					} else {
						level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz), fence, 2);
					}
				}
			}
		}
		// Shallow waterlogged slab trough + hay bale corner (animals cannot get stuck!)
		level.setBlock(new BlockPos(cx - hw + 1, y0, cz - hd + 1),
			Blocks.OAK_SLAB.defaultBlockState()
				.setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.BOTTOM)
				.setValue(net.minecraft.world.level.block.SlabBlock.WATERLOGGED, true), 2);
		level.setBlock(new BlockPos(cx - hw + 1, y0 + 1, cz + hd - 1), Blocks.HAY_BLOCK.defaultBlockState(), 2);
		if (!ruined) {
			for (int i = 0; i < 3; i++) {
				var mob = (i == 0 ? EntityTypes.COW : EntityTypes.SHEEP).create(level, EntitySpawnReason.STRUCTURE);
				if (mob != null) {
					mob.snapTo(cx - 1 + i + 0.5, y0 + 1.0, cz + 0.5, rand.nextFloat() * 360f, 0f);
					level.addFreshEntity(mob);
				}
			}
		}
	}

	private static void buildInteriorOrchard(
		ServerLevel level, int cx, int y0, int cz, int hw, int hd, AgePalette.BlockPalette pal, BlockState stone, Random rand
	) {
		for (int dx = -hw; dx <= hw; dx++) {
			for (int dz = -hd; dz <= hd; dz++) {
				boolean rim = Math.abs(dx) == hw || Math.abs(dz) == hd;
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), rim ? stone : Blocks.GRASS_BLOCK.defaultBlockState(), 2);
			}
		}
		// 2 tidy ornamental orchard trees with glowing fruit/lantern accents
		for (int tx : new int[]{cx - 3, cx + 3}) {
			for (int dy = 1; dy <= 4; dy++) {
				level.setBlock(new BlockPos(tx, y0 + dy, cz), pal.logBlock().defaultBlockState(), 2);
			}
			for (int ox = -2; ox <= 2; ox++) {
				for (int oz = -2; oz <= 2; oz++) {
					for (int oy = 3; oy <= 5; oy++) {
						if (Math.abs(ox) == 2 && Math.abs(oz) == 2 && oy > 3) continue;
						BlockPos lp = new BlockPos(tx + ox, y0 + oy, cz + oz);
						if (level.getBlockState(lp).isAir()) {
							level.setBlock(lp, pal.leavesBlock().defaultBlockState(), 2);
						}
					}
				}
			}
		}
	}

	private static void buildCleanWell(ServerLevel level, int cx, int y0, int cz, BlockState stone, BlockState wall, BlockState fence, BlockState slab) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				boolean center = dx == 0 && dz == 0;
				if (center) {
					// Shallow 1-block basin so no villager can ever drown or get trapped!
					level.setBlock(new BlockPos(cx, y0 - 1, cz), stone, 2);
					level.setBlock(new BlockPos(cx, y0, cz), Blocks.WATER.defaultBlockState(), 2);
				} else if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
					level.setBlock(new BlockPos(cx + dx, y0, cz + dz), stone, 2);
					level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz), stone, 2);
					level.setBlock(new BlockPos(cx + dx, y0 + 2, cz + dz), fence, 2);
					level.setBlock(new BlockPos(cx + dx, y0 + 3, cz + dz), fence, 2);
					level.setBlock(new BlockPos(cx + dx, y0 + 4, cz + dz), slab, 2);
				} else {
					level.setBlock(new BlockPos(cx + dx, y0, cz + dz), stone, 2);
					level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz), stone, 2);
					// Raised stone parapet prevents villagers from walking/hopping into the well!
					level.setBlock(new BlockPos(cx + dx, y0 + 2, cz + dz), wall, 2);
					level.setBlock(new BlockPos(cx + dx, y0 + 4, cz + dz), slab, 2);
				}
			}
		}
		level.setBlock(new BlockPos(cx, y0 + 4, cz), slab, 2);
		level.setBlock(new BlockPos(cx, y0 + 3, cz), Blocks.LANTERN.defaultBlockState(), 2);
	}

	// =========================================================================
	// 2. SEA-TRACK CITADEL (Mechanical Age — Singular Monumental Ocean Fortress!)
	// =========================================================================

	public static void buildSeaTrackCitadel(
		ServerLevel level, AgeConfig cfg, AgePalette.BlockPalette pal, AgeConfig.TribeInfo primaryTribe,
		StructureNodeGraph.WorldLayout layout, Random rand
	) {
		int deckY = AgeChunkGenerator.SEA_LEVEL + 4; // y = 68 (high clear deck above waves!)
		int fortX = 0, fortZ = 48;
		boolean ruined = cfg.isRuinedCivilization();

		BlockState mainStone = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
		BlockState trimStone = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
		BlockState copper = Blocks.COPPER_BLOCK.waxed().unaffected().defaultBlockState();
		BlockState copperSlab = Blocks.CUT_COPPER_SLAB.waxed().unaffected().defaultBlockState();
		BlockState oxidized = Blocks.COPPER_BLOCK.waxed().oxidized().defaultBlockState();
		BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
		BlockState bars = Blocks.IRON_BARS.defaultBlockState();
		BlockState glass = Blocks.GLASS.defaultBlockState();
		BlockState light = Blocks.SEA_LANTERN.defaultBlockState();
		BlockState stair = Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState();

		// 1. Railed Iron-and-Copper Causeway Bridge from Arrival Dais South Edge -> Citadel North Gate (z = 32)
		int daisY = AgeStructureGenerator.computeSafeGroundY(level, 0, 0);
		int daisWalkEnd = ((cfg.resolvedDaisStyle() == DaisStyle.CANTILEVERED) ? 12 : 9) + 5;
		int causewayStartZ = daisWalkEnd + 1;
		for (int z = causewayStartZ; z <= 32; z++) {
			for (int dx = -2; dx <= 2; dx++) {
				for (int dy = 1; dy <= 7; dy++) {
					level.setBlock(new BlockPos(dx, deckY + dy, z), Blocks.AIR.defaultBlockState(), 2);
				}
				if (Math.abs(dx) == 2) {
					level.setBlock(new BlockPos(dx, deckY, z), copper, 2);
					level.setBlock(new BlockPos(dx, deckY + 1, z), bars, 2);
					if (z % 6 == 0) {
						AgeStructureGenerator.fillFoundationDown(level, dx, deckY, z, mainStone, 28);
						level.setBlock(new BlockPos(dx, deckY + 2, z), light, 2);
					}
				} else {
					level.setBlock(new BlockPos(dx, deckY, z), dx == 0 ? trimStone : mainStone, 2);
					level.setBlock(new BlockPos(dx, deckY - 1, z), trimStone, 2);
				}
			}
		}
		// Connect Dais elevation cleanly to bridge deck if Dais sits above/below y=68!
		if (Math.abs(daisY - deckY) >= 1) {
			StructureNodeGraph.buildTerrainStairFlight(level, 0, daisY, causewayStartZ, Direction.SOUTH, deckY - daisY, pal, stair, ruined);
		}

		// 2. Signature Raised Circular Ring-Track encircling the entire Citadel over deep ocean (radius 22..25)!
		for (int dx = -26; dx <= 26; dx++) {
			for (int dz = -26; dz <= 26; dz++) {
				double d = Math.hypot(dx, dz);
				if (d < 21.5 || d > 25.5) continue;
				int wx = fortX + dx;
				int wz = fortZ + dz;
				for (int dy = 1; dy <= 6; dy++) {
					level.setBlock(new BlockPos(wx, deckY + dy, wz), Blocks.AIR.defaultBlockState(), 2);
				}
				boolean outerRail = d >= 24.6;
				boolean innerRail = d <= 22.3;
				if (outerRail) {
					level.setBlock(new BlockPos(wx, deckY, wz), copper, 2);
					level.setBlock(new BlockPos(wx, deckY + 1, wz), bars, 2);
				} else if (innerRail) {
					level.setBlock(new BlockPos(wx, deckY, wz), oxidized, 2);
				} else {
					level.setBlock(new BlockPos(wx, deckY, wz), ((dx + dz) & 3) == 0 ? iron : mainStone, 2);
				}
				level.setBlock(new BlockPos(wx, deckY - 1, wz), trimStone, 2);
			}
		}
		// 12 Massive Underwater Stone Caisson Piers supporting the circular ring-track!
		for (int i = 0; i < 12; i++) {
			double ang = i * (Math.PI * 2.0 / 12.0);
			int px = fortX + (int) Math.round(Math.cos(ang) * 23.5);
			int pz = fortZ + (int) Math.round(Math.sin(ang) * 23.5);
			for (int ox = -1; ox <= 1; ox++) {
				for (int oz = -1; oz <= 1; oz++) {
					AgeStructureGenerator.fillFoundationDown(level, px + ox, deckY - 1, pz + oz, mainStone, 30);
				}
			}
			level.setBlock(new BlockPos(px, deckY + 2, pz), light, 2);
		}

		// 3. 4 Cardinal Radial Walkways linking Citadel Gates to the Outer Ring-Track!
		for (Direction dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
			Direction side = dir.getClockWise();
			for (int step = 15; step <= 23; step++) {
				for (int w = -2; w <= 2; w++) {
					int wx = fortX + dir.getStepX() * step + side.getStepX() * w;
					int wz = fortZ + dir.getStepZ() * step + side.getStepZ() * w;
					for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(wx, deckY + dy, wz), Blocks.AIR.defaultBlockState(), 2);
					level.setBlock(new BlockPos(wx, deckY, wz), Math.abs(w) == 2 ? copper : mainStone, 2);
					if (Math.abs(w) == 2 && step < 22) level.setBlock(new BlockPos(wx, deckY + 1, wz), bars, 2);
				}
			}
		}

		// 4. Monumental 3-Story Octagonal Sea Fortress (Ground r=16, 2nd r=12, 3rd r=8 + Copper Dome Spire!)
		// Massive underwater caisson & Ground Floor (y = 68..74)
		buildOctagonalStory(level, fortX, deckY, fortZ, 16, 7, mainStone, trimStone, copper, glass, light, true, true);
		// 2nd Floor Mechanical Archive & Sea-View Gallery (y = 75..81)
		buildOctagonalStory(level, fortX, deckY + 7, fortZ, 12, 7, mainStone, trimStone, oxidized, glass, light, false, false);
		// 3rd Floor Observation Rotunda (y = 82..87)
		buildOctagonalStory(level, fortX, deckY + 14, fortZ, 8, 6, trimStone, copper, copper, glass, light, false, false);

		// Ribbed Copper-and-Glass Dome Crown (y = 88..95) + Spire Beacon!
		for (int dy = 0; dy <= 7; dy++) {
			double r = Math.sqrt(Math.max(0.0, 64.0 - dy * dy * 1.15));
			int ri = (int) Math.ceil(r);
			for (int dx = -ri; dx <= ri; dx++) {
				for (int dz = -ri; dz <= ri; dz++) {
					double d = Math.hypot(dx, dz);
					if (d >= r - 1.1 && d <= r + 0.4) {
						boolean rib = dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz);
						level.setBlock(new BlockPos(fortX + dx, deckY + 20 + dy, fortZ + dz), rib ? copper : glass, 2);
					}
				}
			}
		}
		for (int dy = 27; dy <= 31; dy++) {
			level.setBlock(new BlockPos(fortX, deckY + dy, fortZ), dy == 31 ? light : iron, 2);
		}

		// 5. Open 4 Tall Arched Gateways on Ground Floor + Interior Central Mechanical Axle + Walkable Staircases!
		for (Direction dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
			Direction side = dir.getClockWise();
			for (int step = 13; step <= 17; step++) {
				for (int w = -2; w <= 2; w++) {
					int gx = fortX + dir.getStepX() * step + side.getStepX() * w;
					int gz = fortZ + dir.getStepZ() * step + side.getStepZ() * w;
					for (int dy = 1; dy <= 4; dy++) {
						if (Math.abs(w) == 2 && dy == 4) continue;
						level.setBlock(new BlockPos(gx, deckY + dy, gz), Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		// Central Mechanical Gear Core Pillar rising through Floor 1 & 2
		for (int dy = 1; dy <= 14; dy++) {
			level.setBlock(new BlockPos(fortX, deckY + dy, fortZ), (dy % 3 == 0) ? copper : iron, 2);
			if (dy == 4 || dy == 11) {
				for (int ox = -2; ox <= 2; ox++) level.setBlock(new BlockPos(fortX + ox, deckY + dy, fortZ), copper, 2);
				for (int oz = -2; oz <= 2; oz++) level.setBlock(new BlockPos(fortX, deckY + dy, fortZ + oz), copper, 2);
			}
		}
		// Offering Shrine, Stockpile Chest, Forge & Greenhouse Planter inside the Ground Hall!
		if (primaryTribe != null) {
			BlockPos shrinePos = new BlockPos(fortX, deckY + 1, fortZ - 5);
			level.setBlock(shrinePos, ReltoBlocks.OFFERING_SHRINE.defaultBlockState(), 3);
			if (level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity be) {
				be.configureTribe(primaryTribe.tribeId(), primaryTribe.name());
			}
			com.relto.gameplay.VillagerJobEngine.placeVillageStockpileChest(level, new BlockPos(fortX + 2, deckY + 1, fortZ - 5), cfg, pal, rand);
		}
		level.setBlock(new BlockPos(fortX - 5, deckY + 1, fortZ - 4), Blocks.BLAST_FURNACE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(fortX - 5, deckY + 1, fortZ - 3), Blocks.ANVIL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(fortX - 5, deckY + 1, fortZ - 2), Blocks.SMOKER.defaultBlockState(), 2);
		level.setBlock(new BlockPos(fortX + 5, deckY + 1, fortZ - 4), Blocks.COMPOSTER.defaultBlockState(), 2);
		level.setBlock(new BlockPos(fortX + 5, deckY, fortZ + 2), Blocks.WATER.defaultBlockState(), 2);
		for (int gx = 4; gx <= 6; gx++) {
			for (int gz = 1; gz <= 3; gz++) {
				if (gx == 5 && gz == 2) continue;
				level.setBlock(new BlockPos(fortX + gx, deckY, fortZ + gz), Blocks.FARMLAND.defaultBlockState(), 2);
				level.setBlock(new BlockPos(fortX + gx, deckY + 1, fortZ + gz), (gz % 2 == 0 ? Blocks.CARROTS : Blocks.WHEAT).defaultBlockState(), 2);
			}
		}
		// Clean Walkable Staircase: Floor 1 -> Floor 2 (East side) & Floor 2 -> Floor 3 (West side)!
		for (int s = 0; s < 7; s++) {
			for (int w = 0; w <= 1; w++) {
				level.setBlock(new BlockPos(fortX + 6 + w, deckY + 1 + s, fortZ - 3 + s), stair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
				for (int h = 2; h <= 4; h++) {
					level.setBlock(new BlockPos(fortX + 6 + w, deckY + s + h, fortZ - 3 + s), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
		for (int s = 0; s < 7; s++) {
			for (int w = 0; w <= 1; w++) {
				level.setBlock(new BlockPos(fortX - 5 + w, deckY + 8 + s, fortZ + 3 - s), stair.setValue(StairBlock.FACING, Direction.NORTH), 2);
				for (int h = 2; h <= 4; h++) {
					level.setBlock(new BlockPos(fortX - 5 + w, deckY + 7 + s + h, fortZ + 3 - s), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
		// Furnish 2nd Floor Archive & 3rd Floor Observation Deck with Bookshelves, Lecterns & Treasure Chest!
		for (int ox = -3; ox <= 3; ox++) {
			if (ox == 0) continue;
			level.setBlock(new BlockPos(fortX + ox, deckY + 8, fortZ - 9), Blocks.BOOKSHELF.defaultBlockState(), 2);
			level.setBlock(new BlockPos(fortX + ox, deckY + 9, fortZ - 9), Blocks.BOOKSHELF.defaultBlockState(), 2);
		}
		level.setBlock(new BlockPos(fortX, deckY + 15, fortZ - 4), Blocks.LECTERN.defaultBlockState(), 2);
		BlockPos vaultChest = new BlockPos(fortX, deckY + 15, fortZ + 4);
		level.setBlock(vaultChest, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(vaultChest) instanceof ChestBlockEntity c) {
			c.setItem(0, new ItemStack(Items.COPPER_INGOT, 24));
			c.setItem(1, new ItemStack(Items.GOLD_INGOT, 10));
			c.setItem(2, new ItemStack(Items.DIAMOND, 4));
			c.setItem(3, new ItemStack(Items.SPYGLASS, 1));
			c.setItem(4, new ItemStack(Items.COMPASS, 1));
			c.setItem(5, new ItemStack(ReltoItems.STABILIZER_CRYSTAL, 2));
		}

		// 6. Two Satellite Basalt Pier Outposts at East & West with Boat Slips & Moored Boats!
		for (int sign : new int[]{-1, 1}) {
			int px = fortX + sign * 33;
			int pz = fortZ;
			// Connecting footbridge from ring-track (25) to pier (30)
			for (int bx = 25; bx <= 30; bx++) {
				for (int w = -1; w <= 1; w++) {
					level.setBlock(new BlockPos(fortX + sign * bx, deckY, pz + w), mainStone, 2);
					for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(fortX + sign * bx, deckY + dy, pz + w), Blocks.AIR.defaultBlockState(), 2);
				}
			}
			// Circular stone pier platform + beacon + stair down to sea-level boat slip!
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					if (dx * dx + dz * dz > 18) continue;
					AgeStructureGenerator.fillFoundationDown(level, px + dx, deckY, pz + dz, Blocks.BASALT.defaultBlockState(), 28);
					level.setBlock(new BlockPos(px + dx, deckY, pz + dz), trimStone, 2);
					for (int dy = 1; dy <= 7; dy++) level.setBlock(new BlockPos(px + dx, deckY + dy, pz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
			for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(px, deckY + dy, pz), dy == 5 ? light : copper, 2);
			// Stair down to water-level wooden boat dock
			for (int s = 0; s < 3; s++) {
				level.setBlock(new BlockPos(px, deckY - s, pz + 4 + s), stair.setValue(StairBlock.FACING, Direction.NORTH), 2);
			}
			for (int dx = -2; dx <= 2; dx++) {
				level.setBlock(new BlockPos(px + dx, AgeChunkGenerator.SEA_LEVEL + 1, pz + 7), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 2);
			}
			if (!ruined) {
				var boat = EntityTypes.OAK_CHEST_BOAT.create(level, EntitySpawnReason.STRUCTURE);
				if (boat != null) {
					boat.snapTo(px + 0.5, AgeChunkGenerator.SEA_LEVEL + 0.25, pz + 9.0, 0f, 0f);
					level.addFreshEntity(boat);
				}
			}
		}

		if (layout != null) {
			layout.registerBuilding(new StructureNodeGraph.PlotFootprint(-38, 38, 12, 82, deckY, deckY + 32, 2, "sea_citadel"));
			if (primaryTribe != null) {
				layout.tribeHubNodes.put(primaryTribe.tribeId(), new StructureNodeGraph.ConnectionNode(0, deckY, 32, Direction.NORTH, StructureNodeGraph.NodeKind.PLAZA_HUB, primaryTribe.tribeId()));
			}
		}
	}

	private static void buildOctagonalStory(
		ServerLevel level, int cx, int y0, int cz, int radius, int height,
		BlockState wall, BlockState floor, BlockState accent, BlockState glass, BlockState light,
		boolean foundationDown, boolean groundFloor
	) {
		int cut = (int) Math.round(radius * 1.414);
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				int oct = Math.abs(dx) + Math.abs(dz);
				if (oct > cut) continue;
				int wx = cx + dx, wz = cz + dz;
				boolean outer = Math.abs(dx) == radius || Math.abs(dz) == radius || oct == cut;
				if (foundationDown) {
					AgeStructureGenerator.fillFoundationDown(level, wx, y0, wz, wall, 28);
				}
				level.setBlock(new BlockPos(wx, y0, wz), outer ? accent : floor, 2);
				for (int dy = 1; dy <= height; dy++) {
					BlockPos p = new BlockPos(wx, y0 + dy, wz);
					if (dy == height) {
						level.setBlock(p, outer ? accent : floor, 2);
					} else if (!outer) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else {
						boolean window = (dy >= 2 && dy <= height - 2) && ((Math.abs(dx) <= 2 && Math.abs(dz) == radius)
							|| (Math.abs(dz) <= 2 && Math.abs(dx) == radius));
						boolean cornerRib = (Math.abs(dx) == radius && Math.abs(dz) == cut - radius)
							|| (Math.abs(dz) == radius && Math.abs(dx) == cut - radius);
						if (cornerRib) level.setBlock(p, accent, 2);
						else if (window && !groundFloor) level.setBlock(p, glass, 2);
						else if (dy == height - 1) level.setBlock(p, accent, 2);
						else level.setBlock(p, wall, 2);
					}
				}
				// Warm recessed floor lighting ring
				if (!outer && (dx * dx + dz * dz >= (radius - 4) * (radius - 4)) && (dx % 4 == 0 && dz % 4 == 0)) {
					level.setBlock(new BlockPos(wx, y0, wz), light, 2);
				}
			}
		}
	}

	// =========================================================================
	// 3. CANYON RIVER SANCTUARY (Tomahna — Sculpted Gorge Promenade + Cliffside Observatory!)
	// =========================================================================

	public static void buildCanyonRiverSanctuary(
		ServerLevel level, AgeConfig cfg, AgePalette.BlockPalette pal, AgeConfig.TribeInfo primaryTribe,
		StructureNodeGraph.WorldLayout layout, Random rand
	) {
		int promY = AgeChunkGenerator.SEA_LEVEL + 1; // y = 65 water-level riverside stone promenade!
		int eastY = AgeChunkGenerator.SEA_LEVEL + 9; // y = 73 mid-cliff East pavilions
		int westY = AgeChunkGenerator.SEA_LEVEL + 15; // y = 79 upper-cliff West Domed Observatory!

		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState cutStone = pal.buildPolished().defaultBlockState();
		BlockState warmWall = pal.buildStone().defaultBlockState();
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState copper = Blocks.COPPER_BLOCK.waxed().unaffected().defaultBlockState();
		BlockState copperSlab = pal.buildSlab().defaultBlockState();
		BlockState stair = pal.buildStair().defaultBlockState();
		BlockState woodStair = pal.woodStairBlock().defaultBlockState();
		BlockState wallFence = pal.buildWall().defaultBlockState();
		BlockState glass = Blocks.GLASS_PANE.defaultBlockState();
		BlockState fullGlass = Blocks.GLASS.defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();

		// 1. Curved Water-Level Stone River Promenade along BOTH Canyon Banks (z = 34..88, y = 65)!
		for (int z = 34; z <= 88; z++) {
			int bend = (int) Math.round(Math.sin((z - 62) * 0.045) * 4.0);
			for (int side : new int[]{-1, 1}) {
				for (int w = 7; w <= 12; w++) {
					int px = bend + side * w;
					AgeStructureGenerator.fillFoundationDown(level, px, promY, z, stone, 12);
					level.setBlock(new BlockPos(px, promY, z), w == 7 ? cutStone : stone, 2);
					for (int dy = 1; dy <= 8; dy++) level.setBlock(new BlockPos(px, promY + dy, z), Blocks.AIR.defaultBlockState(), 2);
					// Low riverside parapet & warm lanterns every 8 blocks (leave open at bridge z=60..64 and water-exit stairs!)
					boolean waterExitSlot = (z >= 44 && z <= 46) || (z >= 78 && z <= 80);
					if (w == 7 && Math.abs(z - 62) > 2 && !waterExitSlot) {
						level.setBlock(new BlockPos(px, promY + 1, z), wallFence, 2);
						if (z % 8 == 0) level.setBlock(new BlockPos(px, promY + 2, z), light, 2);
					}
				}
			}
		}

		// 1b. Four Recessed Stone Water-Exit Stairways dipping cleanly into the river so anyone can walk right out!
		for (int exitZ : new int[]{45, 79}) {
			int bend = (int) Math.round(Math.sin((exitZ - 62) * 0.045) * 4.0);
			for (int side : new int[]{-1, 1}) {
				Direction climbOut = (side == 1) ? Direction.EAST : Direction.WEST;
				for (int dz = -1; dz <= 1; dz++) {
					int wz = exitZ + dz;
					// Step 1 underwater (w=6, y=64 -> climbs out), Step 2 flush edge (w=7, y=65)
					int xWater = bend + side * 6;
					int xEdge = bend + side * 7;
					level.setBlock(new BlockPos(xWater, AgeChunkGenerator.SEA_LEVEL - 1, wz), stone, 2);
					level.setBlock(new BlockPos(xWater, AgeChunkGenerator.SEA_LEVEL, wz),
						stair.setValue(StairBlock.FACING, climbOut)
							.setValue(StairBlock.WATERLOGGED, true), 2);
					level.setBlock(new BlockPos(xEdge, promY, wz), stair.setValue(StairBlock.FACING, climbOut), 2);
					level.setBlock(new BlockPos(xEdge, promY + 1, wz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		// 2. Smooth Walkable Arched Stone River Footbridge at z = 60..64 with REAL SANDSTONE_STAIRS on every step!
		int[] archOffsets = {0, 1, 1, 2, 2, 3, 3, 3, 3, 3, 3, 3, 2, 2, 1, 1, 0}; // x = -8..+8 (17 blocks)
		for (int i = 0; i < archOffsets.length; i++) {
			int x = -8 + i;
			int h = archOffsets[i];
			int by = promY + h;
			int prevH = (i > 0) ? archOffsets[i - 1] : 0;
			int nextH = (i + 1 < archOffsets.length) ? archOffsets[i + 1] : 0;
			boolean stepUpEast = (h > prevH);
			boolean stepDownEast = (h > nextH);

			for (int dz = -2; dz <= 2; dz++) {
				int wz = 62 + dz;
				for (int dy = 1; dy <= 6; dy++) level.setBlock(new BlockPos(x, by + dy, wz), Blocks.AIR.defaultBlockState(), 2);
				if (Math.abs(dz) == 2) {
					// Solid stepped stone parapet walls (zero floating gaps underneath!)
					level.setBlock(new BlockPos(x, by - 1, wz), cutStone, 2);
					level.setBlock(new BlockPos(x, by, wz), cutStone, 2);
					level.setBlock(new BlockPos(x, by + 1, wz), wallFence, 2);
					if (x == 0 || Math.abs(x) == 5) level.setBlock(new BlockPos(x, by + 2, wz), light, 2);
				} else if (stepUpEast) {
					level.setBlock(new BlockPos(x, by - 1, wz), stone, 2);
					level.setBlock(new BlockPos(x, by, wz), stair.setValue(StairBlock.FACING, Direction.EAST), 2);
				} else if (stepDownEast) {
					level.setBlock(new BlockPos(x, by - 1, wz), stone, 2);
					level.setBlock(new BlockPos(x, by, wz), stair.setValue(StairBlock.FACING, Direction.WEST), 2);
				} else {
					level.setBlock(new BlockPos(x, by, wz), stone, 2);
				}
			}
		}

		// 3. Ruler-Straight Railed Sandstone Viaduct & Grand Staircase: Arrival Dais South Edge -> East Promenade (9, promY, 34)!
		int daisY = AgeStructureGenerator.computeSafeGroundY(level, 0, 0);
		int daisWalkEnd = ((cfg.resolvedDaisStyle() == DaisStyle.CANTILEVERED) ? 12 : 9) + 5;
		int viaductNorthZ = daisWalkEnd + 1;
		int viaductSouthZ = daisWalkEnd + 3;
		// 3a. Level 3-wide railed sandstone bridge from Dais South Walkway east to the East Rim (x = 9)!
		for (int z = daisWalkEnd; z <= viaductSouthZ; z++) {
			for (int x = -1; x <= 10; x++) {
				if (z < viaductNorthZ && x > 1) continue;
				AgeStructureGenerator.fillFoundationDown(level, x, daisY, z, stone, 16);
				level.setBlock(new BlockPos(x, daisY, z), (z == viaductNorthZ || z == viaductSouthZ) ? cutStone : stone, 2);
				for (int dy = 1; dy <= 7; dy++) level.setBlock(new BlockPos(x, daisY + dy, z), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		for (int x = 2; x <= 10; x++) {
			level.setBlock(new BlockPos(x, daisY + 1, viaductNorthZ), wallFence, 2);
			if (x < 8) level.setBlock(new BlockPos(x, daisY + 1, viaductSouthZ), wallFence, 2);
			if (x == 5 || x == 10) level.setBlock(new BlockPos(x, daisY + 2, viaductNorthZ), light, 2);
		}
		// 3b. Ruler-Straight Grand Sandstone Staircase along x = 8..10 descending from viaduct -> East Promenade (z=35)!
		int drop = Math.max(1, daisY - promY);
		int stairStartZ = viaductSouthZ + 1;
		for (int z = stairStartZ; z <= 35; z++) {
			int stepIdx = z - stairStartZ;
			boolean isStep = (stepIdx >= 0 && stepIdx < drop);
			int sy = isStep ? (daisY - 1 - stepIdx) : promY;
			// Solid stepped side stringers at x=7 & x=11 (ZERO floating wall posts!)
			for (int sideX : new int[]{7, 11}) {
				AgeStructureGenerator.fillFoundationDown(level, sideX, sy, z, cutStone, 16);
				level.setBlock(new BlockPos(sideX, sy, z), cutStone, 2);
				level.setBlock(new BlockPos(sideX, sy + 1, z), wallFence, 2);
				for (int dy = 2; dy <= 9; dy++) level.setBlock(new BlockPos(sideX, sy + dy, z), Blocks.AIR.defaultBlockState(), 2);
				if (z % 5 == 0) level.setBlock(new BlockPos(sideX, sy + 2, z), light, 2);
			}
			for (int wx = 8; wx <= 10; wx++) {
				AgeStructureGenerator.fillFoundationDown(level, wx, sy, z, stone, 16);
				level.setBlock(new BlockPos(wx, sy, z),
					isStep ? stair.setValue(StairBlock.FACING, Direction.NORTH) : stone, 2);
				for (int dy = 1; dy <= 9; dy++) level.setBlock(new BlockPos(wx, sy + dy, z), Blocks.AIR.defaultBlockState(), 2);
			}
		}

		// 4. East Mid-Cliff Covered Timber & Copper Pavilions (x = 13..26, z = 48..76, y = eastY)!
		for (int x = 13; x <= 26; x++) {
			for (int z = 48; z <= 76; z++) {
				AgeStructureGenerator.fillFoundationDown(level, x, eastY, z, stone, 14);
				level.setBlock(new BlockPos(x, eastY, z), (x == 13 || z == 48 || z == 76) ? cutStone : stone, 2);
				for (int dy = 1; dy <= 12; dy++) level.setBlock(new BlockPos(x, eastY + dy, z), Blocks.AIR.defaultBlockState(), 2);
				if (x == 13 && (z < 55 || z > 63)) level.setBlock(new BlockPos(x, eastY + 1, z), wallFence, 2);
			}
		}
		buildCanyonPavilion(level, 19, eastY, 54, 4, 4, warmWall, log, plank, copper, copperSlab, woodStair, glass, pal.doorBlock(), light, rand);
		buildCanyonPavilion(level, 19, eastY, 70, 4, 4, warmWall, log, plank, copper, copperSlab, woodStair, glass, pal.doorBlock(), light, rand);
		if (primaryTribe != null) {
			BlockPos shrinePos = new BlockPos(18, eastY + 1, 62);
			level.setBlock(shrinePos, ReltoBlocks.OFFERING_SHRINE.defaultBlockState(), 3);
			if (level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity be) {
				be.configureTribe(primaryTribe.tribeId(), primaryTribe.name());
			}
			com.relto.gameplay.VillagerJobEngine.placeVillageStockpileChest(level, new BlockPos(18, eastY + 1, 64), cfg, pal, rand);
		}
		// Working Canyon Forge & Terraced Crop Planter on East Terrace so Blacksmiths & Farmers actively harvest!
		level.setBlock(new BlockPos(24, eastY + 1, 60), Blocks.BLAST_FURNACE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(24, eastY + 1, 61), Blocks.ANVIL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(24, eastY + 1, 63), Blocks.COMPOSTER.defaultBlockState(), 2);
		level.setBlock(new BlockPos(22, eastY, 62), Blocks.WATER.defaultBlockState(), 2);
		for (int fx = 21; fx <= 23; fx++) {
			for (int fz = 60; fz <= 64; fz++) {
				if (fx == 22 && fz == 62) continue;
				level.setBlock(new BlockPos(fx, eastY, fz), Blocks.FARMLAND.defaultBlockState(), 2);
				level.setBlock(new BlockPos(fx, eastY + 1, fz), (fz % 2 == 0 ? Blocks.WHEAT : Blocks.CARROTS).defaultBlockState(), 2);
			}
		}
		// Direct Open-Sky Railed Cliff Staircase: East Terrace (y=eastY, z=56) -> East Promenade (y=promY, z=48)!
		int eastDrop = eastY - promY;
		for (int s = 0; s <= eastDrop; s++) {
			int sy = eastY - s;
			int sz = 56 - s;
			boolean isLanding = (s == 0 || s == eastDrop);
			for (int wx = 11; wx <= 13; wx++) {
				AgeStructureGenerator.fillFoundationDown(level, wx, sy, sz, stone, 14);
				level.setBlock(new BlockPos(wx, sy, sz), isLanding ? cutStone : stair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
				// Clear full open sky headroom (ZERO low terracotta overhang!)
				for (int dy = 1; dy <= 12; dy++) level.setBlock(new BlockPos(wx, sy + dy, sz), Blocks.AIR.defaultBlockState(), 2);
			}
			// Solid stepped outer stringer wall at x=10 so parapet posts NEVER float!
			AgeStructureGenerator.fillFoundationDown(level, 10, sy, sz, cutStone, 14);
			level.setBlock(new BlockPos(10, sy, sz), cutStone, 2);
			level.setBlock(new BlockPos(10, sy + 1, sz), wallFence, 2);
			for (int dy = 2; dy <= 12; dy++) level.setBlock(new BlockPos(10, sy + dy, sz), Blocks.AIR.defaultBlockState(), 2);
			if (s == 0 || s == eastDrop || s == eastDrop / 2) {
				level.setBlock(new BlockPos(10, sy + 2, sz), light, 2);
			}
		}

		// 5. West Upper Cliffside Domed Glass-Ribbed Observatory & Main Lodge (x = -30..-11, z = 50..74, y = westY)!
		int obsX = -21, obsZ = 62;
		for (int x = -30; x <= -11; x++) {
			for (int z = 50; z <= 74; z++) {
				AgeStructureGenerator.fillFoundationDown(level, x, westY, z, stone, 20);
				level.setBlock(new BlockPos(x, westY, z), (x == -11) ? cutStone : stone, 2);
				for (int dy = 1; dy <= 16; dy++) level.setBlock(new BlockPos(x, westY + dy, z), Blocks.AIR.defaultBlockState(), 2);
				if (x == -11 && (z < 60 || z > 68)) level.setBlock(new BlockPos(x, westY + 1, z), wallFence, 2);
			}
		}
		// Circular Domed Glass-Ribbed Observatory Room (radius 7)
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				double d = Math.hypot(dx, dz);
				if (d > 7.4) continue;
				int wx = obsX + dx, wz = obsZ + dz;
				level.setBlock(new BlockPos(wx, westY, wz), plank, 2);
				boolean rim = d >= 6.2;
				if (rim) {
					boolean doorway = (dx >= 6 && Math.abs(dz) <= 1);
					for (int dy = 1; dy <= 5; dy++) {
						if (doorway && dy <= 3) continue;
						boolean window = dy == 2 || dy == 3;
						boolean rib = dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz);
						level.setBlock(new BlockPos(wx, westY + dy, wz), rib ? copper : (window ? fullGlass : warmWall), 2);
					}
				}
			}
		}
		// Ribbed Glass-and-Copper Hemispherical Dome (y = westY + 5..westY + 12)
		for (int dy = 0; dy <= 7; dy++) {
			double r = Math.sqrt(Math.max(0.0, 52.0 - dy * dy * 1.1));
			int ri = (int) Math.ceil(r);
			for (int dx = -ri; dx <= ri; dx++) {
				for (int dz = -ri; dz <= ri; dz++) {
					double d = Math.hypot(dx, dz);
					if (d >= r - 1.1 && d <= r + 0.4) {
						boolean rib = dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz);
						level.setBlock(new BlockPos(obsX + dx, westY + 5 + dy, obsZ + dz), rib ? copper : fullGlass, 2);
					}
				}
			}
		}
		// Observatory Study Furnishings
		level.setBlock(new BlockPos(obsX, westY + 1, obsZ), copper, 2);
		level.setBlock(new BlockPos(obsX, westY + 2, obsZ), Blocks.SEA_LANTERN.defaultBlockState(), 2);
		level.setBlock(new BlockPos(obsX - 3, westY + 1, obsZ), Blocks.LECTERN.defaultBlockState(), 2);
		for (int oz = -2; oz <= 2; oz++) {
			level.setBlock(new BlockPos(obsX - 5, westY + 1, obsZ + oz), Blocks.BOOKSHELF.defaultBlockState(), 2);
			level.setBlock(new BlockPos(obsX - 5, westY + 2, obsZ + oz), Blocks.BOOKSHELF.defaultBlockState(), 2);
		}
		BlockPos studyChest = new BlockPos(obsX - 2, westY + 1, obsZ - 3);
		level.setBlock(studyChest, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(studyChest) instanceof ChestBlockEntity c) {
			c.setItem(0, new ItemStack(Items.SPYGLASS, 1));
			c.setItem(1, new ItemStack(Items.BOOK, 6));
			c.setItem(2, new ItemStack(Items.GOLD_INGOT, 8));
			c.setItem(3, new ItemStack(Items.AMETHYST_SHARD, 12));
			c.setItem(4, new ItemStack(ReltoItems.STABILIZER_CRYSTAL, 2));
		}

		// Direct Open-Sky Railed Cliff Staircase: West Observatory Balcony (y=westY, z=68) -> West Promenade (y=promY, z=82)!
		int westDrop = westY - promY;
		for (int s = 0; s <= westDrop; s++) {
			int sy = westY - s;
			int sz = 68 + s;
			boolean isLanding = (s == 0 || s == westDrop);
			for (int wx = -13; wx <= -11; wx++) {
				AgeStructureGenerator.fillFoundationDown(level, wx, sy, sz, stone, 18);
				level.setBlock(new BlockPos(wx, sy, sz), isLanding ? cutStone : stair.setValue(StairBlock.FACING, Direction.NORTH), 2);
				// Clear full open sky headroom (ZERO dark cliff tunnel ceiling!)
				for (int dy = 1; dy <= 16; dy++) level.setBlock(new BlockPos(wx, sy + dy, sz), Blocks.AIR.defaultBlockState(), 2);
			}
			// Solid stepped outer stringer wall at x=-10 so parapet posts NEVER float!
			AgeStructureGenerator.fillFoundationDown(level, -10, sy, sz, cutStone, 18);
			level.setBlock(new BlockPos(-10, sy, sz), cutStone, 2);
			level.setBlock(new BlockPos(-10, sy + 1, sz), wallFence, 2);
			for (int dy = 2; dy <= 16; dy++) level.setBlock(new BlockPos(-10, sy + dy, sz), Blocks.AIR.defaultBlockState(), 2);
			if (s == 0 || s == westDrop || s % 5 == 0) {
				level.setBlock(new BlockPos(-10, sy + 2, sz), light, 2);
			}
		}

		if (layout != null) {
			layout.registerBuilding(new StructureNodeGraph.PlotFootprint(-34, 30, 32, 92, promY, westY + 14, 2, "canyon_sanctuary"));
			if (primaryTribe != null) {
				layout.tribeHubNodes.put(primaryTribe.tribeId(), new StructureNodeGraph.ConnectionNode(9, promY, 35, Direction.NORTH, StructureNodeGraph.NodeKind.PLAZA_HUB, primaryTribe.tribeId()));
			}
		}
	}

	private static void buildCanyonPavilion(
		ServerLevel level, int cx, int y0, int cz, int hw, int hd,
		BlockState wall, BlockState log, BlockState plank, BlockState copper, BlockState copperSlab, BlockState woodStair,
		BlockState glass, Block doorBlock, BlockState light, Random rand
	) {
		for (int dx = -hw; dx <= hw; dx++) {
			for (int dz = -hd; dz <= hd; dz++) {
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), plank, 2);
				boolean edgeX = Math.abs(dx) == hw;
				boolean edgeZ = Math.abs(dz) == hd;
				boolean corner = edgeX && edgeZ;
				for (int dy = 1; dy <= 4; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (!edgeX && !edgeZ) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (corner) {
						level.setBlock(p, log, 2);
					} else if (dy == 4) {
						level.setBlock(p, log, 2); // Clean top timber tie-beam
					} else if ((dy == 2 || dy == 3) && ((edgeX && Math.abs(dz) <= 1 && !(dx == -hw && dz == 0)) || (edgeZ && Math.abs(dx) <= 1))) {
						level.setBlock(p, glass, 2); // Wide framed 2-block scenic canyon windows!
					} else {
						level.setBlock(p, wall, 2);
					}
				}
			}
		}
		// Pitched overhanging timber-and-copper gable roof!
		for (int step = 0; step <= hd + 1; step++) {
			int ry = y0 + 5 + step;
			for (int dx = -(hw + 1); dx <= hw + 1; dx++) {
				int zN = cz - (hd + 1) + step;
				int zS = cz + (hd + 1) - step;
				if (zN < zS) {
					level.setBlock(new BlockPos(cx + dx, ry, zN), woodStair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
					level.setBlock(new BlockPos(cx + dx, ry, zS), woodStair.setValue(StairBlock.FACING, Direction.NORTH), 2);
					if (Math.abs(dx) == hw && step > 0) {
						for (int fz = zN + 1; fz <= zS - 1; fz++) level.setBlock(new BlockPos(cx + dx, ry, fz), wall, 2);
					}
				} else if (zN == zS) {
					level.setBlock(new BlockPos(cx + dx, ry, zN), copperSlab, 2);
				}
			}
		}
		// Proper front West door overlooking the river gorge + clear doorway!
		AgeStructureGenerator.placeDoor(level, new BlockPos(cx - hw, y0 + 1, cz), Direction.EAST, doorBlock);
		level.setBlock(new BlockPos(cx - hw - 1, y0 + 1, cz), Blocks.AIR.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - hw - 1, y0 + 2, cz), Blocks.AIR.defaultBlockState(), 2);
		placeBedSafe(level, cx + 2, y0 + 1, cz + 1, Direction.NORTH);
		level.setBlock(new BlockPos(cx, y0 + 4, cz), light, 2);
		level.setBlock(new BlockPos(cx + 2, y0 + 1, cz - 2), Blocks.BOOKSHELF.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 1, y0 + 1, cz - 2), Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
	}

	// =========================================================================
	// 4. FLOODED CANOPY VILLAGE (World-Native Flooded Wetland + Giant Trees + Boardwalks + Boathouse Lodge!)
	// =========================================================================

	public static void buildChannelwoodBogVillage(
		ServerLevel level, AgeConfig cfg, AgePalette.BlockPalette pal, AgeConfig.TribeInfo primaryTribe,
		StructureNodeGraph.WorldLayout layout, Random rand
	) {
		int walkY = AgeChunkGenerator.SEA_LEVEL + 1; // y = 65 low stilted timber boardwalks just above wetland water!
		int canopyY = walkY + 12; // y = 77 — matches exact 1-turn 2-wide architectural spiral staircase!
		int hubX = 0, hubZ = 56;
		boolean ruined = cfg.isRuinedCivilization();

		// World-native palette so every Flooded Canopy Age reflects its own biome's wood, foliage & stone!
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState leaves = pal.leavesBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState slab = pal.buildSlab().defaultBlockState();
		BlockState stair = pal.woodStairBlock().defaultBlockState();
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();

		// 1. Place Colossal Organic Multi-Tiered Wetland Trees (3 Anchor Trees + 11 Asymmetric Backdrop Giants!)
		int[][] giantTrees = {
			// 3 Primary Anchor Trees (tall 28-block trunks so lush branching crowns soar ABOVE the pitched cabin roofs!)
			{-24, 56, 28, 1},
			{24, 56, 28, 1},
			{0, 88, 29, 1},
			// 11 Varied Organic Backdrop Wetland Trees asymmetrically framing the surrounding bayou
			{-49, 34, 21 + rand.nextInt(7), 0}, {48, 36, 22 + rand.nextInt(6), 0},
			{-56, 74, 24 + rand.nextInt(6), 0}, {58, 72, 23 + rand.nextInt(6), 0},
			{-31, 108, 22 + rand.nextInt(6), 0}, {33, 111, 23 + rand.nextInt(6), 0},
			{-74, 54, 20 + rand.nextInt(7), 0}, {76, 59, 21 + rand.nextInt(6), 0},
			{-18, 28, 19 + rand.nextInt(5), 0}, {19, 31, 18 + rand.nextInt(5), 0},
			{-45, 96, 20 + rand.nextInt(6), 0}
		};
		for (int[] t : giantTrees) {
			boolean isAnchor = (t[3] == 1);
			buildFlaredGiantSwampTree(level, t[0], AgeChunkGenerator.SEA_LEVEL, t[1], t[2], isAnchor, log, leaves, rand);
		}

		// 2. Central Covered Shrine Plaza Deck at (0, walkY, 56) with Pitched Overhanging Pagoda Roof!
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				if (Math.abs(dx) == 5 && Math.abs(dz) == 5) continue;
				level.setBlock(new BlockPos(hubX + dx, walkY, hubZ + dz), plank, 2);
				for (int dy = 1; dy <= 10; dy++) level.setBlock(new BlockPos(hubX + dx, walkY + dy, hubZ + dz), Blocks.AIR.defaultBlockState(), 2);
				boolean edge = Math.abs(dx) == 4 || Math.abs(dz) == 4;
				boolean corner = Math.abs(dx) == 4 && Math.abs(dz) == 4;
				if (corner) {
					AgeStructureGenerator.fillFoundationDown(level, hubX + dx, walkY, hubZ + dz, log, 12);
					for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(hubX + dx, walkY + dy, hubZ + dz), log, 2);
				} else if (edge && Math.abs(dx) <= 4 && Math.abs(dz) <= 4 && Math.abs(dx) > 1 && Math.abs(dz) > 1) {
					level.setBlock(new BlockPos(hubX + dx, walkY + 1, hubZ + dz), fence, 2);
				}
			}
		}
		// Pitched 4-sided overhanging timber hip roof (walkY+5 .. walkY+8) replacing the flat slab box!
		buildPitchedHipRoof(level, hubX, walkY + 5, hubZ, 5, 3, plank, stair, slab);
		level.setBlock(new BlockPos(hubX, walkY + 5, hubZ), plank, 2);
		level.setBlock(new BlockPos(hubX, walkY + 4, hubZ), light, 2);
		if (primaryTribe != null) {
			BlockPos shrinePos = new BlockPos(hubX, walkY + 1, hubZ);
			level.setBlock(shrinePos, ReltoBlocks.OFFERING_SHRINE.defaultBlockState(), 3);
			if (level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity be) {
				be.configureTribe(primaryTribe.tribeId(), primaryTribe.name());
			}
			com.relto.gameplay.VillagerJobEngine.placeVillageStockpileChest(level, new BlockPos(hubX + 2, walkY + 1, hubZ + 2), cfg, pal, rand);
		}

		// 3. Clean Symmetric Stilted Timber Boardwalks (pure timber railings & warm lanterns!)
		int daisWalkEnd = ((cfg.resolvedDaisStyle() == DaisStyle.CANTILEVERED) ? 12 : 9) + 5;
		int daisY = AgeStructureGenerator.computeSafeGroundY(level, 0, 0);
		// North Boardwalk: Arrival Dais South Walkway -> Central Plaza (0, 51)
		buildBogBoardwalk(level, 0, daisWalkEnd + 1, 0, 51, walkY, plank, log, fence, light, ruined);
		// Flush 3-wide Dais-to-Boardwalk transition stairs so there is ZERO 1-block stone drop!
		int daisRise = daisY - walkY;
		if (daisRise >= 1) {
			for (int s = 0; s < daisRise; s++) {
				int sz = daisWalkEnd + daisRise - s;
				int sy = walkY + 1 + s;
				for (int wx = -1; wx <= 1; wx++) {
					level.setBlock(new BlockPos(wx, sy - 1, sz), plank, 2);
					level.setBlock(new BlockPos(wx, sy, sz), stair.setValue(StairBlock.FACING, Direction.NORTH), 2);
					for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(wx, sy + dy, sz), Blocks.AIR.defaultBlockState(), 2);
				}
				for (int side : new int[]{-2, 2}) {
					AgeStructureGenerator.fillFoundationDown(level, side, sy, sz, log, 12);
					level.setBlock(new BlockPos(side, sy, sz), log, 2);
					level.setBlock(new BlockPos(side, sy + 1, sz), fence, 2);
					if (s == daisRise - 1) level.setBlock(new BlockPos(side, sy + 2, sz), light, 2);
				}
			}
		}
		// Keep Dais south landing mouth wide open
		for (int wx = -1; wx <= 1; wx++) {
			for (int dy = 1; dy <= 5; dy++) {
				level.setBlock(new BlockPos(wx, daisY + dy, daisWalkEnd), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		// West, East & South Lower Boardwalks
		buildBogBoardwalk(level, -5, 56, -20, 56, walkY, plank, log, fence, light, ruined);
		buildBogBoardwalk(level, 5, 56, 20, 56, walkY, plank, log, fence, light, ruined);
		buildBogBoardwalk(level, 0, 61, 0, 84, walkY, plank, log, fence, light, ruined);
		// East Boathouse Lodge Boardwalk: East Anchor Tree (28, 56) -> Boathouse West Doorway (35, 56) — ZERO GAP!
		buildBogBoardwalk(level, 28, 56, 35, 56, walkY, plank, log, fence, light, ruined);
		// West Outer-Horizon Boat Launch Pier: West Anchor Tree (-28, 56) -> (-42, 56) with moored Chest Boat!
		buildBogBoardwalk(level, -28, 56, -42, 56, walkY, plank, log, fence, light, ruined);
		if (!ruined) {
			var boat = EntityTypes.OAK_CHEST_BOAT.create(level, EntitySpawnReason.STRUCTURE);
			if (boat != null) {
				boat.snapTo(-44.0, AgeChunkGenerator.SEA_LEVEL + 0.25, 56.5, 90f, 0f);
				level.addFreshEntity(boat);
			}
		}

		// 4. Flush Base Decks + Pitched-Roof Canopy Cabins + Crisp 2-Wide Architectural Spiral Staircases!
		Direction[] cabinBridgeDirs = {Direction.EAST, Direction.WEST, Direction.NORTH};
		for (int i = 0; i < 3; i++) {
			int tx = giantTrees[i][0];
			int tz = giantTrees[i][1];
			// Flush 9x9 ground boardwalk collar wrapped cleanly around each anchor tree!
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) continue; // preserve core trunk
					level.setBlock(new BlockPos(tx + dx, walkY, tz + dz), plank, 2);
					for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(tx + dx, walkY + dy, tz + dz), Blocks.AIR.defaultBlockState(), 2);
					if (Math.abs(dx) == 4 && Math.abs(dz) == 4) {
						AgeStructureGenerator.fillFoundationDown(level, tx + dx, walkY, tz + dz, log, 12);
						level.setBlock(new BlockPos(tx + dx, walkY, tz + dz), log, 2);
						level.setBlock(new BlockPos(tx + dx, walkY + 1, tz + dz), fence, 2);
						level.setBlock(new BlockPos(tx + dx, walkY + 2, tz + dz), light, 2);
					}
				}
			}
			buildCanopyTreeCabin(level, tx, canopyY, tz, cabinBridgeDirs[i], plank, log, fence, slab, stair, light, rand);
			// Build architectural 2-wide spiral staircase AFTER cabin so top stairwell cutout & guardrails stay spotless!
			buildTreeSpiralStaircase(level, tx, walkY, tz, canopyY, plank, stair, fence, log, light);
		}

		// 5. Aerial Sky-Bridges connecting the 3 Canopy Cabins + OPEN 5x5 T-Junction Deck (ZERO blocking fences!)
		buildBogBoardwalk(level, -18, 56, 18, 56, canopyY, plank, log, fence, light, ruined);
		buildBogBoardwalk(level, 0, 56, 0, 82, canopyY, plank, log, fence, light, ruined);
		// Carve crisp open 5x5 timber T-junction deck at (0, canopyY, 56) — clears ALL blocking cross-railings!
		carveBoardwalkJunction(level, 0, canopyY, 56, plank, log, fence, light, false, true, true, true);
		// Ensure all 3 aerial sky-bridge -> cabin portals are 100% unobstructed 3-wide × 4-high entries!
		clearBridgePortal(level, -18, canopyY, 56, true, plank);
		clearBridgePortal(level, 18, canopyY, 56, true, plank);
		clearBridgePortal(level, 0, canopyY, 82, false, plank);

		// 6. Purposeful Waterside Boathouse & Watchtower Lodge at (39, walkY, 56) — Flush West Doorway, Pitched Roof & Solid Boat Slip!
		buildWatersideBoathouseLodge(level, 39, walkY, 56, pal, stone, log, plank, fence, slab, stair, light, ruined, rand);

		// 7. Living Bayou Flora: Organic Smaller Hummock Trees, Floating Lily Pads & Wetland Reeds!
		populateWetlandFlora(level, log, leaves, rand);

		if (layout != null) {
			layout.registerBuilding(new StructureNodeGraph.PlotFootprint(-45, 48, 14, 98, walkY, canopyY + 12, 2, "flooded_canopy"));
			if (primaryTribe != null) {
				layout.tribeHubNodes.put(primaryTribe.tribeId(), new StructureNodeGraph.ConnectionNode(0, walkY, 51, Direction.NORTH, StructureNodeGraph.NodeKind.PLAZA_HUB, primaryTribe.tribeId()));
			}
		}
	}

	/**
	 * Builds a crisp 4-sided overhanging pitched hip roof using directional StairBlocks (zero flat boxes!).
	 */
	private static void buildPitchedHipRoof(
		ServerLevel level, int cx, int baseY, int cz, int startRad, int tiers,
		BlockState plank, BlockState stair, BlockState slab
	) {
		for (int t = 0; t < tiers; t++) {
			int r = startRad - t;
			int ry = baseY + t;
			if (r <= 0) break;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					boolean onRim = Math.abs(dx) == r || Math.abs(dz) == r;
					if (!onRim) {
						// Fill solid ceiling deck only on the inner underside of higher tiers (avoid blocking trunks!)
						if (t > 0 && (Math.abs(dx) > 1 || Math.abs(dz) > 1)) {
							level.setBlock(new BlockPos(cx + dx, ry - 1, cz + dz), plank, 2);
						}
						continue;
					}
					Direction face;
					if (dz == -r) face = Direction.SOUTH;
					else if (dz == r) face = Direction.NORTH;
					else if (dx == -r) face = Direction.EAST;
					else face = Direction.WEST;
					level.setBlock(new BlockPos(cx + dx, ry, cz + dz), stair.setValue(StairBlock.FACING, face), 2);
				}
			}
		}
		int topR = Math.max(1, startRad - tiers);
		int topY = baseY + tiers;
		for (int dx = -topR; dx <= topR; dx++) {
			for (int dz = -topR; dz <= topR; dz++) {
				if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && startRad >= 7) continue; // Keep giant 3x3 trunk intact on tree cabins!
				level.setBlock(new BlockPos(cx + dx, topY - 1, cz + dz), plank, 2);
				level.setBlock(new BlockPos(cx + dx, topY, cz + dz), slab, 2);
			}
		}
	}

	/**
	 * Carves an open 5x5 timber boardwalk junction deck AFTER laying intersecting boardwalks/sky-bridges
	 * so crossing railings NEVER block movement through a T-junction or 4-way crossing!
	 */
	private static void carveBoardwalkJunction(
		ServerLevel level, int cx, int y, int cz,
		BlockState plank, BlockState log, BlockState fence, BlockState light,
		boolean openNorth, boolean openSouth, boolean openEast, boolean openWest
	) {
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
				level.setBlock(new BlockPos(cx + dx, y, cz + dz), corner ? log : plank, 2);
				for (int dy = 1; dy <= 4; dy++) {
					level.setBlock(new BlockPos(cx + dx, y + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
				if (corner) {
					level.setBlock(new BlockPos(cx + dx, y + 1, cz + dz), fence, 2);
					level.setBlock(new BlockPos(cx + dx, y + 2, cz + dz), light, 2);
				} else if (dz == -2 && !openNorth) {
					level.setBlock(new BlockPos(cx + dx, y + 1, cz + dz), fence, 2);
				} else if (dz == 2 && !openSouth) {
					level.setBlock(new BlockPos(cx + dx, y + 1, cz + dz), fence, 2);
				} else if (dx == 2 && !openEast) {
					level.setBlock(new BlockPos(cx + dx, y + 1, cz + dz), fence, 2);
				} else if (dx == -2 && !openWest) {
					level.setBlock(new BlockPos(cx + dx, y + 1, cz + dz), fence, 2);
				}
			}
		}
		// Clear 1 extra block into each open bridge mouth so zero end-cap rail stubs remain!
		if (openNorth) clearBridgeMouth(level, cx, y, cz - 3, true, plank);
		if (openSouth) clearBridgeMouth(level, cx, y, cz + 3, true, plank);
		if (openEast) clearBridgeMouth(level, cx + 3, y, cz, false, plank);
		if (openWest) clearBridgeMouth(level, cx - 3, y, cz, false, plank);
	}

	private static void clearBridgeMouth(ServerLevel level, int cx, int y, int cz, boolean spanX, BlockState plank) {
		for (int w = -1; w <= 1; w++) {
			int px = spanX ? cx + w : cx;
			int pz = spanX ? cz : cz + w;
			level.setBlock(new BlockPos(px, y, pz), plank, 2);
			for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(px, y + dy, pz), Blocks.AIR.defaultBlockState(), 2);
		}
	}

	private static void clearBridgePortal(ServerLevel level, int cx, int y, int cz, boolean alongX, BlockState plank) {
		for (int d = -1; d <= 1; d++) {
			for (int w = -1; w <= 1; w++) {
				int px = alongX ? cx + d : cx + w;
				int pz = alongX ? cz + w : cz + d;
				level.setBlock(new BlockPos(px, y, pz), plank, 2);
				for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(px, y + dy, pz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
	}

	/**
	 * Grows a colossal organic flared-root wetland tree with angled spreading boughs, asymmetric multi-tiered
	 * foliage clusters, and natural hanging leaf drapes (replaces uniform sphere/lollipop trees!).
	 */
	private static void buildFlaredGiantSwampTree(
		ServerLevel level, int cx, int waterY, int cz, int height, boolean isAnchor,
		BlockState log, BlockState leaves, Random rand
	) {
		// 1. Sturdy 3x3 core trunk + organic flared buttress roots plunging down into the bog floor
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				double d = Math.hypot(dx, dz);
				boolean core = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
				boolean buttress = (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz)) && d <= 4.3;
				if (core) {
					AgeStructureGenerator.fillFoundationDown(level, cx + dx, waterY, cz + dz, log, 10);
					for (int dy = 0; dy < height; dy++) {
						level.setBlock(new BlockPos(cx + dx, waterY + dy, cz + dz), log, 2);
					}
				} else if (buttress) {
					// On Anchor Trees, keep buttress roots flush at/below walkY so they never jut through the collar floor!
					int rootH = isAnchor ? 1 : Math.max(1, 5 - (int) Math.round(d));
					AgeStructureGenerator.fillFoundationDown(level, cx + dx, waterY, cz + dz, log, 10);
					for (int dy = 0; dy <= rootH; dy++) {
						level.setBlock(new BlockPos(cx + dx, waterY + dy, cz + dz), log, 2);
					}
				}
			}
		}

		// 2. Sweeping organic timber boughs radiating outward into asymmetric canopy sub-crowns!
		int crownY = waterY + height;
		int minLeafY = isAnchor ? (waterY + 23) : (crownY - 6); // Keep anchor cabin roofs 100% clear of leaves!
		int branchCount = 5 + rand.nextInt(3);
		double baseAngle = rand.nextDouble() * Math.PI * 2.0;
		// Central upper crown cluster
		placeOrganicLeafCluster(level, cx, crownY + 2, cz, 5, 3, minLeafY, leaves, rand);
		for (int b = 0; b < branchCount; b++) {
			double ang = baseAngle + (b * Math.PI * 2.0 / branchCount) + (rand.nextDouble() - 0.5) * 0.45;
			int len = 5 + rand.nextInt(4);
			int startDy = -3 + rand.nextInt(3);
			int rise = 1 + rand.nextInt(3);
			int endX = cx, endY = crownY + startDy, endZ = cz;
			for (int s = 1; s <= len; s++) {
				int bx = cx + (int) Math.round(Math.cos(ang) * s);
				int bz = cz + (int) Math.round(Math.sin(ang) * s);
				int by = crownY + startDy + (s * rise) / len;
				level.setBlock(new BlockPos(bx, by, bz), log, 2);
				if (s <= len - 2) level.setBlock(new BlockPos(bx, by - 1, bz), log, 2);
				endX = bx;
				endY = by;
				endZ = bz;
			}
			int subRad = 3 + rand.nextInt(3);
			placeOrganicLeafCluster(level, endX, endY + 1, endZ, subRad, 2, minLeafY, leaves, rand);
		}
	}

	private static void placeOrganicLeafCluster(
		ServerLevel level, int cx, int cy, int cz, int radH, int radV, int minLeafY, BlockState leaves, Random rand
	) {
		for (int dy = -radV; dy <= radV; dy++) {
			int wy = cy + dy;
			if (wy < minLeafY) continue;
			double layerScale = 1.0 - (Math.abs(dy) / (double) (radV + 1.4));
			int r = Math.max(1, (int) Math.round(radH * layerScale));
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					double dist = Math.hypot(dx, dz);
					if (dist > r + 0.35) continue;
					if (dist > r - 0.5 && rand.nextInt(3) == 0) continue; // Soft organic dappled rim!
					BlockPos p = new BlockPos(cx + dx, wy, cz + dz);
					if (level.getBlockState(p).isAir()) {
						level.setBlock(p, leaves, 2);
					}
					// Occasional natural hanging willow/swamp foliage drapes along the outer canopy rim!
					if (dy == -radV + 1 && dist >= r - 1.2 && rand.nextInt(7) == 0) {
						int drapeLen = 1 + rand.nextInt(3);
						for (int d = 1; d <= drapeLen; d++) {
							if (wy - d < minLeafY) break;
							BlockPos dp = new BlockPos(cx + dx, wy - d, cz + dz);
							if (level.getBlockState(dp).isAir()) level.setBlock(dp, leaves, 2);
							else break;
						}
					}
				}
			}
		}
	}

	/**
	 * Enriches the flooded wetland bog with smaller asymmetric hummock trees, floating lily pads, and reeds
	 * so the surrounding water feels like a lush living bayou from both boardwalk and aerial views!
	 */
	private static void populateWetlandFlora(ServerLevel level, BlockState log, BlockState leaves, Random rand) {
		int sea = AgeChunkGenerator.SEA_LEVEL;
		BlockState lily = Blocks.LILY_PAD.defaultBlockState();
		BlockState cane = Blocks.SUGAR_CANE.defaultBlockState();
		BlockState moss = Blocks.MOSS_CARPET.defaultBlockState();

		// 1. Scatter 16 organic smaller wetland trees on dry mossy hummocks around the outer bog!
		for (int i = 0; i < 42; i++) {
			double ang = rand.nextDouble() * Math.PI * 2.0;
			double dist = 34.0 + rand.nextDouble() * 48.0;
			int tx = (int) Math.round(Math.cos(ang) * dist);
			int tz = 56 + (int) Math.round(Math.sin(ang) * dist);
			// Stay well clear of Dais, main boardwalks, anchor trees & Boathouse Lodge!
			if (Math.hypot(tx, tz) < 22) continue;
			if (Math.abs(tx) < 7 && tz >= 10 && tz <= 96) continue;
			if (Math.abs(tz - 56) < 10 && tx >= -46 && tx <= 50) continue;
			int surfY = AgeStructureGenerator.computeSafeGroundY(level, tx, tz);
			if (surfY > sea + 5) continue;
			BlockPos ground = new BlockPos(tx, sea, tz);
			BlockState gState = level.getBlockState(ground);
			if (gState.is(Blocks.WATER) || gState.isAir()) continue;
			// Grow a graceful slender 1x1 crooked wetland tree!
			int h = 6 + rand.nextInt(5);
			int leanX = rand.nextInt(3) - 1;
			int leanZ = rand.nextInt(3) - 1;
			int topX = tx, topZ = tz;
			for (int dy = 1; dy <= h; dy++) {
				if (dy == h / 2) { topX += leanX; topZ += leanZ; }
				level.setBlock(new BlockPos(topX, sea + dy, topZ), log, 2);
			}
			placeOrganicLeafCluster(level, topX, sea + h, topZ, 3, 2, sea + 4, leaves, rand);
		}

		// 2. Scatter floating Lily Pads across open wetland water + Sugar Cane & Moss Carpets on hummock edges!
		for (int i = 0; i < 240; i++) {
			int wx = -72 + rand.nextInt(145);
			int wz = 14 + rand.nextInt(108);
			if (Math.abs(wx) <= 5 && wz >= 10 && wz <= 92) continue;
			if (Math.abs(wz - 56) <= 6 && wx >= -46 && wx <= 48) continue;
			BlockPos waterPos = new BlockPos(wx, sea, wz);
			BlockPos abovePos = waterPos.above();
			if (level.getBlockState(waterPos).is(Blocks.WATER) && level.getBlockState(abovePos).isAir()) {
				level.setBlock(abovePos, lily, 2);
			} else if (level.getBlockState(waterPos).isSolidRender() && level.getBlockState(abovePos).isAir()) {
				boolean adjWater = level.getBlockState(waterPos.north()).is(Blocks.WATER)
					|| level.getBlockState(waterPos.south()).is(Blocks.WATER)
					|| level.getBlockState(waterPos.east()).is(Blocks.WATER)
					|| level.getBlockState(waterPos.west()).is(Blocks.WATER);
				if (adjWater && rand.nextInt(3) == 0) {
					int caneH = 2 + rand.nextInt(2);
					for (int c = 0; c < caneH; c++) {
						if (level.getBlockState(abovePos.above(c)).isAir()) level.setBlock(abovePos.above(c), cane, 2);
					}
				} else if (rand.nextInt(4) == 0) {
					level.setBlock(abovePos, moss, 2);
				}
			}
		}
	}

	private static void buildBogBoardwalk(
		ServerLevel level, int x1, int z1, int x2, int z2, int y,
		BlockState plank, BlockState log, BlockState fence, BlockState light, boolean ruined
	) {
		int dx = Integer.compare(x2, x1);
		int dz = Integer.compare(z2, z1);
		int steps = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1));
		boolean alongX = Math.abs(x2 - x1) >= Math.abs(z2 - z1);
		for (int s = 0; s <= steps; s++) {
			int cx = x1 + dx * s;
			int cz = z1 + dz * s;
			for (int w = -1; w <= 1; w++) {
				int px = alongX ? cx : cx + w;
				int pz = alongX ? cz + w : cz;
				for (int h = 1; h <= 4; h++) level.setBlock(new BlockPos(px, y + h, pz), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(px, y, pz), plank, 2);
			}
			// Clean symmetric wooden fence railings & stilt posts (NO copper water-pipe!)
			for (int side : new int[]{-2, 2}) {
				int rx = alongX ? cx : cx + side;
				int rz = alongX ? cz + side : cz;
				if (s % 5 == 0) {
					if (y <= AgeChunkGenerator.SEA_LEVEL + 3) {
						AgeStructureGenerator.fillFoundationDown(level, rx, y, rz, log, 12);
					}
					level.setBlock(new BlockPos(rx, y, rz), log, 2);
					level.setBlock(new BlockPos(rx, y + 1, rz), fence, 2);
					if (!ruined && side == 2 && s % 10 == 0) {
						level.setBlock(new BlockPos(rx, y + 2, rz), light, 2);
					}
				} else {
					level.setBlock(new BlockPos(rx, y, rz), plank, 2);
					level.setBlock(new BlockPos(rx, y + 1, rz), fence, 2);
				}
			}
		}
	}

	/**
	 * Builds a crisp, architectural, 2-block-wide (r = 2 & r = 3) wrap-around Spiral Staircase around the 3x3 tree trunk:
	 * - Four straight 3-step StairBlock flights (+3 rise per side = 12 blocks per exact revolution!)
	 * - Three flat 2x2 corner landings (SE, NE, NW) with corner lantern posts — ZERO jagged corner steps!
	 * - Top West flight arrives DEAD-FLUSH onto the Canopy Cabin's SW floor (y = targetY) with a neat fenced stairwell guard!
	 */
	private static void buildTreeSpiralStaircase(
		ServerLevel level, int cx, int startY, int cz, int targetY,
		BlockState plank, BlockState stair, BlockState fence, BlockState log, BlockState light
	) {
		int y = startY;

		// Flight 1 (South, climbing EAST): x = -1, 0, 1 across z = 2 & 3 (y = startY+1 .. startY+3)
		for (int i = 0; i < 3; i++) {
			y++;
			placeSpiralStep(level, cx - 1 + i, y, cz + 2, Direction.EAST, plank, stair);
			placeSpiralStep(level, cx - 1 + i, y, cz + 3, Direction.EAST, plank, stair);
		}
		// Landing 1 (SE 2x2 flat deck: x = 2..3, z = 2..3 at y = startY+3)
		placeSpiralLanding(level, cx + 2, y, cz + 2, cx + 4, cz + 4, plank, log, fence, light);

		// Flight 2 (East, climbing NORTH): z = 1, 0, -1 across x = 2 & 3 (y = startY+4 .. startY+6)
		for (int i = 0; i < 3; i++) {
			y++;
			placeSpiralStep(level, cx + 2, y, cz + 1 - i, Direction.NORTH, plank, stair);
			placeSpiralStep(level, cx + 3, y, cz + 1 - i, Direction.NORTH, plank, stair);
		}
		// Landing 2 (NE 2x2 flat deck: x = 2..3, z = -3..-2 at y = startY+6)
		placeSpiralLanding(level, cx + 2, y, cz - 3, cx + 4, cz - 4, plank, log, fence, light);

		// Flight 3 (North, climbing WEST): x = 1, 0, -1 across z = -2 & -3 (y = startY+7 .. startY+9)
		for (int i = 0; i < 3; i++) {
			y++;
			placeSpiralStep(level, cx + 1 - i, y, cz - 2, Direction.WEST, plank, stair);
			placeSpiralStep(level, cx + 1 - i, y, cz - 3, Direction.WEST, plank, stair);
		}
		// Landing 3 (NW 2x2 flat deck: x = -3..-2, z = -3..-2 at y = startY+9)
		placeSpiralLanding(level, cx - 3, y, cz - 3, cx - 4, cz - 4, plank, log, fence, light);

		// Flight 4 (West, climbing SOUTH): z = -1, 0, 1 across x = -2 & -3 (y = startY+10 .. startY+12 = targetY!)
		for (int i = 0; i < 3; i++) {
			y++;
			placeSpiralStep(level, cx - 2, y, cz - 1 + i, Direction.SOUTH, plank, stair);
			placeSpiralStep(level, cx - 3, y, cz - 1 + i, Direction.SOUTH, plank, stair);
		}

		// Ensure generous 4-block headroom & clean rectangular cabin floor opening over NW landing + West ascent!
		for (int ox = -3; ox <= -2; ox++) {
			for (int oz = -3; oz <= 0; oz++) {
				for (int hy = targetY; hy <= targetY + 4; hy++) {
					BlockPos p = new BlockPos(cx + ox, hy, cz + oz);
					// Preserve the actual stairs we just placed at hy < targetY, clear cabin floor at targetY+!
					if (hy >= targetY) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
		// Extra headroom clear over top North step (-1, -3..-2) so you never clip the cabin floor turning NW!
		for (int oz = -3; oz <= -2; oz++) {
			level.setBlock(new BlockPos(cx - 1, targetY, cz + oz), Blocks.AIR.defaultBlockState(), 2);
			for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(cx - 1, targetY + dy, cz + oz), Blocks.AIR.defaultBlockState(), 2);
		}
		// Neat timber safety railing along the cabin floor stairwell cutout (leaves South exit z=+2 wide open!)
		for (int oz = -4; oz <= 0; oz++) {
			level.setBlock(new BlockPos(cx - 4, targetY + 1, cz + oz), fence, 2);
		}
		for (int ox = -3; ox <= -1; ox++) {
			level.setBlock(new BlockPos(cx + ox, targetY + 1, cz - 4), fence, 2);
		}
		// Guarantee flat unobstructed SW landing right off the top West stair at (x = -3..-2, z = 2..3, y = targetY)!
		for (int ox = -3; ox <= -2; ox++) {
			for (int oz = 2; oz <= 3; oz++) {
				level.setBlock(new BlockPos(cx + ox, targetY, cz + oz), plank, 2);
				for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(cx + ox, targetY + dy, cz + oz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
	}

	private static void placeSpiralStep(
		ServerLevel level, int x, int y, int z, Direction facing, BlockState plank, BlockState stair
	) {
		level.setBlock(new BlockPos(x, y - 1, z), plank, 2);
		level.setBlock(new BlockPos(x, y, z), stair.setValue(StairBlock.FACING, facing), 2);
		for (int dy = 1; dy <= 4; dy++) {
			level.setBlock(new BlockPos(x, y + dy, z), Blocks.AIR.defaultBlockState(), 2);
		}
	}

	private static void placeSpiralLanding(
		ServerLevel level, int minX, int y, int minZ, int postX, int postZ,
		BlockState plank, BlockState log, BlockState fence, BlockState light
	) {
		for (int dx = 0; dx <= 1; dx++) {
			for (int dz = 0; dz <= 1; dz++) {
				level.setBlock(new BlockPos(minX + dx, y, minZ + dz), plank, 2);
				for (int dy = 1; dy <= 4; dy++) {
					level.setBlock(new BlockPos(minX + dx, y + dy, minZ + dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
		level.setBlock(new BlockPos(postX, y, postZ), log, 2);
		level.setBlock(new BlockPos(postX, y + 1, postZ), fence, 2);
		level.setBlock(new BlockPos(postX, y + 2, postZ), light, 2);
	}

	/**
	 * Roomy 13x13 Elevated Canopy Tree Cabin with framed panoramic glass-pane windows, open sky-bridge portals,
	 * and a pitched overhanging timber hip roof wrapping cleanly around the giant 3x3 tree trunk!
	 */
	private static void buildCanopyTreeCabin(
		ServerLevel level, int cx, int y0, int cz, Direction bridgeDir,
		BlockState plank, BlockState log, BlockState fence, BlockState slab, BlockState stair, BlockState light, Random rand
	) {
		int r = 6;
		BlockState glass = Blocks.GLASS_PANE.defaultBlockState();
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) continue; // Keep giant trunk intact!
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), plank, 2);
				for (int dy = 1; dy <= 9; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);

				boolean onN = dz == -r, onS = dz == r, onW = dx == -r, onE = dx == r;
				boolean edge = onN || onS || onW || onE;
				boolean corner = (onN || onS) && (onW || onE);
				boolean midPost = edge && ((Math.abs(dx) == 2 && (onN || onS)) || (Math.abs(dz) == 2 && (onW || onE)));
				boolean bridgeMouth = (bridgeDir == Direction.NORTH && onN && Math.abs(dx) <= 1)
					|| (bridgeDir == Direction.SOUTH && onS && Math.abs(dx) <= 1)
					|| (bridgeDir == Direction.EAST && onE && Math.abs(dz) <= 1)
					|| (bridgeDir == Direction.WEST && onW && Math.abs(dz) <= 1);

				if (corner || midPost) {
					for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), log, 2);
				} else if (edge && !bridgeMouth) {
					boolean windowSlot = ((onN || onS) && (Math.abs(dx) <= 1 || Math.abs(dx) == 4))
						|| ((onW || onE) && (Math.abs(dz) <= 1 || Math.abs(dz) == 4));
					level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz), plank, 2);
					if (windowSlot) {
						level.setBlock(new BlockPos(cx + dx, y0 + 2, cz + dz), glass, 2);
						level.setBlock(new BlockPos(cx + dx, y0 + 3, cz + dz), glass, 2);
					} else {
						level.setBlock(new BlockPos(cx + dx, y0 + 2, cz + dz), plank, 2);
						level.setBlock(new BlockPos(cx + dx, y0 + 3, cz + dz), plank, 2);
					}
					level.setBlock(new BlockPos(cx + dx, y0 + 4, cz + dz), plank, 2);
				} else if (bridgeMouth) {
					// Clean framed timber archway over the sky-bridge entrance!
					level.setBlock(new BlockPos(cx + dx, y0 + 4, cz + dz), plank, 2);
				}
			}
		}

		// Pitched overhanging 4-sided timber hip roof (y0+5 .. y0+8) wrapping around the giant trunk!
		buildPitchedHipRoof(level, cx, y0 + 5, cz, r + 1, 4, plank, stair, slab);

		// Cozy furnishings tucked on the East/SE side (completely clear of the NW/West spiral stairwell!)
		level.setBlock(new BlockPos(cx + 4, y0 + 4, cz + 4), light, 2);
		level.setBlock(new BlockPos(cx - 4, y0 + 4, cz + 4), light, 2);
		level.setBlock(new BlockPos(cx + 4, y0 + 4, cz - 4), light, 2);
		placeBedSafe(level, cx + 4, y0 + 1, cz - 4, Direction.SOUTH);
		level.setBlock(new BlockPos(cx + 4, y0 + 1, cz + 4), Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 3, y0 + 1, cz + 4), Blocks.BOOKSHELF.defaultBlockState(), 2);
		BlockPos chest = new BlockPos(cx + 4, y0 + 1, cz + 3);
		level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chest) instanceof ChestBlockEntity c) {
			c.setItem(0, new ItemStack(Items.SPRUCE_PLANKS, 16));
			c.setItem(1, new ItemStack(Items.COOKED_SALMON, 6));
			c.setItem(2, new ItemStack(Items.EMERALD, 4 + rand.nextInt(4)));
			c.setItem(3, new ItemStack(Items.COPPER_INGOT, 8));
		}
	}

	/**
	 * Purposeful 2-Story Waterside Boathouse & Watchtower Lodge:
	 * - Meets the East boardwalk dead-flush at its West doorway (x = cx - 4, z = cz) with ZERO gap!
	 * - Clean 3-wide framed glass-pane windows on North, East & South walls (ZERO exterior pillar obstructing any window!).
	 * - Pitched overhanging timber gable roof over the 2nd-story Lookout Deck.
	 * - Grounded South Covered Boat Slip with continuous solid log corner piers (ZERO floating gap!) & pitched gable roof!
	 */
	private static void buildWatersideBoathouseLodge(
		ServerLevel level, int cx, int y0, int cz, AgePalette.BlockPalette pal,
		BlockState stone, BlockState log, BlockState plank, BlockState fence, BlockState slab, BlockState stair, BlockState light,
		boolean ruined, Random rand
	) {
		int hw = 4, hd = 4;
		BlockState glass = Blocks.GLASS_PANE.defaultBlockState();

		// 1. Sturdy Stilt Pier Foundation & 2-Story Timber Lodge (Ground y0..y0+4, Lookout Deck y0+5..y0+8)
		for (int dx = -hw; dx <= hw; dx++) {
			for (int dz = -hd; dz <= hd; dz++) {
				boolean wallX = Math.abs(dx) == hw;
				boolean wallZ = Math.abs(dz) == hd;
				boolean wall = wallX || wallZ;
				boolean corner = wallX && wallZ;
				if (corner || (wall && ((dx + dz) & 1) == 0)) {
					AgeStructureGenerator.fillFoundationDown(level, cx + dx, y0, cz + dz, log, 14);
				}
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), wall ? stone : plank, 2);
				for (int dy = 1; dy <= 14; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == 5) {
						level.setBlock(p, wall ? log : plank, 2); // 2nd-story Lookout Deck floor
					} else if (dy > 5 && dy <= 8) {
						// Open-air covered Lookout Deck on 2nd story
						if (corner) {
							level.setBlock(p, log, 2);
						} else if (wall && dy == 6) {
							level.setBlock(p, fence, 2);
						} else {
							level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
						}
					} else if (dy >= 9) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (!wall) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (corner) {
						level.setBlock(p, log, 2);
					} else if ((dy == 2 || dy == 3)
						&& ((wallZ && Math.abs(dx) <= 1) || (dx == hw && Math.abs(dz) <= 1))) {
						// Crisp 3-block-wide unobstructed panoramic glass-pane windows on North, South & East walls!
						level.setBlock(p, glass, 2);
					} else {
						level.setBlock(p, dy == 1 ? stone : (dy == 4 ? log : plank), 2);
					}
				}
			}
		}

		// 1b. Pitched Overhanging Timber Gable Roof over the 2nd-story Lookout Deck (y0 + 9 .. y0 + 13)!
		for (int step = 0; step <= hd + 1; step++) {
			int ry = y0 + 9 + step;
			int zN = cz - (hd + 1) + step;
			int zS = cz + (hd + 1) - step;
			for (int dx = -(hw + 1); dx <= hw + 1; dx++) {
				if (zN < zS) {
					level.setBlock(new BlockPos(cx + dx, ry, zN), stair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
					level.setBlock(new BlockPos(cx + dx, ry, zS), stair.setValue(StairBlock.FACING, Direction.NORTH), 2);
					if (Math.abs(dx) == hw && step > 0) {
						for (int fz = zN + 1; fz <= zS - 1; fz++) level.setBlock(new BlockPos(cx + dx, ry, fz), plank, 2);
					}
				} else if (zN == zS) {
					level.setBlock(new BlockPos(cx + dx, ry, zN), slab, 2);
				}
			}
		}

		// 2. Real West Entrance Door flush with the East Boardwalk (ZERO gap!) + clear threshold!
		AgeStructureGenerator.placeDoor(level, new BlockPos(cx - hw, y0 + 1, cz), Direction.EAST, pal.doorBlock());
		level.setBlock(new BlockPos(cx - hw, y0, cz), plank, 2);
		level.setBlock(new BlockPos(cx - hw - 1, y0, cz), plank, 2);
		for (int dy = 1; dy <= 3; dy++) {
			level.setBlock(new BlockPos(cx - hw - 1, y0 + dy, cz), Blocks.AIR.defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx - hw + 1, y0 + dy, cz), Blocks.AIR.defaultBlockState(), 2);
		}

		// 3. Purposeful Lodge Furnishings (Smoker, Barrels, Crafting Table, Bed, Supply Chest & Lookout Ladder!)
		level.setBlock(new BlockPos(cx + 2, y0 + 1, cz - 3), Blocks.SMOKER.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 1, y0 + 1, cz - 3), Blocks.BARREL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx, y0 + 1, cz - 3), Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
		placeBedSafe(level, cx + 2, y0 + 1, cz + 2, Direction.WEST);
		BlockPos chest = new BlockPos(cx - 1, y0 + 1, cz - 3);
		level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chest) instanceof ChestBlockEntity c) {
			c.setItem(0, new ItemStack(Items.COOKED_SALMON, 8 + rand.nextInt(6)));
			c.setItem(1, new ItemStack(Items.FISHING_ROD, 1));
			c.setItem(2, new ItemStack(Items.SPYGLASS, 1));
			c.setItem(3, new ItemStack(Items.EMERALD, 6 + rand.nextInt(5)));
			c.setItem(4, new ItemStack(Items.IRON_INGOT, 8));
			c.setItem(5, new ItemStack(Items.COMPASS, 1));
		}
		level.setBlock(new BlockPos(cx, y0 + 4, cz), light, 2);
		level.setBlock(new BlockPos(cx, y0 + 11, cz), light, 2);
		// Continuous interior ladder up to the 2nd-story Lookout Deck (placed at cz - 2 so East window stays wide open!)
		for (int dy = 1; dy <= 5; dy++) {
			level.setBlock(new BlockPos(cx + hw - 1, y0 + dy, cz - 2), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST), 2);
		}

		// 4. Solidly Grounded South Covered Boat Slip (dx = -3..3, dz = 5..9 — posts sit OUTSIDE the South window span!)
		for (int sideX : new int[]{-3, 3}) {
			for (int postZ : new int[]{5, 9}) {
				AgeStructureGenerator.fillFoundationDown(level, cx + sideX, y0 + 1, cz + postZ, log, 14);
				for (int dy = 0; dy <= 4; dy++) {
					level.setBlock(new BlockPos(cx + sideX, y0 + dy, cz + postZ), log, 2);
				}
			}
			// Continuous longitudinal tie-beam at y0+4 directly uniting the piers (ZERO floating gap!)
			for (int dz = 5; dz <= 9; dz++) {
				level.setBlock(new BlockPos(cx + sideX, y0 + 4, cz + dz), log, 2);
			}
		}
		// Pitched timber gable roof cleanly resting on top of the boat-slip tie beams (y0+4 .. y0+7)!
		for (int dz = 5; dz <= 9; dz++) {
			for (int dx = -3; dx <= 3; dx++) {
				int absX = Math.abs(dx);
				if (absX == 3) {
					level.setBlock(new BlockPos(cx + dx, y0 + 5, cz + dz), stair.setValue(StairBlock.FACING, dx < 0 ? Direction.EAST : Direction.WEST), 2);
				} else if (absX == 2) {
					level.setBlock(new BlockPos(cx + dx, y0 + 5, cz + dz), plank, 2);
					level.setBlock(new BlockPos(cx + dx, y0 + 6, cz + dz), stair.setValue(StairBlock.FACING, dx < 0 ? Direction.EAST : Direction.WEST), 2);
				} else if (absX == 1) {
					level.setBlock(new BlockPos(cx + dx, y0 + 6, cz + dz), plank, 2);
					level.setBlock(new BlockPos(cx + dx, y0 + 7, cz + dz), stair.setValue(StairBlock.FACING, dx < 0 ? Direction.EAST : Direction.WEST), 2);
				} else {
					level.setBlock(new BlockPos(cx, y0 + 7, cz + dz), slab, 2);
				}
			}
		}
		level.setBlock(new BlockPos(cx, y0 + 6, cz + 7), light, 2);
		if (!ruined) {
			var boat = EntityTypes.OAK_CHEST_BOAT.create(level, EntitySpawnReason.STRUCTURE);
			if (boat != null) {
				boat.snapTo(cx + 0.5, AgeChunkGenerator.SEA_LEVEL + 0.25, cz + 7.0, 0f, 0f);
				level.addFreshEntity(boat);
			}
		}
	}

	// =========================================================================
	// 5. SECRET FAR ISLAND SHRINES & DORMANT CALIBRATION SHRINE (STORYLINE-READY POI!)
	// =========================================================================

	public static void buildSecretFarIslandShrines(ServerLevel level, AgeConfig cfg, AgePalette.BlockPalette pal, Random rand) {
		List<AgeConfig.SecretFarIsland> farIslands = cfg.resolveSecretFarIslands();
		if (farIslands.isEmpty()) return;

		for (AgeConfig.SecretFarIsland far : farIslands) {
			int fx = far.x();
			int fz = far.z();
			int fy = AgeStructureGenerator.computeSafeGroundY(level, fx, fz);
			if (fy <= AgeChunkGenerator.SEA_LEVEL) continue;

			BlockState stone = Blocks.QUARTZ_BRICKS.defaultBlockState();
			BlockState pillar = Blocks.QUARTZ_PILLAR.defaultBlockState();
			BlockState accent = Blocks.GOLD_BLOCK.defaultBlockState();
			BlockState light = Blocks.SEA_LANTERN.defaultBlockState();

			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					if (dx * dx + dz * dz > 18) continue;
					AgeStructureGenerator.fillFoundationDown(level, fx + dx, fy, fz + dz, stone, 12);
					level.setBlock(new BlockPos(fx + dx, fy, fz + dz), stone, 2);
					for (int dy = 1; dy <= 10; dy++) level.setBlock(new BlockPos(fx + dx, fy + dy, fz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
			for (int[] c : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
				for (int dy = 1; dy <= 6; dy++) level.setBlock(new BlockPos(fx + c[0], fy + dy, fz + c[1]), pillar, 2);
				level.setBlock(new BlockPos(fx + c[0], fy + 7, fz + c[1]), light, 2);
			}
			level.setBlock(new BlockPos(fx, fy + 1, fz), accent, 2);
			BlockPos chestPos = new BlockPos(fx, fy + 2, fz);
			level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
			if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity c) {
				c.setItem(0, new ItemStack(Items.DIAMOND, 4 + rand.nextInt(5)));
				c.setItem(1, new ItemStack(Items.EMERALD, 8 + rand.nextInt(8)));
				c.setItem(2, new ItemStack(Items.GOLDEN_APPLE, 2));
				c.setItem(3, new ItemStack(ReltoItems.STABILIZER_CRYSTAL, 2));
				c.setItem(4, BookDataHelper.createReltoPage(ReltoPageType.randomPage(rand)));
				if (rand.nextBoolean()) {
					var data = com.relto.age.ReltoSavedData.get(level.getServer());
					AgeConfig lostCfg = AgeConfig.createLostAge(LostAgePreset.DIAMOND_HOLLOWS, rand.nextLong());
					var lostState = data.createAge(lostCfg, level.getServer().overworld().getGameTime());
					AgeManager.getOrCreateAgeLevel(level.getServer(), lostState);
					c.setItem(5, BookDataHelper.createDescriptiveBook(lostState.getAgeId(), lostCfg));
				}
			}
		}
	}

	/**
	 * Standardized Spawn-Radius Calibration Shrine (curved Myst monolith pedestal — storyline relay hook for v1.0.12!).
	 */
	public static void buildDormantCalibrationShrine(
		ServerLevel level, BlockPos origin, AgePalette.BlockPalette pal, AgeConfig cfg, Random rand
	) {
		int cx = origin.getX(), y0 = origin.getY(), cz = origin.getZ();
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState polished = pal.buildPolished().defaultBlockState();
		BlockState pillar = pal.buildPillar().defaultBlockState();
		BlockState light = Blocks.SEA_LANTERN.defaultBlockState();
		BlockState copper = Blocks.COPPER_BLOCK.waxed().unaffected().defaultBlockState();

		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				if (dx * dx + dz * dz > 18) continue;
				AgeStructureGenerator.fillFoundationDown(level, cx + dx, y0, cz + dz, stone, 12);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), (dx * dx + dz * dz <= 4) ? polished : stone, 2);
				for (int dy = 1; dy <= 10; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		// Curved rear monolith arc framing the central calibration pedestal
		int[][] arc = {{-3, -2}, {-2, -3}, {-1, -3}, {0, -3}, {1, -3}, {2, -3}, {3, -2}};
		for (int[] a : arc) {
			int h = 6 - Math.abs(a[0]) / 2;
			for (int dy = 1; dy <= h; dy++) {
				level.setBlock(new BlockPos(cx + a[0], y0 + dy, cz + a[1]), dy == h ? copper : pillar, 2);
			}
		}
		level.setBlock(new BlockPos(cx, y0 + 1, cz), copper, 2);
		level.setBlock(new BlockPos(cx, y0 + 2, cz), Blocks.LECTERN.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx, y0 + 5, cz - 3), light, 2);
		BlockPos chest = new BlockPos(cx + 2, y0 + 1, cz - 1);
		level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chest) instanceof ChestBlockEntity c) {
			c.setItem(0, new ItemStack(ReltoItems.STABILIZER_CRYSTAL, 2));
			c.setItem(1, new ItemStack(Items.AMETHYST_SHARD, 6));
			c.setItem(2, new ItemStack(Items.BOOK, 3));
		}
	}

	// =========================================================================
	// HELPERS
	// =========================================================================

	private static BlockState resolveNaturalGround(AgeConfig cfg, AgePalette.BlockPalette pal) {
		return switch (cfg.primaryBiome()) {
			case GOLDEN_DESERT -> Blocks.SANDSTONE.defaultBlockState();
			case RED_WASTELAND -> Blocks.RED_SANDSTONE.defaultBlockState();
			case STONY_BARRENS, VOLCANIC_ASH -> pal.primaryStoneState();
			case GLACIAL_TUNDRA -> Blocks.SNOW_BLOCK.defaultBlockState();
			default -> pal.surfaceTopState();
		};
	}

	private static Direction directionToward(int fromX, int fromZ, int toX, int toZ) {
		int dx = toX - fromX;
		int dz = toZ - fromZ;
		if (Math.abs(dx) >= Math.abs(dz)) return dx >= 0 ? Direction.EAST : Direction.WEST;
		return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
	}

	private static void placeBedSafe(ServerLevel level, int x, int y, int z, Direction facing) {
		BlockPos foot = new BlockPos(x, y, z);
		BlockPos head = foot.relative(facing);
		if (level.getBlockState(foot).isAir() && level.getBlockState(head).isAir()) {
			level.setBlock(foot, Blocks.BED.blue().defaultBlockState()
				.setValue(BedBlock.FACING, facing).setValue(BedBlock.PART, BedPart.FOOT), 2);
			level.setBlock(head, Blocks.BED.blue().defaultBlockState()
				.setValue(BedBlock.FACING, facing).setValue(BedBlock.PART, BedPart.HEAD), 2);
		}
	}
}
