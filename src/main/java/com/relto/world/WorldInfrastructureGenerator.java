package com.relto.world;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import com.relto.age.AgeState;
import com.relto.registry.BookDataHelper;
import com.relto.registry.ReltoItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Random;

/**
 * Cohesive World Infrastructure & Societal Layer-of-Detail Generator:
 * 1. Dais -> Nearest Settlement Lantern Roads & Automatic Water Bridges
 * 2. Island-to-Island Arched Wooden Bridges & Elaborate Seafaring Harbors (Boathouses, real Boats, Lighthouses, Buoys)
 * 3. Inter-Tribe Trade Roads (Cooperative) vs Border Outpost (Warring)
 * 4. Resource-Driven Civilization Industry Sites (100% real useful Minecraft resources — active OR ruined Post-Civ!)
 *    - Minehead + Rails + Minecart + Hoist Crane + Smelter Yard
 *    - Lumber Mill + Log Yard + Sawmill Shed
 *    - Crystal Quarry (Lapis/Emerald/Amethyst/Quartz) + Extraction Derrick
 *    - Walkable 3-Story Windmill + Granary
 *    - Harbor Fishery + Lighthouse
 * 5. Secret Subterranean Undercroft Tunnel Network beneath villages (hidden trapdoor -> brick tunnels -> Secret Vault -> Escape Hatch!)
 */
public final class WorldInfrastructureGenerator {
	private WorldInfrastructureGenerator() {}

	public static void buildWorldInfrastructure(
		ServerLevel level, AgeState state, AgePalette.BlockPalette pal, StructureNodeGraph.WorldLayout layout
	) {
		AgeConfig cfg = state.getConfig();
		if (!cfg.hasCivilizationStructures()) return;
		if (!(level.getChunkSource().getGenerator() instanceof AgeChunkGenerator ageGen)) return;

		List<AgeConfig.TribeInfo> tribes = cfg.resolveTribes();
		if (tribes.isEmpty()) return;

		Random rand = new Random(cfg.seed() ^ 0x8F4C2B1AL);
		boolean ruined = cfg.isRuinedCivilization();
		boolean floating = ageGen.isFloatingWorld();
		boolean mars = (cfg.primaryBiome() == PrimaryBiome.RED_WASTELAND);
		VillageStyle vStyle = cfg.resolvedVillageStyle();
		boolean bespokeMystWorld = (vStyle == VillageStyle.SEA_CITADEL
			|| vStyle == VillageStyle.CANYON_SANCTUARY
			|| vStyle == VillageStyle.CHANNELWOOD_BOG);

		// Bespoke Myst set-piece worlds already have custom-engineered causeways, cliff stairs & boardwalks!
		if (bespokeMystWorld) {
			return;
		}

		// 1. Connect Arrival Dais Exit Node -> Primary Surface Settlement Nearest Exterior Gate/Hub Node!
		AgeConfig.TribeInfo primary = tribes.get(0);
		if (!primary.underground()) {
			StructureNodeGraph.ConnectionNode daisNode = (layout != null && layout.daisNode != null)
				? layout.daisNode
				: AgeStructureGenerator.computeDaisExitNode(level, cfg);
			StructureNodeGraph.ConnectionNode primaryHub = (layout != null)
				? layout.nearestTribeGate(primary.tribeId(), daisNode.x(), daisNode.z())
				: null;
			if (primaryHub == null) {
				primaryHub = new StructureNodeGraph.ConnectionNode(
					primary.centerX(), AgeStructureGenerator.computeSafeGroundY(level, primary.centerX(), primary.centerZ()), primary.centerZ(),
					Direction.NORTH, StructureNodeGraph.NodeKind.PLAZA_HUB, primary.tribeId()
				);
			}
			StructureNodeGraph.connectSurfaceNodes(level, ageGen, daisNode, primaryHub, pal, cfg, layout, ruined, rand);
		}

		// 1b. Floating Islands: Connect the Bigger Central Sky-Island (0, 72) to its 3 Surrounding Offshoot Sky-Islands via Cardinal Sky-Bridges!
		if (floating) {
			int centralY = AgeStructureGenerator.computeSafeGroundY(level, 0, 72);
			int[][] offshoots = {
				{34, 72, 60, 72, Direction.EAST.get2DDataValue()},
				{-34, 72, -60, 72, Direction.WEST.get2DDataValue()},
				{0, 106, 0, 132, Direction.SOUTH.get2DDataValue()}
			};
			for (int[] off : offshoots) {
				Direction dir = Direction.from2DDataValue(off[4]);
				int sy = AgeStructureGenerator.computeSafeGroundY(level, off[0], off[1]);
				int ey = AgeStructureGenerator.computeSafeGroundY(level, off[2], off[3]);
				StructureNodeGraph.ConnectionNode a = new StructureNodeGraph.ConnectionNode(off[0], Math.max(centralY, sy), off[1], dir, StructureNodeGraph.NodeKind.PLAZA_HUB, 0);
				StructureNodeGraph.ConnectionNode b = new StructureNodeGraph.ConnectionNode(off[2], Math.max(centralY, ey), off[3], dir.getOpposite(), StructureNodeGraph.NodeKind.PLAZA_HUB, 0);
				StructureNodeGraph.connectSurfaceNodes(level, ageGen, a, b, pal, cfg, layout, ruined, rand);
			}
		}

		// 2. Inter-Tribe Connectivity: Lit Stair Trade Road between nearest exterior gates!
		if (tribes.size() >= 2 && !floating) {
			AgeConfig.TribeInfo t0 = tribes.get(0);
			AgeConfig.TribeInfo t1 = tribes.get(1);
			if (!t0.underground() && !t1.underground()) {
				if (cfg.resolvedTribeRelation() == TribeRelation.COOPERATIVE) {
					StructureNodeGraph.ConnectionNode n0 = (layout != null) ? layout.nearestTribeGate(t0.tribeId(), t1.centerX(), t1.centerZ()) : null;
					if (n0 == null) n0 = new StructureNodeGraph.ConnectionNode(t0.centerX(), AgeStructureGenerator.computeSafeGroundY(level, t0.centerX(), t0.centerZ()), t0.centerZ(), Direction.EAST, StructureNodeGraph.NodeKind.PLAZA_HUB, t0.tribeId());
					StructureNodeGraph.ConnectionNode n1 = (layout != null) ? layout.nearestTribeGate(t1.tribeId(), n0.x(), n0.z()) : null;
					if (n1 == null) n1 = new StructureNodeGraph.ConnectionNode(t1.centerX(), AgeStructureGenerator.computeSafeGroundY(level, t1.centerX(), t1.centerZ()), t1.centerZ(), Direction.WEST, StructureNodeGraph.NodeKind.PLAZA_HUB, t1.tribeId());
					StructureNodeGraph.connectSurfaceNodes(level, ageGen, n0, n1, pal, cfg, layout, ruined, rand);
				} else {
					int midX = (t0.centerX() + t1.centerX()) / 2;
					int midZ = (t0.centerZ() + t1.centerZ()) / 2;
					int midY = ageGen.computeSurfaceY(midX, midZ);
					if (midY > AgeChunkGenerator.SEA_LEVEL + 1 && (layout == null || !layout.overlapsBuilding(midX, midZ, 8))) {
						StructureNodeGraph.prepareSurroundPlot(level, midX, midY, midZ, 4, 3, 2, 6, Direction.SOUTH, false, cfg, pal, layout, -3, "border_watchpost", rand);
						buildBorderWatchpost(level, midX, midY, midZ, pal, t0, t1, ruined, rand);
					}
				}
			}
		}

		// 3. Per-Settlement Cultural Layers: Harbor & Boats (BEFORE island bridges so bridges never span over harbor bays!), Industry Site & Undercrofts!
		java.util.List<int[]> placedLighthouses = new java.util.ArrayList<>();
		for (AgeConfig.TribeInfo tribe : tribes) {
			if (tribe.underground()) continue;

			int sy = AgeStructureGenerator.computeSafeGroundY(level, tribe.centerX(), tribe.centerZ());
			StructureNodeGraph.ConnectionNode hubNode = (layout != null && layout.tribeHubNodes.containsKey(tribe.tribeId()))
				? layout.tribeHubNodes.get(tribe.tribeId())
				: new StructureNodeGraph.ConnectionNode(tribe.centerX(), sy, tribe.centerZ(), Direction.SOUTH, StructureNodeGraph.NodeKind.PLAZA_HUB, tribe.tribeId());

			// 3a. Elaborate Island Harbor, Boathouse with real moored Boats, Fish-Drying Racks & Single Coastal Lighthouse!
			if (!floating && !mars && cfg.worldStyle() == WorldStyle.OVERWORLD) {
				tryBuildCoastalHarborAndLighthouse(level, ageGen, tribe.centerX(), tribe.centerZ(), hubNode, cfg, pal, layout, placedLighthouses, ruined, rand);
			}

			// 3b. Resource-Driven Civilization Industry Site (skipped on Mars surface — surface is degraded ruins only!)
			if (!floating && !mars && (cfg.resourceAbundance() >= 50 || cfg.resourceFocus() != ResourceFocus.AUTO)) {
				buildCivilizationIndustrySite(level, ageGen, tribe, hubNode, cfg, pal, layout, ruined, rand);
			}

			// 3c. Post-Town Multi-Node 3x3 Themed Undercroft Tunnel Network (strictly clear of topside buildings!)
			if (!floating && !tribe.treetop() && sy >= AgeChunkGenerator.SEA_LEVEL + 2) {
				StructureNodeGraph.buildMultiNodeUndercroft(level, tribe.tribeId(), tribe.centerX(), sy, tribe.centerZ(), cfg, pal, layout, ruined, rand);
			}
		}

		// 4. Cardinal De-Duplicated Island-to-Island Arched Wooden Bridges (strictly clear of registered Harbors & Bridges!)
		if (!floating && !mars && cfg.worldStyle() == WorldStyle.OVERWORLD && cfg.landWaterRatio() < 88) {
			connectNearbyIslands(level, ageGen, 0, 0, pal, layout, ruined, rand);
			for (AgeConfig.TribeInfo tribe : tribes) {
				if (!tribe.underground()) {
					connectNearbyIslands(level, ageGen, tribe.centerX(), tribe.centerZ(), pal, layout, ruined, rand);
				}
			}
		}
	}

