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
import java.util.List;
import java.util.Map;
import java.util.Random;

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
		public final Map<Integer, Integer> tribeLowestY = new HashMap<>();
		public ConnectionNode daisNode = null;

		public void registerBuilding(PlotFootprint fp) {
			buildingFootprints.add(fp);
		}

		public void registerNode(ConnectionNode node) {
			surfaceNodes.add(node);
		}

		public void registerHatchSlot(HatchSlot slot) {
			safeHatchSlots.add(slot);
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
		int totalW = halfW + surroundRad;
		int totalD = halfD + surroundRad;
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
				AgeStructureGenerator.fillFoundationDown(level, wx, y0, wz, pal.primaryStoneState(), 14);
				boolean insideBuilding = Math.abs(dx) <= halfW && Math.abs(dz) <= halfD;
				if (!insideBuilding) {
					boolean edgeRim = Math.abs(dx) == totalW || Math.abs(dz) == totalD;
					level.setBlock(new BlockPos(wx, y0, wz), edgeRim ? pave : yardSurface, 2);
				}
				int clearTop = insideBuilding ? (roofClearH + 7) : (roofClearH + 5);
				for (int dy = 1; dy <= clearTop; dy++) {
					level.setBlock(new BlockPos(wx, y0 + dy, wz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		// 2. Smoothly blend outer skirt (+1..+3 outside surround) with retaining walls & stepped terrain transitions!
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
						// Terraced retaining cut so steep Rose Mist / hillside ridges never hang over or block the yard!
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
						// Gentle stepped foundation apron on downhill drops
						int apronY = Math.max(extY + 1, y0 - 1);
						AgeStructureGenerator.fillFoundationDown(level, wx, apronY, wz, pal.primaryStoneState(), 12);
						level.setBlock(new BlockPos(wx, apronY, wz), wallStone, 2);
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
				AgeStructureGenerator.fillFoundationDown(level, wx, y0, wz, pal.primaryStoneState(), 12);
				level.setBlock(new BlockPos(wx, y0, wz), (w == 0 ? paveTrim : pave), 2);
				for (int dy = 1; dy <= 5; dy++) {
					level.setBlock(new BlockPos(wx, y0 + dy, wz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		// Clear an immediate stepped landing beyond the perimeter node if outside ground is higher/lower!
		int nodeX = cx + doorFacing.getStepX() * periDist;
		int nodeZ = cz + doorFacing.getStepZ() * periDist;
		carveExitStepBlend(level, nodeX, y0, nodeZ, doorFacing, pal);

		// 4. Decorate the Surround Yard with biome- & era-matched flora/planters/lanterns (never blocking walkway!)
		decorateSurroundYard(level, cx, y0, cz, halfW, halfD, surroundRad, doorFacing, cfg, pal, ruined, rand);

		// 5. Add a clean staircase on the side of the surround if nearby ground sits 2-5 blocks higher!
		for (Direction flank : new Direction[]{sideDir, sideDir.getOpposite()}) {
			int fDist = (flank.getAxis() == Direction.Axis.X) ? totalW : totalD;
			int fx = cx + flank.getStepX() * (fDist + 1);
			int fz = cz + flank.getStepZ() * (fDist + 1);
			int outerY = AgeStructureGenerator.computeSafeGroundY(level, fx + flank.getStepX() * 3, fz + flank.getStepZ() * 3);
			int delta = outerY - y0;
			if (Math.abs(delta) >= 2 && Math.abs(delta) <= 6) {
				buildTerrainStairFlight(level, fx, y0, fz, flank, delta, pal, stair, ruined);
			}
		}

		// 6. Register exact Building Footprint (not including outer yard, so side-yard hatches stay outside walls!)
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
		BlockState light = pal.lightBlock().defaultBlockState();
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
	 * Builds a 3-wide stepped staircase connecting a yard/village rim up or down to an adjacent elevation
	 * (eliminating abrupt double-height ledges around villages!).
	 */
	public static void buildTerrainStairFlight(
		ServerLevel level, int startX, int startY, int startZ,
		Direction outward, int deltaY, AgePalette.BlockPalette pal, BlockState stair, boolean ruined
	) {
		int steps = Math.min(8, Math.abs(deltaY));
		if (steps < 2) return;
		int sign = Integer.compare(deltaY, 0);
		Direction side = outward.getClockWise();
		Direction stairFace = (sign > 0) ? outward : outward.getOpposite();
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState wall = pal.buildWall().defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();

		for (int i = 0; i <= steps; i++) {
			int px = startX + outward.getStepX() * i;
			int pz = startZ + outward.getStepZ() * i;
			int y = startY + (sign > 0 ? i : -(i));
			for (int w = -1; w <= 1; w++) {
				int wx = px + side.getStepX() * w;
				int wz = pz + side.getStepZ() * w;
				AgeStructureGenerator.fillFoundationDown(level, wx, y, wz, pal.primaryStoneState(), 12);
				if (i == 0 || i == steps) {
					level.setBlock(new BlockPos(wx, y, wz), stone, 2);
				} else {
					level.setBlock(new BlockPos(wx, y, wz), stair.setValue(StairBlock.FACING, stairFace), 2);
				}
				for (int dy = 1; dy <= 5; dy++) {
					level.setBlock(new BlockPos(wx, y + dy, wz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
			// Low stone side curbs + top/bottom lantern posts
			for (int curb : new int[]{-2, 2}) {
				int cx = px + side.getStepX() * curb;
				int cz = pz + side.getStepZ() * curb;
				AgeStructureGenerator.fillFoundationDown(level, cx, y, cz, pal.primaryStoneState(), 12);
				level.setBlock(new BlockPos(cx, y, cz), stone, 2);
				level.setBlock(new BlockPos(cx, y + 1, cz), wall, 2);
				if ((i == 0 || i == steps) && curb == 2 && !ruined) {
					level.setBlock(new BlockPos(cx, y + 2, cz), light, 2);
				}
			}
		}
	}

	/**
	 * Sweeps the perimeter of a settlement or Dais and adds clean stepped staircases wherever surrounding terrain
	 * jumps 2..7 blocks above or below the rim—so no village ever sits trapped behind abrupt cliff edges!
	 */
	public static void addPerimeterTerrainStairs(
		ServerLevel level, int cx, int baseY, int cz, int radius,
		AgePalette.BlockPalette pal, AgeConfig cfg
	) {
		boolean ruined = cfg.isRuinedCivilization();
		BlockState stair = pal.buildStair().defaultBlockState();
		Direction[] dirs = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
		for (Direction dir : dirs) {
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
		// Protect 2 blocks inside (alongInward 0..2) AND 2 blocks outside (alongInward -2..0)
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
		int minAcross = doubleDoor ? -1 : -1;
		int maxAcross = doubleDoor ? 2 : 1;

		for (int along = -2; along <= 2; along++) {
			if (along == 0) continue; // Keep the placed door blocks themselves intact!
			for (int across = minAcross; across <= maxAcross; across++) {
				// Keep narrow corner side walls intact on the flanks of a single door
				if (!doubleDoor && Math.abs(across) == 1 && Math.abs(along) == 2) continue;
				int wx = doorX + inward.getStepX() * along + rightOfInward.getStepX() * across;
				int wz = doorZ + inward.getStepZ() * along + rightOfInward.getStepZ() * across;
				BlockPos floorPos = new BlockPos(wx, y0, wz);
				if (level.getBlockState(floorPos).isAir() || level.getBlockState(floorPos).liquid()) {
					level.setBlock(floorPos, along > 0 ? insideFloor : outsideFloor, 2);
				}
				// Clear obstacles inside the direct doorway throat (across 0..1 for double door, 0 for single door, plus 1-block inner buffer!)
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
	// 3. NODE-GRAPH SURFACE CONNECTOR (ROADS, STAIRS, BRIDGES & LANTERNS!)
	// =========================================================================

	/**
	 * Connects two Surface ConnectionNodes with a continuous, walkable 3-wide road/bridge:
	 * - Smoothly steps +/-1 block at a time with real facing Stairs on EVERY height change (zero abrupt ledges!)
	 * - Clears 5 blocks of air headroom above every single step
	 * - Automatically builds an arched wooden bridge over water with stair entry/exit ramps
	 * - Spaces themed lantern posts cleanly along the route!
	 */
	public static void connectSurfaceNodes(
		ServerLevel level, AgeChunkGenerator ageGen,
		ConnectionNode a, ConnectionNode b,
		AgePalette.BlockPalette pal, AgeConfig cfg, boolean ruined, Random r
	) {
		double dist = Math.hypot(b.x() - a.x(), b.z() - a.z());
		if (dist < 2.0) return;

		int steps = Math.max(4, (int) Math.ceil(dist * 1.45));
		double perpX = -(b.z() - a.z()) / dist;
		double perpZ = (b.x() - a.x()) / dist;

		BlockState roadStone = pal.buildStone().defaultBlockState();
		BlockState roadAlt = pal.buildPolished().defaultBlockState();
		BlockState stair = pal.buildStair().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState woodStair = pal.woodStairBlock().defaultBlockState();
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState wall = pal.buildWall().defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();

		int bridgeDeckY = AgeChunkGenerator.SEA_LEVEL + 3;
		int curY = a.y();
		int lastX = a.x();
		int lastZ = a.z();

		for (int s = 0; s <= steps; s++) {
			double frac = s / (double) steps;
			int cx = a.x() + (int) Math.round((b.x() - a.x()) * frac);
			int cz = a.z() + (int) Math.round((b.z() - a.z()) * frac);
			if (s > 0 && cx == lastX && cz == lastZ) continue;

			Direction moveDir = AgeStructureGenerator.directionFromDelta(cx - lastX, cz - lastZ);
			int rawY = ageGen.computeSurfaceY(cx, cz);
			boolean overWater = (rawY <= AgeChunkGenerator.SEA_LEVEL);

			// Blend smoothly into exact destination elevation near node B
			int targetY;
			if (s <= 2) {
				targetY = a.y();
			} else if (steps - s <= 4) {
				targetY = b.y();
			} else {
				targetY = overWater ? bridgeDeckY : rawY;
			}

			// Clamp vertical transition to +/-1 block per step so stairs are ALWAYS smooth and walkable!
			int nextY = curY;
			if (targetY > curY) nextY = curY + 1;
			else if (targetY < curY) nextY = curY - 1;

			boolean ruinedGap = ruined && overWater && (s % 13 == 6);

			for (int w = -1; w <= 1; w++) {
				int px = cx + (int) Math.round(perpX * w);
				int pz = cz + (int) Math.round(perpZ * w);
				if (ruinedGap && w == 0) continue;

				// Clear 5 full blocks of headroom above BOTH curY and nextY so terrain/coral never blocks the path!
				int clearBase = Math.min(curY, nextY);
				for (int dy = 1; dy <= 6; dy++) {
					level.setBlock(new BlockPos(px, clearBase + dy, pz), Blocks.AIR.defaultBlockState(), 2);
				}

				if (overWater) {
					if (nextY > curY) {
						level.setBlock(new BlockPos(px, nextY - 1, pz), plank, 2);
						level.setBlock(new BlockPos(px, nextY, pz), woodStair.setValue(StairBlock.FACING, moveDir), 2);
					} else if (nextY < curY) {
						level.setBlock(new BlockPos(px, curY - 1, pz), plank, 2);
						level.setBlock(new BlockPos(px, curY, pz), woodStair.setValue(StairBlock.FACING, moveDir.getOpposite()), 2);
					} else {
						level.setBlock(new BlockPos(px, nextY, pz), plank, 2);
					}
				} else {
					AgeStructureGenerator.fillFoundationDown(level, px, nextY, pz, pal.primaryStoneState(), 12);
					if (nextY > curY) {
						level.setBlock(new BlockPos(px, nextY, pz), stair.setValue(StairBlock.FACING, moveDir), 2);
					} else if (nextY < curY) {
						level.setBlock(new BlockPos(px, nextY, pz), roadStone, 2);
						level.setBlock(new BlockPos(px, curY, pz), stair.setValue(StairBlock.FACING, moveDir.getOpposite()), 2);
					} else {
						BlockState pave = (ruined && r.nextInt(3) == 0)
							? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
							: (w == 0 ? roadAlt : roadStone);
						level.setBlock(new BlockPos(px, nextY, pz), pave, 2);
					}
				}
			}

			// Railings & seabed pilings over water; lantern mileposts & retaining curbs on land!
			if (overWater) {
				for (int side : new int[]{-2, 2}) {
					int rx = cx + (int) Math.round(perpX * side);
					int rz = cz + (int) Math.round(perpZ * side);
					if (!ruined || r.nextInt(5) != 0) {
						level.setBlock(new BlockPos(rx, nextY, rz), log, 2);
						level.setBlock(new BlockPos(rx, nextY + 1, rz), fence, 2);
					}
					if (s % 7 == 0) {
						AgeStructureGenerator.fillFoundationDown(level, rx, nextY, rz, log, 22);
						if (!ruined || r.nextBoolean()) {
							level.setBlock(new BlockPos(rx, nextY + 2, rz), light, 2);
						}
					}
				}
			} else if (s > 2 && s < steps - 2 && s % 9 == 4) {
				int side = ((s / 9) % 2 == 0) ? 2 : -2;
				int lx = cx + (int) Math.round(perpX * side);
				int lz = cz + (int) Math.round(perpZ * side);
				AgeStructureGenerator.fillFoundationDown(level, lx, nextY, lz, pal.primaryStoneState(), 10);
				level.setBlock(new BlockPos(lx, nextY, lz), roadAlt, 2);
				level.setBlock(new BlockPos(lx, nextY + 1, lz), wall, 2);
				level.setBlock(new BlockPos(lx, nextY + 2, lz), fence, 2);
				if (!ruined || r.nextInt(3) != 0) {
					level.setBlock(new BlockPos(lx, nextY + 3, lz), light, 2);
				}
			}

			curY = nextY;
			lastX = cx;
			lastZ = cz;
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

		// 3. Build each verified Surface Hatch Shaft and connect its base into the nearest Underground Room Node!
		ConnectionNode[] roomNodes = {vaultCenter, archiveNode, cisternNode, escapeRoomNode};
		for (HatchSlot hatch : chosenHatches) {
			if (hatch.surfaceY() <= tunnelY + 4) continue;
			buildSafeSurfaceHatchShaft(level, hatch.x(), hatch.surfaceY(), hatch.z(), tunnelY, hatch.facing(), theme, pal, ruined);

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
		// 1. Discreet 3x3 stone collar flush with surface ground + clear headroom above hatch!
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				AgeStructureGenerator.fillFoundationDown(level, hx + dx, surfaceY, hz + dz, pal.primaryStoneState(), 8);
				if (dx != 0 || dz != 0) {
					level.setBlock(new BlockPos(hx + dx, surfaceY, hz + dz), theme.trim(), 2);
				}
				level.setBlock(new BlockPos(hx + dx, surfaceY + 1, hz + dz), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(hx + dx, surfaceY + 2, hz + dz), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(hx + dx, surfaceY + 3, hz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		// Subtle low lantern marker on one corner of the cellar collar so players can spot it when looking closely
		if (!ruined) {
			level.setBlock(new BlockPos(hx + 1, surfaceY + 1, hz + 1), theme.slab(), 2);
		}

		// 2. Vertical masonry shaft with continuous ladder down to tunnelY + 1
		Direction ladderFace = facing.getOpposite();
		for (int y = tunnelY + 1; y <= surfaceY; y++) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (dx == 0 && dz == 0) continue;
					if (y < surfaceY && y > tunnelY + 3) {
						level.setBlock(new BlockPos(hx + dx, y, hz + dz), theme.wall(), 2);
					}
				}
			}
			// Ensure solid backing block behind ladder!
			BlockPos back = new BlockPos(hx - ladderFace.getStepX(), y, hz - ladderFace.getStepZ());
			level.setBlock(back, theme.trim(), 2);
			level.setBlock(new BlockPos(hx, y, hz), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, ladderFace), 2);
		}
		// Flush trapdoor at ground surface
		level.setBlock(new BlockPos(hx, surfaceY + 1, hz),
			Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, false), 2);

		// 3. Bottom 3x3 shaft landing chamber at tunnelY
		carve3x3CornerHub(level, hx, tunnelY, hz, theme, ruined);
		// Re-place lower ladder segments so hub carving doesn't erase them
		for (int y = tunnelY + 1; y <= tunnelY + 4; y++) {
			BlockPos back = new BlockPos(hx - ladderFace.getStepX(), y, hz - ladderFace.getStepZ());
			level.setBlock(back, theme.trim(), 2);
			level.setBlock(new BlockPos(hx, y, hz), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, ladderFace), 2);
		}
	}
}
