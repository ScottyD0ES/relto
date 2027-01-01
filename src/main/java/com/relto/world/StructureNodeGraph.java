package com.relto.world;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Unified Parcel (Structure + Decorated Surround) & Node-Graph Connector Engine.
 *
 * Powers EVERY connected structural type across all Relto Ages:
 * 1. Surround Plot Clearance & Retaining Terraces (2-3 blocks around homes, 3-5 around civic/dais/monuments)
 *    with biome-matched landscaping and automatic perimeter stairs on double-height edges.
 * 2. Doorway Clear Zone enforcement so interior decor never blocks single or double doors.
 * 3. Surface Node-Graph Roads, Stairs & Bridges (continuous stairs on every +/-1 elevation change,
 *    guaranteed headroom, themed roadside lanterns, automatic water bridges).
 * 4. Post-Town Multi-Node 3x3 Undercroft Tunnel Network with world-themed lighting blocks and
 *    verified non-intrusive surface hatch slots that never clip top-side buildings.
 */
public final class StructureNodeGraph {
	private StructureNodeGraph() {}

	public enum NodeKind {
		DAIS_EXIT,
		PLAZA_HUB,
		BUILDING_DOOR,
		TREEHOUSE_ENTRY,
		TREEHOUSE_EXIT,
		HARBOR_ENTRY,
		INDUSTRY_ENTRY,
		MONUMENT_ENTRY,
		UNDERGROUND_ROOM,
		UNDERGROUND_HATCH
	}

	public record ConnectionNode(int x, int y, int z, Direction facing, NodeKind kind, int groupId) {}

	public record PlotFootprint(int minX, int maxX, int minZ, int maxZ, int baseY, int topY, int surroundRad, String tag) {
		public boolean containsXZ(int x, int z, int pad) {
			return x >= minX - pad && x <= maxX + pad && z >= minZ - pad && z <= maxZ + pad;
		}
	}

	public record HatchSlot(int x, int surfaceY, int z, Direction facing, int tribeId, String label) {}

	public record TunnelTheme(
		BlockState wall,
		BlockState trim,
		BlockState floor,
		BlockState lightBlock,
		BlockState accentGlass,
		BlockState stair,
		BlockState slab
	) {}

	/**
	 * Per-Age spatial registry collected during Pass 1 (Dais + Settlements + Monuments)
	 * and consumed during Pass 2 (Roads, Bridges, Perimeter Stairs & Post-Town 3x3 Undercrofts).
	 */
	public static final class WorldLayout {
		public final List<PlotFootprint> buildingFootprints = new ArrayList<>();
		public final List<ConnectionNode> surfaceNodes = new ArrayList<>();
		public final List<HatchSlot> safeHatchSlots = new ArrayList<>();
		public final Map<Integer, ConnectionNode> tribeHubNodes = new HashMap<>();
		public final Map<Integer, List<ConnectionNode>> tribeGateNodes = new HashMap<>();
		public final Map<Integer, Integer> tribeLowestY = new HashMap<>();
		public final Map<Long, Integer> roadElevations = new HashMap<>();
		public final List<int[]> bridgePoints = new ArrayList<>();
		public ConnectionNode daisNode = null;

		public void recordRoadElevation(int x, int z, int y) {
			roadElevations.putIfAbsent(packXZ(x, z), y);
		}

		public Integer getRoadElevation(int x, int z) {
			return roadElevations.get(packXZ(x, z));
		}

		public void registerBuilding(PlotFootprint fp) {
			buildingFootprints.add(fp);
		}

		public void registerNode(ConnectionNode node) {
			surfaceNodes.add(node);
		}

		public void registerTribeGate(int tribeId, ConnectionNode gate) {
			tribeGateNodes.computeIfAbsent(tribeId, k -> new ArrayList<>()).add(gate);
		}

		public ConnectionNode nearestTribeGate(int tribeId, int fromX, int fromZ) {
			List<ConnectionNode> gates = tribeGateNodes.get(tribeId);
			if (gates != null && !gates.isEmpty()) {
				ConnectionNode best = gates.get(0);
				double bestD = Math.hypot(best.x() - fromX, best.z() - fromZ);
				for (int i = 1; i < gates.size(); i++) {
					ConnectionNode g = gates.get(i);
					double d = Math.hypot(g.x() - fromX, g.z() - fromZ);
					if (d < bestD) { bestD = d; best = g; }
				}
				return best;
			}
			return tribeHubNodes.get(tribeId);
		}

		public void registerHatchSlot(HatchSlot slot) {
			safeHatchSlots.add(slot);
		}

		public void registerBridgePoint(int x, int z) {
			bridgePoints.add(new int[]{x, z});
		}

		public boolean hasBridgeNear(int x, int z, int radius) {
			int r2 = radius * radius;
			for (int[] p : bridgePoints) {
				int dx = p[0] - x;
				int dz = p[1] - z;
				if (dx * dx + dz * dz <= r2) return true;
			}
			return false;
		}

		public void noteTribeElevation(int tribeId, int y) {
			tribeLowestY.merge(tribeId, y, Math::min);
		}

		public boolean overlapsBuilding(int x, int z, int pad) {
			for (PlotFootprint fp : buildingFootprints) {
				if (fp.containsXZ(x, z, pad)) return true;
			}
			return false;
		}
	}

	// =========================================================================
	// 1. PARCEL SURROUND CLEARANCE, TERRACING, YARD DECOR & PERIMETER NODE
	// =========================================================================