	// =========================================================================
	// 1. TERRAIN-CONFORMING LANTERN ROADS & AUTOMATIC ARCHED BRIDGES
	// =========================================================================

	private static void buildTerrainRoadWithBridges(
		ServerLevel level, AgeChunkGenerator ageGen,
		int x1, int z1, int x2, int z2, int skipStart, int skipEnd,
		AgePalette.BlockPalette pal, boolean ruined, Random r
	) {
		double dist = Math.hypot(x2 - x1, z2 - z1);
		int steps = (int) Math.ceil(dist * 1.25);
		if (steps <= skipStart + skipEnd + 4) return;

		double dxStep = (x2 - x1) / dist;
		double dzStep = (z2 - z1) / dist;
		double perpX = -dzStep;
		double perpZ = dxStep;

		BlockState roadStone = pal.buildStone().defaultBlockState();
		BlockState roadAlt = Blocks.COBBLESTONE.defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState light = pal.lanternBlock().defaultBlockState();

		int bridgeDeckY = AgeChunkGenerator.SEA_LEVEL + 3; // High enough for boats to pass right underneath!

		for (int s = skipStart; s <= steps - skipEnd; s++) {
			double frac = s / (double) steps;
			int cx = x1 + (int) Math.round((x2 - x1) * frac);
			int cz = z1 + (int) Math.round((z2 - z1) * frac);
			int rawY = ageGen.computeSurfaceY(cx, cz);
			boolean overWater = (rawY <= AgeChunkGenerator.SEA_LEVEL);

			int y = overWater ? bridgeDeckY : rawY;

			// Post-Civilization bridges have occasional 1-block jumpable weathered plank gaps!
			boolean ruinedGap = ruined && overWater && (s % 11 == 5);

			for (int w = -1; w <= 1; w++) {
				int px = cx + (int) Math.round(perpX * w);
				int pz = cz + (int) Math.round(perpZ * w);
				if (ruinedGap && w == 0) continue;

				if (overWater) {
					level.setBlock(new BlockPos(px, y, pz), plank, 2);
					for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(px, y + dy, pz), Blocks.AIR.defaultBlockState(), 2);
				} else {
					BlockState pave = (ruined && r.nextInt(3) == 0)
						? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
						: (r.nextInt(3) == 0 ? roadAlt : roadStone);
					AgeStructureGenerator.fillFoundationDown(level, px, y, pz, pal.primaryStoneState(), 8);
					level.setBlock(new BlockPos(px, y, pz), pave, 2);
					for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(px, y + dy, pz), Blocks.AIR.defaultBlockState(), 2);
				}
			}

