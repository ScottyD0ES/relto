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
		// Offering Shrine at exact center (cx, y0 + 1, cz) + Villager-Safe Well + Bell + Street Lanterns!
		BlockPos shrinePos = new BlockPos(cx, y0 + 1, cz);
		level.setBlock(shrinePos, ReltoBlocks.OFFERING_SHRINE.defaultBlockState(), 3);
		if (level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity be) {
			be.configureTribe(tribe.tribeId(), tribe.name());
		}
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

		// 6. Register the Cardinal Gate Node facing the Arrival Dais + entire walled footprint in WorldLayout!
		Direction towardDais = directionToward(cx, cz, 0, 0);
		int gateX = cx + towardDais.getStepX() * (half + 3);
		int gateZ = cz + towardDais.getStepZ() * (half + 3);
		StructureNodeGraph.ConnectionNode gateNode = new StructureNodeGraph.ConnectionNode(
			gateX, y0, gateZ, towardDais, StructureNodeGraph.NodeKind.PLAZA_HUB, tribe.tribeId()
		);
		if (layout != null) {
			layout.registerBuilding(new StructureNodeGraph.PlotFootprint(
				cx - half - 3, cx + half + 3, cz - half - 3, cz + half + 3, y0, y0 + 18, 3, "walled_compound_" + tribe.tribeId()
			));
			layout.tribeHubNodes.put(tribe.tribeId(), gateNode);
			layout.registerNode(gateNode);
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

		// 1. Railed Iron-and-Copper Causeway Bridge from Arrival Dais South Edge (z = 11) -> Citadel North Gate (z = 32)
		int daisY = AgeStructureGenerator.computeSafeGroundY(level, 0, 0);
		for (int z = 11; z <= 32; z++) {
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
			StructureNodeGraph.buildTerrainStairFlight(level, 0, deckY, 11, Direction.NORTH, daisY - deckY, pal, stair, ruined);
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
		// Offering Shrine right inside the Grand North Entry Hall!
		if (primaryTribe != null) {
			BlockPos shrinePos = new BlockPos(fortX, deckY + 1, fortZ - 5);
			level.setBlock(shrinePos, ReltoBlocks.OFFERING_SHRINE.defaultBlockState(), 3);
			if (level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity be) {
				be.configureTribe(primaryTribe.tribeId(), primaryTribe.name());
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
		boolean ruined = cfg.isRuinedCivilization();

		BlockState stone = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
		BlockState cutStone = Blocks.CUT_SANDSTONE.defaultBlockState();
		BlockState warmWall = Blocks.TERRACOTTA.defaultBlockState();
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState copper = Blocks.COPPER_BLOCK.waxed().unaffected().defaultBlockState();
		BlockState copperSlab = Blocks.CUT_COPPER_SLAB.waxed().unaffected().defaultBlockState();
		BlockState stair = Blocks.SANDSTONE_STAIRS.defaultBlockState();
		BlockState wallFence = Blocks.SANDSTONE_WALL.defaultBlockState();
		BlockState glass = Blocks.GLASS.defaultBlockState();
		BlockState light = Blocks.LANTERN.defaultBlockState();

		// 1. Curved Water-Level Stone River Promenade along BOTH Canyon Banks (z = 34..88, y = 65)!
		for (int z = 34; z <= 88; z++) {
			int bend = (int) Math.round(Math.sin((z - 62) * 0.065) * 4.0);
			for (int side : new int[]{-1, 1}) {
				for (int w = 7; w <= 12; w++) {
					int px = bend + side * w;
					AgeStructureGenerator.fillFoundationDown(level, px, promY, z, stone, 12);
					level.setBlock(new BlockPos(px, promY, z), w == 7 ? cutStone : stone, 2);
					for (int dy = 1; dy <= 7; dy++) level.setBlock(new BlockPos(px, promY + dy, z), Blocks.AIR.defaultBlockState(), 2);
					// Low riverside parapet & warm lanterns every 8 blocks (leave open at bridge z=60..64!)
					if (w == 7 && Math.abs(z - 62) > 2) {
						level.setBlock(new BlockPos(px, promY + 1, z), wallFence, 2);
						if (z % 8 == 0) level.setBlock(new BlockPos(px, promY + 2, z), light, 2);
					}
				}
			}
		}

		// 2. Graceful Arched Stone River Footbridge at z = 60..64 (spanning x = -8..8 over the turquoise river!)
		for (int x = -8; x <= 8; x++) {
			int arch = (int) Math.round(Math.cos(x / 8.0 * (Math.PI / 2.0)) * 3.0);
			int by = promY + arch;
			for (int dz = -2; dz <= 2; dz++) {
				int wz = 62 + dz;
				for (int dy = 1; dy <= 6; dy++) level.setBlock(new BlockPos(x, by + dy, wz), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(x, by, wz), Math.abs(dz) == 2 ? cutStone : stone, 2);
				if (Math.abs(dz) == 2) {
					level.setBlock(new BlockPos(x, by + 1, wz), wallFence, 2);
					if (x == 0 || Math.abs(x) == 6) level.setBlock(new BlockPos(x, by + 2, wz), light, 2);
				}
			}
		}

		// 3. Arrival Dais (0, yDais, 12) -> North River Landing (z = 34) Direct Railed Path!
		int daisY = AgeStructureGenerator.computeSafeGroundY(level, 0, 0);
		for (int z = 12; z <= 35; z++) {
			double frac = (z - 12) / 23.0;
			int py = (int) Math.round(daisY + (promY - daisY) * frac);
			int bend = (int) Math.round(Math.sin((z - 62) * 0.065) * 4.0);
			int pathX = (int) Math.round(frac * (bend + 9));
			for (int dx = -1; dx <= 1; dx++) {
				AgeStructureGenerator.fillFoundationDown(level, pathX + dx, py, z, stone, 12);
				level.setBlock(new BlockPos(pathX + dx, py, z), stone, 2);
				for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(pathX + dx, py + dy, z), Blocks.AIR.defaultBlockState(), 2);
			}
			if (z % 6 == 0) {
				level.setBlock(new BlockPos(pathX + 2, py + 1, z), wallFence, 2);
				level.setBlock(new BlockPos(pathX + 2, py + 2, z), light, 2);
			}
		}

		// 4. East Mid-Cliff Covered Timber & Copper Pavilions (x = 14..26, z = 48..76, y = eastY)!
		for (int x = 13; x <= 26; x++) {
			for (int z = 48; z <= 76; z++) {
				AgeStructureGenerator.fillFoundationDown(level, x, eastY, z, stone, 14);
				level.setBlock(new BlockPos(x, eastY, z), (x == 13 || z == 48 || z == 76) ? cutStone : stone, 2);
				for (int dy = 1; dy <= 10; dy++) level.setBlock(new BlockPos(x, eastY + dy, z), Blocks.AIR.defaultBlockState(), 2);
				if (x == 13 && (z < 60 || z > 64)) level.setBlock(new BlockPos(x, eastY + 1, z), wallFence, 2);
			}
		}
		// Two warm covered cliff pavilions (North Pavilion z=51..58, South Pavilion z=66..73) + Offering Shrine in between!
		buildCanyonPavilion(level, 19, eastY, 54, 4, 4, warmWall, log, plank, copper, copperSlab, glass, light, rand);
		buildCanyonPavilion(level, 19, eastY, 70, 4, 4, warmWall, log, plank, copper, copperSlab, glass, light, rand);
		if (primaryTribe != null) {
			BlockPos shrinePos = new BlockPos(18, eastY + 1, 62);
			level.setBlock(shrinePos, ReltoBlocks.OFFERING_SHRINE.defaultBlockState(), 3);
			if (level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity be) {
				be.configureTribe(primaryTribe.tribeId(), primaryTribe.name());
			}
		}
		// Direct Railed Cliff Staircase descending from East Terrace (y=eastY, x=13, z=62) -> East Promenade (y=promY)!
		for (int s = 0; s <= (eastY - promY); s++) {
			int sy = eastY - s;
			int sz = 62 - 6 - s; // hugs the cliff face cleanly down to the promenade!
			for (int wx = 11; wx <= 13; wx++) {
				AgeStructureGenerator.fillFoundationDown(level, wx, sy, sz, stone, 10);
				level.setBlock(new BlockPos(wx, sy, sz), stair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
				for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(wx, sy + dy, sz), Blocks.AIR.defaultBlockState(), 2);
			}
			level.setBlock(new BlockPos(10, sy + 1, sz), wallFence, 2);
		}

		// 5. West Upper Cliffside Domed Glass-Ribbed Observatory & Main Lodge (x = -26..-13, z = 52..72, y = westY)!
		int obsX = -21, obsZ = 62;
		for (int x = -30; x <= -11; x++) {
			for (int z = 50; z <= 74; z++) {
				AgeStructureGenerator.fillFoundationDown(level, x, westY, z, stone, 20);
				level.setBlock(new BlockPos(x, westY, z), (x == -11) ? cutStone : stone, 2);
				for (int dy = 1; dy <= 16; dy++) level.setBlock(new BlockPos(x, westY + dy, z), Blocks.AIR.defaultBlockState(), 2);
				if (x == -11 && Math.abs(z - 62) > 2) level.setBlock(new BlockPos(x, westY + 1, z), wallFence, 2);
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
						level.setBlock(new BlockPos(wx, westY + dy, wz), rib ? copper : (window ? glass : warmWall), 2);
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
						level.setBlock(new BlockPos(obsX + dx, westY + 5 + dy, obsZ + dz), rib ? copper : glass, 2);
					}
				}
			}
		}
		// Observatory Study Furnishings (Lecterns, Bookshelves, Telescope pillar, Treasure Chest!)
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

		// Direct Switchback Railed Cliff Staircase descending from West Observatory Balcony (y=westY) -> West Promenade (y=promY)!
		for (int s = 0; s <= (westY - promY); s++) {
			int sy = westY - s;
			int sz = 66 + s;
			for (int wx = -13; wx <= -11; wx++) {
				AgeStructureGenerator.fillFoundationDown(level, wx, sy, sz, stone, 14);
				level.setBlock(new BlockPos(wx, sy, sz), stair.setValue(StairBlock.FACING, Direction.NORTH), 2);
				for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(wx, sy + dy, sz), Blocks.AIR.defaultBlockState(), 2);
			}
			level.setBlock(new BlockPos(-10, sy + 1, sz), wallFence, 2);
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
		BlockState wall, BlockState log, BlockState plank, BlockState copper, BlockState copperSlab, BlockState glass, BlockState light, Random rand
	) {
		for (int dx = -hw; dx <= hw; dx++) {
			for (int dz = -hd; dz <= hd; dz++) {
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), plank, 2);
				boolean edgeX = Math.abs(dx) == hw;
				boolean edgeZ = Math.abs(dz) == hd;
				boolean corner = edgeX && edgeZ;
				if (corner) {
					for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), log, 2);
				} else if ((edgeX && dx == hw) || edgeZ) {
					for (int dy = 1; dy <= 4; dy++) {
						level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), (dy == 2 || dy == 3) && (dx == 0 || dz == 0) ? glass : wall, 2);
					}
				}
				// Sloped cantilevered copper-and-timber roof
				int roofY = y0 + 5 + Math.max(0, 2 - Math.max(Math.abs(dx), Math.abs(dz)) / 2);
				level.setBlock(new BlockPos(cx + dx, roofY, cz + dz), (Math.abs(dx) == hw || Math.abs(dz) == hd) ? copperSlab : copper, 2);
			}
		}
		placeBedSafe(level, cx + 2, y0 + 1, cz, Direction.SOUTH);
		level.setBlock(new BlockPos(cx, y0 + 4, cz), light, 2);
		level.setBlock(new BlockPos(cx + 2, y0 + 1, cz - 2), Blocks.BOOKSHELF.defaultBlockState(), 2);
	}

	// =========================================================================
	// 4. FLOODED CANOPY VILLAGE (World-Native Flooded Wetland + Giant Trees + Boardwalks + Boathouse Lodge!)
	// =========================================================================

	public static void buildChannelwoodBogVillage(
		ServerLevel level, AgeConfig cfg, AgePalette.BlockPalette pal, AgeConfig.TribeInfo primaryTribe,
		StructureNodeGraph.WorldLayout layout, Random rand
	) {
		int walkY = AgeChunkGenerator.SEA_LEVEL + 1; // y = 65 low stilted timber boardwalks just above wetland water!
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

		// 1. Place 12 Colossal Flared-Root Wetland Trees — 3 Anchor Trees aligned DIRECTLY on the boardwalk axes!
		int[][] giantTrees = {
			// 3 Primary Anchor Trees with flush boardwalk landings, real spiral stairs & elevated canopy cabins!
			{-24, 56, 25, 1},
			{24, 56, 25, 1},
			{0, 88, 26, 1},
			// 9 Organic Backdrop Wetland Trees framing the surrounding bog with varied heights
			{-46, 36, 21 + rand.nextInt(5), 0}, {46, 38, 21 + rand.nextInt(5), 0},
			{-54, 76, 23 + rand.nextInt(5), 0}, {56, 74, 22 + rand.nextInt(5), 0},
			{-30, 108, 22 + rand.nextInt(5), 0}, {32, 110, 21 + rand.nextInt(5), 0},
			{-72, 58, 20 + rand.nextInt(5), 0}, {74, 62, 20 + rand.nextInt(5), 0},
			{-16, 28, 19 + rand.nextInt(4), 0}
		};
		for (int[] t : giantTrees) {
			buildFlaredGiantSwampTree(level, t[0], AgeChunkGenerator.SEA_LEVEL, t[1], t[2], log, leaves, rand);
		}

		// 2. Central Covered Shrine Plaza Deck at (0, walkY, 56) with open timber pergola & Offering Shrine!
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				if (Math.abs(dx) == 5 && Math.abs(dz) == 5) continue;
				level.setBlock(new BlockPos(hubX + dx, walkY, hubZ + dz), plank, 2);
				for (int dy = 1; dy <= 6; dy++) level.setBlock(new BlockPos(hubX + dx, walkY + dy, hubZ + dz), Blocks.AIR.defaultBlockState(), 2);
				if (Math.abs(dx) == 4 && Math.abs(dz) == 4) {
					AgeStructureGenerator.fillFoundationDown(level, hubX + dx, walkY, hubZ + dz, log, 12);
					for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(hubX + dx, walkY + dy, hubZ + dz), log, 2);
				}
			}
		}
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				level.setBlock(new BlockPos(hubX + dx, walkY + 5, hubZ + dz), slab, 2);
			}
		}
		level.setBlock(new BlockPos(hubX, walkY + 4, hubZ), light, 2);
		if (primaryTribe != null) {
			BlockPos shrinePos = new BlockPos(hubX, walkY + 1, hubZ);
			level.setBlock(shrinePos, ReltoBlocks.OFFERING_SHRINE.defaultBlockState(), 3);
			if (level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity be) {
				be.configureTribe(primaryTribe.tribeId(), primaryTribe.name());
			}
		}

		// 3. Clean Symmetric Stilted Timber Boardwalks (ZERO copper pipes — pure timber railings & lanterns!)
		// North Boardwalk: Arrival Dais South Edge (0, 12) -> Central Plaza (0, 51)
		buildBogBoardwalk(level, 0, 12, 0, 51, walkY, plank, log, fence, light, ruined);
		int daisY = AgeStructureGenerator.computeSafeGroundY(level, 0, 0);
		if (Math.abs(daisY - walkY) >= 1) {
			StructureNodeGraph.buildTerrainStairFlight(level, 0, walkY, 12, Direction.NORTH, daisY - walkY, pal, stair, ruined);
		}
		// West Boardwalk: Hub (-5, 56) -> West Anchor Tree Base Deck (-20, 56)
		buildBogBoardwalk(level, -5, 56, -20, 56, walkY, plank, log, fence, light, ruined);
		// East Boardwalk: Hub (5, 56) -> East Anchor Tree Base Deck (20, 56)
		buildBogBoardwalk(level, 5, 56, 20, 56, walkY, plank, log, fence, light, ruined);
		// South Boardwalk: Hub (0, 61) -> South Anchor Tree Base Deck (0, 84)
		buildBogBoardwalk(level, 0, 61, 0, 84, walkY, plank, log, fence, light, ruined);

		// East Boathouse Lodge Boardwalk: East Anchor Tree (28, 56) -> Boathouse West Doorway (34, 56) — ZERO GAP!
		buildBogBoardwalk(level, 27, 56, 35, 56, walkY, plank, log, fence, light, ruined);
		// West Outer-Horizon Boat Launch Pier: West Anchor Tree (-28, 56) -> (-42, 56) with moored exploration boat!
		buildBogBoardwalk(level, -27, 56, -41, 56, walkY, plank, log, fence, light, ruined);
		if (!ruined) {
			var boat = EntityTypes.OAK_CHEST_BOAT.create(level, EntitySpawnReason.STRUCTURE);
			if (boat != null) {
				boat.snapTo(-43.0, AgeChunkGenerator.SEA_LEVEL + 0.25, 56.5, 90f, 0f);
				level.addFreshEntity(boat);
			}
		}

		// 4. Flush Base Decks + Real Walkable Directional Spiral Staircases -> Elevated Canopy Tree Cabins!
		int canopyY = walkY + 14; // y = 79
		for (int i = 0; i < 3; i++) {
			int tx = giantTrees[i][0];
			int tz = giantTrees[i][1];
			// Flush 9x9 ground boardwalk collar wrapped right around each anchor tree so boardwalks & stairs connect seamlessly!
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) continue; // preserve core trunk
					level.setBlock(new BlockPos(tx + dx, walkY, tz + dz), plank, 2);
					for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(tx + dx, walkY + dy, tz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
			buildCanopyTreeCabin(level, tx, canopyY, tz, plank, log, fence, slab, light, rand);
			// Build directional spiral staircase AFTER cabin so its top stairwell cutout & exit landing stay 100% open!
			buildTreeSpiralStaircase(level, tx, walkY, tz, canopyY, plank, stair, fence, log, light);
		}
		// Aerial Sky-Bridges connecting the 3 Canopy Cabins directly through the treetops (clean timber railings)!
		buildBogBoardwalk(level, -19, 56, 19, 56, canopyY, plank, log, fence, light, ruined);
		buildBogBoardwalk(level, 0, 56, 0, 83, canopyY, plank, log, fence, light, ruined);

		// 5. Purposeful Waterside Boathouse & Watchtower Lodge at (39, walkY, 56) — Flush West Doorway at x=35, ZERO GAP!
		buildWatersideBoathouseLodge(level, 39, walkY, 56, pal, stone, log, plank, fence, slab, stair, light, ruined, rand);

		if (layout != null) {
			layout.registerBuilding(new StructureNodeGraph.PlotFootprint(-45, 48, 14, 98, walkY, canopyY + 12, 2, "flooded_canopy"));
			if (primaryTribe != null) {
				layout.tribeHubNodes.put(primaryTribe.tribeId(), new StructureNodeGraph.ConnectionNode(0, walkY, 51, Direction.NORTH, StructureNodeGraph.NodeKind.PLAZA_HUB, primaryTribe.tribeId()));
			}
		}
	}

	private static void buildFlaredGiantSwampTree(
		ServerLevel level, int cx, int waterY, int cz, int height, BlockState log, BlockState leaves, Random rand
	) {
		// Flared buttress roots plunging down into the bog floor!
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
					int rootH = Math.max(1, 5 - (int) Math.round(d));
					AgeStructureGenerator.fillFoundationDown(level, cx + dx, waterY, cz + dz, log, 10);
					for (int dy = 0; dy <= rootH; dy++) {
						level.setBlock(new BlockPos(cx + dx, waterY + dy, cz + dz), log, 2);
					}
				}
			}
		}
		// Sweeping high canopy (stays clear of canopy cabin elevation at y = waterY + 15!)
		int crownY = waterY + height;
		for (int dy = -2; dy <= 3; dy++) {
			int rad = (dy == 0 || dy == 1) ? 7 : (dy == -1 || dy == 2 ? 5 : 3);
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					if (dx * dx + dz * dz > rad * rad + 2) continue;
					BlockPos p = new BlockPos(cx + dx, crownY + dy, cz + dz);
					if (level.getBlockState(p).isAir()) {
						level.setBlock(p, leaves, 2);
					}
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
					level.setBlock(new BlockPos(rx, y + 1, rz), fence, 2);
				}
			}
		}
	}

	/**
	 * Builds a true, smooth, walkable directional Spiral Staircase wrapping cleanly around the 3x3 tree trunk
	 * from startY (boardwalk collar) straight up into the elevated Canopy Tree Cabin at targetY!
	 */
	private static void buildTreeSpiralStaircase(
		ServerLevel level, int cx, int startY, int cz, int targetY,
		BlockState plank, BlockState stair, BlockState fence, BlockState log, BlockState light
	) {
		// Exact perimeter path at Chebyshev radius 2 (immediately hugging the 3x3 trunk -1..1!) with 2-wide clearance (r=2 & r=3)!
		// Ordered clockwise starting at South-West corner (-2, +2) -> climbing East, North, West, South!
		int[][] steps = {
			// South side heading EAST (+X): 4 steps + SE corner landing
			{-2, 2, 1}, {-1, 2, 1}, {0, 2, 1}, {1, 2, 1}, {2, 2, 0},
			// East side heading NORTH (-Z): 4 steps + NE corner landing
			{2, 1, 2}, {2, 0, 2}, {2, -1, 2}, {2, -2, 0},
			// North side heading WEST (-X): 4 steps + NW corner landing
			{1, -2, 3}, {0, -2, 3}, {-1, -2, 3}, {-2, -2, 0},
			// West side heading SOUTH (+Z): 4 steps + SW corner landing
			{-2, -1, 4}, {-2, 0, 4}, {-2, 1, 4}
		};
		int curY = startY;
		int idx = 0;
		while (curY < targetY && idx < 48) {
			int[] s = steps[idx % steps.length];
			int ox = s[0], oz = s[1], mode = s[2];
			boolean isStair = (mode != 0);
			if (isStair) curY++;

			Direction climbDir = switch (mode) {
				case 1 -> Direction.EAST;
				case 2 -> Direction.NORTH;
				case 3 -> Direction.WEST;
				case 4 -> Direction.SOUTH;
				default -> Direction.EAST;
			};

			// Inner step hugging the trunk (r=2) + outer step (r=3) for a comfortable 2-block-wide walkable spiral!
			int outerX = ox + Integer.compare(ox, 0);
			int outerZ = oz + Integer.compare(oz, 0);
			int[][] cols = {{cx + ox, cz + oz}, {cx + outerX, cz + outerZ}};
			for (int c = 0; c < cols.length; c++) {
				int px = cols[c][0], pz = cols[c][1];
				// Clear 4 full blocks of headroom above every step (including cutting neatly through the canopy cabin floor at the top!)
				for (int dy = 1; dy <= 4; dy++) {
					level.setBlock(new BlockPos(px, curY + dy, pz), Blocks.AIR.defaultBlockState(), 2);
				}
				if (isStair) {
					level.setBlock(new BlockPos(px, curY - 1, pz), plank, 2);
					level.setBlock(new BlockPos(px, curY, pz), stair.setValue(StairBlock.FACING, climbDir), 2);
				} else {
					level.setBlock(new BlockPos(px, curY, pz), plank, 2);
				}
			}
			// Outer safety fence rail + warm lantern on corners!
			int railX = cx + ox + Integer.compare(ox, 0) * 2;
			int railZ = cz + oz + Integer.compare(oz, 0) * 2;
			if (!isStair) {
				level.setBlock(new BlockPos(railX, curY, railZ), log, 2);
				level.setBlock(new BlockPos(railX, curY + 1, railZ), fence, 2);
				level.setBlock(new BlockPos(railX, curY + 2, railZ), light, 2);
			}
			idx++;
		}
		// Guarantee a completely clear, flat landing stepping right onto the Canopy Cabin floor at targetY!
		int[] top = steps[(idx - 1) % steps.length];
		int topX = cx + top[0];
		int topZ = cz + top[1];
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (Math.abs((topX + dx) - cx) <= 1 && Math.abs((topZ + dz) - cz) <= 1) continue;
				level.setBlock(new BlockPos(topX + dx, targetY, topZ + dz), plank, 2);
				for (int dy = 1; dy <= 4; dy++) {
					level.setBlock(new BlockPos(topX + dx, targetY + dy, topZ + dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
	}

	private static void buildCanopyTreeCabin(
		ServerLevel level, int cx, int y0, int cz,
		BlockState plank, BlockState log, BlockState fence, BlockState slab, BlockState light, Random rand
	) {
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) continue; // Keep giant trunk intact!
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), plank, 2);
				for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				boolean edge = Math.abs(dx) == 5 || Math.abs(dz) == 5;
				boolean corner = Math.abs(dx) == 5 && Math.abs(dz) == 5;
				if (corner) {
					for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), log, 2);
				} else if (edge && Math.abs(dx) > 1 && Math.abs(dz) > 1) {
					level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz), fence, 2);
				}
				level.setBlock(new BlockPos(cx + dx, y0 + 5, cz + dz), slab, 2);
			}
		}
		level.setBlock(new BlockPos(cx + 3, y0 + 4, cz + 3), light, 2);
		level.setBlock(new BlockPos(cx - 3, y0 + 4, cz - 3), light, 2);
		placeBedSafe(level, cx + 3, y0 + 1, cz - 3, Direction.SOUTH);
		BlockPos chest = new BlockPos(cx - 3, y0 + 1, cz + 3);
		level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chest) instanceof ChestBlockEntity c) {
			c.setItem(0, new ItemStack(Items.SPRUCE_PLANKS, 16));
			c.setItem(1, new ItemStack(Items.COOKED_SALMON, 6));
			c.setItem(2, new ItemStack(Items.EMERALD, 4 + rand.nextInt(4)));
			c.setItem(3, new ItemStack(Items.COPPER_INGOT, 8));
		}
	}

	/**
	 * Purposeful 2-Story Waterside Boathouse & Lookout Lodge (replaces the old windmill!):
	 * - Meets the East boardwalk dead-flush at its West doorway (x = cx - 4, z = cz) with ZERO gap!
	 * - Ground floor: Cozy Fishing & Supply Lodge (Smoker, Barrels, Crafting Table, Supply Chest, real Door!)
	 * - Upper floor (interior ladder): Covered Lookout Lantern Deck overlooking the flooded bog & outer forest!
	 * - South covered boat slip with a moored Chest Boat ready to explore!
	 */
	private static void buildWatersideBoathouseLodge(
		ServerLevel level, int cx, int y0, int cz, AgePalette.BlockPalette pal,
		BlockState stone, BlockState log, BlockState plank, BlockState fence, BlockState slab, BlockState stair, BlockState light,
		boolean ruined, Random rand
	) {
		int hw = 4, hd = 4;
		BlockState glass = Blocks.GLASS_PANE.defaultBlockState();

		// 1. Sturdy Stilt Pier Foundation & 2-Story Timber Lodge (Ground y0..y0+4, Lookout Deck y0+5..y0+9)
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
				for (int dy = 1; dy <= 10; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == 5) {
						level.setBlock(p, wall ? log : plank, 2); // 2nd-story Lookout Deck floor
					} else if (dy > 5 && dy <= 9) {
						// Open-air covered Lookout Deck on 2nd story!
						if (dy == 9) {
							level.setBlock(p, slab, 2);
						} else if (corner) {
							level.setBlock(p, log, 2);
						} else if (wall && dy == 6) {
							level.setBlock(p, fence, 2);
						} else {
							level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
						}
					} else if (dy == 10) {
						level.setBlock(p, (Math.abs(dx) <= 2 && Math.abs(dz) <= 2) ? slab : Blocks.AIR.defaultBlockState(), 2);
					} else if (!wall) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (corner) {
						level.setBlock(p, log, 2);
					} else if ((dy == 2 || dy == 3) && (dx == 0 || dz == 0) && !(dx == -hw && dz == 0)) {
						level.setBlock(p, glass, 2);
					} else {
						level.setBlock(p, dy == 1 ? stone : plank, 2);
					}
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
		level.setBlock(new BlockPos(cx, y0 + 8, cz), light, 2);
		// Continuous interior ladder up to the 2nd-story Lookout Deck (cut ceiling neatly at y0 + 5!)
		for (int dy = 1; dy <= 5; dy++) {
			level.setBlock(new BlockPos(cx + hw - 1, y0 + dy, cz), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST), 2);
		}

		// 4. Covered South Boat Slip with a real Moored Chest Boat ready to sail out into the wetland!
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = 5; dz <= 8; dz++) {
				level.setBlock(new BlockPos(cx + dx, y0 + 4, cz + dz), slab, 2);
				if (Math.abs(dx) == 2 && (dz == 5 || dz == 8)) {
					AgeStructureGenerator.fillFoundationDown(level, cx + dx, y0 + 3, cz + dz, log, 14);
				}
			}
		}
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