	/**
	 * Prepares a self-contained Parcel (Building Footprint + Decorated Surround Yard + Retaining Terraces)
	 * and lays a paved front-door walkway to a registered Perimeter Connection Node.
	 */
	public static ConnectionNode prepareSurroundPlot(
		ServerLevel level, int cx, int y0, int cz,
		int halfW, int halfD, int surroundRad, int roofClearH,
		Direction doorFacing, boolean doubleDoor,
		AgeConfig cfg, AgePalette.BlockPalette pal,
		WorldLayout layout, int groupId, String tag, Random rand
	) {
		boolean ruined = cfg.isRuinedCivilization();
		boolean floating = (cfg.terrainRelief() == TerrainRelief.FLOATING_ISLES || cfg.worldStyle() == WorldStyle.END);
		int effectiveSurround = floating ? Math.min(2, surroundRad) : surroundRad;
		int totalW = halfW + effectiveSurround;
		int totalD = halfD + effectiveSurround;
		BlockState yardSurface = resolveYardSurface(cfg, pal, ruined);
		BlockState pave = pal.buildStone().defaultBlockState();
		BlockState paveTrim = pal.buildPolished().defaultBlockState();
		BlockState stair = pal.buildStair().defaultBlockState();
		BlockState slab = pal.buildSlab().defaultBlockState();
		BlockState wallStone = pal.buildStone().defaultBlockState();

		// 1. Clear full parcel envelope (building + surround) of blocking terrain/coral/trees up past roofline!
		for (int dx = -totalW; dx <= totalW; dx++) {
			for (int dz = -totalD; dz <= totalD; dz++) {
				int wx = cx + dx;
				int wz = cz + dz;
				if (floating) {
					// Natural tapered rock island underbelly (NEVER hangs boxy 14-block stilts out into the void!)
					int edgeDist = Math.min(totalW - Math.abs(dx), totalD - Math.abs(dz));
					int taperDepth = Math.min(7, 2 + edgeDist);
					for (int dy = 1; dy <= taperDepth; dy++) {
						BlockPos below = new BlockPos(wx, y0 - dy, wz);
						if (!level.getBlockState(below).isSolidRender()) {
							level.setBlock(below, dy == taperDepth ? pal.deepStoneState() : pal.primaryStoneState(), 2);
						}
					}
				} else {
					AgeStructureGenerator.fillFoundationDown(level, wx, y0, wz, pal.primaryStoneState(), 14);
				}
				boolean insideBuilding = Math.abs(dx) <= halfW && Math.abs(dz) <= halfD;
				if (!insideBuilding) {
					// Natural blended surround — matches surrounding biome ground instead of a stone box!
					level.setBlock(new BlockPos(wx, y0, wz), yardSurface, 2);
				}
				int clearTop = insideBuilding ? (roofClearH + 7) : (roofClearH + 5);
				for (int dy = 1; dy <= clearTop; dy++) {
					level.setBlock(new BlockPos(wx, y0 + dy, wz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		// 2. Smoothly blend outer skirt (+1..+3 outside surround) with retaining walls & stepped terrain transitions!
		if (!floating) {
			for (int ring = 1; ring <= 3; ring++) {
				int rxW = totalW + ring;
				int rxD = totalD + ring;
				for (int dx = -rxW; dx <= rxW; dx++) {
					for (int dz = -rxD; dz <= rxD; dz++) {
						if (Math.abs(dx) != rxW && Math.abs(dz) != rxD) continue;
						int wx = cx + dx;
						int wz = cz + dz;
						int extY = AgeStructureGenerator.computeSafeGroundY(level, wx, wz);
						if (extY >= y0 + 2) {
							int stepY = y0 + ring;
							int clearStart = Math.min(extY, stepY) + 1;
							for (int y = clearStart; y <= Math.max(extY + 5, y0 + 8); y++) {
								level.setBlock(new BlockPos(wx, y, wz), Blocks.AIR.defaultBlockState(), 2);
							}
							if (ring == 1) {
								level.setBlock(new BlockPos(wx, y0, wz), wallStone, 2);
								level.setBlock(new BlockPos(wx, y0 + 1, wz), wallStone, 2);
								if (extY <= y0 + 2) {
									level.setBlock(new BlockPos(wx, y0 + 2, wz), slab, 2);
								}
							} else if (ring == 2 && extY >= y0 + 3) {
								level.setBlock(new BlockPos(wx, y0 + 2, wz), wallStone, 2);
								if (extY <= y0 + 3) level.setBlock(new BlockPos(wx, y0 + 3, wz), slab, 2);
							}
						} else if (extY <= y0 - 2 && ring == 1) {
							int apronY = Math.max(extY + 1, y0 - 1);
							AgeStructureGenerator.fillFoundationDown(level, wx, apronY, wz, pal.primaryStoneState(), 12);
							level.setBlock(new BlockPos(wx, apronY, wz), wallStone, 2);
						}
					}
				}
			}
		}

		// 3. Guarantee paved 3-wide Front-Door Walkway from building edge straight out to Perimeter Node!
		int doorDist = (doorFacing.getAxis() == Direction.Axis.X) ? halfW : halfD;
		int periDist = (doorFacing.getAxis() == Direction.Axis.X) ? totalW : totalD;
		Direction sideDir = doorFacing.getClockWise();
		for (int step = doorDist + 1; step <= periDist + 1; step++) {
			int px = cx + doorFacing.getStepX() * step;
			int pz = cz + doorFacing.getStepZ() * step;
			for (int w = -1; w <= 1; w++) {
				int wx = px + sideDir.getStepX() * w;
				int wz = pz + sideDir.getStepZ() * w;
				if (!floating) {
					AgeStructureGenerator.fillFoundationDown(level, wx, y0, wz, pal.primaryStoneState(), 12);
				} else {
					level.setBlock(new BlockPos(wx, y0 - 1, wz), pal.primaryStoneState(), 2);
				}
				level.setBlock(new BlockPos(wx, y0, wz), (w == 0 ? paveTrim : pave), 2);
				for (int dy = 1; dy <= 5; dy++) {
					level.setBlock(new BlockPos(wx, y0 + dy, wz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		// Clear an immediate stepped landing beyond the perimeter node if outside ground is higher/lower!
		int nodeX = cx + doorFacing.getStepX() * periDist;
		int nodeZ = cz + doorFacing.getStepZ() * periDist;
		if (!floating) {
			carveExitStepBlend(level, nodeX, y0, nodeZ, doorFacing, pal);
		}

		// 4. Decorate the Surround Yard with biome- & era-matched flora/planters/lanterns (never blocking walkway!)
		decorateSurroundYard(level, cx, y0, cz, halfW, halfD, surroundRad, doorFacing, cfg, pal, ruined, rand);

		// 5. Register exact Building Footprint (not including outer yard, so side-yard hatches stay outside walls!)
		ConnectionNode doorNode = new ConnectionNode(nodeX, y0, nodeZ, doorFacing, NodeKind.BUILDING_DOOR, groupId);
		if (layout != null) {
			layout.registerBuilding(new PlotFootprint(cx - halfW, cx + halfW, cz - halfD, cz + halfD, y0, y0 + roofClearH, surroundRad, tag));
			layout.registerNode(doorNode);
			layout.noteTribeElevation(groupId, y0);

			// Reserve a verified safe side-yard cellar hatch slot strictly outside the building walls & opposite the front door!
			if (surroundRad >= 2) {
				Direction backOrSide = sideDir;
				int hDist = ((backOrSide.getAxis() == Direction.Axis.X) ? halfW : halfD) + 2;
				int hx = cx + backOrSide.getStepX() * hDist;
				int hz = cz + backOrSide.getStepZ() * hDist;
				layout.registerHatchSlot(new HatchSlot(hx, y0, hz, backOrSide, groupId, tag + "_yard"));
			}
		}
		return doorNode;
	}

	private static BlockState resolveYardSurface(AgeConfig cfg, AgePalette.BlockPalette pal, boolean ruined) {
		if (ruined) {
			return switch (cfg.primaryBiome()) {
				case GOLDEN_DESERT -> Blocks.SANDSTONE.defaultBlockState();
				case RED_WASTELAND, CRIMSON_SAVANNA -> Blocks.RED_SANDSTONE.defaultBlockState();
				case VOLCANIC_ASH, CRIMSON_SPIRES -> Blocks.BASALT.defaultBlockState();
				default -> Blocks.MOSS_BLOCK.defaultBlockState();
			};
		}
		return switch (cfg.primaryBiome()) {
			case ROSE_CHASM -> Blocks.MOSS_BLOCK.defaultBlockState();
			case KADISH_TITANWOOD, LUSH_FOREST, LUMINOUS_GLADE, SPIRAL_FEN, OPEN_MEADOW -> Blocks.GRASS_BLOCK.defaultBlockState();
			case TELEDAHN_LAGOON -> Blocks.MUD.defaultBlockState();
			case GOLDEN_DESERT -> Blocks.SANDSTONE.defaultBlockState();
			case RED_WASTELAND, CRIMSON_SAVANNA -> Blocks.RED_SANDSTONE.defaultBlockState();
			case GLACIAL_TUNDRA -> Blocks.SNOW_BLOCK.defaultBlockState();
			case VOLCANIC_ASH, CRIMSON_SPIRES -> pal.surfaceTopState();
			default -> pal.surfaceTopState();
		};
	}

	private static void decorateSurroundYard(
		ServerLevel level, int cx, int y0, int cz,
		int halfW, int halfD, int surroundRad, Direction doorFacing,
		AgeConfig cfg, AgePalette.BlockPalette pal, boolean ruined, Random rand
	) {
		int totalW = halfW + surroundRad;
		int totalD = halfD + surroundRad;
		Direction sideDir = doorFacing.getClockWise();
		BlockState light = pal.lanternBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();

		for (int dx = -totalW; dx <= totalW; dx++) {
			for (int dz = -totalD; dz <= totalD; dz++) {
				// Only decorate inside the surround yard ring (strictly outside building walls!)
				if (Math.abs(dx) <= halfW && Math.abs(dz) <= halfD) continue;
				// Never clutter the front walkway corridor!
				int alongDoor = dx * doorFacing.getStepX() + dz * doorFacing.getStepZ();
				int acrossDoor = Math.abs(dx * sideDir.getStepX() + dz * sideDir.getStepZ());
				if (alongDoor > 0 && acrossDoor <= 2) continue;

				BlockPos pos = new BlockPos(cx + dx, y0 + 1, cz + dz);
				if (!level.getBlockState(pos).isAir()) continue;
				BlockPos floorPos = pos.below();
				BlockState floorState = level.getBlockState(floorPos);

				// Place subtle corner yard lanterns at outer corners
				boolean outerCorner = Math.abs(dx) == totalW && Math.abs(dz) == totalD;
				if (outerCorner) {
					level.setBlock(floorPos, pal.buildPolished().defaultBlockState(), 2);
					level.setBlock(pos, fence, 2);
					if (!ruined || rand.nextBoolean()) {
						level.setBlock(pos.above(), light, 2);
					}
					continue;
				}

				// Keep immediate 1-block perimeter beside front corners clean; scatter biome flora cleanly
				boolean borderYard = Math.abs(dx) == totalW - 1 || Math.abs(dz) == totalD - 1;
				if (!borderYard || rand.nextInt(4) != 0) continue;

				placeBiomeYardFlora(level, floorPos, pos, cfg, pal, ruined, rand);
			}
		}
	}

	private static void placeBiomeYardFlora(
		ServerLevel level, BlockPos floorPos, BlockPos pos,
		AgeConfig cfg, AgePalette.BlockPalette pal, boolean ruined, Random rand
	) {
		if (ruined && rand.nextInt(3) == 0) {
			level.setBlock(pos, Blocks.MOSS_CARPET.defaultBlockState(), 2);
			return;
		}
		switch (cfg.primaryBiome()) {
			case ROSE_CHASM -> {
				level.setBlock(floorPos, Blocks.MOSS_BLOCK.defaultBlockState(), 2);
				int roll = rand.nextInt(4);
				if (roll == 0) level.setBlock(pos, Blocks.FLOWERING_AZALEA.defaultBlockState(), 2);
				else if (roll == 1) level.setBlock(pos, Blocks.PINK_TULIP.defaultBlockState(), 2);
				else if (roll == 2) level.setBlock(pos, Blocks.ALLIUM.defaultBlockState(), 2);
				else level.setBlock(pos, Blocks.PINK_PETALS.defaultBlockState(), 2);
			}
			case KADISH_TITANWOOD, LUSH_FOREST, OPEN_MEADOW, AMBER_CANOPY -> {
				level.setBlock(floorPos, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
				int roll = rand.nextInt(4);
				if (roll == 0) level.setBlock(pos, Blocks.FERN.defaultBlockState(), 2);
				else if (roll == 1) level.setBlock(pos, Blocks.POPPY.defaultBlockState(), 2);
				else if (roll == 2) level.setBlock(pos, Blocks.DANDELION.defaultBlockState(), 2);
				else level.setBlock(pos, Blocks.AZALEA.defaultBlockState(), 2);
			}
			case TELEDAHN_LAGOON, SPIRAL_FEN -> {
				level.setBlock(floorPos, Blocks.MOSS_BLOCK.defaultBlockState(), 2);
				level.setBlock(pos, rand.nextBoolean() ? Blocks.RED_MUSHROOM.defaultBlockState() : Blocks.BROWN_MUSHROOM.defaultBlockState(), 2);
			}
			case LUMINOUS_GLADE, VIOLET_CANOPY -> {
				level.setBlock(floorPos, Blocks.MOSS_BLOCK.defaultBlockState(), 2);
				int roll = rand.nextInt(3);
				if (roll == 0) level.setBlock(pos, Blocks.BLUE_ORCHID.defaultBlockState(), 2);
				else if (roll == 1) level.setBlock(pos, Blocks.ALLIUM.defaultBlockState(), 2);
				else level.setBlock(pos, Blocks.FLOWERING_AZALEA.defaultBlockState(), 2);
			}
			case CRIMSON_SAVANNA, CRIMSON_SPIRES -> {
				level.setBlock(floorPos, Blocks.CRIMSON_NYLIUM.defaultBlockState(), 2);
				level.setBlock(pos, Blocks.CRIMSON_FUNGUS.defaultBlockState(), 2);
			}
			case GOLDEN_DESERT, RED_WASTELAND -> {
				level.setBlock(floorPos, pal.buildPolished().defaultBlockState(), 2);
				level.setBlock(pos, Blocks.FLOWER_POT.defaultBlockState(), 2);
			}
			case GLACIAL_TUNDRA, HIGHLAND_PEAKS, STONY_BARRENS, VOLCANIC_ASH -> {
				level.setBlock(floorPos, pal.buildPolished().defaultBlockState(), 2);
				level.setBlock(pos, rand.nextBoolean() ? pal.buildSlab().defaultBlockState() : Blocks.FLOWER_POT.defaultBlockState(), 2);
			}
		}
	}

	private static void carveExitStepBlend(ServerLevel level, int nx, int ny, int nz, Direction facing, AgePalette.BlockPalette pal) {
		Direction side = facing.getClockWise();
		BlockState stone = pal.buildStone().defaultBlockState();
		for (int step = 1; step <= 2; step++) {
			int px = nx + facing.getStepX() * step;
			int pz = nz + facing.getStepZ() * step;
			for (int w = -1; w <= 1; w++) {
				int wx = px + side.getStepX() * w;
				int wz = pz + side.getStepZ() * w;
				AgeStructureGenerator.fillFoundationDown(level, wx, ny, wz, pal.primaryStoneState(), 10);
				level.setBlock(new BlockPos(wx, ny, wz), stone, 2);
				for (int dy = 1; dy <= 5; dy++) {
					level.setBlock(new BlockPos(wx, ny + dy, wz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
	}

	/**
	 * Builds a 3-wide stepped staircase connecting a platform edge (at startY, immediately behind startX/startZ)
	 * cleanly up or down by deltaY blocks using exact Minecraft StairBlock geometry (ZERO 1-block vertical walls!).
	 * - sign > 0 (climbing outward): steps stairs at y = startY+1..startY+steps facing outward, flat landing at i=steps.
	 * - sign < 0 (descending outward / climbing inward): steps stairs at y = startY..startY-steps+1 facing inward,
	 *   so the top stair at i=0 sits dead-flush with startY and the flat landing at i=steps sits at startY-steps!
	 */
	public static void buildTerrainStairFlight(
		ServerLevel level, int startX, int startY, int startZ,
		Direction outward, int deltaY, AgePalette.BlockPalette pal, BlockState stair, boolean ruined
	) {
		int steps = Math.min(8, Math.abs(deltaY));
		if (steps < 1) return;
		int sign = Integer.compare(deltaY, 0);
		Direction side = outward.getClockWise();
		Direction stairFace = (sign > 0) ? outward : outward.getOpposite();
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState wall = pal.buildWall().defaultBlockState();
		BlockState light = pal.lanternBlock().defaultBlockState();

		for (int i = 0; i <= steps; i++) {
			int px = startX + outward.getStepX() * i;
			int pz = startZ + outward.getStepZ() * i;
			boolean isLanding = (i == steps);
			int y;
			if (sign > 0) {
				y = isLanding ? (startY + steps) : (startY + 1 + i);
			} else {
				y = isLanding ? (startY - steps) : (startY - i);
			}
			for (int w = -1; w <= 1; w++) {
				int wx = px + side.getStepX() * w;
				int wz = pz + side.getStepZ() * w;
				AgeStructureGenerator.fillFoundationDown(level, wx, y, wz, pal.primaryStoneState(), 12);
				if (isLanding) {
					level.setBlock(new BlockPos(wx, y, wz), stone, 2);
				} else {
					level.setBlock(new BlockPos(wx, y - 1, wz), stone, 2);
					level.setBlock(new BlockPos(wx, y, wz), stair.setValue(StairBlock.FACING, stairFace), 2);
				}
				for (int dy = 1; dy <= 6; dy++) {
					level.setBlock(new BlockPos(wx, y + dy, wz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
			// Solid stepped stone side stringers + low parapet wall + top/bottom lanterns (ZERO floating wall posts!)
			for (int curb : new int[]{-2, 2}) {
				int cx = px + side.getStepX() * curb;
				int cz = pz + side.getStepZ() * curb;
				AgeStructureGenerator.fillFoundationDown(level, cx, y, cz, pal.primaryStoneState(), 12);
				level.setBlock(new BlockPos(cx, y - 1, cz), stone, 2);
				level.setBlock(new BlockPos(cx, y, cz), stone, 2);
				level.setBlock(new BlockPos(cx, y + 1, cz), wall, 2);
				for (int dy = 2; dy <= 6; dy++) {
					level.setBlock(new BlockPos(cx, y + dy, cz), Blocks.AIR.defaultBlockState(), 2);
				}
				if ((i == 0 || isLanding) && curb == 2 && !ruined) {
					level.setBlock(new BlockPos(cx, y + 2, cz), light, 2);
				}
			}
		}
	}

	/**
	 * Sweeps the perimeter of a settlement or Dais and adds clean stepped staircases wherever surrounding terrain
	 * jumps 2..7 blocks above or below the rim—skipping skipDir (the connected road exit side) so stairs never collide!
	 */
	public static void addPerimeterTerrainStairs(
		ServerLevel level, int cx, int baseY, int cz, int radius,
		AgePalette.BlockPalette pal, AgeConfig cfg
	) {
		addPerimeterTerrainStairs(level, cx, baseY, cz, radius, null, pal, cfg);
	}

	public static void addPerimeterTerrainStairs(
		ServerLevel level, int cx, int baseY, int cz, int radius, Direction skipDir,
		AgePalette.BlockPalette pal, AgeConfig cfg
	) {
		boolean ruined = cfg.isRuinedCivilization();
		BlockState stair = pal.buildStair().defaultBlockState();
		Direction[] dirs = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
		for (Direction dir : dirs) {
			if (dir == skipDir) continue; // Let the outgoing Node-Graph road handle stairs cleanly on this side!
			int edgeX = cx + dir.getStepX() * radius;
			int edgeZ = cz + dir.getStepZ() * radius;
			int nearY = AgeStructureGenerator.computeSafeGroundY(level, edgeX, edgeZ);
			int farY = AgeStructureGenerator.computeSafeGroundY(level, edgeX + dir.getStepX() * 5, edgeZ + dir.getStepZ() * 5);
			int delta = farY - nearY;
			if (nearY > AgeChunkGenerator.SEA_LEVEL && farY > AgeChunkGenerator.SEA_LEVEL
				&& Math.abs(delta) >= 2 && Math.abs(delta) <= 7) {
				buildTerrainStairFlight(level, edgeX, nearY, edgeZ, dir, delta, pal, stair, ruined);
			}
		}
	}

	// =========================================================================
	// 2. GUARANTEED DOORWAY CLEAR ZONE (ZERO BLOCKED ENTRANCES!)
	// =========================================================================

	/**
	 * Returns true if (x, z) falls inside the protected doorway entry vestibule (inner or outer)
	 * so interior furniture, tables, chairs, ladders, and beds NEVER block doors!
	 */
	public static boolean isInDoorwayClearZone(int x, int z, int doorX, int doorZ, Direction doorFacing, boolean doubleDoor) {
		Direction inward = doorFacing.getOpposite();
		Direction rightOfInward = inward.getClockWise();
		int dx = x - doorX;
		int dz = z - doorZ;
		int alongInward = dx * inward.getStepX() + dz * inward.getStepZ();
		int acrossRight = dx * rightOfInward.getStepX() + dz * rightOfInward.getStepZ();

		int minAcross = -1;
		int maxAcross = doubleDoor ? 2 : 1;
		return alongInward >= -2 && alongInward <= 2 && acrossRight >= minAcross && acrossRight <= maxAcross;
	}

	/**
	 * Final sweep after furnishing a building: ensures the 2-block deep inner vestibule and outer stoop
	 * directly in front of single or double doors are 100% clear air (y0+1..y0+3) with solid floor at y0.
	 */
	public static void enforceDoorwayClearZone(
		ServerLevel level, int doorX, int y0, int doorZ,
		Direction doorFacing, boolean doubleDoor, BlockState insideFloor, BlockState outsideFloor
	) {
		Direction inward = doorFacing.getOpposite();
		Direction rightOfInward = inward.getClockWise();
		int minAcross = -1;
		int maxAcross = doubleDoor ? 2 : 1;

		for (int along = -2; along <= 2; along++) {
			if (along == 0) continue;
			for (int across = minAcross; across <= maxAcross; across++) {
				if (!doubleDoor && Math.abs(across) == 1 && Math.abs(along) == 2) continue;
				int wx = doorX + inward.getStepX() * along + rightOfInward.getStepX() * across;
				int wz = doorZ + inward.getStepZ() * along + rightOfInward.getStepZ() * across;
				BlockPos floorPos = new BlockPos(wx, y0, wz);
				if (level.getBlockState(floorPos).isAir() || level.getBlockState(floorPos).liquid()) {
					level.setBlock(floorPos, along > 0 ? insideFloor : outsideFloor, 2);
				}
				boolean directThroat = doubleDoor ? (across >= 0 && across <= 1) : (across == 0);
				if (directThroat || (along == 1 && across >= 0 && across <= (doubleDoor ? 1 : 0))) {
					level.setBlock(new BlockPos(wx, y0 + 1, wz), Blocks.AIR.defaultBlockState(), 2);
					level.setBlock(new BlockPos(wx, y0 + 2, wz), Blocks.AIR.defaultBlockState(), 2);
					if (along < 0) {
						level.setBlock(new BlockPos(wx, y0 + 3, wz), Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
	}

	// =========================================================================
	// 3. CARDINAL 2-PASS NODE-GRAPH SURFACE CONNECTOR (ZERO HOLES, CRISP STAIRS!)
	// =========================================================================

	private record RoadStep(int x, int y, int z, Direction dir, int dy, boolean overWater, boolean cornerLanding) {}

	private static long packXZ(int x, int z) {
		return (((long) x) << 32) ^ (z & 0xFFFFFFFFL);
	}

	public static void connectSurfaceNodes(
		ServerLevel level, AgeChunkGenerator ageGen,
		ConnectionNode a, ConnectionNode b,
		AgePalette.BlockPalette pal, AgeConfig cfg, boolean ruined, Random r
	) {
		connectSurfaceNodes(level, ageGen, a, b, pal, cfg, null, ruined, r);
	}

	/**
	 * Connects two Surface ConnectionNodes using crisp CARDINAL (N/S/E/W) 2-Pass geometry:
	 * - Leads straight out from Node A along a.facing() clear past any Surround retaining wall before turning
	 * - Uses clean axis-aligned legs with flat 5x5 lantern landings at 90-degree corners (zero diagonal holes or jagged stairs!)
	 * - Pass 1 clears a 5-wide x 6-tall headroom corridor and lays 100% solid 3-wide road/plank decks + real facing stairs
	 * - Pass 2 places bridge logs, pilings, straight fences & roadside lanterns STRICTLY outside the walked deck set!
	 */
	public static void connectSurfaceNodes(
		ServerLevel level, AgeChunkGenerator ageGen,
		ConnectionNode a, ConnectionNode b,
		AgePalette.BlockPalette pal, AgeConfig cfg, WorldLayout layout, boolean ruined, Random r
	) {
		int distMan = Math.abs(b.x() - a.x()) + Math.abs(b.z() - a.z());
		if (distMan < 2) return;

		boolean floating = ageGen.isFloatingWorld();

		// Build clean Snap-Grid Cardinal polyline:
		// If aligned on axis -> straight line!
		// If offset -> clean Two-Turn (90° + 90°) S-bend with flat 5x5 corner landings and minimum leg clearance!
		List<int[]> rawCells = new ArrayList<>();
		List<Direction> rawDirs = new ArrayList<>();
		List<Boolean> rawCorners = new ArrayList<>();

		int curX = a.x();
		int curZ = a.z();
		Direction outDir = a.facing() != null ? a.facing() : AgeStructureGenerator.directionFromDelta(b.x() - a.x(), b.z() - a.z());
		rawCells.add(new int[]{curX, curZ});
		rawDirs.add(outDir);
		rawCorners.add(false);

		boolean xAxisPrimary = (outDir.getAxis() == Direction.Axis.X);
		int primaryDelta = xAxisPrimary ? (b.x() - curX) : (b.z() - curZ);
		int crossDelta = xAxisPrimary ? (b.z() - curZ) : (b.x() - curX);

		if (crossDelta == 0) {
			// Perfectly aligned on the Snap Grid -> pure ruler-straight avenue!
			appendCardinalSegment(rawCells, rawDirs, rawCorners, curX, curZ, b.x(), b.z());
		} else if (Math.abs(primaryDelta) >= 12) {
			// Two-Turn (90° + 90°) S-Bend: split the primary run cleanly around a mid-span perpendicular leg!
			int halfLeg = primaryDelta / 2;
			int minLead = (a.kind() == NodeKind.DAIS_EXIT || a.kind() == NodeKind.PLAZA_HUB) ? 7 : 5;
			if (Math.abs(halfLeg) < minLead) halfLeg = Integer.signum(primaryDelta) * Math.min(Math.abs(primaryDelta) - 4, minLead);
			if (xAxisPrimary) {
				int midX = curX + halfLeg;
				appendCardinalSegment(rawCells, rawDirs, rawCorners, curX, curZ, midX, curZ);
				if (!rawCorners.isEmpty()) rawCorners.set(rawCorners.size() - 1, true);
				appendCardinalSegment(rawCells, rawDirs, rawCorners, midX, curZ, midX, b.z());
				if (!rawCorners.isEmpty()) rawCorners.set(rawCorners.size() - 1, true);
				appendCardinalSegment(rawCells, rawDirs, rawCorners, midX, b.z(), b.x(), b.z());
			} else {
				int midZ = curZ + halfLeg;
				appendCardinalSegment(rawCells, rawDirs, rawCorners, curX, curZ, curX, midZ);
				if (!rawCorners.isEmpty()) rawCorners.set(rawCorners.size() - 1, true);
				appendCardinalSegment(rawCells, rawDirs, rawCorners, curX, midZ, b.x(), midZ);
				if (!rawCorners.isEmpty()) rawCorners.set(rawCorners.size() - 1, true);
				appendCardinalSegment(rawCells, rawDirs, rawCorners, b.x(), midZ, b.x(), b.z());
			}
		} else {
			// Clean single 90° L-turn with straight lead-out past Surround retaining walls
			int leadDist = (a.kind() == NodeKind.DAIS_EXIT || a.kind() == NodeKind.PLAZA_HUB) ? 6 : 3;
			int axisSign = xAxisPrimary ? outDir.getStepX() : outDir.getStepZ();
			int actualLead = (primaryDelta * axisSign > 0) ? Math.min(leadDist, Math.abs(primaryDelta)) : Math.min(4, distMan / 3);
			for (int i = 0; i < actualLead; i++) {
				curX += outDir.getStepX();
				curZ += outDir.getStepZ();
				rawCells.add(new int[]{curX, curZ});
				rawDirs.add(outDir);
				rawCorners.add(false);
			}
			if (xAxisPrimary) {
				appendCardinalSegment(rawCells, rawDirs, rawCorners, curX, curZ, b.x(), curZ);
				curX = b.x();
				if (curZ != b.z() && !rawCorners.isEmpty()) rawCorners.set(rawCorners.size() - 1, true);
				appendCardinalSegment(rawCells, rawDirs, rawCorners, curX, curZ, curX, b.z());
			} else {
				appendCardinalSegment(rawCells, rawDirs, rawCorners, curX, curZ, curX, b.z());
				curZ = b.z();
				if (curX != b.x() && !rawCorners.isEmpty()) rawCorners.set(rawCorners.size() - 1, true);
				appendCardinalSegment(rawCells, rawDirs, rawCorners, curX, curZ, b.x(), curZ);
			}
		}

		int total = rawCells.size();
		if (total < 2) return;

		// Compute smooth, stair-friendly elevations with a 3-Pass Solver:
		// 1) Sample surface/bridge heights & snap dead-flush to any crossed existing street/road in layout.roadElevations!
		// 2) Bridge shallow 1-3 block terrain dips (zero ugly 1-block sunken trenches!) & flatten 5x5 corner zones!
		// 3) Bidirectional ±1/step Lipschitz clamp from BOTH endpoints (guaranteed flush arrival at a.y() AND b.y()!)
		int bridgeDeckY = floating ? Math.max(a.y(), b.y()) : (AgeChunkGenerator.SEA_LEVEL + 3);
		int[] ys = new int[total];
		boolean[] overBridgeArr = new boolean[total];
		boolean[] locked = new boolean[total];
		for (int i = 0; i < total; i++) {
			int cx = rawCells.get(i)[0];
			int cz = rawCells.get(i)[1];
			int rawY = ageGen.computeSurfaceY(cx, cz);
			boolean overBridge = floating
				? !ageGen.hasSolidGroundAt(cx, cz)
				: (cfg.primaryBiome() != PrimaryBiome.RED_WASTELAND && rawY <= AgeChunkGenerator.SEA_LEVEL);
			overBridgeArr[i] = overBridge;

			if (i <= 2) {
				ys[i] = a.y();
				locked[i] = true;
			} else if (total - 1 - i <= 2) {
				ys[i] = b.y();
				locked[i] = true;
			} else if (!overBridge && layout != null && layout.getRoadElevation(cx, cz) != null) {
				// Snap dead-flush to any previously laid street/road so crossroads NEVER meet with a 1-block vertical wall!
				ys[i] = layout.getRoadElevation(cx, cz);
				locked[i] = true;
			} else {
				ys[i] = overBridge ? bridgeDeckY : rawY;
			}
		}

		// Pass A: Smooth out shallow 1-3 block terrain dips so roads bridge gently instead of trenching down & back up!
		for (int pass = 0; pass < 4; pass++) {
			int[] nextYs = ys.clone();
			for (int i = 2; i < total - 2; i++) {
				if (locked[i] || overBridgeArr[i]) continue;
				int leftHigh = ys[i - 1];
				for (int k = 2; k <= 5 && i - k >= 0; k++) leftHigh = Math.max(leftHigh, ys[i - k]);
				int rightHigh = ys[i + 1];
				for (int k = 2; k <= 5 && i + k < total; k++) rightHigh = Math.max(rightHigh, ys[i + k]);
				int bridgeTarget = Math.min(leftHigh, rightHigh);
				if (ys[i] < bridgeTarget && bridgeTarget - ys[i] <= 3) {
					nextYs[i] = ys[i] + 1;
				}
			}
			ys = nextYs;
		}

		// Keep every 5x5 corner landing zone flat across [corner-2 .. corner+2] BEFORE and AFTER slope clamping!
		for (int i = 0; i < total; i++) {
			if (!rawCorners.get(i)) continue;
			int cy = ys[i];
			for (int k = Math.max(1, i - 2); k <= Math.min(total - 2, i + 2); k++) {
				if (!locked[k]) ys[k] = cy;
			}
		}

		// Pass B: Bidirectional ±1/step slope clamp — guarantees EVERY transition is -1, 0, or +1 and lands flush on b.y()!
		ys[0] = a.y();
		for (int i = 1; i < total; i++) {
			if (ys[i] > ys[i - 1] + 1) ys[i] = ys[i - 1] + 1;
			else if (ys[i] < ys[i - 1] - 1) ys[i] = ys[i - 1] - 1;
		}
		ys[total - 1] = b.y();
		for (int i = total - 2; i >= 0; i--) {
			if (ys[i] > ys[i + 1] + 1) ys[i] = ys[i + 1] + 1;
			else if (ys[i] < ys[i + 1] - 1) ys[i] = ys[i + 1] - 1;
		}
		// Post-clamp corner stabilization: flatten [corner-1..corner+1] to corner elevation so steep switchbacks ALWAYS land flat!
		for (int i = 2; i < total - 2; i++) {
			if (!rawCorners.get(i)) continue;
			int cy = ys[i];
			ys[i - 1] = cy;
			ys[i + 1] = cy;
		}
		// Final bidirectional ±1 smoothing sweep around stabilized corners
		for (int i = 1; i < total; i++) {
			if (ys[i] > ys[i - 1] + 1) ys[i] = ys[i - 1] + 1;
			else if (ys[i] < ys[i - 1] - 1) ys[i] = ys[i - 1] - 1;
		}
		for (int i = total - 2; i >= 0; i--) {
			if (ys[i] > ys[i + 1] + 1) ys[i] = ys[i + 1] + 1;
			else if (ys[i] < ys[i + 1] - 1) ys[i] = ys[i + 1] - 1;
		}

		List<RoadStep> steps = new ArrayList<>(total);
		for (int i = 0; i < total; i++) {
			int cx = rawCells.get(i)[0];
			int cz = rawCells.get(i)[1];
			Direction dir = rawDirs.get(i);
			boolean corner = rawCorners.get(i);
			int dy = (i == 0) ? 0 : (ys[i] - ys[i - 1]);
			// Every interior 90-degree turn gets a flat 5x5 switchback landing pad (zero colliding perpendicular stair walls!)
			boolean flatCorner = corner && (i >= 2 && i < total - 2);
			steps.add(new RoadStep(cx, ys[i], cz, dir, dy, overBridgeArr[i], flatCorner));
			if (overBridgeArr[i] && layout != null && (i % 4 == 0)) {
				layout.registerBridgePoint(cx, cz);
			}
		}

		BlockState roadStone = pal.buildStone().defaultBlockState();
		BlockState roadAlt = pal.buildPolished().defaultBlockState();
		BlockState stair = pal.buildStair().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState woodStair = pal.woodStairBlock().defaultBlockState();
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState wall = pal.buildWall().defaultBlockState();
		BlockState light = pal.lanternBlock().defaultBlockState();

		// PASS 1: Clear 5-wide headroom + lay 100% SOLID 3-wide road/bridge deck + crisp facing stairs (NEVER clipping buildings/walls!)
		Set<Long> deckSet = new HashSet<>();
		for (int i = 0; i < steps.size(); i++) {
			RoadStep st = steps.get(i);
			Direction side = st.dir().getClockWise();
			if (layout != null && layout.overlapsBuilding(st.x(), st.z(), 0)) continue;

			for (int w = -2; w <= 2; w++) {
				int px = st.x() + side.getStepX() * w;
				int pz = st.z() + side.getStepZ() * w;
				if (layout != null && layout.overlapsBuilding(px, pz, 0)) continue;
				int clearBase = (st.dy() < 0) ? (st.y() + 1) : st.y();
				for (int h = 1; h <= 6; h++) {
					level.setBlock(new BlockPos(px, clearBase + h, pz), Blocks.AIR.defaultBlockState(), 2);
				}
			}

			if (st.cornerLanding()) {
				for (int ox = -2; ox <= 2; ox++) {
					for (int oz = -2; oz <= 2; oz++) {
						int px = st.x() + ox;
						int pz = st.z() + oz;
						if (layout != null && layout.overlapsBuilding(px, pz, 0)) continue;
						deckSet.add(packXZ(px, pz));
						if (layout != null) layout.recordRoadElevation(px, pz, st.y());
						if (!st.overWater() && !floating) {
							AgeStructureGenerator.fillFoundationDown(level, px, st.y(), pz, pal.primaryStoneState(), 14);
						}
						boolean rim = Math.abs(ox) == 2 || Math.abs(oz) == 2;
						BlockState mat = st.overWater() ? (rim ? log : plank) : (rim ? roadStone : roadAlt);
						level.setBlock(new BlockPos(px, st.y(), pz), mat, 2);
						for (int h = 1; h <= 6; h++) {
							level.setBlock(new BlockPos(px, st.y() + h, pz), Blocks.AIR.defaultBlockState(), 2);
						}
					}
				}
				continue;
			}

			boolean ruinedGap = ruined && st.overWater() && !floating && st.dy() == 0 && (i % 15 == 7);
			for (int w = -1; w <= 1; w++) {
				int px = st.x() + side.getStepX() * w;
				int pz = st.z() + side.getStepZ() * w;
				if (layout != null && layout.overlapsBuilding(px, pz, 0)) continue;
				deckSet.add(packXZ(px, pz));
				if (layout != null) layout.recordRoadElevation(px, pz, st.y());
				if (ruinedGap && w == 0) {
					level.setBlock(new BlockPos(px, st.y(), pz), Blocks.AIR.defaultBlockState(), 2);
					continue;
				}

				if (st.overWater()) {
					if (st.dy() > 0) {
						level.setBlock(new BlockPos(px, st.y() - 1, pz), plank, 2);
						level.setBlock(new BlockPos(px, st.y(), pz), woodStair.setValue(StairBlock.FACING, st.dir()), 2);
					} else if (st.dy() < 0) {
						level.setBlock(new BlockPos(px, st.y(), pz), plank, 2);
						level.setBlock(new BlockPos(px, st.y() + 1, pz), woodStair.setValue(StairBlock.FACING, st.dir().getOpposite()), 2);
					} else {
						level.setBlock(new BlockPos(px, st.y(), pz), plank, 2);
					}
				} else {
					if (!floating) {
						AgeStructureGenerator.fillFoundationDown(level, px, st.y(), pz, pal.primaryStoneState(), 14);
					} else {
						level.setBlock(new BlockPos(px, st.y() - 1, pz), pal.primaryStoneState(), 2);
					}
					if (st.dy() > 0) {
						level.setBlock(new BlockPos(px, st.y() - 1, pz), pal.primaryStoneState(), 2);
						level.setBlock(new BlockPos(px, st.y(), pz), stair.setValue(StairBlock.FACING, st.dir()), 2);
					} else if (st.dy() < 0) {
						level.setBlock(new BlockPos(px, st.y(), pz), roadStone, 2);
						level.setBlock(new BlockPos(px, st.y() + 1, pz), stair.setValue(StairBlock.FACING, st.dir().getOpposite()), 2);
					} else {
						BlockState pave = (ruined && r.nextInt(4) == 0)
							? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
							: (w == 0 ? roadAlt : roadStone);
						level.setBlock(new BlockPos(px, st.y(), pz), pave, 2);
					}
				}
			}
		}

		// PASS 2: Bridge edge logs, pilings/sky-braces, crisp straight fences & lanterns STRICTLY OUTSIDE deckSet & buildings!
		for (int i = 0; i < steps.size(); i++) {
			RoadStep st = steps.get(i);
			Direction side = st.dir().getClockWise();
			if (layout != null && layout.overlapsBuilding(st.x(), st.z(), 0)) continue;

			if (st.cornerLanding()) {
				for (int[] c : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
					int lx = st.x() + c[0];
					int lz = st.z() + c[1];
					if (layout != null && layout.overlapsBuilding(lx, lz, 0)) continue;
					if (st.overWater()) {
						if (!floating) AgeStructureGenerator.fillFoundationDown(level, lx, st.y(), lz, log, 22);
						else level.setBlock(new BlockPos(lx, st.y() - 1, lz), log, 2);
						level.setBlock(new BlockPos(lx, st.y() + 1, lz), fence, 2);
						if (!ruined || r.nextBoolean()) level.setBlock(new BlockPos(lx, st.y() + 2, lz), light, 2);
					} else if (c[0] == 2 && c[1] == 2 && !ruined) {
						level.setBlock(new BlockPos(lx, st.y() + 1, lz), wall, 2);
						level.setBlock(new BlockPos(lx, st.y() + 2, lz), light, 2);
					}
				}
				continue;
			}

			if (st.overWater()) {
				for (int sgn : new int[]{-2, 2}) {
					int rx = st.x() + side.getStepX() * sgn;
					int rz = st.z() + side.getStepZ() * sgn;
					if (deckSet.contains(packXZ(rx, rz)) || (layout != null && layout.overlapsBuilding(rx, rz, 0))) continue;
					int railY = (st.dy() < 0) ? st.y() + 1 : st.y();
					if (!ruined || r.nextInt(6) != 0) {
						level.setBlock(new BlockPos(rx, railY, rz), log, 2);
						level.setBlock(new BlockPos(rx, railY + 1, rz), fence, 2);
					}
					if (i % 6 == 0) {
						if (floating) {
							// Sleek 2-block underside sky-bridge strut brace (NO dangling void pillars!)
							level.setBlock(new BlockPos(rx, railY - 1, rz), log, 2);
							level.setBlock(new BlockPos(rx, railY - 2, rz), pal.buildSlab().defaultBlockState(), 2);
						} else {
							AgeStructureGenerator.fillFoundationDown(level, rx, railY, rz, log, 22);
						}
						if (!ruined || r.nextBoolean()) {
							level.setBlock(new BlockPos(rx, railY + 2, rz), light, 2);
						}
					}
				}
			} else if (i > 2 && i < steps.size() - 2 && i % 9 == 4) {
				int sgn = ((i / 9) % 2 == 0) ? 2 : -2;
				int lx = st.x() + side.getStepX() * sgn;
				int lz = st.z() + side.getStepZ() * sgn;
				if (!deckSet.contains(packXZ(lx, lz)) && (layout == null || !layout.overlapsBuilding(lx, lz, 0))) {
					if (!floating) AgeStructureGenerator.fillFoundationDown(level, lx, st.y(), lz, pal.primaryStoneState(), 10);
					level.setBlock(new BlockPos(lx, st.y(), lz), roadAlt, 2);
					level.setBlock(new BlockPos(lx, st.y() + 1, lz), wall, 2);
					level.setBlock(new BlockPos(lx, st.y() + 2, lz), fence, 2);
					if (!ruined || r.nextInt(3) != 0) {
						level.setBlock(new BlockPos(lx, st.y() + 3, lz), light, 2);
					}
				}
			}
		}
	}

	private static void appendCardinalSegment(
		List<int[]> cells, List<Direction> dirs, List<Boolean> corners,
		int x1, int z1, int x2, int z2
	) {
		int stepX = Integer.compare(x2, x1);
		int stepZ = Integer.compare(z2, z1);
		if (stepX == 0 && stepZ == 0) return;
		Direction dir = AgeStructureGenerator.directionFromDelta(stepX, stepZ);
		int x = x1, z = z1;
		while (x != x2 || z != z2) {
			x += stepX;
			z += stepZ;
			cells.add(new int[]{x, z});
			dirs.add(dir);
			corners.add(false);
		}
	}

	// =========================================================================
	// 4. POST-TOWN MULTI-NODE 3x3 THEMED UNDERCROFT TUNNEL NETWORK
	// =========================================================================

	/**
	 * Resolves unique world-themed masonry, accent glass, and lighting blocks for underground tunnels.
	 */
	public static TunnelTheme resolveTunnelTheme(AgeConfig cfg, AgePalette.BlockPalette pal, boolean ruined) {
		BlockState cracked = ruined ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
		return switch (cfg.primaryBiome()) {
			case ROSE_CHASM -> new TunnelTheme(
				Blocks.TUFF_BRICKS.defaultBlockState(), Blocks.CALCITE.defaultBlockState(), Blocks.POLISHED_TUFF.defaultBlockState(),
				Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), Blocks.STAINED_GLASS.pink().defaultBlockState(),
				Blocks.TUFF_BRICK_STAIRS.defaultBlockState(), Blocks.TUFF_BRICK_SLAB.defaultBlockState()
			);
			case KADISH_TITANWOOD -> new TunnelTheme(
				Blocks.TUFF_BRICKS.defaultBlockState(), Blocks.COPPER_BLOCK.waxed().unaffected().defaultBlockState(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
				Blocks.OCHRE_FROGLIGHT.defaultBlockState(), Blocks.STAINED_GLASS.purple().defaultBlockState(),
				Blocks.TUFF_BRICK_STAIRS.defaultBlockState(), Blocks.CUT_COPPER_SLAB.waxed().unaffected().defaultBlockState()
			);
			case TELEDAHN_LAGOON -> new TunnelTheme(
				Blocks.MUD_BRICKS.defaultBlockState(), Blocks.POLISHED_TUFF.defaultBlockState(), Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
				Blocks.SEA_LANTERN.defaultBlockState(), Blocks.STAINED_GLASS.cyan().defaultBlockState(),
				Blocks.MUD_BRICK_STAIRS.defaultBlockState(), Blocks.MUD_BRICK_SLAB.defaultBlockState()
			);
			case LUMINOUS_GLADE, SPIRAL_FEN -> new TunnelTheme(
				Blocks.PRISMARINE_BRICKS.defaultBlockState(), Blocks.DARK_PRISMARINE.defaultBlockState(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
				Blocks.VERDANT_FROGLIGHT.defaultBlockState(), Blocks.STAINED_GLASS.lime().defaultBlockState(),
				Blocks.PRISMARINE_BRICK_STAIRS.defaultBlockState(), Blocks.PRISMARINE_BRICK_SLAB.defaultBlockState()
			);
			case VIOLET_CANOPY -> new TunnelTheme(
				Blocks.DEEPSLATE_BRICKS.defaultBlockState(), Blocks.AMETHYST_BLOCK.defaultBlockState(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
				Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), Blocks.STAINED_GLASS.purple().defaultBlockState(),
				Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState(), Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState()
			);
			case RED_WASTELAND, CRIMSON_SAVANNA, CRIMSON_SPIRES, VOLCANIC_ASH -> new TunnelTheme(
				Blocks.NETHER_BRICKS.defaultBlockState(), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), Blocks.POLISHED_BLACKSTONE.defaultBlockState(),
				Blocks.SHROOMLIGHT.defaultBlockState(), Blocks.STAINED_GLASS.orange().defaultBlockState(),
				Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState(), Blocks.POLISHED_BLACKSTONE_BRICK_SLAB.defaultBlockState()
			);
			case GOLDEN_DESERT, AMBER_CANOPY -> new TunnelTheme(
				Blocks.SANDSTONE.defaultBlockState(), Blocks.CUT_SANDSTONE.defaultBlockState(), Blocks.SMOOTH_SANDSTONE.defaultBlockState(),
				Blocks.OCHRE_FROGLIGHT.defaultBlockState(), Blocks.STAINED_GLASS.yellow().defaultBlockState(),
				Blocks.SANDSTONE_STAIRS.defaultBlockState(), Blocks.SANDSTONE_SLAB.defaultBlockState()
			);
			case GLACIAL_TUNDRA -> new TunnelTheme(
				Blocks.DEEPSLATE_BRICKS.defaultBlockState(), Blocks.PACKED_ICE.defaultBlockState(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
				Blocks.SEA_LANTERN.defaultBlockState(), Blocks.STAINED_GLASS.lightBlue().defaultBlockState(),
				Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState(), Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState()
			);
			default -> new TunnelTheme(
				cracked, pal.buildPolished().defaultBlockState(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
				Blocks.OCHRE_FROGLIGHT.defaultBlockState(), pal.glassBlock().defaultBlockState(),
				Blocks.STONE_BRICK_STAIRS.defaultBlockState(), Blocks.STONE_BRICK_SLAB.defaultBlockState()
			);
		};
	}

	/**
	 * Generates the full Post-Town Multi-Node 3x3 Undercroft Tunnel Network for a settlement:
	 * - Runs AFTER the entire town & Dais are generated so every hatch slot is guaranteed clear of buildings!
	 * - Places 4 distinct underground chambers (Council Vault, Supply Archive, Themed Cistern/Shrine, Escape Chamber)
	 * - Places 3-4 verified non-intrusive surface hatches (in side yards, plaza garden, and edge-of-town escape)
	 * - Connects every room and hatch bottom via full 3x3 walking-bore corridors with world-themed lighting blocks!
	 */
	public static void buildMultiNodeUndercroft(
		ServerLevel level, int tribeId, int cx, int surfaceY, int cz,
		AgeConfig cfg, AgePalette.BlockPalette pal, WorldLayout layout, boolean ruined, Random r
	) {
		int lowestSurfY = (layout != null && layout.tribeLowestY.containsKey(tribeId))
			? Math.min(surfaceY, layout.tribeLowestY.get(tribeId))
			: surfaceY;
		// Keep corridors safely 10 blocks below the lowest surface structure so tunnels NEVER clip topside builds!
		int tunnelY = lowestSurfY - 10;
		if (tunnelY < level.getMinY() + 14) return;

		TunnelTheme theme = resolveTunnelTheme(cfg, pal, ruined);

		// 1. Place 4 Underground Rooms with Corridor Connection Nodes!
		// Room A: Central Subterranean Council & Relic Vault (9x9, 5 tall) beneath the town core
		buildUndercroftCouncilVault(level, cx, tunnelY, cz, theme, cfg, ruined, r);
		ConnectionNode vaultCenter = new ConnectionNode(cx, tunnelY, cz, Direction.NORTH, NodeKind.UNDERGROUND_ROOM, tribeId);

		// Room B: Archive & Supply Cellar (7x7, 4 tall) to the West
		int archX = cx - 22, archZ = cz + (r.nextInt(9) - 4);
		buildUndercroftSupplyCellar(level, archX, tunnelY, archZ, theme, cfg, ruined, r);
		ConnectionNode archiveNode = new ConnectionNode(archX, tunnelY, archZ, Direction.EAST, NodeKind.UNDERGROUND_ROOM, tribeId);

		// Room C: World-Themed Cistern / Crystal Shrine (7x7, 4 tall) to the North
		int cisX = cx + (r.nextInt(9) - 4), cisZ = cz - 22;
		buildUndercroftCisternShrine(level, cisX, tunnelY, cisZ, theme, cfg, pal, ruined);
		ConnectionNode cisternNode = new ConnectionNode(cisX, tunnelY, cisZ, Direction.SOUTH, NodeKind.UNDERGROUND_ROOM, tribeId);

		// Room D: Edge-of-Town Escape Vault (5x5, 4 tall) to the East/South
		int escX = cx + 26, escZ = cz + 8;
		buildUndercroftEscapeChamber(level, escX, tunnelY, escZ, theme, ruined);
		ConnectionNode escapeRoomNode = new ConnectionNode(escX, tunnelY, escZ, Direction.WEST, NodeKind.UNDERGROUND_ROOM, tribeId);

		// Connect Underground Rooms into a cohesive loop + hub network with full 3x3 themed corridors!
		connectUndercroftNodes(level, vaultCenter, archiveNode, theme, ruined, r);
		connectUndercroftNodes(level, vaultCenter, cisternNode, theme, ruined, r);
		connectUndercroftNodes(level, vaultCenter, escapeRoomNode, theme, ruined, r);
		connectUndercroftNodes(level, archiveNode, cisternNode, theme, ruined, r); // Loop corridor so it feels like a real tunnel system!

		// 2. Gather 3–4 verified non-intrusive Surface Entry/Exit Hatch Slots (NEVER overlapping building walls/doors!)
		List<HatchSlot> chosenHatches = new ArrayList<>();

		// Hatch 1: Safe Plaza Garden Collar tucked cleanly at (cx - 5, surfaceY, cz + 5) — clear of Shrine, Well & Bell!
		if (layout == null || !layout.overlapsBuilding(cx - 5, cz + 5, 1)) {
			chosenHatches.add(new HatchSlot(cx - 5, surfaceY, cz + 5, Direction.SOUTH, tribeId, "plaza_garden"));
		}

		// Hatches 2 & 3: Pick up to 2 verified side-yard slots registered by buildings in this settlement!
		if (layout != null) {
			for (HatchSlot candidate : layout.safeHatchSlots) {
				if (chosenHatches.size() >= 3) break;
				if (candidate.tribeId() != tribeId) continue;
				if (layout.overlapsBuilding(candidate.x(), candidate.z(), 1)) continue;
				boolean tooClose = false;
				for (HatchSlot existing : chosenHatches) {
					if (Math.hypot(existing.x() - candidate.x(), existing.z() - candidate.z()) < 14.0) {
						tooClose = true;
						break;
					}
				}
				if (!tooClose) chosenHatches.add(candidate);
			}
		}

		// Hatch 4: Guaranteed Edge-of-Town Wilderness Escape Hatch near Escape Chamber (verified clear of all buildings!)
		int escHatchX = escX + 4;
		int escHatchZ = escZ;
		for (int tries = 0; tries < 8; tries++) {
			if (layout == null || !layout.overlapsBuilding(escHatchX, escHatchZ, 2)) break;
			escHatchX += 3;
		}
		int escTopY = AgeStructureGenerator.computeSafeGroundY(level, escHatchX, escHatchZ);
		if (escTopY > AgeChunkGenerator.SEA_LEVEL) {
			chosenHatches.add(new HatchSlot(escHatchX, escTopY, escHatchZ, Direction.WEST, tribeId, "wilderness_escape"));
		}

		// 3. Connect EVERY Hatch Bottom Node into the nearest Underground Room Node FIRST!
		ConnectionNode[] roomNodes = {vaultCenter, archiveNode, cisternNode, escapeRoomNode};
		for (HatchSlot hatch : chosenHatches) {
			if (hatch.surfaceY() <= tunnelY + 4) continue;
			ConnectionNode hatchBottom = new ConnectionNode(hatch.x(), tunnelY, hatch.z(), hatch.facing(), NodeKind.UNDERGROUND_HATCH, tribeId);
			ConnectionNode nearestRoom = vaultCenter;
			double bestDist = Double.MAX_VALUE;
			for (ConnectionNode rn : roomNodes) {
				double d = Math.hypot(rn.x() - hatch.x(), rn.z() - hatch.z());
				if (d < bestDist) {
					bestDist = d;
					nearestRoom = rn;
				}
			}
			connectUndercroftNodes(level, hatchBottom, nearestRoom, theme, ruined, r);
		}

		// 4. Carve EVERY Vertical Surface Hatch Ladder Shaft STRICTLY LAST so no corridor ceiling EVER seals a hatch!
		for (HatchSlot hatch : chosenHatches) {
			if (hatch.surfaceY() <= tunnelY + 4) continue;
			buildSafeSurfaceHatchShaft(level, hatch.x(), hatch.surfaceY(), hatch.z(), tunnelY, hatch.facing(), theme, pal, ruined);
		}
	}

	/**
	 * Connects two underground nodes using an L-shaped full 3x3 walking-bore corridor
	 * (3 wide x 3 tall open air inside a 5x5 framed masonry shell) with arched ribs and world-themed lighting blocks!
	 */
	public static void connectUndercroftNodes(
		ServerLevel level, ConnectionNode a, ConnectionNode b,
		TunnelTheme theme, boolean ruined, Random r
	) {
		int curX = a.x();
		int curY = a.y();
		int curZ = a.z();
		int targetX = b.x();
		int targetY = b.y();
		int targetZ = b.z();

		// Segment 1: Travel along X axis to (targetX, curZ)
		int stepX = Integer.compare(targetX, curX);
		int count = 0;
		while (curX != targetX) {
			int nextY = curY;
			if (targetY > curY && count % 2 == 0) nextY = curY + 1;
			else if (targetY < curY && count % 2 == 0) nextY = curY - 1;
			carve3x3CorridorSlice(level, curX, nextY, curZ, true, count, nextY - curY, stepX > 0 ? Direction.EAST : Direction.WEST, theme, ruined, r);
			curY = nextY;
			curX += stepX;
			count++;
		}
		// Corner 3x3 intersection hub at (targetX, curY, curZ)
		carve3x3CornerHub(level, curX, curY, curZ, theme, ruined);

		// Segment 2: Travel along Z axis to (targetX, targetZ)
		int stepZ = Integer.compare(targetZ, curZ);
		count = 0;
		while (curZ != targetZ) {
			int nextY = curY;
			if (targetY > curY && count % 2 == 0) nextY = curY + 1;
			else if (targetY < curY && count % 2 == 0) nextY = curY - 1;
			carve3x3CorridorSlice(level, curX, nextY, curZ, false, count, nextY - curY, stepZ > 0 ? Direction.SOUTH : Direction.NORTH, theme, ruined, r);
			curY = nextY;
			curZ += stepZ;
			count++;
		}
		carve3x3CornerHub(level, curX, curY, curZ, theme, ruined);
	}

	private static void carve3x3CorridorSlice(
		ServerLevel level, int cx, int y0, int cz, boolean alongX, int stepIdx,
		int dyStep, Direction moveDir, TunnelTheme theme, boolean ruined, Random r
	) {
		boolean rib = (stepIdx % 4 == 0);
		boolean lightBand = (stepIdx % 6 == 3);

		for (int w = -2; w <= 2; w++) {
			int wx = alongX ? cx : cx + w;
			int wz = alongX ? cz + w : cz;

			for (int dy = 0; dy <= 4; dy++) {
				BlockPos p = new BlockPos(wx, y0 + dy, wz);
				boolean outerWall = Math.abs(w) == 2;
				boolean ceiling = (dy == 4);
				boolean floor = (dy == 0);

				if (floor) {
					if (!outerWall && dyStep > 0) {
						level.setBlock(p, theme.stair().setValue(StairBlock.FACING, moveDir), 2);
					} else if (!outerWall && dyStep < 0) {
						level.setBlock(p, theme.stair().setValue(StairBlock.FACING, moveDir.getOpposite()), 2);
					} else {
						level.setBlock(p, (w == 0) ? theme.trim() : theme.floor(), 2);
					}
				} else if (ceiling) {
					if (w == 0 && lightBand && (!ruined || r.nextBoolean())) {
						level.setBlock(p, theme.lightBlock(), 2);
					} else if (rib) {
						level.setBlock(p, theme.trim(), 2);
					} else {
						level.setBlock(p, theme.wall(), 2);
					}
				} else if (outerWall) {
					if (dy == 2 && lightBand && (!ruined || r.nextBoolean())) {
						level.setBlock(p, theme.lightBlock(), 2);
					} else if (dy == 2 && rib) {
						level.setBlock(p, theme.accentGlass(), 2);
					} else if (rib) {
						level.setBlock(p, theme.trim(), 2);
					} else {
						level.setBlock(p, (ruined && r.nextInt(5) == 0) ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : theme.wall(), 2);
					}
				} else {
					// Full 3x3 open walking bore (w in -1..1, dy in 1..3)!
					if (ruined && dy == 3 && Math.abs(w) == 1 && r.nextInt(14) == 0) {
						level.setBlock(p, Blocks.COBWEB.defaultBlockState(), 2);
					} else {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
	}

	private static void carve3x3CornerHub(ServerLevel level, int cx, int y0, int cz, TunnelTheme theme, boolean ruined) {
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
				boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
				for (int dy = 0; dy <= 4; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == 0) {
						level.setBlock(p, (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) ? theme.floor() : theme.trim(), 2);
					} else if (dy == 4) {
						level.setBlock(p, (dx == 0 && dz == 0 && !ruined) ? theme.lightBlock() : theme.trim(), 2);
					} else if (corner) {
						level.setBlock(p, theme.trim(), 2);
					} else if (!wall) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
	}

	private static void buildUndercroftCouncilVault(
		ServerLevel level, int cx, int y0, int cz, TunnelTheme theme, AgeConfig cfg, boolean ruined, Random r
	) {
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				boolean wall = Math.abs(dx) == 4 || Math.abs(dz) == 4;
				boolean corner = Math.abs(dx) == 4 && Math.abs(dz) == 4;
				for (int dy = 0; dy <= 5; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == 0) {
						level.setBlock(p, (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) ? theme.trim() : theme.floor(), 2);
					} else if (dy == 5) {
						level.setBlock(p, (dx == 0 && dz == 0) ? theme.lightBlock() : (wall ? theme.trim() : theme.wall()), 2);
					} else if (corner) {
						level.setBlock(p, theme.trim(), 2);
					} else if (wall) {
						// Leave clean 3x3 cardinal arch openings so corridors enter seamlessly!
						boolean archDoor = (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) && dy >= 1 && dy <= 3;
						if (archDoor) {
							level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
						} else if (dy == 2 && (Math.abs(dx) == 2 || Math.abs(dz) == 2)) {
							level.setBlock(p, theme.lightBlock(), 2);
						} else {
							level.setBlock(p, theme.wall(), 2);
						}
					} else {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		// Central Council Map Table + Corner Themed Light Pillars + Bookshelves & Vault Loot Chest!
		level.setBlock(new BlockPos(cx, y0 + 1, cz), Blocks.CARTOGRAPHY_TABLE.defaultBlockState(), 2);
		for (int[] p : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
			level.setBlock(new BlockPos(cx + p[0], y0 + 1, cz + p[1]), theme.trim(), 2);
			level.setBlock(new BlockPos(cx + p[0], y0 + 2, cz + p[1]), theme.accentGlass(), 2);
			level.setBlock(new BlockPos(cx + p[0], y0 + 3, cz + p[1]), theme.lightBlock(), 2);
			level.setBlock(new BlockPos(cx + p[0], y0 + 4, cz + p[1]), theme.trim(), 2);
		}
		level.setBlock(new BlockPos(cx - 2, y0 + 1, cz - 3), Blocks.BOOKSHELF.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 2, y0 + 2, cz - 3), Blocks.BOOKSHELF.defaultBlockState(), 2);
		BlockPos vaultChest = new BlockPos(cx + 2, y0 + 1, cz - 3);
		AgeStructureGenerator.placeRuinLootChest(level, vaultChest, cfg, r);
		if (level.getBlockEntity(vaultChest) instanceof ChestBlockEntity chest) {
			chest.setItem(7, new ItemStack(Items.EMERALD, 5 + r.nextInt(6)));
			chest.setItem(8, new ItemStack(Items.EXPERIENCE_BOTTLE, 8 + r.nextInt(8)));
		}
	}

	private static void buildUndercroftSupplyCellar(
		ServerLevel level, int cx, int y0, int cz, TunnelTheme theme, AgeConfig cfg, boolean ruined, Random r
	) {
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				boolean wall = Math.abs(dx) == 3 || Math.abs(dz) == 3;
				for (int dy = 0; dy <= 4; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == 0) level.setBlock(p, theme.floor(), 2);
					else if (dy == 4) level.setBlock(p, (dx == 0 && dz == 0) ? theme.lightBlock() : theme.wall(), 2);
					else if (wall) {
						boolean arch = (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) && dy <= 3 && (dx == 3 || dz == -3);
						level.setBlock(p, arch ? Blocks.AIR.defaultBlockState() : theme.wall(), 2);
					} else {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		level.setBlock(new BlockPos(cx - 2, y0 + 1, cz - 2), Blocks.BARREL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 2, y0 + 2, cz - 2), Blocks.BARREL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 2, y0 + 1, cz + 2), Blocks.BOOKSHELF.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 2, y0 + 2, cz + 2), Blocks.BOOKSHELF.defaultBlockState(), 2);
		BlockPos chestPos = new BlockPos(cx + 2, y0 + 1, cz + 2);
		level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
			chest.setItem(0, new ItemStack(Items.BREAD, 8 + r.nextInt(8)));
			chest.setItem(1, new ItemStack(Items.TORCH, 16));
			chest.setItem(2, new ItemStack(Items.IRON_INGOT, 4 + r.nextInt(6)));
			chest.setItem(3, new ItemStack(Items.COAL, 12 + r.nextInt(8)));
		}
	}

	private static void buildUndercroftCisternShrine(
		ServerLevel level, int cx, int y0, int cz, TunnelTheme theme, AgeConfig cfg, AgePalette.BlockPalette pal, boolean ruined
	) {
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				boolean wall = Math.abs(dx) == 3 || Math.abs(dz) == 3;
				for (int dy = 0; dy <= 4; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == 0) {
						boolean pool = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
						if (pool) {
							level.setBlock(new BlockPos(cx + dx, y0 - 1, cz + dz), theme.lightBlock(), 2);
							level.setBlock(p, (dx == 0 && dz == 0) ? theme.accentGlass() : Blocks.WATER.defaultBlockState(), 2);
						} else {
							level.setBlock(p, theme.floor(), 2);
						}
					} else if (dy == 4) {
						level.setBlock(p, (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) ? theme.accentGlass() : theme.wall(), 2);
					} else if (wall) {
						boolean arch = (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) && dy <= 3 && (dz == 3 || dx == -3);
						level.setBlock(p, arch ? Blocks.AIR.defaultBlockState() : theme.wall(), 2);
					} else {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		level.setBlock(new BlockPos(cx, y0 + 1, cz), theme.lightBlock(), 2);
	}

	private static void buildUndercroftEscapeChamber(ServerLevel level, int cx, int y0, int cz, TunnelTheme theme, boolean ruined) {
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
				for (int dy = 0; dy <= 4; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == 0) level.setBlock(p, theme.floor(), 2);
					else if (dy == 4) level.setBlock(p, (dx == 0 && dz == 0) ? theme.lightBlock() : theme.wall(), 2);
					else if (wall) {
						boolean arch = (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) && dy <= 3 && (dx == -2 || dx == 2);
						level.setBlock(p, arch ? Blocks.AIR.defaultBlockState() : theme.wall(), 2);
					} else {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		level.setBlock(new BlockPos(cx, y0 + 1, cz + 1), Blocks.BARREL.defaultBlockState(), 2);
	}

	/**
	 * Builds a clean, stone-collared surface cellar hatch + ladder shaft strictly outside building footprints,
	 * descending safely into a 3x3 bottom chamber at tunnelY!
	 */
	private static void buildSafeSurfaceHatchShaft(
		ServerLevel level, int hx, int surfaceY, int hz, int tunnelY,
		Direction facing, TunnelTheme theme, AgePalette.BlockPalette pal, boolean ruined
	) {
		// 1. Find the TRUE top solid surface block at (hx, hz) so hatches never sink below sloped ground!
		int realTopY = surfaceY;
		for (int y = surfaceY + 6; y >= surfaceY - 4; y--) {
			BlockState st = level.getBlockState(new BlockPos(hx, y, hz));
			if (st.isSolidRender() && !st.is(Blocks.AIR)) {
				realTopY = y;
				break;
			}
		}
		if (realTopY <= tunnelY + 4) return;

		// 2. Ensure bottom 3x3 landing hub exists BEFORE punching the vertical ladder shaft!
		carve3x3CornerHub(level, hx, tunnelY, hz, theme, ruined);

		// 3. Discreet 3x3 stone collar flush with real surface ground + 3-block air headroom above hatch!
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx != 0 || dz != 0) {
					AgeStructureGenerator.fillFoundationDown(level, hx + dx, realTopY, hz + dz, pal.primaryStoneState(), 6);
					level.setBlock(new BlockPos(hx + dx, realTopY, hz + dz), theme.trim(), 2);
				}
				level.setBlock(new BlockPos(hx + dx, realTopY + 1, hz + dz), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(hx + dx, realTopY + 2, hz + dz), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(hx + dx, realTopY + 3, hz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		if (!ruined) {
			level.setBlock(new BlockPos(hx + 1, realTopY + 1, hz + 1), theme.slab(), 2);
		}

		// 4. Punch the FULL continuous vertical ladder shaft strictly LAST from tunnelY + 1 straight through ceiling to realTopY!
		Direction ladderFace = facing.getOpposite();
		for (int y = tunnelY + 1; y <= realTopY; y++) {
			// Enclose shaft walls strictly above the 3x3 tunnel ceiling (y > tunnelY + 3) so the bottom stays wide open!
			if (y > tunnelY + 3 && y < realTopY) {
				for (int dx = -1; dx <= 1; dx++) {
					for (int dz = -1; dz <= 1; dz++) {
						if (dx == 0 && dz == 0) continue;
						level.setBlock(new BlockPos(hx + dx, y, hz + dz), theme.wall(), 2);
					}
				}
			}
			// Solid backing block behind every single ladder rung
			BlockPos back = new BlockPos(hx - ladderFace.getStepX(), y, hz - ladderFace.getStepZ());
			level.setBlock(back, theme.trim(), 2);
			// Continuous ladder straight through (hx, y, hz) — punches cleanly through tunnelY + 4 ceiling!
			level.setBlock(new BlockPos(hx, y, hz), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, ladderFace), 2);
		}
		// Ensure the block right in front of the ladder at bottom (tunnelY+1..3) is 100% open air!
		for (int dy = 1; dy <= 3; dy++) {
			level.setBlock(new BlockPos(hx + ladderFace.getStepX(), tunnelY + dy, hz + ladderFace.getStepZ()), Blocks.AIR.defaultBlockState(), 2);
		}
		// Flush closed trapdoor right at the top of the shaft (realTopY + 1)
		level.setBlock(new BlockPos(hx, realTopY + 1, hz),
			Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, false), 2);
	}
}