			// Bridge railings, seabed pilings every 7 blocks & warm lanterns!
			if (overWater) {
				for (int side : new int[]{-2, 2}) {
					int rx = cx + (int) Math.round(perpX * side);
					int rz = cz + (int) Math.round(perpZ * side);
					if (!ruined || r.nextInt(5) != 0) {
						level.setBlock(new BlockPos(rx, y, rz), log, 2);
						level.setBlock(new BlockPos(rx, y + 1, rz), fence, 2);
					}
					if (s % 7 == 0) {
						AgeStructureGenerator.fillFoundationDown(level, rx, y, rz, log, 22);
						if (!ruined || r.nextBoolean()) {
							level.setBlock(new BlockPos(rx, y + 2, rz), light, 2);
						}
					}
				}
			} else if (s % 14 == 7) {
				// Roadside mile-marker lantern post on dry land
				int lx = cx + (int) Math.round(perpX * 2);
				int lz = cz + (int) Math.round(perpZ * 2);
				int ly = ageGen.computeSurfaceY(lx, lz);
				if (ly > AgeChunkGenerator.SEA_LEVEL) {
					level.setBlock(new BlockPos(lx, ly + 1, lz), pal.buildWall().defaultBlockState(), 2);
					level.setBlock(new BlockPos(lx, ly + 2, lz), fence, 2);
					if (!ruined) level.setBlock(new BlockPos(lx, ly + 3, lz), light, 2);
				}
			}
		}
	}

	// =========================================================================
	// 2. CARDINAL DE-DUPLICATED ISLAND-TO-ISLAND ARCHED WOODEN BRIDGES!
	// =========================================================================

	private static void connectNearbyIslands(
		ServerLevel level, AgeChunkGenerator ageGen,
		int originX, int originZ, AgePalette.BlockPalette pal,
		StructureNodeGraph.WorldLayout layout, boolean ruined, Random r
	) {
		int bridgesBuilt = 0;
		// Strictly scan TRUE CARDINAL directions (N/S/E/W) — never diagonals!
		Direction[] dirs = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
		for (Direction dir : dirs) {
			if (bridgesBuilt >= 2) break;

			int shoreStartDist = -1;
			int farShoreDist = -1;
			int farShoreY = AgeChunkGenerator.SEA_LEVEL;
			for (int d = 18; d <= 116; d += 2) {
				int sx = originX + dir.getStepX() * d;
				int sz = originZ + dir.getStepZ() * d;
				int sy = ageGen.computeSurfaceY(sx, sz);

				if (shoreStartDist < 0) {
					if (sy <= AgeChunkGenerator.SEA_LEVEL) {
						shoreStartDist = d - 2;
					}
				} else {
					int gap = d - shoreStartDist;
					if (gap > 66) break;
					if (sy >= AgeChunkGenerator.SEA_LEVEL + 1) {
						if (gap >= 10 && sy <= AgeChunkGenerator.SEA_LEVEL + 8) {
							farShoreDist = d;
							farShoreY = sy;
						}
						break;
					}
				}
			}

			if (shoreStartDist > 0 && farShoreDist > shoreStartDist) {
				int ax = originX + dir.getStepX() * shoreStartDist;
				int az = originZ + dir.getStepZ() * shoreStartDist;
				int bx = originX + dir.getStepX() * farShoreDist;
				int bz = originZ + dir.getStepZ() * farShoreDist;
				int midX = (ax + bx) / 2;
				int midZ = (az + bz) / 2;

				// De-duplicate against already-built bridges AND keep strictly clear of registered Harbors & Docks!
				if (layout != null && (layout.hasBridgeNear(ax, az, 26) || layout.hasBridgeNear(midX, midZ, 26) || layout.hasBridgeNear(bx, bz, 26)
					|| layout.overlapsBuilding(ax, az, 22) || layout.overlapsBuilding(midX, midZ, 18) || layout.overlapsBuilding(bx, bz, 22))) {
					continue;
				}
				int nearShoreY = Math.max(AgeChunkGenerator.SEA_LEVEL + 1, ageGen.computeSurfaceY(ax, az));
				buildCardinalArchedBridge(level, ax, az, dir, farShoreDist - shoreStartDist, nearShoreY, farShoreY, pal, layout, ruined, r);
				bridgesBuilt++;
			}
		}
	}

	/**
	 * Builds a razor-clean Cardinal 2-Pass Arched Wooden Bridge with:
	 * - 100% solid 3-wide plank deck (ZERO diagonal holes!)
	 * - Facing wooden stairs on EVERY arch elevation step + shore approach stairs at both ends
	 * - Strict Pass 2 outer logs, seabed pilings, crisp straight fences & warm lanterns (never inside the deck!)
	 */
	private static void buildCardinalArchedBridge(
		ServerLevel level, int startX, int startZ, Direction dir, int spanLen,
		int startShoreY, int endShoreY, AgePalette.BlockPalette pal,
		StructureNodeGraph.WorldLayout layout, boolean ruined, Random r
	) {
		if (spanLen < 6) return;
		Direction side = dir.getClockWise();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState woodStair = pal.woodStairBlock().defaultBlockState();
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();

		int baseDeck = AgeChunkGenerator.SEA_LEVEL + 2;
		int[] ys = new int[spanLen + 1];
		ys[0] = Math.max(baseDeck, Math.min(baseDeck + 2, startShoreY));
		for (int s = 1; s <= spanLen; s++) {
			double t = s / (double) spanLen;
			int desired = (s == spanLen)
				? Math.max(baseDeck, Math.min(baseDeck + 2, endShoreY))
				: baseDeck + (int) Math.round(Math.sin(t * Math.PI) * 3.0);
			// Clamp strictly to +/-1 per step so every arch transition is a crisp walkable wooden stair!
			if (desired > ys[s - 1]) ys[s] = ys[s - 1] + 1;
			else if (desired < ys[s - 1]) ys[s] = ys[s - 1] - 1;
			else ys[s] = ys[s - 1];
		}

		// PASS 1: Clear 5-wide headroom + lay 100% solid 3-wide deck + crisp facing stairs on EVERY arch step!
		for (int s = 0; s <= spanLen; s++) {
			int cx = startX + dir.getStepX() * s;
			int cz = startZ + dir.getStepZ() * s;
			int y = ys[s];
			int dy = (s == 0) ? 0 : (ys[s] - ys[s - 1]);
			if (layout != null && s % 4 == 0) layout.registerBridgePoint(cx, cz);

			for (int w = -2; w <= 2; w++) {
				int px = cx + side.getStepX() * w;
				int pz = cz + side.getStepZ() * w;
				int clearBase = (dy < 0) ? y : (y - Math.max(0, dy));
				for (int h = 1; h <= 6; h++) {
					level.setBlock(new BlockPos(px, clearBase + h, pz), Blocks.AIR.defaultBlockState(), 2);
				}
			}

			boolean brokenPlank = ruined && dy == 0 && s > 4 && s < spanLen - 4 && (s % 15 == 7);
			for (int w = -1; w <= 1; w++) {
				int px = cx + side.getStepX() * w;
				int pz = cz + side.getStepZ() * w;
				if (brokenPlank && w == 0) {
					level.setBlock(new BlockPos(px, y, pz), Blocks.AIR.defaultBlockState(), 2);
					continue;
				}
				if (dy > 0) {
					level.setBlock(new BlockPos(px, y - 1, pz), plank, 2);
					level.setBlock(new BlockPos(px, y, pz), woodStair.setValue(StairBlock.FACING, dir), 2);
				} else if (dy < 0) {
					level.setBlock(new BlockPos(px, y, pz), plank, 2);
					level.setBlock(new BlockPos(px, y + 1, pz), woodStair.setValue(StairBlock.FACING, dir.getOpposite()), 2);
				} else {
					level.setBlock(new BlockPos(px, y, pz), plank, 2);
				}
			}
		}

		// PASS 2: Outer edge logs, seabed pilings, straight fences & warm lanterns strictly at w = +/-2!
		for (int s = 0; s <= spanLen; s++) {
			int cx = startX + dir.getStepX() * s;
			int cz = startZ + dir.getStepZ() * s;
			int dy = (s == 0) ? 0 : (ys[s] - ys[s - 1]);
			int railY = (dy < 0) ? ys[s] + 1 : ys[s];
			for (int sgn : new int[]{-2, 2}) {
				int rx = cx + side.getStepX() * sgn;
				int rz = cz + side.getStepZ() * sgn;
				if (!ruined || r.nextInt(6) != 0) {
					level.setBlock(new BlockPos(rx, railY, rz), log, 2);
					level.setBlock(new BlockPos(rx, railY + 1, rz), fence, 2);
				}
				if (s == 0 || s == spanLen || s % 7 == 0) {
					AgeStructureGenerator.fillFoundationDown(level, rx, railY, rz, log, 24);
					if (!ruined || r.nextBoolean()) {
						level.setBlock(new BlockPos(rx, railY + 2, rz), light, 2);
					}
				}
			}
		}

		// Clean shore approach stairs if either island shore sits 2+ blocks above/below the bridge landing!
		int endX = startX + dir.getStepX() * spanLen;
		int endZ = startZ + dir.getStepZ() * spanLen;
		if (Math.abs(startShoreY - ys[0]) >= 2) {
			StructureNodeGraph.buildTerrainStairFlight(level, startX - dir.getStepX(), ys[0], startZ - dir.getStepZ(), dir.getOpposite(), startShoreY - ys[0], pal, pal.buildStair().defaultBlockState(), ruined);
		}
		if (Math.abs(endShoreY - ys[spanLen]) >= 2) {
			StructureNodeGraph.buildTerrainStairFlight(level, endX + dir.getStepX(), ys[spanLen], endZ + dir.getStepZ(), dir, endShoreY - ys[spanLen], pal, pal.buildStair().defaultBlockState(), ruined);
		}
	}

	// =========================================================================
	// 3. ELABORATE ISLAND HARBOR, BOATHOUSE WITH REAL BOATS & WALKABLE LIGHTHOUSE
	// =========================================================================

	private static void tryBuildCoastalHarborAndLighthouse(
		ServerLevel level, AgeChunkGenerator ageGen,
		int townX, int townZ, StructureNodeGraph.ConnectionNode hubNode,
		AgeConfig cfg, AgePalette.BlockPalette pal, StructureNodeGraph.WorldLayout layout,
		java.util.List<int[]> placedLighthouses, boolean ruined, Random r
	) {
		int minDist = (cfg.resolvedVillageStyle() == VillageStyle.WALLED_COMPOUND) ? 46 : 20;
		int maxDist = (cfg.resolvedVillageStyle() == VillageStyle.WALLED_COMPOUND) ? 84 : 76;
		// Search outward from town for a true shoreline opening onto open water (never clipping a Walled Compound!)
		for (int dirIdx = 0; dirIdx < 4; dirIdx++) {
			Direction dir = Direction.from2DDataValue(dirIdx);
			for (int dist = minDist; dist <= maxDist; dist += 3) {
				int sx = townX + dir.getStepX() * dist;
				int sz = townZ + dir.getStepZ() * dist;
				if (layout != null && layout.overlapsBuilding(sx, sz, 12)) continue;
				int yShore = ageGen.computeSurfaceY(sx, sz);
				int ySea = ageGen.computeSurfaceY(sx + dir.getStepX() * 8, sz + dir.getStepZ() * 8);
				if (yShore >= AgeChunkGenerator.SEA_LEVEL && yShore <= AgeChunkGenerator.SEA_LEVEL + 5 && ySea <= AgeChunkGenerator.SEA_LEVEL - 2) {
					buildHarborComplex(level, sx, sz, dir, cfg, pal, layout, placedLighthouses, ruined, r);
					StructureNodeGraph.ConnectionNode harborNode = new StructureNodeGraph.ConnectionNode(
						sx - dir.getStepX() * 3, AgeChunkGenerator.SEA_LEVEL + 1, sz - dir.getStepZ() * 3,
						dir.getOpposite(), StructureNodeGraph.NodeKind.HARBOR_ENTRY, hubNode.groupId()
					);
					StructureNodeGraph.ConnectionNode targetGate = (layout != null)
						? layout.nearestTribeGate(hubNode.groupId(), harborNode.x(), harborNode.z())
						: hubNode;
					StructureNodeGraph.connectSurfaceNodes(level, ageGen, harborNode, targetGate != null ? targetGate : hubNode, pal, cfg, layout, ruined, r);
					return;
				}
			}
		}
	}

	private static void buildHarborComplex(
		ServerLevel level, int sx, int sz, Direction outDir,
		AgeConfig cfg, AgePalette.BlockPalette pal, StructureNodeGraph.WorldLayout layout,
		java.util.List<int[]> placedLighthouses, boolean ruined, Random r
	) {
		int dockY = AgeChunkGenerator.SEA_LEVEL + 1;
		Direction side = outDir.getClockWise();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState slab = pal.buildSlab().defaultBlockState();
		BlockState light = pal.lanternBlock().defaultBlockState();

		// 1. Wide Quay Wharf & Generous Main Pier jutting cleanly into the harbor!
		for (int along = -2; along <= 16; along++) {
			int halfW = (along <= 4) ? 6 : 3;
			for (int w = -halfW; w <= halfW; w++) {
				int px = sx + outDir.getStepX() * along + side.getStepX() * w;
				int pz = sz + outDir.getStepZ() * along + side.getStepZ() * w;
				if (ruined && along > 6 && r.nextInt(7) == 0) continue;
				level.setBlock(new BlockPos(px, dockY, pz), plank, 2);
				for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(px, dockY + dy, pz), Blocks.AIR.defaultBlockState(), 2);
				if ((Math.abs(w) == halfW && along % 4 == 0) || along == 16) {
					AgeStructureGenerator.fillFoundationDown(level, px, dockY, pz, log, 18);
				}
			}
			// Mooring bollards & sleek lanterns along the main pier
			if (along == 6 || along == 14) {
				for (int s : new int[]{-3, 3}) {
					int lx = sx + outDir.getStepX() * along + side.getStepX() * s;
					int lz = sz + outDir.getStepZ() * along + side.getStepZ() * s;
					level.setBlock(new BlockPos(lx, dockY + 1, lz), fence, 2);
					if (!ruined || r.nextBoolean()) level.setBlock(new BlockPos(lx, dockY + 2, lz), light, 2);
				}
			}
		}

		// 2. Covered Boathouse Slip + 3 REAL MOORED RIDEABLE BOATS!
		for (int along = 6; along <= 13; along++) {
			for (int w = 4; w <= 7; w++) {
				int bx = sx + outDir.getStepX() * along + side.getStepX() * w;
				int bz = sz + outDir.getStepZ() * along + side.getStepZ() * w;
				for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(bx, dockY + dy, bz), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(bx, dockY + 4, bz), slab, 2);
				if (w == 7 && (along == 6 || along == 13)) {
					AgeStructureGenerator.fillFoundationDown(level, bx, dockY + 3, bz, log, 18);
				}
			}
		}
		if (!ruined) {
			int[][] boatCoords = {{8, 5, 1}, {12, 5, 0}, {10, -5, 0}};
			for (int[] bc : boatCoords) {
				int boatX = sx + outDir.getStepX() * bc[0] + side.getStepX() * bc[1];
				int boatZ = sz + outDir.getStepZ() * bc[0] + side.getStepZ() * bc[1];
				var boat = (bc[2] == 1 ? EntityTypes.OAK_CHEST_BOAT : EntityTypes.OAK_BOAT).create(level, EntitySpawnReason.STRUCTURE);
				if (boat != null) {
					boat.snapTo(boatX + 0.5, AgeChunkGenerator.SEA_LEVEL + 0.2, boatZ + 0.5, outDir.toYRot(), 0.0f);
					level.addFreshEntity(boat);
				}
			}
		}

		// 3. Fishery Drying Racks (Smokers, Barrels & Fishery Supply Chest with real Fish, Kelp & Fishing Rod!)
		int fx = sx + side.getStepX() * (-4);
		int fz = sz + side.getStepZ() * (-4);
		level.setBlock(new BlockPos(fx, dockY + 1, fz), Blocks.SMOKER.defaultBlockState(), 2);
		level.setBlock(new BlockPos(fx + outDir.getStepX(), dockY + 1, fz + outDir.getStepZ()), Blocks.BARREL.defaultBlockState(), 2);
		BlockPos fishChestPos = new BlockPos(fx - outDir.getStepX(), dockY + 1, fz - outDir.getStepZ());
		level.setBlock(fishChestPos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(fishChestPos) instanceof ChestBlockEntity chest) {
			chest.setItem(0, new ItemStack(Items.COOKED_SALMON, 6 + r.nextInt(6)));
			chest.setItem(1, new ItemStack(Items.COD, 8 + r.nextInt(6)));
			chest.setItem(2, new ItemStack(Items.DRIED_KELP_BLOCK, 4 + r.nextInt(4)));
			chest.setItem(3, new ItemStack(Items.FISHING_ROD, 1));
			chest.setItem(4, new ItemStack(Items.INK_SAC, 5 + r.nextInt(5)));
			if (r.nextInt(3) == 0) chest.setItem(5, new ItemStack(Items.NAUTILUS_SHELL, 1));
		}

		// 4. Floating Lantern Channel Buoys guiding ships out into open water (skipping bridges!)
		for (int buoy = 22; buoy <= 34; buoy += 6) {
			int bx = sx + outDir.getStepX() * buoy + side.getStepX() * (buoy == 28 ? 3 : -3);
			int bz = sz + outDir.getStepZ() * buoy + side.getStepZ() * (buoy == 28 ? 3 : -3);
			if (layout != null && layout.hasBridgeNear(bx, bz, 12)) continue;
			level.setBlock(new BlockPos(bx, AgeChunkGenerator.SEA_LEVEL, bz), plank, 2);
			level.setBlock(new BlockPos(bx, AgeChunkGenerator.SEA_LEVEL + 1, bz), fence, 2);
			if (!ruined) level.setBlock(new BlockPos(bx, AgeChunkGenerator.SEA_LEVEL + 2, bz), light, 2);
		}

		// 5. Max ONE Coastal Lighthouse anchored right on the shoreline headland (skip if another stands within 180 blocks!)
		int lx = sx + outDir.getStepX() * 2 + side.getStepX() * (-8);
		int lz = sz + outDir.getStepZ() * 2 + side.getStepZ() * (-8);
		boolean lighthouseNearby = false;
		if (placedLighthouses != null) {
			for (int[] existing : placedLighthouses) {
				if (Math.hypot(lx - existing[0], lz - existing[1]) < 180.0) {
					lighthouseNearby = true;
					break;
				}
			}
		}
		if (!lighthouseNearby) {
			int ly = Math.max(AgeChunkGenerator.SEA_LEVEL + 1, AgeStructureGenerator.computeSafeGroundY(level, lx, lz));
			buildWalkableLighthouse(level, lx, ly, lz, side, pal, ruined);
			if (placedLighthouses != null) placedLighthouses.add(new int[]{lx, lz});
			if (layout != null) {
				layout.registerBuilding(new StructureNodeGraph.PlotFootprint(lx - 3, lx + 3, lz - 3, lz + 3, ly, ly + 19, 1, "coastal_lighthouse"));
			}
		}
		if (layout != null) {
			layout.registerBuilding(new StructureNodeGraph.PlotFootprint(sx - 10, sx + 10, sz - 10, sz + 10, dockY, dockY + 6, 4, "coastal_harbor"));
		}
	}

	private static void buildWalkableLighthouse(
		ServerLevel level, int cx, int y0, int cz, Direction doorFacing, AgePalette.BlockPalette pal, boolean ruined
	) {
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState stripe = Blocks.CONCRETE.white().defaultBlockState();
		BlockState redBand = Blocks.DYED_TERRACOTTA.red().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		int h = 16;

		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
				AgeStructureGenerator.fillFoundationDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 14);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), stone, 2);
				boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
				for (int dy = 1; dy <= h + 2; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == h + 2) {
						level.setBlock(p, (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) ? pal.buildSlab().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
					} else if (dy == h - 2 || dy == 6 || dy == 11) {
						level.setBlock(p, wall ? stone : plank, 2);
					} else if (!wall) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (dy >= h - 1 && dy <= h + 1) {
						// Glass lantern beacon chamber!
						level.setBlock(p, (dy == h + 1) ? stone : Blocks.GLASS.defaultBlockState(), 2);
					} else {
						BlockState band = (dy <= 3) ? stone : (((dy / 3) & 1) == 0 ? stripe : redBand);
						level.setBlock(p, band, 2);
					}
				}
			}
		}
		AgeStructureGenerator.placeDoor(level, new BlockPos(cx + doorFacing.getStepX() * 2, y0 + 1, cz + doorFacing.getStepZ() * 2),
			doorFacing.getOpposite(), pal.doorBlock());
		// Continuous interior ladder up to the Sea-Lantern Beacon Room!
		for (int dy = 1; dy <= h - 2; dy++) {
			level.setBlock(new BlockPos(cx - 1, y0 + dy, cz - 1), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST), 2);
		}
		if (!ruined) {
			level.setBlock(new BlockPos(cx, y0 + h - 1, cz), Blocks.SEA_LANTERN.defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx, y0 + h, cz), Blocks.SEA_LANTERN.defaultBlockState(), 2);
		}
	}

	// =========================================================================
	// 4. RESOURCE-DRIVEN CIVILIZATION INDUSTRY SITES (REAL USEFUL RESOURCES!)
	// =========================================================================

	private static void buildCivilizationIndustrySite(
		ServerLevel level, AgeChunkGenerator ageGen, AgeConfig.TribeInfo tribe,
		StructureNodeGraph.ConnectionNode hubNode, AgeConfig cfg, AgePalette.BlockPalette pal,
		StructureNodeGraph.WorldLayout layout, boolean ruined, Random r
	) {
		double ang = (tribe.tribeId() * 2.1 + 0.9) + r.nextDouble() * 0.5;
		double dist = (cfg.resolvedVillageStyle() == VillageStyle.WALLED_COMPOUND) ? 64.0 : 48.0;
		int ix = tribe.centerX() + (int) Math.round(Math.cos(ang) * dist);
		int iz = tribe.centerZ() + (int) Math.round(Math.sin(ang) * dist);
		if (Math.hypot(ix, iz) < 30.0) return;
		if (layout != null && layout.overlapsBuilding(ix, iz, 13)) return;
		int iy = ageGen.computeSurfaceY(ix, iz);
		if (iy <= AgeChunkGenerator.SEA_LEVEL + 1) return;

		Direction towardTown = AgeStructureGenerator.directionFromDelta(tribe.centerX() - ix, tribe.centerZ() - iz);
		StructureNodeGraph.ConnectionNode indNode = StructureNodeGraph.prepareSurroundPlot(
			level, ix, iy, iz, 8, 8, 3, 16, towardTown, true, cfg, pal, layout, tribe.tribeId(), "industry_" + tribe.tribeId(), r
		);

		IndustryType industry = cfg.resolvedIndustry();
		switch (industry) {
			case MINEHEAD -> buildMineheadAndSmelter(level, ix, iy, iz, cfg, pal, ruined, r);
			case LUMBER_MILL -> buildLumberMillCamp(level, ix, iy, iz, pal, ruined, r);
			case CRYSTAL_QUARRY -> buildCrystalQuarryDerrick(level, ix, iy, iz, cfg, pal, ruined, r);
			case WINDMILL_GRANARY -> buildWalkableWindmill(level, ix, iy, iz, pal, ruined, r);
			case HARBOR_FISHERY -> buildLumberMillCamp(level, ix, iy, iz, pal, ruined, r);
		}
		if (ruined) {
			AgeStructureGenerator.applyPostCivWeathering(level, ix, iy, iz, 14, 16, r);
		}
		// Connect Industry Perimeter Node straight back to the nearest exterior Gate/Hub Node via lit stair road!
		StructureNodeGraph.ConnectionNode targetGate = (layout != null)
			? layout.nearestTribeGate(hubNode.groupId(), indNode.x(), indNode.z())
			: hubNode;
		StructureNodeGraph.connectSurfaceNodes(level, ageGen, indNode, targetGate != null ? targetGate : hubNode, pal, cfg, layout, ruined, r);
	}

	private static void buildMineheadAndSmelter(
		ServerLevel level, int cx, int y0, int cz, AgeConfig cfg, AgePalette.BlockPalette pal, boolean ruined, Random r
	) {
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState oreBlock = switch (cfg.resourceFocus()) {
			case DIAMOND_RICH -> Blocks.DIAMOND_ORE.defaultBlockState();
			case GOLD_EMERALD -> Blocks.GOLD_ORE.defaultBlockState();
			case ANCIENT_DEBRIS -> Blocks.ANCIENT_DEBRIS.defaultBlockState();
			default -> Blocks.IRON_ORE.defaultBlockState();
		};
		BlockState rawPile = switch (cfg.resourceFocus()) {
			case DIAMOND_RICH -> Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
			case GOLD_EMERALD -> Blocks.RAW_GOLD_BLOCK.defaultBlockState();
			case ANCIENT_DEBRIS -> Blocks.GILDED_BLACKSTONE.defaultBlockState();
			default -> Blocks.RAW_IRON_BLOCK.defaultBlockState();
		};

		// 1. Level work yard + exposed ore stockpiles + blast furnace smelter row!
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				AgeStructureGenerator.fillFoundationDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 12);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), Blocks.GRAVEL.defaultBlockState(), 2);
				for (int dy = 1; dy <= 8; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}

		// 2. Timber-Braced Descending Mine Shaft with Real Rails & Exposed Ore Veins!
		for (int step = 0; step < 12; step++) {
			int mz = cz - 2 - step;
			int my = y0 - step;
			for (int ox = -1; ox <= 1; ox++) {
				level.setBlock(new BlockPos(cx + ox, my, mz), pal.buildStone().defaultBlockState(), 2);
				for (int dy = 1; dy <= 3; dy++) level.setBlock(new BlockPos(cx + ox, my + dy, mz), Blocks.AIR.defaultBlockState(), 2);
			}
			// Timber support arches every 3 blocks + embedded signature ore veins along the shaft walls!
			if (step % 3 == 0) {
				for (int dy = 1; dy <= 3; dy++) {
					level.setBlock(new BlockPos(cx - 2, my + dy, mz), log, 2);
					level.setBlock(new BlockPos(cx + 2, my + dy, mz), log, 2);
				}
				for (int ox = -2; ox <= 2; ox++) level.setBlock(new BlockPos(cx + ox, my + 4, mz), plank, 2);
				if (!ruined) level.setBlock(new BlockPos(cx, my + 3, mz), Blocks.LANTERN.defaultBlockState(), 2);
			} else {
				level.setBlock(new BlockPos(cx - 2, my + 1, mz), oreBlock, 2);
				level.setBlock(new BlockPos(cx + 2, my + 2, mz), oreBlock, 2);
			}
			if (!ruined || r.nextInt(4) != 0) {
				level.setBlock(new BlockPos(cx, my + 1, mz), Blocks.RAIL.defaultBlockState(), 2);
			}
		}

		// Spawn real Chest Minecart on the minehead rail!
		var cart = EntityTypes.CHEST_MINECART.create(level, EntitySpawnReason.STRUCTURE);
		if (cart != null) {
			cart.snapTo(cx + 0.5, y0 + 1.2, cz - 1.5, 0, 0);
			level.addFreshEntity(cart);
		}

		// 3. Wooden Hoist Crane over the Minehead + Smelter Yard + Stacked Raw Ore Piles!
		for (int dy = 1; dy <= 7; dy++) {
			level.setBlock(new BlockPos(cx - 3, y0 + dy, cz - 1), log, 2);
			level.setBlock(new BlockPos(cx + 3, y0 + dy, cz - 1), log, 2);
		}
		for (int dx = -3; dx <= 3; dx++) level.setBlock(new BlockPos(cx + dx, y0 + 7, cz - 1), plank, 2);
		level.setBlock(new BlockPos(cx, y0 + 6, cz - 1), Blocks.IRON_CHAIN.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx, y0 + 5, cz - 1), Blocks.IRON_CHAIN.defaultBlockState(), 2);

		// Stacked Real Harvestable Ore Stockpile + Blast Furnaces
		level.setBlock(new BlockPos(cx + 4, y0 + 1, cz + 2), rawPile, 2);
		level.setBlock(new BlockPos(cx + 5, y0 + 1, cz + 2), rawPile, 2);
		level.setBlock(new BlockPos(cx + 4, y0 + 2, cz + 2), rawPile, 2);
		level.setBlock(new BlockPos(cx - 4, y0 + 1, cz + 2), Blocks.BLAST_FURNACE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 4, y0 + 1, cz + 3), Blocks.BLAST_FURNACE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 4, y0 + 1, cz + 4), Blocks.ANVIL.defaultBlockState(), 2);

		// Miner's Supply Chest (100% real useful mining gear & harvested ores!)
		BlockPos chestPos = new BlockPos(cx + 3, y0 + 1, cz + 4);
		level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
			chest.setItem(0, new ItemStack(cfg.resourceFocus() == ResourceFocus.DIAMOND_RICH ? Items.DIAMOND_PICKAXE : Items.IRON_PICKAXE, 1));
			chest.setItem(1, new ItemStack(Items.COAL, 14 + r.nextInt(10)));
			chest.setItem(2, new ItemStack(Items.TORCH, 16));
			chest.setItem(3, new ItemStack(Items.RAIL, 12));
			if (cfg.resourceFocus() == ResourceFocus.DIAMOND_RICH) {
				chest.setItem(4, new ItemStack(Items.DIAMOND, 3 + r.nextInt(4)));
			} else if (cfg.resourceFocus() == ResourceFocus.GOLD_EMERALD) {
				chest.setItem(4, new ItemStack(Items.GOLD_INGOT, 8 + r.nextInt(6)));
				chest.setItem(5, new ItemStack(Items.EMERALD, 4 + r.nextInt(4)));
			} else if (cfg.resourceFocus() == ResourceFocus.ANCIENT_DEBRIS) {
				chest.setItem(4, new ItemStack(Items.NETHERITE_SCRAP, 1 + r.nextInt(2)));
				chest.setItem(5, new ItemStack(Items.GOLD_INGOT, 8));
			} else {
				chest.setItem(4, new ItemStack(Items.IRON_INGOT, 10 + r.nextInt(8)));
				chest.setItem(5, new ItemStack(Items.RAW_COPPER, 10));
			}
		}
	}

	private static void buildLumberMillCamp(
		ServerLevel level, int cx, int y0, int cz, AgePalette.BlockPalette pal, boolean ruined, Random r
	) {
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState slab = pal.buildSlab().defaultBlockState();

		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				AgeStructureGenerator.fillFoundationDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 12);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), Blocks.COARSE_DIRT.defaultBlockState(), 2);
				for (int dy = 1; dy <= 6; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		// Covered Sawmill Shed (Stonecutter "Circular Saw" + Plank Conveyor!)
		for (int dx = -3; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), plank, 2);
				level.setBlock(new BlockPos(cx + dx, y0 + 4, cz + dz), slab, 2);
			}
		}
		for (int dx : new int[]{-3, 2}) {
			for (int dz : new int[]{-2, 2}) {
				for (int dy = 1; dy <= 3; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), log, 2);
			}
		}
		level.setBlock(new BlockPos(cx, y0 + 1, cz), Blocks.STONECUTTER.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 1, y0 + 1, cz), log, 2);
		level.setBlock(new BlockPos(cx + 1, y0 + 1, cz), plank, 2);

		// Stacked Real Harvestable Log Piles & Woodcutter Chest!
		for (int dz = -2; dz <= 2; dz++) {
			level.setBlock(new BlockPos(cx + 4, y0 + 1, cz + dz), log, 2);
			level.setBlock(new BlockPos(cx + 5, y0 + 1, cz + dz), log, 2);
			if (Math.abs(dz) <= 1) level.setBlock(new BlockPos(cx + 4, y0 + 2, cz + dz), log, 2);
		}
		if (!ruined) level.setBlock(new BlockPos(cx - 4, y0 + 1, cz + 4), Blocks.CAMPFIRE.defaultBlockState(), 2);
		BlockPos chestPos = new BlockPos(cx - 2, y0 + 1, cz + 4);
		level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
			chest.setItem(0, new ItemStack(Items.IRON_AXE, 1));
			chest.setItem(1, new ItemStack(pal.logBlock().asItem(), 24 + r.nextInt(16)));
			chest.setItem(2, new ItemStack(pal.plankBlock().asItem(), 32));
			chest.setItem(3, new ItemStack(Items.CHARCOAL, 12));
			chest.setItem(4, new ItemStack(Items.SCAFFOLDING, 16));
		}
	}

	private static void buildCrystalQuarryDerrick(
		ServerLevel level, int cx, int y0, int cz, AgeConfig cfg, AgePalette.BlockPalette pal, boolean ruined, Random r
	) {
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		// Stepped 3-tier open-pit Crystal Quarry revealing real Lapis, Emerald, Quartz & Amethyst!
		for (int tier = 0; tier < 4; tier++) {
			int rad = 6 - tier;
			int y = y0 - tier;
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					boolean rim = Math.abs(dx) == rad || Math.abs(dz) == rad;
					if (rim) {
						BlockState vein = switch ((dx * 7 + dz * 13 + tier) & 7) {
							case 0 -> Blocks.LAPIS_ORE.defaultBlockState();
							case 1 -> Blocks.EMERALD_ORE.defaultBlockState();
							case 2 -> Blocks.AMETHYST_BLOCK.defaultBlockState();
							case 3 -> Blocks.NETHER_QUARTZ_ORE.defaultBlockState();
							default -> stone;
						};
						level.setBlock(new BlockPos(cx + dx, y, cz + dz), vein, 2);
					} else {
						level.setBlock(new BlockPos(cx + dx, y, cz + dz), Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		// Quarry floor with exposed Crystal Heart + Scaffolding Ladder Climb + Overhead Derrick!
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				level.setBlock(new BlockPos(cx + dx, y0 - 4, cz + dz),
					(dx == 0 && dz == 0) ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState(), 2);
			}
		}
		for (int dy = -3; dy <= 0; dy++) {
			level.setBlock(new BlockPos(cx - 2, y0 + dy, cz), Blocks.SCAFFOLDING.defaultBlockState(), 2);
		}
		// Wooden/Copper Extraction Derrick Crane
		for (int dy = 1; dy <= 7; dy++) {
			level.setBlock(new BlockPos(cx - 5, y0 + dy, cz - 5), pal.buildPillar().defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx + 5, y0 + dy, cz - 5), pal.buildPillar().defaultBlockState(), 2);
		}
		for (int dx = -5; dx <= 5; dx++) level.setBlock(new BlockPos(cx + dx, y0 + 7, cz - 5), Blocks.COPPER_BLOCK.waxed().unaffected().defaultBlockState(), 2);
		if (!ruined) level.setBlock(new BlockPos(cx, y0 + 6, cz - 5), Blocks.SEA_LANTERN.defaultBlockState(), 2);

		BlockPos chestPos = new BlockPos(cx + 5, y0 + 1, cz + 5);
		level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
			chest.setItem(0, new ItemStack(Items.LAPIS_LAZULI, 12 + r.nextInt(10)));
			chest.setItem(1, new ItemStack(Items.AMETHYST_SHARD, 12 + r.nextInt(8)));
			chest.setItem(2, new ItemStack(Items.QUARTZ, 12 + r.nextInt(8)));
			chest.setItem(3, new ItemStack(Items.EMERALD, 3 + r.nextInt(4)));
			chest.setItem(4, new ItemStack(Items.SPYGLASS, 1));
			chest.setItem(5, new ItemStack(ReltoItems.BLANK_LINKING_BOOK, 1));
		}
	}

	private static void buildWalkableWindmill(
		ServerLevel level, int cx, int y0, int cz, AgePalette.BlockPalette pal, boolean ruined, Random r
	) {
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState sail = Blocks.WOOL.white().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		int h = 13;

		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				if (Math.abs(dx) == 3 && Math.abs(dz) == 3) continue;
				AgeStructureGenerator.fillFoundationDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 12);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), stone, 2);
				boolean wall = Math.abs(dx) == 3 || Math.abs(dz) == 3;
				for (int dy = 1; dy <= h + 1; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == h + 1) {
						level.setBlock(p, (Math.abs(dx) <= 2 && Math.abs(dz) <= 2) ? pal.buildSlab().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
					} else if (dy == 5 || dy == 9) {
						level.setBlock(p, wall ? log : plank, 2);
					} else if (wall) {
						level.setBlock(p, (dy <= 4) ? stone : plank, 2);
					} else {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		AgeStructureGenerator.placeDoor(level, new BlockPos(cx, y0 + 1, cz + 3), Direction.NORTH, pal.doorBlock());
		// Continuous interior ladder up to the Grinding Loft!
		for (int dy = 1; dy <= 9; dy++) {
			level.setBlock(new BlockPos(cx - 2, y0 + dy, cz - 1), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST), 2);
		}
		level.setBlock(new BlockPos(cx, y0 + 6, cz), Blocks.GRINDSTONE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 1, y0 + 1, cz - 1), Blocks.HAY_BLOCK.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 1, y0 + 2, cz - 1), Blocks.HAY_BLOCK.defaultBlockState(), 2);

		// Giant 4-Blade Windmill Sails on the South Face!
		int hubY = y0 + 10;
		int sailZ = cz + 4;
		level.setBlock(new BlockPos(cx, hubY, sailZ), log, 2);
		for (int arm = 1; arm <= 6; arm++) {
			// Up, Down, Left, Right blades
			level.setBlock(new BlockPos(cx, hubY + arm, sailZ), fence, 2);
			level.setBlock(new BlockPos(cx, hubY - arm, sailZ), fence, 2);
			level.setBlock(new BlockPos(cx + arm, hubY, sailZ), fence, 2);
			level.setBlock(new BlockPos(cx - arm, hubY, sailZ), fence, 2);
			if (arm >= 2 && (!ruined || r.nextInt(3) != 0)) {
				level.setBlock(new BlockPos(cx + 1, hubY + arm, sailZ), sail, 2);
				level.setBlock(new BlockPos(cx - 1, hubY - arm, sailZ), sail, 2);
				level.setBlock(new BlockPos(cx + arm, hubY - 1, sailZ), sail, 2);
				level.setBlock(new BlockPos(cx - arm, hubY + 1, sailZ), sail, 2);
			}
		}

		BlockPos chestPos = new BlockPos(cx + 2, y0 + 1, cz + 1);
		level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
			chest.setItem(0, new ItemStack(Items.WHEAT, 24 + r.nextInt(16)));
			chest.setItem(1, new ItemStack(Items.BREAD, 8 + r.nextInt(6)));
			chest.setItem(2, new ItemStack(Items.CARROT, 12));
			chest.setItem(3, new ItemStack(Items.POTATO, 12));
			chest.setItem(4, new ItemStack(Items.HONEY_BOTTLE, 3));
		}
	}

	private static void buildBorderWatchpost(
		ServerLevel level, int cx, int y0, int cz, AgePalette.BlockPalette pal,
		AgeConfig.TribeInfo t0, AgeConfig.TribeInfo t1, boolean ruined, Random r
	) {
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				AgeStructureGenerator.fillFoundationDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 10);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), stone, 2);
				for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		for (int dx = -4; dx <= 4; dx++) {
			if (Math.abs(dx) >= 2) {
				level.setBlock(new BlockPos(cx + dx, y0 + 1, cz), stone, 2);
				level.setBlock(new BlockPos(cx + dx, y0 + 2, cz), fence, 2);
			}
		}
		level.setBlock(new BlockPos(cx - 3, y0 + 3, cz), AgeStructureGenerator.getFactionBanner(t0.emblem()), 2);
		level.setBlock(new BlockPos(cx + 3, y0 + 3, cz), AgeStructureGenerator.getFactionBanner(t1.emblem()), 2);
		if (!ruined) level.setBlock(new BlockPos(cx, y0 + 1, cz - 1), Blocks.CAMPFIRE.defaultBlockState(), 2);
		if (ruined) AgeStructureGenerator.applyPostCivWeathering(level, cx, y0, cz, 6, 5, r);
	}

	// =========================================================================
	// 5. SECRET SUBTERRANEAN UNDERCROFT TUNNEL NETWORK BENEATH EVERY VILLAGE!
	// =========================================================================

	private static void buildSecretUndercroftNetwork(
		ServerLevel level, int cx, int surfaceY, int cz,
		AgeConfig cfg, AgePalette.BlockPalette pal, boolean ruined, Random r
	) {
		int vaultY = surfaceY - 9;
		if (vaultY < level.getMinY() + 12) return;

		BlockState brick = ruined ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
		BlockState floor = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();

		// 1. Hidden Subterranean Council / Relic Vault (9x9, 4 blocks tall) right beneath the Village Square!
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				boolean wall = Math.abs(dx) == 4 || Math.abs(dz) == 4;
				for (int dy = 0; dy <= 4; dy++) {
					BlockPos p = new BlockPos(cx + dx, vaultY + dy, cz + dz);
					if (dy == 0) level.setBlock(p, floor, 2);
					else if (dy == 4 || wall) level.setBlock(p, (r.nextInt(5) == 0 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : brick), 2);
					else level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
		// Furnish the Secret Undercroft Chamber!
		level.setBlock(new BlockPos(cx, vaultY + 3, cz), light, 2);
		level.setBlock(new BlockPos(cx, vaultY + 1, cz), Blocks.CARTOGRAPHY_TABLE.defaultBlockState(), 2);
		for (int k = -2; k <= 2; k++) {
			level.setBlock(new BlockPos(cx - 3, vaultY + 1, cz + k), Blocks.BOOKSHELF.defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx - 3, vaultY + 2, cz + k), Blocks.BOOKSHELF.defaultBlockState(), 2);
		}
		// Secret Undercroft Vault Chest (real useful rewards + Lore/Relto Page odds!)
		BlockPos secretChest = new BlockPos(cx + 3, vaultY + 1, cz - 2);
		AgeStructureGenerator.placeRuinLootChest(level, secretChest, cfg, r);
		if (level.getBlockEntity(secretChest) instanceof ChestBlockEntity chest) {
			chest.setItem(7, new ItemStack(Items.EMERALD, 5 + r.nextInt(6)));
			chest.setItem(8, new ItemStack(Items.EXPERIENCE_BOTTLE, 8 + r.nextInt(8)));
		}

		// 2. Hidden Entrance Trapdoor Shaft tucked discreetly beside the Village Plaza (cx - 2, surfaceY, cz + 4)!
		int entX = cx - 2, entZ = cz + 4;
		for (int y = vaultY + 1; y <= surfaceY; y++) {
			for (int ox = -1; ox <= 1; ox++) {
				for (int oz = -1; oz <= 1; oz++) {
					if (ox == 0 && oz == 0) continue;
					if (y < surfaceY) level.setBlock(new BlockPos(entX + ox, y, entZ + oz), brick, 2);
				}
			}
			level.setBlock(new BlockPos(entX, y, entZ), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), 2);
		}
		// Discreet closed Spruce Trapdoor flush with the stone plaza!
		level.setBlock(new BlockPos(entX, surfaceY + 1, entZ),
			Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, false), 2);

		// 3. Three Subterranean Brick Tunnels branching out beneath the village + a Secret Wilderness Escape Hatch!
		int escapeDist = 28;
		int[][] dirs = {{1, 0}, {-1, 0}, {0, -1}};
		for (int i = 0; i < dirs.length; i++) {
			int dx = dirs[i][0], dz = dirs[i][1];
			int len = (i == 0) ? escapeDist : 16;
			for (int s = 4; s <= len; s++) {
				int tx = cx + dx * s;
				int tz = cz + dz * s;
				for (int w = -1; w <= 1; w++) {
					int rx = tx + dz * w;
					int rz = tz - dx * w;
					level.setBlock(new BlockPos(rx, vaultY, rz), floor, 2);
					level.setBlock(new BlockPos(rx, vaultY + 3, rz), brick, 2);
					if (w == 0) {
						level.setBlock(new BlockPos(rx, vaultY + 1, rz), Blocks.AIR.defaultBlockState(), 2);
						level.setBlock(new BlockPos(rx, vaultY + 2, rz), Blocks.AIR.defaultBlockState(), 2);
					} else {
						level.setBlock(new BlockPos(rx, vaultY + 1, rz), brick, 2);
						level.setBlock(new BlockPos(rx, vaultY + 2, rz), brick, 2);
					}
				}
				if (s % 6 == 0 && !ruined) {
					level.setBlock(new BlockPos(tx, vaultY + 2, tz), Blocks.TORCH.defaultBlockState(), 2);
				}
			}
			if (i == 0) {
				// Secret Escape Hatch rising cleanly up into the wilderness outside town!
				int ex = cx + dx * escapeDist;
				int ez = cz + dz * escapeDist;
				int topY = AgeStructureGenerator.computeSafeGroundY(level, ex, ez);
				for (int y = vaultY + 1; y <= topY; y++) {
					level.setBlock(new BlockPos(ex, y, ez), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST), 2);
					level.setBlock(new BlockPos(ex + 1, y, ez), brick, 2);
				}
				level.setBlock(new BlockPos(ex, topY + 1, ez),
					Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, false), 2);
				level.setBlock(new BlockPos(ex + 1, topY + 1, ez), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
			} else {
				// Hidden dead-end storage cellar alcoves with supply barrels!
				int ax = cx + dx * 16;
				int az = cz + dz * 16;
				level.setBlock(new BlockPos(ax, vaultY + 1, az), Blocks.BARREL.defaultBlockState(), 2);
				level.setBlock(new BlockPos(ax, vaultY + 2, az), Blocks.COBWEB.defaultBlockState(), 2);
			}
		}
	}
}
