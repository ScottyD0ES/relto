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
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Parametric, terrain-conforming procedural builder for:
 * - Minimal Relto Arrival Platform (leaving the entire flat island open for player construction!)
 * - 4 Arrival Dais styles at (0, Y, 0)
 * - Organic, non-symmetrical, expansive Functioning Villages (Town Hall, Blacksmith, Library, Spire,
 *   Market Stalls, Irrigated Farms, Animal Pen, Foundries, and varied 1- & 2-story homes — ALL with real Doors!)
 * - Walkable Tree-Fort Canopy Villages with continuous spiral staircases + ladder from ground/water level
 * - Biome-specific grounded Ancient Ruins with interiors and loot chests
 */
public final class AgeStructureGenerator {
	private AgeStructureGenerator() {}

	private record Box2D(int minX, int maxX, int minZ, int maxZ) {
		boolean overlaps(Box2D o, int pad) {
			return this.minX - pad <= o.maxX && this.maxX + pad >= o.minX
				&& this.minZ - pad <= o.maxZ && this.maxZ + pad >= o.minZ;
		}
	}

	private record RoadNode(int x, int y, int z, Direction dir) {}

	private enum BuildingRole {
		TOWN_HALL,
		BLACKSMITH,
		LIBRARY,
		SPIRE_TOWER,
		MARKET_STALLS,
		FARM_PLOT,
		ANIMAL_PEN,
		FOUNDRY,
		SMALL_COTTAGE,
		MEDIUM_HOUSE,
		TWO_STORY_HOUSE,
		WORKSHOP_LOOM
	}

	// =========================================================================
	// 1. DEFAULT RELTO SANCTUARY RESIDENCE at (0, 96, 0) + PAGE UPGRADES
	// =========================================================================

	/**
	 * Builds the player's default Smooth-Quartz Relto Sanctuary Residence (cross-shaped Atrium + 4 functional wings,
	 * 4 corner crop gardens, radiating walkways & 4 cantilevered Soul-Fire gazebos).
	 */
	public static void buildReltoPavilion(ServerLevel level) {
		ReltoSanctuaryBuilder.buildSanctuaryResidence(level);
	}

	/**
	 * Refreshes neighbor connection shapes on all Glass Panes, Stained Glass Panes, Iron Bars, Fences & Walls
	 * inside a bounding box so worldgen flag-2 placements NEVER leave half-covered windows or disconnected bars!
	 */
	public static void refreshConnectedBlocks(ServerLevel level, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				for (int y = minY; y <= maxY; y++) {
					pos.set(x, y, z);
					BlockState st = level.getBlockState(pos);
					Block b = st.getBlock();
					if (b instanceof net.minecraft.world.level.block.IronBarsBlock
						|| b instanceof net.minecraft.world.level.block.FenceBlock
						|| b instanceof net.minecraft.world.level.block.WallBlock) {
						BlockState updated = Block.updateFromNeighbourShapes(st, level, pos);
						if (updated != st) {
							level.setBlock(pos, updated, 2);
						}
					}
				}
			}
		}
	}

	/**
	 * Materializes physical Uru Relto Page upgrades onto the Relto island (Cascading Waterfall & Sister Garden Isle)!
	 */
	public static void applyReltoPageStructures(ServerLevel relto, com.relto.age.ReltoSavedData data) {
		int y0 = ReltoChunkGenerator.ISLAND_SURFACE_Y;

		// 1. Page of Waters: Mossy Cliff Spring & Cascading Waterfall spilling into the clouds at (-36, y0, -24)!
		if (data.isReltoPageEnabled(ReltoPageType.PAGE_OF_WATERS) && !data.isReltoPageBuilt(ReltoPageType.PAGE_OF_WATERS)) {
			int wx = -36, wz = -24;
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					int d2 = dx * dx + dz * dz;
					if (d2 > 18) continue;
					if (d2 <= 6) {
						relto.setBlock(new BlockPos(wx + dx, y0, wz + dz), Blocks.WATER.defaultBlockState(), 3);
						relto.setBlock(new BlockPos(wx + dx, y0 - 1, wz + dz), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
					} else {
						relto.setBlock(new BlockPos(wx + dx, y0, wz + dz), Blocks.MOSS_BLOCK.defaultBlockState(), 2);
					}
					for (int dy = 1; dy <= 5; dy++) relto.setBlock(new BlockPos(wx + dx, y0 + dy, wz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
			for (int dy = 1; dy <= 3; dy++) {
				relto.setBlock(new BlockPos(wx + 2, y0 + dy, wz + 2), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
				relto.setBlock(new BlockPos(wx + 1, y0 + dy, wz + 2), Blocks.STONE.defaultBlockState(), 2);
			}
			relto.setBlock(new BlockPos(wx + 1, y0 + 3, wz + 1), Blocks.WATER.defaultBlockState(), 3);
			relto.setBlock(new BlockPos(wx, y0 - 1, wz), Blocks.SEA_LANTERN.defaultBlockState(), 2);
			for (int step = 0; step <= 18; step++) {
				int fx = wx - step, fz = wz - (step / 2);
				for (int w = -1; w <= 1; w++) {
					relto.setBlock(new BlockPos(fx, y0, fz + w), Blocks.WATER.defaultBlockState(), 3);
					relto.setBlock(new BlockPos(fx, y0 + 1, fz + w), Blocks.AIR.defaultBlockState(), 2);
					relto.setBlock(new BlockPos(fx, y0 + 2, fz + w), Blocks.AIR.defaultBlockState(), 2);
				}
			}
			data.markReltoPageBuilt(ReltoPageType.PAGE_OF_WATERS);
		}

		// 2. Page of the Garden Isle: Naturally tapered East Ridge Pass + Sky-Bridge + Cherry-Blossom Sister Isle!
		if (data.isReltoPageEnabled(ReltoPageType.PAGE_OF_GARDEN_ISLE) && !data.isReltoPageBuilt(ReltoPageType.PAGE_OF_GARDEN_ISLE)) {
			buildGardenIsleWithTaperedPass(relto);
			data.markReltoPageBuilt(ReltoPageType.PAGE_OF_GARDEN_ISLE);
		}
	}

	/**
	 * Smoothly grades and tapers the East Ridge berm on Relto into a natural grass pass leading flush onto the
	 * Lantern Sky-Bridge (x = 54..68) and the floating Cherry-Blossom Sister Garden Isle at (80, y0, 0)!
	 */
	public static void buildGardenIsleWithTaperedPass(ServerLevel relto) {
		int y0 = ReltoChunkGenerator.ISLAND_SURFACE_Y;

		// 1. Grade & taper the East Ridge pass (x = 26..56, z = -10..10) so ZERO berm obstructs the bridge!
		for (int x = 26; x <= 56; x++) {
			for (int z = -10; z <= 10; z++) {
				int az = Math.abs(z);
				int curTop = computeSafeGroundY(relto, x, z);
				if (az <= 3) {
					// Flush central approach walkway + smooth quartz border right out to the bridgehead
					boolean walk = (az <= 1);
					relto.setBlock(new BlockPos(x, y0, z),
						walk ? (az == 0 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.QUARTZ_BRICKS.defaultBlockState())
							: Blocks.GRASS_BLOCK.defaultBlockState(), 2);
					if (relto.getBlockState(new BlockPos(x, y0 - 1, z)).isAir()) {
						relto.setBlock(new BlockPos(x, y0 - 1, z), Blocks.DIRT.defaultBlockState(), 2);
						relto.setBlock(new BlockPos(x, y0 - 2, z), Blocks.STONE.defaultBlockState(), 2);
					}
					for (int y = y0 + 1; y <= Math.max(curTop + 6, y0 + 9); y++) {
						relto.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
					}
				} else {
					// Natural gently tapered grassy side banks blending smoothly back into the ridge!
					double t = (az - 3.0) / 7.0;
					double smooth = t * t * (3.0 - 2.0 * t);
					int targetY = (int) Math.round(y0 + Math.max(0, curTop - y0) * smooth);
					if (curTop > targetY) {
						for (int y = targetY + 1; y <= curTop + 6; y++) {
							relto.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
						}
						relto.setBlock(new BlockPos(x, targetY, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
						if (targetY - 1 >= y0 - 2) {
							relto.setBlock(new BlockPos(x, targetY - 1, z), Blocks.DIRT.defaultBlockState(), 2);
						}
					}
				}
			}
		}

		// 2. Railed Lantern Sky-Bridge spanning cleanly from East cliff edge (x = 52) to Sister Garden Isle (x = 69)
		for (int x = 52; x <= 69; x++) {
			for (int dz = -1; dz <= 1; dz++) {
				relto.setBlock(new BlockPos(x, y0, dz), Blocks.BIRCH_PLANKS.defaultBlockState(), 2);
				for (int dy = 1; dy <= 5; dy++) relto.setBlock(new BlockPos(x, y0 + dy, dz), Blocks.AIR.defaultBlockState(), 2);
			}
			relto.setBlock(new BlockPos(x, y0, -2), Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
			relto.setBlock(new BlockPos(x, y0, 2), Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
			relto.setBlock(new BlockPos(x, y0 + 1, -2), Blocks.PALE_OAK_FENCE.defaultBlockState(), 2);
			relto.setBlock(new BlockPos(x, y0 + 1, 2), Blocks.PALE_OAK_FENCE.defaultBlockState(), 2);
			for (int dy = 2; dy <= 5; dy++) {
				relto.setBlock(new BlockPos(x, y0 + dy, -2), Blocks.AIR.defaultBlockState(), 2);
				relto.setBlock(new BlockPos(x, y0 + dy, 2), Blocks.AIR.defaultBlockState(), 2);
			}
			if (x % 5 == 2) {
				relto.setBlock(new BlockPos(x, y0 + 2, -2), Blocks.LANTERN.defaultBlockState(), 2);
				relto.setBlock(new BlockPos(x, y0 + 2, 2), Blocks.LANTERN.defaultBlockState(), 2);
			}
		}
		refreshConnectedBlocks(relto, 51, y0, -3, 70, y0 + 3, 3);

		// 3. Tapered Floating Cherry-Blossom Garden Isle (radius 13 centered at x = 80, z = 0)
		int gx = 80, gz = 0;
		for (int dx = -13; dx <= 13; dx++) {
			for (int dz = -13; dz <= 13; dz++) {
				double d = Math.hypot(dx, dz);
				if (d > 13.2) continue;
				int depth = (int) Math.max(2, Math.round((1.0 - d / 13.5) * 14.0));
				for (int dy = 1; dy <= depth; dy++) {
					relto.setBlock(new BlockPos(gx + dx, y0 - dy, gz + dz),
						dy <= 2 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2);
				}
				boolean pond = (d <= 3.6);
				relto.setBlock(new BlockPos(gx + dx, y0, gz + dz),
					pond ? Blocks.WATER.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState(), 2);
				for (int dy = 1; dy <= 9; dy++) relto.setBlock(new BlockPos(gx + dx, y0 + dy, gz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		relto.setBlock(new BlockPos(gx, y0 - 1, gz), Blocks.SEA_LANTERN.defaultBlockState(), 2);
		for (int[] t : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}}) {
			int tx = gx + t[0], tz = gz + t[1];
			for (int y = 1; y <= 5; y++) relto.setBlock(new BlockPos(tx, y0 + y, tz), Blocks.CHERRY_LOG.defaultBlockState(), 2);
			for (int ox = -2; ox <= 2; ox++) {
				for (int oz = -2; oz <= 2; oz++) {
					for (int oy = 4; oy <= 6; oy++) {
						if (Math.abs(ox) == 2 && Math.abs(oz) == 2 && oy != 4) continue;
						BlockPos lp = new BlockPos(tx + ox, y0 + oy, tz + oz);
						if (relto.getBlockState(lp).isAir()) {
							relto.setBlock(lp, ((ox + oz) & 1) == 0 ? Blocks.CHERRY_LEAVES.defaultBlockState() : Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState(), 2);
						}
					}
				}
			}
			relto.setBlock(new BlockPos(tx, y0 + 3, tz + 1), Blocks.BEEHIVE.defaultBlockState(), 2);
		}
	}

	// =========================================================================
	// 2. ARRIVAL DAIS at (0, Y, 0) — 4 ARCHITECTURAL STYLES
	// =========================================================================

	public static int buildArrivalDais(ServerLevel level, AgeState state) {
		AgeConfig cfg = state.getConfig();
		AgePalette.BlockPalette pal = AgePalette.resolveBlocks(cfg);
		boolean oreCavern = cfg.lostAgePreset().isOreCavern();
		boolean floating = (cfg.terrainRelief() == TerrainRelief.FLOATING_ISLES || cfg.worldStyle() == WorldStyle.END);
		boolean mars = (cfg.primaryBiome() == PrimaryBiome.RED_WASTELAND);
		int baseY = oreCavern ? 42 : computeSafeGroundY(level, 0, 0);
		DaisStyle style = cfg.resolvedDaisStyle();
		Random r = new Random(cfg.seed() ^ 0xD415A771L);

		// 1. Prepare cleared Surround Yard around the Arrival Dais (tight on Giant Timber Forest so trees embrace the Dais!)
		int daisHalf = (style == DaisStyle.CANTILEVERED) ? 12 : 9;
		boolean giantForest = (cfg.primaryBiome() == PrimaryBiome.KADISH_TITANWOOD);
		int surroundRad = floating ? 2 : (giantForest ? 2 : 4);
		Direction primaryExit = resolveDaisExitDirection(cfg);
		if (!oreCavern) {
			StructureNodeGraph.prepareSurroundPlot(
				level, 0, baseY, 0, daisHalf, daisHalf, surroundRad, 14, primaryExit, true,
				cfg, pal, null, -1, "arrival_dais", r
			);
		}

		boolean warmFlame = (cfg.primaryBiome() == PrimaryBiome.GOLDEN_DESERT
			|| cfg.primaryBiome() == PrimaryBiome.RED_WASTELAND
			|| cfg.primaryBiome() == PrimaryBiome.CRIMSON_SAVANNA
			|| cfg.primaryBiome() == PrimaryBiome.CRIMSON_SPIRES
			|| cfg.primaryBiome() == PrimaryBiome.VOLCANIC_ASH
			|| cfg.worldStyle() == WorldStyle.NETHER);

		switch (style) {
			case CANTILEVERED -> buildCantileveredDais(level, baseY, pal, cfg.daisHasPools(), floating, warmFlame);
			case ZIGGURAT -> buildZigguratDais(level, baseY, pal, floating);
			case COLONNADE -> buildColonnadeDais(level, baseY, pal, floating, warmFlame);
			case CAVERN_SHRINE -> buildCavernShrineDais(level, baseY, pal, cfg, floating);
		}

		// 2. Pave ALL 4 cardinal stone walkways straight across the Dais Surround Yard (with flush recessed Sea Lanterns!)
		BlockState walkStone = pal.buildStone().defaultBlockState();
		BlockState walkCenter = pal.buildPolished().defaultBlockState();
		int walkEnd = daisHalf + surroundRad + 1;
		for (Direction dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
			Direction side = dir.getClockWise();
			for (int step = daisHalf - 1; step <= walkEnd; step++) {
				int px = dir.getStepX() * step;
				int pz = dir.getStepZ() * step;
				for (int w = -1; w <= 1; w++) {
					int wx = px + side.getStepX() * w;
					int wz = pz + side.getStepZ() * w;
					if (!floating) fillFoundationDown(level, wx, baseY, wz, pal.primaryStoneState(), 14);
					else level.setBlock(new BlockPos(wx, baseY - 1, wz), pal.primaryStoneState(), 2);
					boolean flushGlow = (w == 0 && step == daisHalf + 1);
					level.setBlock(new BlockPos(wx, baseY, wz),
						flushGlow ? Blocks.SEA_LANTERN.defaultBlockState() : (w == 0 ? walkCenter : walkStone), 2);
					for (int dy = 1; dy <= 6; dy++) {
						level.setBlock(new BlockPos(wx, baseY + dy, wz), Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}

		// Inside Glittering Hollows (Ore Cavern), add smooth 4-sided deepslate step transitions down from the Dais apron!
		if (oreCavern) {
			BlockState stair = Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState();
			for (Direction dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
				int edgeX = dir.getStepX() * (daisHalf + 1);
				int edgeZ = dir.getStepZ() * (daisHalf + 1);
				int extY = computeSafeGroundY(level, edgeX + dir.getStepX() * 4, edgeZ + dir.getStepZ() * 4);
				int diff = extY - baseY;
				if (Math.abs(diff) >= 1 && Math.abs(diff) <= 8) {
					StructureNodeGraph.buildTerrainStairFlight(level, edgeX, baseY, edgeZ, dir, diff, pal, stair, false);
				}
			}
		}

		// 3. Guarantee walkable stairs off non-road cardinal Dais sides whenever terrain sits above/below baseY!
		//    CRITICAL: Skip primaryExit when a surface road connects from that side so stair barrier walls NEVER pinch/collide!
		if (!floating && !oreCavern) {
			VillageStyle vStyle = cfg.resolvedVillageStyle();
			boolean bespokeSouthLink = (vStyle == VillageStyle.CANYON_SANCTUARY
				|| vStyle == VillageStyle.SEA_CITADEL
				|| vStyle == VillageStyle.CHANNELWOOD_BOG);
			boolean hasSurfaceRoad = cfg.hasCivilizationStructures() && !bespokeSouthLink && !mars;
			BlockState daisStair = pal.buildStair().defaultBlockState();
			for (Direction dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
				if (bespokeSouthLink && dir == Direction.SOUTH) continue;
				if (hasSurfaceRoad && dir == primaryExit) continue;
				int checkX = dir.getStepX() * (walkEnd + 2);
				int checkZ = dir.getStepZ() * (walkEnd + 2);
				int extY = computeSafeGroundY(level, checkX, checkZ);
				if (extY <= AgeChunkGenerator.SEA_LEVEL) continue;
				int diff = extY - baseY;
				if (Math.abs(diff) >= 1 && Math.abs(diff) <= 8) {
					StructureNodeGraph.buildTerrainStairFlight(
						level, dir.getStepX() * (walkEnd + 1), baseY, dir.getStepZ() * (walkEnd + 1),
						dir, diff, pal, daisStair, cfg.isRuinedCivilization()
					);
				}
			}
		}

		// 4. Match Dais condition to World Era — Mars surface Dais is ALWAYS a heavily degraded ruin!
		if (mars || cfg.isRuinedCivilization() || cfg.civilizationEra() == CivilizationEra.FRONTIER) {
			applyDaisWeathering(level, baseY, daisHalf + surroundRad, mars || cfg.isRuinedCivilization(), r);
		}
		refreshConnectedBlocks(level, -(daisHalf + surroundRad + 4), baseY - 2, -(daisHalf + surroundRad + 4),
			daisHalf + surroundRad + 4, baseY + 15, daisHalf + surroundRad + 4);

		return baseY + 3;
	}

	/**
	 * Resolves which cardinal direction the Arrival Dais connects outward toward the primary settlement.
	 */
	public static Direction resolveDaisExitDirection(AgeConfig cfg) {
		List<AgeConfig.TribeInfo> tribes = cfg.resolveTribes();
		if (!tribes.isEmpty()) {
			AgeConfig.TribeInfo hub = tribes.get(0);
			return directionFromDelta(hub.centerX(), hub.centerZ());
		}
		return Direction.SOUTH;
	}

	/**
	 * Computes the Arrival Dais's registered Perimeter Road Node (cleanly aligned at the end of the primary stone walkway).
	 */
	public static StructureNodeGraph.ConnectionNode computeDaisExitNode(ServerLevel level, AgeConfig cfg) {
		boolean oreCavern = cfg.lostAgePreset().isOreCavern();
		boolean floating = (cfg.terrainRelief() == TerrainRelief.FLOATING_ISLES || cfg.worldStyle() == WorldStyle.END);
		int baseY = oreCavern ? 42 : computeSafeGroundY(level, 0, 0);
		int daisHalf = (cfg.resolvedDaisStyle() == DaisStyle.CANTILEVERED) ? 12 : 9;
		boolean giantForest = (cfg.primaryBiome() == PrimaryBiome.KADISH_TITANWOOD);
		int surroundRad = floating ? 2 : (giantForest ? 2 : 4);
		Direction exitDir = resolveDaisExitDirection(cfg);
		int dist = daisHalf + surroundRad + 1;
		return new StructureNodeGraph.ConnectionNode(
			exitDir.getStepX() * dist, baseY, exitDir.getStepZ() * dist,
			exitDir, StructureNodeGraph.NodeKind.DAIS_EXIT, -1
		);
	}

	/**
	 * Weathers the Arrival Dais to match Post-Civilization Ruin or Frontier Decay worlds while keeping the
	 * spawn pad (-2..2), Return Bookstand, and cardinal stairways 100% intact and safe to walk on!
	 */
	private static void applyDaisWeathering(ServerLevel level, int baseY, int radius, boolean fullRuin, Random r) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int chanceDiv = fullRuin ? 3 : 7;
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				// Strictly protect the central arrival pad, Bookstand pedestal, and direct cardinal stair corridors!
				if (Math.abs(dx) <= 2 && Math.abs(dz) <= 2) continue;
				boolean onCardinalWalk = (Math.abs(dx) <= 1 || Math.abs(dz) <= 1);
				for (int dy = 0; dy <= 13; dy++) {
					p.set(dx, baseY + dy, dz);
					BlockState st = level.getBlockState(p);
					if (st.isAir() || st.getBlock() instanceof StairBlock) continue;
					if (st.is(Blocks.STONE_BRICKS) && r.nextInt(chanceDiv) == 0) {
						level.setBlock(p, r.nextBoolean() ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 2);
					} else if (st.is(Blocks.DEEPSLATE_BRICKS) && r.nextInt(chanceDiv) == 0) {
						level.setBlock(p, Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState(), 2);
					} else if ((st.is(Blocks.TUFF_BRICKS) || st.is(Blocks.COBBLESTONE)) && r.nextInt(chanceDiv + 1) == 0) {
						level.setBlock(p, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
					} else if (fullRuin && !onCardinalWalk && dy >= 8 && Math.abs(dx) >= 4 && r.nextInt(5) == 0) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (fullRuin && !onCardinalWalk && dy >= 1 && dy <= 4 && st.isSolidRender()
						&& r.nextInt(14) == 0 && level.getBlockState(p.above()).isAir()) {
						level.setBlock(p.above(), Blocks.MOSS_CARPET.defaultBlockState(), 2);
					}
				}
			}
		}
	}

	private static void buildDiamondHollowsDescent(ServerLevel level, int y0) {
		BlockState stone = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
		BlockState crystal = Blocks.AMETHYST_BLOCK.defaultBlockState();
		BlockState light = Blocks.SEA_LANTERN.defaultBlockState();
		int steps = Math.max(20, y0 - 34);
		for (int i = 0; i <= steps; i++) {
			int z = 10 + i;
			int y = y0 - i;
			for (int ox = -2; ox <= 2; ox++) {
				level.setBlock(new BlockPos(ox, y, z), (Math.abs(ox) == 2 && i % 4 == 0) ? crystal : stone, 2);
				for (int dy = 1; dy <= 4; dy++) {
					level.setBlock(new BlockPos(ox, y + dy, z), Blocks.AIR.defaultBlockState(), 2);
				}
			}
			if (i % 6 == 0) {
				level.setBlock(new BlockPos(-2, y + 2, z), light, 2);
				level.setBlock(new BlockPos(2, y + 2, z), light, 2);
			}
		}
	}

	private static void buildCantileveredDais(ServerLevel level, int y0, AgePalette.BlockPalette pal, boolean withPools, boolean floating, boolean warmFlame) {
		BlockState main = pal.buildStone().defaultBlockState();
		BlockState polished = pal.buildPolished().defaultBlockState();
		BlockState pillar = pal.buildPillar().defaultBlockState();
		BlockState slab = pal.buildSlab().defaultBlockState();
		BlockState stair = pal.buildStair().defaultBlockState();
		BlockState fluid = pal.fluidBlock() == Blocks.AIR ? Blocks.WATER.defaultBlockState() : pal.fluidState();
		BlockState seaLamp = Blocks.SEA_LANTERN.defaultBlockState();

		for (int dx = -12; dx <= 12; dx++) {
			for (int dz = -12; dz <= 12; dz++) {
				for (int dy = 1; dy <= 15; dy++) {
					level.setBlock(new BlockPos(dx, y0 + dy, dz), Blocks.AIR.defaultBlockState(), 2);
				}
				if (!floating) fillFoundationDown(level, dx, y0, dz, pal.primaryStoneState(), 14);
				else level.setBlock(new BlockPos(dx, y0 - 1, dz), pal.primaryStoneState(), 2);
				level.setBlock(new BlockPos(dx, y0, dz), main, 2);
			}
		}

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
							level.setBlock(new BlockPos(wx, y0 - 1, wz), (ix == 7 && iz == 7) ? seaLamp : polished, 2);
						}
					}
				}
			}
		}

		for (int tier = 1; tier <= 3; tier++) {
			int r = 7 - tier;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					level.setBlock(new BlockPos(dx, y0 + tier, dz), (tier == 3 && Math.abs(dx) <= 1 && Math.abs(dz) <= 1) ? polished : main, 2);
				}
			}
		}

		// Recessed flush Sea Lanterns lighting the Dais entry pad cleanly (no loose ground lanterns!)
		for (int sx : new int[]{-2, 2}) {
			for (int sz : new int[]{-2, 2}) {
				level.setBlock(new BlockPos(sx, y0 + 3, sz), seaLamp, 2);
			}
		}

		for (int step = 1; step <= 3; step++) {
			int dist = 7 - step;
			for (int w = -1; w <= 1; w++) {
				level.setBlock(new BlockPos(w, y0 + step, -dist), stair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
				level.setBlock(new BlockPos(w, y0 + step, dist), stair.setValue(StairBlock.FACING, Direction.NORTH), 2);
				level.setBlock(new BlockPos(-dist, y0 + step, w), stair.setValue(StairBlock.FACING, Direction.EAST), 2);
				level.setBlock(new BlockPos(dist, y0 + step, w), stair.setValue(StairBlock.FACING, Direction.WEST), 2);
			}
		}

		int[][] corners = {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}};
		for (int[] c : corners) {
			for (int dy = 4; dy <= 8; dy++) {
				level.setBlock(new BlockPos(c[0], y0 + dy, c[1]), pillar, 2);
			}
			int bx = c[0] + Integer.compare(c[0], 0);
			int bz = c[1] + Integer.compare(c[1], 0);
			level.setBlock(new BlockPos(bx, y0 + 7, bz), polished, 2);
			level.setBlock(new BlockPos(bx, y0 + 8, bz), pillar, 2);
		}

		// Gazebo-style Stepped Coffered Interior Ceiling tapering up to a centered Sea Lantern + crowning Flame Brazier!
		// Tier 1 (y0+9): Outer cantilevered eave (-6..6) + outer coffer perimeter (-4..-3 & 3..4)
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				int m = Math.max(Math.abs(dx), Math.abs(dz));
				if (m == 6) level.setBlock(new BlockPos(dx, y0 + 9, dz), slab, 2);
				else if (m >= 3) level.setBlock(new BlockPos(dx, y0 + 9, dz), main, 2);
			}
		}
		// Tier 2 (y0+10): Inner coffer step (m == 2..4, leaving -1..1 open underneath!)
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				int m = Math.max(Math.abs(dx), Math.abs(dz));
				if (m == 4) level.setBlock(new BlockPos(dx, y0 + 10, dz), slab, 2);
				else if (m >= 2) level.setBlock(new BlockPos(dx, y0 + 10, dz), polished, 2);
			}
		}
		// Tier 3 (y0+11): Tapered apex coffer around centered glowing Sea Lantern!
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				int m = Math.max(Math.abs(dx), Math.abs(dz));
				if (m == 2) level.setBlock(new BlockPos(dx, y0 + 11, dz), slab, 2);
				else if (m == 1) level.setBlock(new BlockPos(dx, y0 + 11, dz), main, 2);
			}
		}
		level.setBlock(new BlockPos(0, y0 + 11, 0), seaLamp, 2);

		// Crowning Blue Soul-Fire or Red Flame Brazier perched atop the stepped pyramid apex!
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) {
					level.setBlock(new BlockPos(0, y0 + 12, 0),
						warmFlame ? Blocks.NETHERRACK.defaultBlockState() : Blocks.SOUL_SAND.defaultBlockState(), 2);
					level.setBlock(new BlockPos(0, y0 + 13, 0),
						warmFlame ? Blocks.FIRE.defaultBlockState() : Blocks.SOUL_FIRE.defaultBlockState(), 2);
				} else {
					level.setBlock(new BlockPos(dx, y0 + 12, dz), slab, 2);
				}
			}
		}
		level.setBlock(new BlockPos(0, y0 + 3, 0), polished, 2);
	}

	private static void buildZigguratDais(ServerLevel level, int y0, AgePalette.BlockPalette pal, boolean floating) {
		BlockState main = pal.buildStone().defaultBlockState();
		BlockState polished = pal.buildPolished().defaultBlockState();
		BlockState pillar = pal.buildPillar().defaultBlockState();
		BlockState stair = pal.buildStair().defaultBlockState();
		BlockState seaLamp = Blocks.SEA_LANTERN.defaultBlockState();
		BlockState lantern = pal.lanternBlock().defaultBlockState();

		for (int dx = -9; dx <= 9; dx++) {
			for (int dz = -9; dz <= 9; dz++) {
				for (int dy = 1; dy <= 14; dy++) level.setBlock(new BlockPos(dx, y0 + dy, dz), Blocks.AIR.defaultBlockState(), 2);
				if (!floating) fillFoundationDown(level, dx, y0, dz, pal.primaryStoneState(), 14);
				else level.setBlock(new BlockPos(dx, y0 - 1, dz), pal.primaryStoneState(), 2);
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
		// Flush Sea Lantern inlays directly in the Ziggurat arrival floor!
		for (int sx : new int[]{-2, 2}) {
			for (int sz : new int[]{-2, 2}) {
				level.setBlock(new BlockPos(sx, y0 + 3, sz), seaLamp, 2);
			}
		}
		for (int sx : new int[]{-4, 4}) {
			for (int dy = 4; dy <= 11; dy++) {
				level.setBlock(new BlockPos(sx, y0 + dy, -4), pillar, 2);
				level.setBlock(new BlockPos(sx, y0 + dy, 4), pillar, 2);
			}
			level.setBlock(new BlockPos(sx, y0 + 12, -4), lantern, 2);
			level.setBlock(new BlockPos(sx, y0 + 12, 4), lantern, 2);
		}
	}

	private static void buildColonnadeDais(ServerLevel level, int y0, AgePalette.BlockPalette pal, boolean floating, boolean warmFlame) {
		BlockState main = pal.buildStone().defaultBlockState();
		BlockState polished = pal.buildPolished().defaultBlockState();
		BlockState pillar = pal.buildPillar().defaultBlockState();
		BlockState slab = pal.buildSlab().defaultBlockState();
		BlockState stair = pal.buildStair().defaultBlockState();
		BlockState seaLamp = Blocks.SEA_LANTERN.defaultBlockState();

		for (int dx = -8; dx <= 8; dx++) {
			for (int dz = -8; dz <= 8; dz++) {
				if (dx * dx + dz * dz > 68) continue;
				for (int dy = 1; dy <= 14; dy++) level.setBlock(new BlockPos(dx, y0 + dy, dz), Blocks.AIR.defaultBlockState(), 2);
				if (!floating) fillFoundationDown(level, dx, y0, dz, pal.primaryStoneState(), 14);
				else level.setBlock(new BlockPos(dx, y0 - 1, dz), pal.primaryStoneState(), 2);
				level.setBlock(new BlockPos(dx, y0, dz), main, 2);
				if (dx * dx + dz * dz <= 42) level.setBlock(new BlockPos(dx, y0 + 1, dz), main, 2);
				if (dx * dx + dz * dz <= 28) level.setBlock(new BlockPos(dx, y0 + 2, dz), polished, 2);
				if (dx * dx + dz * dz <= 18) level.setBlock(new BlockPos(dx, y0 + 3, dz), polished, 2);
			}
		}
		// Flush Sea Lantern inlays directly in the Colonnade arrival floor!
		for (int sx : new int[]{-2, 2}) {
			for (int sz : new int[]{-2, 2}) {
				level.setBlock(new BlockPos(sx, y0 + 3, sz), seaLamp, 2);
			}
		}
		// Crisp 3-wide stone staircases climbing ALL 4 cardinal sides from ground (y0) right up to the Dais top (y0 + 3)!
		for (int step = 1; step <= 3; step++) {
			int dist = 8 - step;
			for (int w = -1; w <= 1; w++) {
				for (int dy = 0; dy < step; dy++) level.setBlock(new BlockPos(w, y0 + dy, -dist), main, 2);
				level.setBlock(new BlockPos(w, y0 + step, -dist), stair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
				for (int dy = 0; dy < step; dy++) level.setBlock(new BlockPos(w, y0 + dy, dist), main, 2);
				level.setBlock(new BlockPos(w, y0 + step, dist), stair.setValue(StairBlock.FACING, Direction.NORTH), 2);
				for (int dy = 0; dy < step; dy++) level.setBlock(new BlockPos(-dist, y0 + dy, w), main, 2);
				level.setBlock(new BlockPos(-dist, y0 + step, w), stair.setValue(StairBlock.FACING, Direction.EAST), 2);
				for (int dy = 0; dy < step; dy++) level.setBlock(new BlockPos(dist, y0 + dy, w), main, 2);
				level.setBlock(new BlockPos(dist, y0 + step, w), stair.setValue(StairBlock.FACING, Direction.WEST), 2);
			}
		}
		for (int w = -1; w <= 1; w++) {
			level.setBlock(new BlockPos(w, y0 + 3, -4), polished, 2);
			level.setBlock(new BlockPos(w, y0 + 3, 4), polished, 2);
			level.setBlock(new BlockPos(-4, y0 + 3, w), polished, 2);
			level.setBlock(new BlockPos(4, y0 + 3, w), polished, 2);
		}
		int[][] ring = {{-4, -2}, {-4, 2}, {4, -2}, {4, 2}, {-2, -4}, {2, -4}, {-2, 4}, {2, 4}};
		for (int[] p : ring) {
			for (int dy = 3; dy <= 7; dy++) {
				level.setBlock(new BlockPos(p[0], y0 + dy, p[1]), pillar, 2);
			}
		}

		// Gazebo-style Stepped Coffered Interior Ceiling tapering up to a centered Sea Lantern + crowning Flame Brazier!
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				int d2 = dx * dx + dz * dz;
				if (d2 >= 14 && d2 <= 29) {
					level.setBlock(new BlockPos(dx, y0 + 8, dz), (d2 > 22) ? slab : main, 2);
				}
			}
		}
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				int d2 = dx * dx + dz * dz;
				if (d2 >= 5 && d2 <= 16) {
					level.setBlock(new BlockPos(dx, y0 + 9, dz), (d2 > 11) ? slab : polished, 2);
				}
			}
		}
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				int m = Math.max(Math.abs(dx), Math.abs(dz));
				if (m == 2) level.setBlock(new BlockPos(dx, y0 + 10, dz), slab, 2);
				else if (m == 1) level.setBlock(new BlockPos(dx, y0 + 10, dz), main, 2);
			}
		}
		level.setBlock(new BlockPos(0, y0 + 10, 0), seaLamp, 2);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) {
					level.setBlock(new BlockPos(0, y0 + 11, 0),
						warmFlame ? Blocks.NETHERRACK.defaultBlockState() : Blocks.SOUL_SAND.defaultBlockState(), 2);
					level.setBlock(new BlockPos(0, y0 + 12, 0),
						warmFlame ? Blocks.FIRE.defaultBlockState() : Blocks.SOUL_FIRE.defaultBlockState(), 2);
				} else {
					level.setBlock(new BlockPos(dx, y0 + 11, dz), slab, 2);
				}
			}
		}
	}

	private static void buildCavernShrineDais(ServerLevel level, int y0, AgePalette.BlockPalette pal, AgeConfig cfg, boolean floating) {
		buildZigguratDais(level, y0, pal, floating);
		List<AgeConfig.TribeInfo> tribes = cfg.resolveTribes();
		if (tribes.isEmpty()) return;
		AgeConfig.TribeInfo hub = tribes.get(0);
		int dxTotal = hub.centerX();
		int dzTotal = hub.centerZ();
		int steps = Math.max(24, y0 - 25);
		BlockState stairStone = pal.buildStone().defaultBlockState();
		BlockState light = pal.lanternBlock().defaultBlockState();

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
	// 3. EXPANSIVE ORGANIC FUNCTIONING VILLAGES & TREE-FORT CANOPY CITIES
	// =========================================================================

	public static void buildSettlementsAndRuins(ServerLevel level, AgeState state) {
		AgeConfig cfg = state.getConfig();
		AgePalette.BlockPalette pal = AgePalette.resolveBlocks(cfg);
		List<AgeConfig.TribeInfo> tribes = cfg.resolveTribes();
		VillageStyle style = cfg.resolvedVillageStyle();
		boolean ruined = cfg.isRuinedCivilization();
		boolean oreCavern = cfg.lostAgePreset().isOreCavern();
		boolean mars = (cfg.primaryBiome() == PrimaryBiome.RED_WASTELAND);
		Random r = new Random(cfg.seed() ^ 0x4A91F2E3L);

		// Shared WorldLayout registry for Pass 1 (Dais + Settlements) -> Pass 2 (Roads, Bridges, Harbors & 3x3 Undercrofts!)
		StructureNodeGraph.WorldLayout layout = new StructureNodeGraph.WorldLayout();
		int daisY = oreCavern ? 42 : computeSafeGroundY(level, 0, 0);
		int daisHalf = (cfg.resolvedDaisStyle() == DaisStyle.CANTILEVERED) ? 12 : 9;
		layout.daisNode = computeDaisExitNode(level, cfg);
		layout.registerBuilding(new StructureNodeGraph.PlotFootprint(-daisHalf, daisHalf, -daisHalf, daisHalf, daisY, daisY + 13, 4, "arrival_dais"));
		layout.registerNode(layout.daisNode);

		// 1. Build Settlements (Active Living Societies, Master-Plan Walled Compounds, or Bespoke Myst Set-Pieces!)
		boolean bespokeMystWorld = (style == VillageStyle.SEA_CITADEL
			|| style == VillageStyle.CANYON_SANCTUARY
			|| style == VillageStyle.CHANNELWOOD_BOG);
		if (bespokeMystWorld) {
			AgeConfig.TribeInfo primary = tribes.isEmpty() ? null : tribes.get(0);
			switch (style) {
				case SEA_CITADEL -> MystSetPieceGenerator.buildSeaTrackCitadel(level, cfg, pal, primary, layout, r);
				case CANYON_SANCTUARY -> MystSetPieceGenerator.buildCanyonRiverSanctuary(level, cfg, pal, primary, layout, r);
				case CHANNELWOOD_BOG -> MystSetPieceGenerator.buildChannelwoodBogVillage(level, cfg, pal, primary, layout, r);
				default -> {}
			}
			if (ruined) {
				applyPostCivWeathering(level, 0, AgeChunkGenerator.SEA_LEVEL + 4, 54, 42, 26, r);
			}
			refreshConnectedBlocks(level, -52, AgeChunkGenerator.SEA_LEVEL - 4, -18, 52, AgeChunkGenerator.SEA_LEVEL + 44, 118);
		} else if (cfg.hasCivilizationStructures()) {
			for (AgeConfig.TribeInfo tribe : tribes) {
				int sy;
				if (tribe.underground()) {
					sy = 25;
					if (mars) {
						buildMarsCavernVaultAndAirlock(level, tribe.centerX(), sy, tribe.centerZ(), daisY, pal);
					}
					buildOrganicVillage(level, tribe.centerX(), sy, tribe.centerZ(), cfg, pal, tribe, VillageStyle.UNDERGROUND_CAVERN, layout);
				} else if (tribe.treetop() || style == VillageStyle.TREE_FORT) {
					sy = computeSafeGroundY(level, tribe.centerX(), tribe.centerZ());
					buildTreeFortSettlement(level, tribe.centerX(), sy, tribe.centerZ(), cfg, pal, tribe, layout);
				} else if (style == VillageStyle.WALLED_COMPOUND) {
					sy = computeSafeGroundY(level, tribe.centerX(), tribe.centerZ());
					MystSetPieceGenerator.buildWalledMasterPlanVillage(level, tribe.centerX(), sy, tribe.centerZ(), cfg, pal, tribe, layout, r);
				} else {
					sy = computeSafeGroundY(level, tribe.centerX(), tribe.centerZ());
					buildOrganicVillage(level, tribe.centerX(), sy, tribe.centerZ(), cfg, pal, tribe, style, layout);
				}
				if (ruined) {
					applyPostCivWeathering(level, tribe.centerX(), sy, tribe.centerZ(), 52, 24, r);
				}
				refreshConnectedBlocks(level,
					tribe.centerX() - 48, sy - 4, tribe.centerZ() - 48,
					tribe.centerX() + 48, sy + 32, tribe.centerZ() + 48);
			}

			// 2. Pass 2 — Cohesive Node-Graph Infrastructure:
			//    Dais -> Village Lit Stair Roads, Floating Sky-Bridges, Island-to-Island Arched Bridges,
			//    Elaborate Harbors & Boats (max 1 Lighthouse), Trade Roads, Resource Industry & Post-Town 3x3 Undercrofts!
			WorldInfrastructureGenerator.buildWorldInfrastructure(level, state, pal, layout);
		}

		// 3. Scatter Biome- & URU-Inspired Ancient Ruins + Standardized Spawn-Radius Calibration Shrine!
		if (cfg.shouldGenerateWildRuins() && !bespokeMystWorld) {
			boolean allowObservatoryDome = (cfg.primaryBiome() == PrimaryBiome.LUMINOUS_GLADE
				|| cfg.primaryBiome() == PrimaryBiome.VIOLET_CANOPY
				|| cfg.worldStyle() == WorldStyle.END
				|| cfg.landscapeDrift() >= 55);

			int ruinCount = (ruined || mars) ? 5 : 4;
			for (int i = 0; i < ruinCount; i++) {
				double angle = (i * (Math.PI * 2.0 / ruinCount)) + r.nextDouble() * 0.55;
				int dist = (i == 0 && cfg.storylineEnabled()) ? (56 + r.nextInt(18)) : (mars ? (78 + r.nextInt(60)) : (110 + r.nextInt(55)));
				int rx = (int) Math.round(Math.cos(angle) * dist);
				int rz = (int) Math.round(Math.sin(angle) * dist);
				if (level.getChunkSource().getGenerator() instanceof AgeChunkGenerator ageGen && !ageGen.hasSolidGroundAt(rx, rz)) {
					continue;
				}
				if (layout.overlapsBuilding(rx, rz, 14)) {
					continue;
				}
				int ry = computeSafeGroundY(level, rx, rz);
				if (mars || ry > AgeChunkGenerator.SEA_LEVEL) {
					StructureNodeGraph.prepareSurroundPlot(
						level, rx, ry, rz, 6, 6, 3, 22, Direction.SOUTH, true, cfg, pal, layout, -2, "wild_ruin_" + i, r
					);
					if (i == 0 && cfg.storylineEnabled()) {
						MystSetPieceGenerator.buildDormantCalibrationShrine(level, new BlockPos(rx, ry, rz), pal, cfg, r);
					} else {
						switch (i % 5) {
							case 0 -> buildDniSplitMonolithRuin(level, new BlockPos(rx, ry, rz), pal, cfg, r);
							case 1 -> buildGahreesenBastionRuin(level, new BlockPos(rx, ry, rz), pal, cfg, r);
							case 2 -> {
								if (allowObservatoryDome && !mars) {
									buildObservatoryDomeRuin(level, new BlockPos(rx, ry, rz), pal, cfg, r);
								} else {
									buildWeatheredWatchtowerRuin(level, new BlockPos(rx, ry, rz), pal, cfg, r);
								}
							}
							case 3 -> buildSteppedMonolithRuin(level, new BlockPos(rx, ry, rz), pal, cfg, r);
							case 4 -> buildOvergrownArchRuin(level, new BlockPos(rx, ry, rz), pal, r);
						}
					}
					if (mars || ruined) {
						applyPostCivWeathering(level, rx, ry, rz, 12, 18, r);
					}
					refreshConnectedBlocks(level, rx - 10, ry - 2, rz - 10, rx + 10, ry + 20, rz + 10);
				}
			}
		}

		// 3b. Secret Far Island Shrines (330-445 blocks across the ocean horizon on Continent/Archipelago/Myst worlds!)
		if (!oreCavern && cfg.worldStyle() == WorldStyle.OVERWORLD) {
			MystSetPieceGenerator.buildSecretFarIslandShrines(level, cfg, pal, r);
		}

		// 4. Build Environment-Matched Major Discovery OR Compact Pocket Vault Lost Age Landmarks!
		MajorDiscoveryGenerator.buildDiscoveryOrLostLandmarks(level, state);
	}

	/**
	 * Carves a vaulted Red-Stone Martian Underground Cavern Dome (red sandstone, terracotta & red nether brick ribs)
	 * and a sheltered Airlock Descent Stairwell right from the weathered Mars Dais down into the safe cavern colony!
	 */
	private static void buildMarsCavernVaultAndAirlock(
		ServerLevel level, int cx, int cy, int cz, int daisY, AgePalette.BlockPalette pal
	) {
		BlockState redSand = Blocks.RED_SANDSTONE.defaultBlockState();
		BlockState smoothRed = Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState();
		BlockState cutRed = Blocks.CUT_RED_SANDSTONE.defaultBlockState();
		BlockState terra = Blocks.TERRACOTTA.defaultBlockState();
		BlockState redBrick = Blocks.RED_NETHER_BRICKS.defaultBlockState();
		BlockState stair = Blocks.RED_SANDSTONE_STAIRS.defaultBlockState();
		BlockState lantern = Blocks.LANTERN.defaultBlockState();

		for (int dx = -36; dx <= 36; dx++) {
			for (int dz = -36; dz <= 36; dz++) {
				double d = Math.hypot(dx, dz);
				if (d > 36.5) continue;
				double norm = d / 36.5;
				int domeH = (int) Math.round(5.0 + Math.sqrt(Math.max(0.0, 1.0 - norm * norm)) * 12.0);
				level.setBlock(new BlockPos(cx + dx, cy - 1, cz + dz), terra, 2);
				level.setBlock(new BlockPos(cx + dx, cy, cz + dz), ((dx + dz) & 3) == 0 ? cutRed : redSand, 2);
				for (int dy = 1; dy <= domeH; dy++) {
					level.setBlock(new BlockPos(cx + dx, cy + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
				boolean rib = (Math.abs(dx) <= 1 || Math.abs(dz) <= 1 || Math.abs(Math.abs(dx) - Math.abs(dz)) <= 1);
				level.setBlock(new BlockPos(cx + dx, cy + domeH + 1, cz + dz), rib ? redBrick : smoothRed, 2);
				level.setBlock(new BlockPos(cx + dx, cy + domeH + 2, cz + dz), terra, 2);
				if (rib && (Math.abs(dx) % 10 == 0 || Math.abs(dz) % 10 == 0) && domeH >= 10) {
					level.setBlock(new BlockPos(cx + dx, cy + domeH, cz + dz), Blocks.SEA_LANTERN.defaultBlockState(), 2);
				}
			}
		}

		// Sheltered Surface Airlock Bunker beside Mars Dais at (0, daisY, 15) descending to underground Martian Colony!
		int startZ = 15;
		int drop = Math.max(12, daisY - cy);
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				boolean wall = Math.abs(dx) == 3 || Math.abs(dz) == 2;
				for (int dy = 0; dy <= 4; dy++) {
					BlockPos p = new BlockPos(dx, daisY + dy, startZ + dz);
					if (dy == 4) {
						level.setBlock(p, redBrick, 2);
					} else if (wall) {
						if (dz == -2 && Math.abs(dx) <= 1 && dy >= 1 && dy <= 3) {
							level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
						} else {
							level.setBlock(p, smoothRed, 2);
						}
					} else if (dy >= 1) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		level.setBlock(new BlockPos(0, daisY + 3, startZ - 2), lantern, 2);

		for (int i = 0; i <= drop; i++) {
			int curY = daisY - i;
			int curZ = startZ + 1 + i;
			for (int ox = -2; ox <= 2; ox++) {
				boolean sideWall = Math.abs(ox) == 2;
				level.setBlock(new BlockPos(ox, curY - 1, curZ), smoothRed, 2);
				if (sideWall) {
					for (int h = 0; h <= 4; h++) {
						level.setBlock(new BlockPos(ox, curY + h, curZ), (h == 4 ? redBrick : cutRed), 2);
					}
				} else {
					level.setBlock(new BlockPos(ox, curY, curZ),
						(i == drop) ? smoothRed : stair.setValue(StairBlock.FACING, Direction.NORTH), 2);
					for (int h = 1; h <= 4; h++) {
						level.setBlock(new BlockPos(ox, curY + h, curZ), Blocks.AIR.defaultBlockState(), 2);
					}
					level.setBlock(new BlockPos(ox, curY + 5, curZ), redBrick, 2);
				}
			}
			if (i % 5 == 2) {
				level.setBlock(new BlockPos(-1, curY + 3, curZ), lantern, 2);
				level.setBlock(new BlockPos(1, curY + 3, curZ), lantern, 2);
			}
		}
	}

	/**
	 * Builds a cohesive, snap-grid aligned functioning village using the Parcel (Surround + Node Graph) system:
	 * - Central Shrine Square with cleared Surround, Well/Fountain, Bell & Offering Shrine + registered Hub Node
	 * - Ruler-straight Cardinal (N/S/E/W) Snap-Grid streets + perpendicular 90° cross-streets reserved in occupied BEFORE plots!
	 * - Post-building street seal pass guarantees zero erased roads and continuous smooth walkways!
	 */
	private static void buildOrganicVillage(
		ServerLevel level, int cx, int cy, int cz,
		AgeConfig cfg, AgePalette.BlockPalette pal, AgeConfig.TribeInfo tribe, VillageStyle style,
		StructureNodeGraph.WorldLayout layout
	) {
		Random rand = new Random(cfg.seed() ^ (tribe.tribeId() * 0x9E3779B9L + 0x517CC1B7L));
		boolean floating = (cfg.terrainRelief() == TerrainRelief.FLOATING_ISLES || cfg.worldStyle() == WorldStyle.END);
		AgeChunkGenerator ageGen = (level.getChunkSource().getGenerator() instanceof AgeChunkGenerator g) ? g : null;
		BlockState road = pal.buildStone().defaultBlockState();
		BlockState roadAlt = pal.buildPolished().defaultBlockState();
		BlockState light = pal.lanternBlock().defaultBlockState();
		BlockState banner = getFactionBanner(tribe.emblem());

		List<Box2D> occupied = new ArrayList<>();
		List<RoadNode> roadNodes = new ArrayList<>();

		// 1. Central Town Square (cleared radius ~9 + terraced rim; tapered stone pad on Floating Islands!)
		Direction towardDais = directionToward(cx, cz, 0, 0);
		if (style != VillageStyle.UNDERGROUND_CAVERN) {
			StructureNodeGraph.prepareSurroundPlot(
				level, cx, cy, cz, 7, 7, floating ? 2 : 3, 12, towardDais, true,
				cfg, pal, layout, tribe.tribeId(), "plaza_" + tribe.tribeId(), rand
			);
		}
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				if (dx * dx + dz * dz > 52) continue;
				for (int dy = 1; dy <= 12; dy++) level.setBlock(new BlockPos(cx + dx, cy + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				if (!floating) fillFoundationDown(level, cx + dx, cy, cz + dz, pal.primaryStoneState(), 14);
				else level.setBlock(new BlockPos(cx + dx, cy - 1, cz + dz), pal.primaryStoneState(), 2);
				boolean rim = dx * dx + dz * dz >= 40;
				level.setBlock(new BlockPos(cx + dx, cy, cz + dz), rim ? roadAlt : road, 2);
			}
		}
		occupied.add(new Box2D(cx - 10, cx + 10, cz - 10, cz + 10));

		// Register the Village Plaza Hub Node facing toward the Arrival Dais!
		StructureNodeGraph.ConnectionNode hubNode = new StructureNodeGraph.ConnectionNode(
			cx + towardDais.getStepX() * (floating ? 9 : 10), cy, cz + towardDais.getStepZ() * (floating ? 9 : 10),
			towardDais, StructureNodeGraph.NodeKind.PLAZA_HUB, tribe.tribeId()
		);
		if (layout != null) {
			layout.tribeHubNodes.put(tribe.tribeId(), hubNode);
			layout.registerNode(hubNode);
			layout.noteTribeElevation(tribe.tribeId(), cy);
		}

		// Offering Shrine right at (cx, cy + 1, cz) + Village Resource Stockpile Chest beside it for active worker deliveries!
		BlockPos shrinePos = new BlockPos(cx, cy + 1, cz);
		level.setBlock(shrinePos, ReltoBlocks.OFFERING_SHRINE.defaultBlockState(), 3);
		if (level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity be) {
			be.configureTribe(tribe.tribeId(), tribe.name());
		}
		com.relto.gameplay.VillagerJobEngine.placeVillageStockpileChest(level, new BlockPos(cx - 2, cy + 1, cz + 2), cfg, pal, rand);

		// Village Gathering Well OR URU Tiered Courtyard Fountain!
		if (style == VillageStyle.DNI_MONOLITHIC) {
			buildDniTieredFountain(level, cx + 4, cy, cz + 2, pal);
		} else {
			buildVillageWell(level, cx + 4, cy, cz + 2, pal);
		}
		level.setBlock(new BlockPos(cx - 3, cy + 1, cz - 2), pal.buildPillar().defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 3, cy + 2, cz - 2), Blocks.BELL.defaultBlockState(), 2);
		for (int[] bp : new int[][]{{-4, 3}, {3, -4}, {-4, -4}}) {
			level.setBlock(new BlockPos(cx + bp[0], cy + 1, cz + bp[1]), pal.buildPillar().defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx + bp[0], cy + 2, cz + bp[1]), pal.buildPillar().defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx + bp[0], cy + 3, cz + bp[1]), light, 2);
			if (style == VillageStyle.DNI_MONOLITHIC) {
				level.setBlock(new BlockPos(cx + bp[0], cy + 4, cz + bp[1]), Blocks.CUT_COPPER_SLAB.waxed().unaffected().defaultBlockState(), 2);
			} else {
				level.setBlock(new BlockPos(cx + bp[0], cy + 4, cz + bp[1]), banner, 2);
			}
		}

		// 2. Snap-Grid Cardinal Street Network: straight N/S/E/W main avenues with asymmetric lengths + 90° cross-streets!
		int mainLen = switch (cfg.developmentTier()) {
			case TRIBAL -> 32;
			case TOWN -> 42;
			case INDUSTRIAL_CITY -> 50;
		};
		if (style == VillageStyle.UNDERGROUND_CAVERN) mainLen = 22;
		if (floating) mainLen = 24; // Fits comfortably inside the 52-radius Central Sky-Island!

		Direction[] cardinalDirs = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
		if (layout != null) {
			for (int dx = -7; dx <= 7; dx++) {
				for (int dz = -7; dz <= 7; dz++) {
					if (dx * dx + dz * dz <= 52) layout.recordRoadElevation(cx + dx, cz + dz, cy);
				}
			}
		}
		List<RoadNode> branchStarts = new ArrayList<>();
		for (int s = 0; s < cardinalDirs.length; s++) {
			Direction dir = cardinalDirs[s];
			int jitter = floating ? (rand.nextInt(5) - 2) : (rand.nextInt(13) - 6);
			int len = Math.max(14, mainLen + jitter);
			carveSnapGridStreet(level, ageGen, cx, cy, cz, dir, 8, len, style, floating, pal, layout, rand, roadNodes, branchStarts);
			// Reserve entire street corridor in occupied BEFORE placing buildings so surrounds NEVER erase roads!
			int sx0 = cx + dir.getStepX() * 8;
			int sz0 = cz + dir.getStepZ() * 8;
			int sx1 = cx + dir.getStepX() * (8 + len);
			int sz1 = cz + dir.getStepZ() * (8 + len);
			occupied.add(new Box2D(Math.min(sx0, sx1) - 3, Math.max(sx0, sx1) + 3, Math.min(sz0, sz1) - 3, Math.max(sz0, sz1) + 3));
		}

		// Perpendicular 90-degree cross-streets branching cleanly off grid intersections!
		int maxBranches = floating ? 2 : (cfg.developmentTier() == DevelopmentTier.TRIBAL ? 2 : 4);
		int branchLen = floating ? 14 : (style == VillageStyle.UNDERGROUND_CAVERN ? 14 : 20);
		for (int b = 0; b < Math.min(branchStarts.size(), maxBranches); b++) {
			RoadNode start = branchStarts.get(b);
			Direction crossDir = ((b + rand.nextInt(2)) % 2 == 0) ? start.dir.getClockWise() : start.dir.getCounterClockWise();
			carveSnapGridStreet(level, ageGen, start.x, start.y, start.z, crossDir, 2, branchLen, style, floating, pal, layout, rand, roadNodes, null);
			int bx0 = start.x + crossDir.getStepX() * 2;
			int bz0 = start.z + crossDir.getStepZ() * 2;
			int bx1 = start.x + crossDir.getStepX() * (2 + branchLen);
			int bz1 = start.z + crossDir.getStepZ() * (2 + branchLen);
			occupied.add(new Box2D(Math.min(bx0, bx1) - 3, Math.max(bx0, bx1) + 3, Math.min(bz0, bz1) - 3, Math.max(bz0, bz1) + 3));
		}

		// 3. Mandatory Functioning Village Paradigm Roster (compact & well-proportioned on Floating Islands!)
		List<BuildingRole> roster = buildMandatoryRoster(cfg.developmentTier(), cfg.indigenousType(), floating, rand);

		// 4. Snap EVERY mandatory building onto exact cardinal street grid offsets so front walkways meet streets at 90°!
		int nodeCursor = 0;
		for (BuildingRole role : roster) {
			boolean placed = false;
			int[] dims = getRoleDimensions(role);
			int halfW = dims[0];
			int halfD = dims[1];
			int surroundRad = floating ? Math.min(2, getSurroundRadius(role)) : getSurroundRadius(role);
			int roofClearH = getRoofClearHeight(role);
			boolean doubleDoor = (role == BuildingRole.TOWN_HALL || role == BuildingRole.LIBRARY);

			int attempts = Math.min(roadNodes.size(), 120);
			for (int a = 0; a < attempts; a++) {
				RoadNode node = roadNodes.get((nodeCursor + a * 3) % roadNodes.size());
				int side = ((a + rand.nextInt(2)) % 2 == 0) ? 1 : -1;
				Direction perp = (side == 1) ? node.dir.getClockWise() : node.dir.getCounterClockWise();
				Direction doorFacing = perp.getOpposite();

				int setback = ((doorFacing.getAxis() == Direction.Axis.X) ? halfW : halfD) + surroundRad + 4;
				int bx = node.x + perp.getStepX() * setback;
				int bz = node.z + perp.getStepZ() * setback;

				Box2D candidate = new Box2D(bx - halfW - surroundRad, bx + halfW + surroundRad, bz - halfD - surroundRad, bz + halfD + surroundRad);
				if (overlapsAny(candidate, occupied, 1)) continue;
				if (Math.hypot(bx, bz) < 26.0) continue;
				if (floating && !isPlotInsideFloatingIsland(ageGen, bx, bz, halfW + surroundRad + 1, halfD + surroundRad + 1)) continue;

				// Step A: Prepare cleared, terraced, natural Surround Plot + Front-Door Perimeter Node!
				StructureNodeGraph.ConnectionNode doorNode = (style == VillageStyle.UNDERGROUND_CAVERN)
					? new StructureNodeGraph.ConnectionNode(bx + doorFacing.getStepX() * (halfD + 2), node.y, bz + doorFacing.getStepZ() * (halfD + 2), doorFacing, StructureNodeGraph.NodeKind.BUILDING_DOOR, tribe.tribeId())
					: StructureNodeGraph.prepareSurroundPlot(level, bx, node.y, bz, halfW, halfD, surroundRad, roofClearH, doorFacing, doubleDoor, cfg, pal, layout, tribe.tribeId(), role.name(), rand);

				// Step B: Place the building cleanly inside the prepared Surround!
				placeVillageStructure(level, bx, node.y, bz, doorFacing, role, style, cfg, pal, banner, floating, rand);

				// Step C: Connect Building Perimeter Node directly to the Snap-Grid Street Node!
				StructureNodeGraph.ConnectionNode streetNode = new StructureNodeGraph.ConnectionNode(node.x, node.y, node.z, perp, StructureNodeGraph.NodeKind.PLAZA_HUB, tribe.tribeId());
				if (ageGen != null && style != VillageStyle.UNDERGROUND_CAVERN) {
					StructureNodeGraph.connectSurfaceNodes(level, ageGen, doorNode, streetNode, pal, cfg, layout, cfg.isRuinedCivilization(), rand);
				} else {
					carveConnectorPath(level, doorNode.x(), node.y, doorNode.z(), node.x, node.z, pal);
				}

				occupied.add(candidate);
				nodeCursor = (nodeCursor + 7 + rand.nextInt(5)) % Math.max(1, roadNodes.size());
				placed = true;
				break;
			}
			// Fallback Snap-Grid cardinal offset placement (guarantees clean 90°+90° two-turn spur!)
			if (!placed && !roadNodes.isEmpty()) {
				RoadNode anchor = roadNodes.get(rand.nextInt(roadNodes.size()));
				for (int dist = 16; dist <= (floating ? 24 : 34); dist += 6) {
					Direction offsetDir = cardinalDirs[rand.nextInt(4)];
					Direction sideShift = offsetDir.getClockWise();
					int bx = anchor.x + offsetDir.getStepX() * dist + sideShift.getStepX() * (rand.nextBoolean() ? 6 : -6);
					int bz = anchor.z + offsetDir.getStepZ() * dist + sideShift.getStepZ() * (rand.nextBoolean() ? 6 : -6);
					Box2D candidate = new Box2D(bx - halfW - surroundRad, bx + halfW + surroundRad, bz - halfD - surroundRad, bz + halfD + surroundRad);
					if (overlapsAny(candidate, occupied, 1) || Math.hypot(bx, bz) < 26.0) continue;
					if (floating && !isPlotInsideFloatingIsland(ageGen, bx, bz, halfW + surroundRad + 1, halfD + surroundRad + 1)) continue;
					Direction facing = offsetDir.getOpposite();
					StructureNodeGraph.ConnectionNode doorNode = (style == VillageStyle.UNDERGROUND_CAVERN)
						? new StructureNodeGraph.ConnectionNode(bx + facing.getStepX() * (halfD + 2), anchor.y, bz + facing.getStepZ() * (halfD + 2), facing, StructureNodeGraph.NodeKind.BUILDING_DOOR, tribe.tribeId())
						: StructureNodeGraph.prepareSurroundPlot(level, bx, anchor.y, bz, halfW, halfD, surroundRad, roofClearH, facing, doubleDoor, cfg, pal, layout, tribe.tribeId(), role.name(), rand);
					placeVillageStructure(level, bx, anchor.y, bz, facing, role, style, cfg, pal, banner, floating, rand);
					StructureNodeGraph.ConnectionNode anchorNode = new StructureNodeGraph.ConnectionNode(anchor.x, anchor.y, anchor.z, offsetDir, StructureNodeGraph.NodeKind.PLAZA_HUB, tribe.tribeId());
					if (ageGen != null && style != VillageStyle.UNDERGROUND_CAVERN) {
						StructureNodeGraph.connectSurfaceNodes(level, ageGen, doorNode, anchorNode, pal, cfg, layout, cfg.isRuinedCivilization(), rand);
					} else {
						carveConnectorPath(level, doorNode.x(), anchor.y, doorNode.z(), anchor.x, anchor.z, pal);
					}
					occupied.add(candidate);
					break;
				}
			}
		}

		// 4b. Post-Building Street Seal Pass: guarantee EVERY carved street tile stays paved and clear of stray grass!
		for (RoadNode rn : roadNodes) {
			Direction side = rn.dir.getClockWise();
			for (int w = -1; w <= 1; w++) {
				int px = rn.x + side.getStepX() * w;
				int pz = rn.z + side.getStepZ() * w;
				BlockPos floorPos = new BlockPos(px, rn.y, pz);
				BlockState cur = level.getBlockState(floorPos);
				if (cur.is(Blocks.GRASS_BLOCK) || cur.is(Blocks.DIRT) || cur.is(Blocks.SAND) || cur.is(Blocks.MOSS_BLOCK) || cur.isAir()) {
					level.setBlock(floorPos, w == 0 ? roadAlt : road, 2);
				}
				for (int dy = 1; dy <= 3; dy++) {
					BlockPos above = floorPos.above(dy);
					if (level.getBlockState(above).is(Blocks.SHORT_GRASS) || level.getBlockState(above).is(Blocks.TALL_GRASS)) {
						level.setBlock(above, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
	}

	private static boolean isPlotInsideFloatingIsland(AgeChunkGenerator ageGen, int cx, int cz, int halfW, int halfD) {
		if (ageGen == null) return true;
		return ageGen.hasSolidGroundAt(cx, cz)
			&& ageGen.hasSolidGroundAt(cx - halfW, cz - halfD)
			&& ageGen.hasSolidGroundAt(cx + halfW, cz - halfD)
			&& ageGen.hasSolidGroundAt(cx - halfW, cz + halfD)
			&& ageGen.hasSolidGroundAt(cx + halfW, cz + halfD);
	}

	private static int getSurroundRadius(BuildingRole role) {
		return switch (role) {
			case TOWN_HALL, LIBRARY, BLACKSMITH, FOUNDRY, TWO_STORY_HOUSE, SPIRE_TOWER -> 3;
			default -> 2;
		};
	}

	private static int getRoofClearHeight(BuildingRole role) {
		return switch (role) {
			case SPIRE_TOWER -> 15;
			case TWO_STORY_HOUSE, LIBRARY -> 12;
			case TOWN_HALL, FOUNDRY -> 10;
			default -> 8;
		};
	}

	private static List<BuildingRole> buildMandatoryRoster(DevelopmentTier tier, IndigenousType people, boolean floating, Random r) {
		List<BuildingRole> list = new ArrayList<>();
		// Core functioning village paradigm — mandatory civic, agricultural, craft, and residential buildings!
		list.add(BuildingRole.TOWN_HALL);
		list.add(BuildingRole.BLACKSMITH);
		list.add(BuildingRole.FARM_PLOT);
		list.add(BuildingRole.MARKET_STALLS);
		if (!floating) {
			list.add(BuildingRole.FARM_PLOT);
			list.add(BuildingRole.ANIMAL_PEN);
		}

		if (tier != DevelopmentTier.TRIBAL) {
			list.add(BuildingRole.LIBRARY);
			list.add(BuildingRole.SPIRE_TOWER);
			if (!floating) {
				list.add(BuildingRole.WORKSHOP_LOOM);
				list.add(BuildingRole.FARM_PLOT);
			}
		}
		if (tier == DevelopmentTier.INDUSTRIAL_CITY) {
			list.add(BuildingRole.FOUNDRY);
			if (!floating) list.add(BuildingRole.FOUNDRY);
		}

		// Varied residential homes (sized cleanly to fit Floating Islands without crowding the sky-cliffs!)
		int homes = floating ? 3 : switch (tier) {
			case TRIBAL -> 4 + r.nextInt(2);          // Total ~10 structures
			case TOWN -> 6 + r.nextInt(3);            // Total ~15 structures
			case INDUSTRIAL_CITY -> 8 + r.nextInt(3); // Total ~19 structures
		};
		for (int i = 0; i < homes; i++) {
			int pick = r.nextInt(3);
			if (pick == 0) list.add(BuildingRole.SMALL_COTTAGE);
			else if (pick == 1) list.add(BuildingRole.MEDIUM_HOUSE);
			else list.add((tier == DevelopmentTier.TRIBAL || floating) ? BuildingRole.MEDIUM_HOUSE : BuildingRole.TWO_STORY_HOUSE);
		}
		return list;
	}

	private static int[] getRoleDimensions(BuildingRole role) {
		return switch (role) {
			case TOWN_HALL -> new int[]{4, 4};
			case BLACKSMITH -> new int[]{4, 3};
			case LIBRARY, FOUNDRY, TWO_STORY_HOUSE -> new int[]{3, 3};
			case FARM_PLOT, ANIMAL_PEN -> new int[]{4, 3};
			case MARKET_STALLS -> new int[]{4, 2};
			case SPIRE_TOWER -> new int[]{2, 2};
			case MEDIUM_HOUSE, WORKSHOP_LOOM -> new int[]{3, 3};
			case SMALL_COTTAGE -> new int[]{2, 2};
		};
	}

	/**
	 * Carves a pure ruler-straight Cardinal (N/S/E/W) Snap-Grid street with 3-block paved width,
	 * crisp directional stairs on elevation steps, flat 5x5 cross-street intersection landings,
	 * roadside lanterns, and Floating Island cliff edge guards!
	 */
	private static void carveSnapGridStreet(
		ServerLevel level, AgeChunkGenerator ageGen,
		int startX, int startY, int startZ, Direction moveDir,
		int skipStart, int length, VillageStyle style, boolean floating, AgePalette.BlockPalette pal,
		StructureNodeGraph.WorldLayout layout, Random rand, List<RoadNode> outNodes, List<RoadNode> branchCandidates
	) {
		BlockState road = pal.buildStone().defaultBlockState();
		BlockState roadTrim = pal.buildPolished().defaultBlockState();
		BlockState curb = pal.buildSlab().defaultBlockState();
		BlockState stair = pal.buildStair().defaultBlockState();
		BlockState wall = pal.buildWall().defaultBlockState();
		BlockState light = pal.lanternBlock().defaultBlockState();
		Direction perp = moveDir.getClockWise();
		int curY = startY;
		int branchStep = (branchCandidates != null) ? Math.max(10, length / 2) : -999;

		for (int step = 0; step < length; step++) {
			int dist = skipStart + step;
			int x = startX + moveDir.getStepX() * dist;
			int z = startZ + moveDir.getStepZ() * dist;

			// On Floating Islands, stop cleanly before stepping off the sky-island cliff rim!
			if (floating && ageGen != null && !ageGen.hasSolidGroundAt(x + moveDir.getStepX() * 5, z + moveDir.getStepZ() * 5)) {
				break;
			}

			int nextY = curY;
			// Keep ±3 blocks around every 5x5 cross-street junction dead-flat so cross-streets never collide with stairs!
			boolean nearJunction = Math.abs(step - branchStep) <= 3;
			if (style != VillageStyle.UNDERGROUND_CAVERN && !floating && !nearJunction && step > 0 && step % 5 == 0) {
				int ground = computeSafeGroundY(level, x, z);
				if (ground > curY + 1) nextY = curY + 1;
				else if (ground < curY - 1 && curY > AgeChunkGenerator.SEA_LEVEL + 2) nextY = curY - 1;
			}

			// 3-block wide ruler-straight paved avenue + crisp directional stairs on ±1 steps!
			int clearBase = Math.max(curY, nextY);
			for (int w = -1; w <= 1; w++) {
				int rx = x + perp.getStepX() * w;
				int rz = z + perp.getStepZ() * w;
				for (int dy = 1; dy <= 6; dy++) {
					level.setBlock(new BlockPos(rx, clearBase + dy, rz), Blocks.AIR.defaultBlockState(), 2);
				}
				if (!floating) fillFoundationDown(level, rx, nextY, rz, pal.primaryStoneState(), 14);
				else level.setBlock(new BlockPos(rx, nextY - 1, rz), pal.primaryStoneState(), 2);

				if (nextY > curY) {
					level.setBlock(new BlockPos(rx, nextY - 1, rz), road, 2);
					level.setBlock(new BlockPos(rx, nextY, rz), stair.setValue(StairBlock.FACING, moveDir), 2);
				} else if (nextY < curY) {
					level.setBlock(new BlockPos(rx, curY, rz), stair.setValue(StairBlock.FACING, moveDir.getOpposite()), 2);
					level.setBlock(new BlockPos(rx, nextY, rz), road, 2);
				} else {
					BlockState pave = (w == 0) ? roadTrim : road;
					if (style == VillageStyle.CLASSIC_VILLAGE || style == VillageStyle.PRIMITIVE_SHANTY) {
						int roll = rand.nextInt(10);
						if (roll < 4) pave = Blocks.DIRT_PATH.defaultBlockState();
						else if (roll < 7) pave = Blocks.COBBLESTONE.defaultBlockState();
						else if (roll == 7) pave = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
						else if (roll == 8) pave = Blocks.GRAVEL.defaultBlockState();
					} else if (rand.nextInt(7) == 0) {
						pave = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
					}
					level.setBlock(new BlockPos(rx, nextY, rz), pave, 2);
				}
				if (layout != null) layout.recordRoadElevation(rx, rz, nextY);
			}

			// Crisp 5x5 intersection landing pad at cross-street junction milestones
			boolean isBranchPoint = (branchCandidates != null && step == branchStep);
			if (isBranchPoint) {
				for (int ox = -2; ox <= 2; ox++) {
					for (int oz = -2; oz <= 2; oz++) {
						int lx = x + ox, lz = z + oz;
						if (!floating) fillFoundationDown(level, lx, nextY, lz, pal.primaryStoneState(), 12);
						else level.setBlock(new BlockPos(lx, nextY - 1, lz), pal.primaryStoneState(), 2);
						level.setBlock(new BlockPos(lx, nextY, lz), (Math.abs(ox) == 2 || Math.abs(oz) == 2) ? road : roadTrim, 2);
						for (int dy = 1; dy <= 6; dy++) level.setBlock(new BlockPos(lx, nextY + dy, lz), Blocks.AIR.defaultBlockState(), 2);
						if (layout != null) layout.recordRoadElevation(lx, lz, nextY);
					}
				}
			} else if (step % 9 == 4) {
				int lx = x + perp.getStepX() * 2;
				int lz = z + perp.getStepZ() * 2;
				if (!floating) fillFoundationDown(level, lx, nextY, lz, pal.primaryStoneState(), 10);
				else level.setBlock(new BlockPos(lx, nextY - 1, lz), pal.primaryStoneState(), 2);
				level.setBlock(new BlockPos(lx, nextY, lz), roadTrim, 2);
				level.setBlock(new BlockPos(lx, nextY + 1, lz), wall, 2);
				level.setBlock(new BlockPos(lx, nextY + 2, lz), wall, 2);
				level.setBlock(new BlockPos(lx, nextY + 3, lz), light, 2);
			} else if (!floating && step % 3 == 0 && nextY != curY) {
				for (int s : new int[]{-2, 2}) {
					int bx = x + perp.getStepX() * s;
					int bz = z + perp.getStepZ() * s;
					fillFoundationDown(level, bx, nextY, bz, pal.primaryStoneState(), 10);
					level.setBlock(new BlockPos(bx, nextY + 1, bz), curb, 2);
				}
			}

			curY = nextY;
			RoadNode rn = new RoadNode(x, curY, z, moveDir);
			if (step >= 3 && step % 4 == 0) outNodes.add(rn);
			if (isBranchPoint) branchCandidates.add(rn);
		}
	}

	private static void carveConnectorPath(ServerLevel level, int x1, int y, int z1, int x2, int z2, AgePalette.BlockPalette pal) {
		// Pure Cardinal L-bend connector for underground cavern villages (zero diagonal gaps!)
		BlockState road = pal.buildStone().defaultBlockState();
		int x = x1, z = z1;
		int stepX = Integer.compare(x2, x1);
		while (x != x2) {
			paveConnectorCell(level, x, y, z, road, pal);
			x += stepX;
		}
		int stepZ = Integer.compare(z2, z1);
		while (z != z2) {
			paveConnectorCell(level, x, y, z, road, pal);
			z += stepZ;
		}
		paveConnectorCell(level, x2, y, z2, road, pal);
	}

	private static void paveConnectorCell(ServerLevel level, int px, int y, int pz, BlockState road, AgePalette.BlockPalette pal) {
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				fillFoundationDown(level, px + ox, y, pz + oz, pal.primaryStoneState(), 12);
				level.setBlock(new BlockPos(px + ox, y, pz + oz), road, 2);
				level.setBlock(new BlockPos(px + ox, y + 1, pz + oz), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(px + ox, y + 2, pz + oz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
	}

	private static void buildVillageWell(ServerLevel level, int cx, int y0, int cz, AgePalette.BlockPalette pal) {
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState wall = pal.buildWall().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState slab = pal.buildSlab().defaultBlockState();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				boolean center = (dx == 0 && dz == 0);
				if (center) {
					// Shallow 1-block water basin with solid floor underneath so no villager can ever get trapped!
					level.setBlock(new BlockPos(cx, y0 - 1, cz), stone, 2);
					level.setBlock(new BlockPos(cx, y0, cz), Blocks.WATER.defaultBlockState(), 2);
				} else {
					level.setBlock(new BlockPos(cx + dx, y0 - 1, cz + dz), stone, 2);
					level.setBlock(new BlockPos(cx + dx, y0, cz + dz), stone, 2);
					level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz), stone, 2);
					if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
						level.setBlock(new BlockPos(cx + dx, y0 + 2, cz + dz), fence, 2);
						level.setBlock(new BlockPos(cx + dx, y0 + 3, cz + dz), fence, 2);
					} else {
						// Raised stone parapet prevents villagers from hopping into the well while keeping water visible!
						level.setBlock(new BlockPos(cx + dx, y0 + 2, cz + dz), wall, 2);
					}
				}
				level.setBlock(new BlockPos(cx + dx, y0 + 4, cz + dz), slab, 2);
			}
		}
	}

	private static void buildDniTieredFountain(ServerLevel level, int cx, int y0, int cz, AgePalette.BlockPalette pal) {
		// URU Eder Gira tiered water fountain — villager-safe parapet + shallow basin with cardinal exit stairs!
		BlockState stone = pal.buildPolished().defaultBlockState();
		BlockState wall = pal.buildWall().defaultBlockState();
		BlockState stair = pal.buildStair().defaultBlockState();
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
				boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
				level.setBlock(new BlockPos(cx + dx, y0 - 1, cz + dz), stone, 2);
				if (edge) {
					level.setBlock(new BlockPos(cx + dx, y0, cz + dz), stone, 2);
					// Raised 1.5-block wall rim stops villagers from wandering into the fountain basin!
					level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz), wall, 2);
				} else {
					// Flush waterlogged top-slab inside the basin rim keeps sparkling water visible while 100% walkable!
					level.setBlock(new BlockPos(cx + dx, y0, cz + dz),
						pal.buildSlab().defaultBlockState()
							.setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.BOTTOM)
							.setValue(net.minecraft.world.level.block.SlabBlock.WATERLOGGED, true), 2);
				}
			}
		}
		for (int dy = 1; dy <= 4; dy++) {
			level.setBlock(new BlockPos(cx, y0 + dy, cz), dy == 4 ? Blocks.COPPER_BLOCK.waxed().unaffected().defaultBlockState() : wall, 2);
		}
		level.setBlock(new BlockPos(cx, y0 + 5, cz), Blocks.LANTERN.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx, y0 - 1, cz), Blocks.SEA_LANTERN.defaultBlockState(), 2);
		// Put a tidy low step on the outer rim corners just in case
		level.setBlock(new BlockPos(cx, y0 + 1, cz - 2), stair.setValue(StairBlock.FACING, Direction.SOUTH), 2);
	}

	private static void placeVillageStructure(
		ServerLevel level, int cx, int y0, int cz, Direction doorFacing,
		BuildingRole role, VillageStyle style, AgeConfig cfg, AgePalette.BlockPalette pal,
		BlockState banner, boolean floating, Random rand
	) {
		boolean villagers = (cfg.indigenousType() == IndigenousType.VILLAGERS);
		boolean groundFound = !floating;
		switch (role) {
			case FARM_PLOT -> buildFarmPlot(level, cx, y0, cz, pal, cfg, villagers, groundFound, rand);
			case ANIMAL_PEN -> buildAnimalPen(level, cx, y0, cz, doorFacing, pal, !cfg.isRuinedCivilization(), groundFound);
			case MARKET_STALLS -> buildMarketStalls(level, cx, y0, cz, pal, banner, villagers, groundFound);
			case BLACKSMITH -> buildBlacksmithForge(level, cx, y0, cz, doorFacing, pal, cfg, banner, groundFound, rand);
			case SPIRE_TOWER -> buildVillageSpire(level, cx, y0, cz, doorFacing, pal, style, cfg, banner, villagers, groundFound, rand);
			case TOWN_HALL -> buildEnclosedBuilding(level, cx, y0, cz, 4, 4, 5, false, true, doorFacing, pal, style,
				role, villagers ? Blocks.CARTOGRAPHY_TABLE : Blocks.CRAFTING_TABLE, banner, true, false, groundFound);
			case LIBRARY -> buildEnclosedBuilding(level, cx, y0, cz, 3, 3, 7, true, true, doorFacing, pal, style,
				role, villagers ? Blocks.LECTERN : Blocks.BOOKSHELF, banner, true, false, groundFound);
			case FOUNDRY -> buildEnclosedBuilding(level, cx, y0, cz, 3, 3, 5, false, false, doorFacing, pal,
				style == VillageStyle.DNI_MONOLITHIC ? VillageStyle.DNI_MONOLITHIC : VillageStyle.MEDIEVAL_STONE,
				role, Blocks.BLAST_FURNACE, banner, false, true, groundFound);
			case WORKSHOP_LOOM -> buildEnclosedBuilding(level, cx, y0, cz, 3, 3, 4, false, false, doorFacing, pal, style,
				role, villagers ? Blocks.LOOM : Blocks.BARREL, banner, false, false, groundFound);
			case TWO_STORY_HOUSE -> buildEnclosedBuilding(level, cx, y0, cz, 3, 3, 8, true, false, doorFacing, pal, style,
				role, villagers ? Blocks.FLETCHING_TABLE : Blocks.BARREL, banner, false, false, groundFound);
			case MEDIUM_HOUSE -> buildEnclosedBuilding(level, cx, y0, cz, 3, 3, 4, false, false, doorFacing, pal, style,
				role, Blocks.BARREL, banner, false, false, groundFound);
			case SMALL_COTTAGE -> buildEnclosedBuilding(level, cx, y0, cz, 2, 2, 4, false, false, doorFacing, pal, style,
				role, Blocks.CRAFTING_TABLE, banner, false, false, groundFound);
		}
	}

	/**
	 * Builds a handcrafted, lived-in village building with:
	 * - Realistic 3-block ceilings (4-block vaulted hall for Town Hall / Foundry)
	 * - Mirrored double doors (LEFT + RIGHT hinges!) on civic halls; single hinged door on homes
	 * - Dedicated role-specific interiors (Council Table, Library Reading Desks + 2nd-floor Loft,
	 *   Family Dining Table + Stair Chairs, Cozy Kitchen Hearth, Upstairs 2-Bed Bedroom, Window Flower Boxes!)
	 * - Exterior side stone chimney (never blocking the middle of the room!)
	 * - URU D'ni Monolithic sloped stone walls + glowing vertical slit windows + copper trim when DNI_MONOLITHIC!
	 */
	private static void buildEnclosedBuilding(
		ServerLevel level, int cx, int y0, int cz,
		int halfW, int halfD, int wallH, boolean twoStory, boolean doubleDoor, Direction doorFacing,
		AgePalette.BlockPalette pal, VillageStyle style, BuildingRole role,
		Block workstation, BlockState banner, boolean addBookshelves, boolean addChimney, boolean groundFoundation
	) {
		boolean dniStyle = (style == VillageStyle.DNI_MONOLITHIC);
		boolean stoneStyle = dniStyle || (style == VillageStyle.MEDIEVAL_STONE || style == VillageStyle.MOUNTAIN_CUT || style == VillageStyle.UNDERGROUND_CAVERN);
		BlockState wallMat = stoneStyle ? pal.buildStone().defaultBlockState() : pal.plankBlock().defaultBlockState();
		BlockState lowerWall = pal.buildStone().defaultBlockState();
		BlockState cornerMat = (style == VillageStyle.CLASSIC_VILLAGE || style == VillageStyle.PRIMITIVE_SHANTY)
			? pal.logBlock().defaultBlockState()
			: pal.buildPillar().defaultBlockState();
		BlockState floorMat = dniStyle ? pal.buildPolished().defaultBlockState() : pal.plankBlock().defaultBlockState();
		BlockState roofStair = stoneStyle ? pal.buildStair().defaultBlockState() : pal.woodStairBlock().defaultBlockState();
		BlockState roofSlab = dniStyle ? Blocks.CUT_COPPER_SLAB.waxed().unaffected().defaultBlockState() : pal.buildSlab().defaultBlockState();
		int secondFloorY = (role == BuildingRole.LIBRARY) ? 4 : 4;

		for (int dx = -halfW; dx <= halfW; dx++) {
			for (int dz = -halfD; dz <= halfD; dz++) {
				if (groundFoundation) {
					fillFoundationDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 14);
				}
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), floorMat, 2);

				boolean edgeX = Math.abs(dx) == halfW;
				boolean edgeZ = Math.abs(dz) == halfD;
				boolean corner = edgeX && edgeZ;

				for (int dy = 1; dy <= wallH + 5; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy > wallH) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
						continue;
					}
					if (dy == wallH) {
						level.setBlock(p, pal.buildPolished().defaultBlockState(), 2);
					} else if (twoStory && dy == secondFloorY && !edgeX && !edgeZ) {
						// Library has an open-railed reading loft balcony on one half; homes get a full 2nd floor!
						if (role == BuildingRole.LIBRARY && dx > 0) {
							level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
						} else {
							level.setBlock(p, pal.plankBlock().defaultBlockState(), 2);
						}
					} else if (corner) {
						level.setBlock(p, cornerMat, 2);
					} else if (edgeX || edgeZ) {
						boolean window;
						if (dniStyle) {
							// URU tall narrow glowing vertical slit windows (Photos 3 & 4!)
							window = (dy >= 2 && dy <= wallH - 2) && (dx == 0 || dz == 0);
						} else {
							window = (dy == 2 || (twoStory && dy == secondFloorY + 2)) && (dx == 0 || dz == 0);
						}
						level.setBlock(p, window ? pal.glassBlock().defaultBlockState() : (dy == 1 ? lowerWall : wallMat), 2);
					} else {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}

		// Architectural Roof matching VillageStyle!
		if (dniStyle) {
			// URU Gahreesen / Ae'gura stepped brutalist monolith crown with copper trim & glowing skylight!
			for (int dx = -halfW; dx <= halfW; dx++) {
				for (int dz = -halfD; dz <= halfD; dz++) {
					boolean rim = Math.abs(dx) == halfW || Math.abs(dz) == halfD;
					if (rim) {
						level.setBlock(new BlockPos(cx + dx, y0 + wallH + 1, cz + dz), pal.buildPolished().defaultBlockState(), 2);
						if ((dx == 0 || dz == 0)) {
							level.setBlock(new BlockPos(cx + dx, y0 + wallH + 2, cz + dz), Blocks.CUT_COPPER_SLAB.waxed().unaffected().defaultBlockState(), 2);
						}
					} else if (Math.abs(dx) <= halfW - 1 && Math.abs(dz) <= halfD - 1) {
						level.setBlock(new BlockPos(cx + dx, y0 + wallH + 1, cz + dz),
							(Math.abs(dx) <= 1 && Math.abs(dz) <= 1) ? pal.glassBlock().defaultBlockState() : pal.buildStone().defaultBlockState(), 2);
					}
				}
			}
		} else if (style == VillageStyle.MEDIEVAL_STONE || style == VillageStyle.MOUNTAIN_CUT) {
			for (int dx = -halfW; dx <= halfW; dx++) {
				for (int dz = -halfD; dz <= halfD; dz++) {
					if ((Math.abs(dx) == halfW || Math.abs(dz) == halfD) && ((dx + dz) & 1) == 0) {
						level.setBlock(new BlockPos(cx + dx, y0 + wallH + 1, cz + dz), pal.buildStone().defaultBlockState(), 2);
					}
				}
			}
		} else {
			// Real pitched gabled roof with overhanging eaves!
			int pitchSteps = halfW + 1;
			for (int step = 0; step <= pitchSteps; step++) {
				int ry = y0 + wallH + step;
				int span = halfW + 1 - step;
				for (int dz = -halfD - 1; dz <= halfD + 1; dz++) {
					if (span == 0) {
						level.setBlock(new BlockPos(cx, ry, cz + dz), roofSlab, 2);
					} else {
						level.setBlock(new BlockPos(cx - span, ry, cz + dz), roofStair.setValue(StairBlock.FACING, Direction.EAST), 2);
						level.setBlock(new BlockPos(cx + span, ry, cz + dz), roofStair.setValue(StairBlock.FACING, Direction.WEST), 2);
						if (Math.abs(dz) == halfD) {
							for (int gx = -span + 1; gx <= span - 1; gx++) {
								level.setBlock(new BlockPos(cx + gx, ry, cz + dz), wallMat, 2);
							}
						}
					}
				}
			}
		}

		// Real Hinged Door (or Properly Mirrored Double Door on Civic Halls!) + Welcoming Stoop
		int doorDist = (doorFacing.getAxis() == Direction.Axis.X) ? halfW : halfD;
		int doorX = cx + doorFacing.getStepX() * doorDist;
		int doorZ = cz + doorFacing.getStepZ() * doorDist;
		Direction inward = doorFacing.getOpposite();
		Direction sideDir = doorFacing.getClockWise();

		if (doubleDoor && halfW >= 3 && halfD >= 3) {
			BlockPos leftDoorPos = new BlockPos(doorX, y0 + 1, doorZ);
			placeDoubleDoor(level, leftDoorPos, inward, pal.doorBlock());
			// Clear entry stoop outside BOTH doors!
			for (int k = 0; k <= 1; k++) {
				BlockPos out = leftDoorPos.relative(inward.getClockWise(), k).relative(doorFacing).below();
				if (groundFoundation) fillFoundationDown(level, out.getX(), y0, out.getZ(), pal.primaryStoneState(), 10);
				level.setBlock(out, pal.buildStone().defaultBlockState(), 2);
				level.setBlock(out.above(), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(out.above(2), Blocks.AIR.defaultBlockState(), 2);
			}
		} else {
			placeDoor(level, new BlockPos(doorX, y0 + 1, doorZ), inward, pal.doorBlock());
		}

		BlockPos outside = new BlockPos(doorX + doorFacing.getStepX(), y0, doorZ + doorFacing.getStepZ());
		if (groundFoundation) fillFoundationDown(level, outside.getX(), y0, outside.getZ(), pal.primaryStoneState(), 10);
		level.setBlock(outside, pal.buildStone().defaultBlockState(), 2);
		level.setBlock(outside.above(), Blocks.AIR.defaultBlockState(), 2);
		level.setBlock(outside.above(2), Blocks.AIR.defaultBlockState(), 2);

		// Welcoming porch lantern & banner flanking the entrance
		BlockPos bannerPos = outside.relative(sideDir, doubleDoor ? 2 : 1).above();
		if (level.getBlockState(bannerPos).isAir()) {
			if (groundFoundation) fillFoundationDown(level, bannerPos.getX(), y0, bannerPos.getZ(), pal.primaryStoneState(), 10);
			level.setBlock(new BlockPos(bannerPos.getX(), y0, bannerPos.getZ()), pal.buildStone().defaultBlockState(), 2);
			level.setBlock(bannerPos, banner, 2);
		}
		BlockPos porchLampPost = outside.relative(sideDir.getOpposite()).above();
		if (level.getBlockState(porchLampPost).isAir()) {
			if (groundFoundation) fillFoundationDown(level, porchLampPost.getX(), y0, porchLampPost.getZ(), pal.primaryStoneState(), 10);
			level.setBlock(new BlockPos(porchLampPost.getX(), y0, porchLampPost.getZ()), pal.buildStone().defaultBlockState(), 2);
			level.setBlock(porchLampPost, pal.fenceBlock().defaultBlockState(), 2);
			level.setBlock(porchLampPost.above(), pal.lanternBlock().defaultBlockState(), 2);
		}

		// Cozy exterior window planter boxes on homes (flower pots on ledges!)
		if (!dniStyle && (role == BuildingRole.SMALL_COTTAGE || role == BuildingRole.MEDIUM_HOUSE || role == BuildingRole.TWO_STORY_HOUSE)) {
			BlockPos winSide = new BlockPos(cx + sideDir.getStepX() * (halfW + 1), y0 + 1, cz + sideDir.getStepZ() * (halfD + 1));
			if (level.getBlockState(winSide).isAir()) {
				level.setBlock(winSide, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
				level.setBlock(winSide.above(), Blocks.POPPY.defaultBlockState(), 2);
			}
		}

		// =========================================================================
		// DEDICATED LIVED-IN INTERIORS BY ROLE (Door-Relative & Guaranteed Clear Entrances!)
		// =========================================================================
		level.setBlock(new BlockPos(cx, y0 + (twoStory ? 3 : wallH - 1), cz), pal.lightBlock().defaultBlockState(), 2);

		// Helper anchor corners strictly along the BACK wall (opposite doorFacing) so nothing blocks doors!
		int backDepth = (inward.getAxis() == Direction.Axis.X) ? (halfW - 1) : (halfD - 1);
		int sideSpan = (sideDir.getAxis() == Direction.Axis.X) ? (halfW - 1) : (halfD - 1);
		int backLeftX = cx + inward.getStepX() * backDepth - sideDir.getStepX() * sideSpan;
		int backLeftZ = cz + inward.getStepZ() * backDepth - sideDir.getStepZ() * sideSpan;
		int backRightX = cx + inward.getStepX() * backDepth + sideDir.getStepX() * sideSpan;
		int backRightZ = cz + inward.getStepZ() * backDepth + sideDir.getStepZ() * sideSpan;
		int backMidX = cx + inward.getStepX() * backDepth;
		int backMidZ = cz + inward.getStepZ() * backDepth;

		if (role == BuildingRole.TOWN_HALL) {
			// Council Hall: Long table centered perpendicular to entry + benches + back-wall bookshelves & lectern!
			for (int k = -1; k <= 1; k++) {
				int tx = cx + sideDir.getStepX() * k;
				int tz = cz + sideDir.getStepZ() * k;
				if (!StructureNodeGraph.isInDoorwayClearZone(tx, tz, doorX, doorZ, doorFacing, doubleDoor)) {
					level.setBlock(new BlockPos(tx, y0 + 1, tz), pal.fenceBlock().defaultBlockState(), 2);
					level.setBlock(new BlockPos(tx, y0 + 2, tz), Blocks.CARPET.brown().defaultBlockState(), 2);
				}
				int bx = cx + inward.getStepX() * 2 + sideDir.getStepX() * k;
				int bz = cz + inward.getStepZ() * 2 + sideDir.getStepZ() * k;
				if (!StructureNodeGraph.isInDoorwayClearZone(bx, bz, doorX, doorZ, doorFacing, doubleDoor)) {
					level.setBlock(new BlockPos(bx, y0 + 1, bz), pal.woodStairBlock().defaultBlockState().setValue(StairBlock.FACING, doorFacing), 2);
				}
			}
			level.setBlock(new BlockPos(backLeftX, y0 + 1, backLeftZ), workstation.defaultBlockState(), 2);
			level.setBlock(new BlockPos(backRightX, y0 + 1, backRightZ), Blocks.LECTERN.defaultBlockState(), 2);
			for (int k = -1; k <= 1; k++) {
				int sx = backMidX + sideDir.getStepX() * k;
				int sz = backMidZ + sideDir.getStepZ() * k;
				level.setBlock(new BlockPos(sx, y0 + 1, sz), Blocks.BOOKSHELF.defaultBlockState(), 2);
				level.setBlock(new BlockPos(sx, y0 + 2, sz), Blocks.BOOKSHELF.defaultBlockState(), 2);
			}
		} else if (role == BuildingRole.LIBRARY) {
			// Vaulted Scholar Library: bookshelves along back wall + safe back-corner ladder up to 2nd-floor reading loft!
			for (int k = -1; k <= 1; k++) {
				int sx = backMidX + sideDir.getStepX() * k;
				int sz = backMidZ + sideDir.getStepZ() * k;
				level.setBlock(new BlockPos(sx, y0 + 1, sz), Blocks.BOOKSHELF.defaultBlockState(), 2);
				level.setBlock(new BlockPos(sx, y0 + 2, sz), Blocks.BOOKSHELF.defaultBlockState(), 2);
				level.setBlock(new BlockPos(sx, y0 + 5, sz), Blocks.BOOKSHELF.defaultBlockState(), 2);
			}
			level.setBlock(new BlockPos(backRightX, y0 + 1, backRightZ), workstation.defaultBlockState(), 2);
			// Loft safety railing + guaranteed clear back-left ladder up to reading loft!
			for (int dz = -2; dz <= 2; dz++) {
				if (dz != 2) level.setBlock(new BlockPos(cx, y0 + 5, cz + dz), pal.fenceBlock().defaultBlockState(), 2);
			}
			for (int dy = 1; dy <= 4; dy++) {
				level.setBlock(new BlockPos(backLeftX, y0 + dy, backLeftZ), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, doorFacing), 2);
			}
			level.setBlock(new BlockPos(backLeftX, y0 + 5, backLeftZ), Blocks.AIR.defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx - 1, y0 + 5, cz - 1), Blocks.LECTERN.defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx, y0 + wallH - 1, cz), pal.lightBlock().defaultBlockState(), 2);
		} else {
			// Cozy Lived-In Dwelling / Workshop / Foundry (all furniture verified outside Doorway Clear Zone!)
			if (!StructureNodeGraph.isInDoorwayClearZone(cx, cz, doorX, doorZ, doorFacing, doubleDoor)) {
				level.setBlock(new BlockPos(cx, y0 + 1, cz), Blocks.CARPET.red().defaultBlockState(), 2);
			}
			if (halfW >= 3 && halfD >= 3) {
				int tx = cx + inward.getStepX() - sideDir.getStepX();
				int tz = cz + inward.getStepZ() - sideDir.getStepZ();
				int chx = tx - sideDir.getStepX();
				int chz = tz - sideDir.getStepZ();
				if (!StructureNodeGraph.isInDoorwayClearZone(tx, tz, doorX, doorZ, doorFacing, doubleDoor)) {
					level.setBlock(new BlockPos(tx, y0 + 1, tz), pal.fenceBlock().defaultBlockState(), 2);
					level.setBlock(new BlockPos(tx, y0 + 2, tz), Blocks.CARPET.white().defaultBlockState(), 2);
				}
				if (!StructureNodeGraph.isInDoorwayClearZone(chx, chz, doorX, doorZ, doorFacing, doubleDoor)
					&& Math.abs(chx - cx) < halfW && Math.abs(chz - cz) < halfD) {
					level.setBlock(new BlockPos(chx, y0 + 1, chz), pal.woodStairBlock().defaultBlockState().setValue(StairBlock.FACING, sideDir), 2);
				}
			}

			// Kitchen hearth & storage strictly on the back wall (opposite the door!)
			level.setBlock(new BlockPos(backLeftX, y0 + 1, backLeftZ), (role == BuildingRole.FOUNDRY ? Blocks.BLAST_FURNACE : Blocks.FURNACE).defaultBlockState(), 2);
			if (workstation != Blocks.AIR && !StructureNodeGraph.isInDoorwayClearZone(backMidX, backMidZ, doorX, doorZ, doorFacing, doubleDoor)) {
				level.setBlock(new BlockPos(backMidX, y0 + 1, backMidZ), workstation.defaultBlockState(), 2);
			}

			if (twoStory) {
				level.setBlock(new BlockPos(cx, y0 + wallH - 1, cz), pal.lightBlock().defaultBlockState(), 2);
				// Clean enclosed back-right corner ladder with hatch up to furnished 2nd-floor Bedroom!
				for (int dy = 1; dy <= 4; dy++) {
					level.setBlock(new BlockPos(backRightX, y0 + dy, backRightZ), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, doorFacing), 2);
				}
				level.setBlock(new BlockPos(backRightX, y0 + 5, backRightZ), Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true), 2);
				// Furnished Upstairs Bedroom: 2 Beds + Nightstand Barrel + Bookshelf + Rug!
				placeBed(level, new BlockPos(cx + halfW - 1, y0 + 5, cz + 1), Direction.NORTH);
				placeBed(level, new BlockPos(cx + halfW - 2, y0 + 5, cz + 1), Direction.NORTH);
				level.setBlock(new BlockPos(cx - halfW + 1, y0 + 5, cz - 2), Blocks.BARREL.defaultBlockState(), 2);
				level.setBlock(new BlockPos(cx - halfW + 1, y0 + 6, cz - 2), pal.lightBlock().defaultBlockState(), 2);
				level.setBlock(new BlockPos(cx, y0 + 5, cz - 2), Blocks.BOOKSHELF.defaultBlockState(), 2);
				level.setBlock(new BlockPos(cx, y0 + 5, cz), Blocks.CARPET.blue().defaultBlockState(), 2);
			} else if (halfW >= 2 && halfD >= 2 && role != BuildingRole.FOUNDRY) {
				if (!StructureNodeGraph.isInDoorwayClearZone(backRightX, backRightZ, doorX, doorZ, doorFacing, doubleDoor)) {
					placeBed(level, new BlockPos(backRightX, y0 + 1, backRightZ), sideDir.getOpposite());
				}
				if (halfW >= 3) {
					int shelfX = backLeftX + doorFacing.getStepX();
					int shelfZ = backLeftZ + doorFacing.getStepZ();
					if (!StructureNodeGraph.isInDoorwayClearZone(shelfX, shelfZ, doorX, doorZ, doorFacing, doubleDoor)) {
						level.setBlock(new BlockPos(shelfX, y0 + 1, shelfZ), Blocks.BARREL.defaultBlockState(), 2);
						level.setBlock(new BlockPos(shelfX, y0 + 2, shelfZ), Blocks.FLOWER_POT.defaultBlockState(), 2);
					}
				}
			}
		}

		// Exterior Side Stone Chimney tucked cleanly on the back wall (never blocking room center or doors!)
		if (addChimney || role == BuildingRole.TWO_STORY_HOUSE || role == BuildingRole.MEDIUM_HOUSE) {
			int chX = cx + inward.getStepX() * halfW - sideDir.getStepX() * Math.max(1, sideSpan - 1);
			int chZ = cz + inward.getStepZ() * halfD - sideDir.getStepZ() * Math.max(1, sideSpan - 1);
			for (int cy = 1; cy <= wallH + 4; cy++) {
				level.setBlock(new BlockPos(chX, y0 + cy, chZ), pal.buildStone().defaultBlockState(), 2);
			}
			level.setBlock(new BlockPos(chX, y0 + wallH + 5, chZ), Blocks.CAMPFIRE.defaultBlockState(), 2);
		}

		// FINAL SAFETY SWEEP: Guarantee inner & outer doorway vestibule is 100% clear of any furniture/decor!
		StructureNodeGraph.enforceDoorwayClearZone(level, doorX, y0, doorZ, doorFacing, doubleDoor, floorMat, pal.buildStone().defaultBlockState());
	}

	private static void buildBlacksmithForge(
		ServerLevel level, int cx, int y0, int cz, Direction doorFacing,
		AgePalette.BlockPalette pal, AgeConfig cfg, BlockState banner, boolean groundFoundation, Random r
	) {
		// Cozy enclosed smithy living/workshop room + open-air covered forge porch strictly on the SIDE wall (never blocking front door!)
		buildEnclosedBuilding(level, cx, y0, cz, 3, 3, 4, false, false, doorFacing, pal,
			cfg.resolvedVillageStyle() == VillageStyle.DNI_MONOLITHIC ? VillageStyle.DNI_MONOLITHIC : VillageStyle.MEDIEVAL_STONE,
			BuildingRole.BLACKSMITH, Blocks.SMITHING_TABLE, banner, false, true, groundFoundation);

		Direction porchSide = doorFacing.getClockWise();
		Direction inward = doorFacing.getOpposite();
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState slab = pal.buildSlab().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();

		for (int out = 4; out <= 5; out++) {
			for (int along = -2; along <= 2; along++) {
				int px = cx + porchSide.getStepX() * out + inward.getStepX() * along;
				int pz = cz + porchSide.getStepZ() * out + inward.getStepZ() * along;
				if (groundFoundation) fillFoundationDown(level, px, y0, pz, pal.primaryStoneState(), 14);
				else level.setBlock(new BlockPos(px, y0 - 1, pz), pal.primaryStoneState(), 2);
				level.setBlock(new BlockPos(px, y0, pz), stone, 2);
				for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(px, y0 + dy, pz), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(new BlockPos(px, y0 + 4, pz), slab, 2);
			}
		}
		for (int along : new int[]{-2, 2}) {
			int fx = cx + porchSide.getStepX() * 5 + inward.getStepX() * along;
			int fz = cz + porchSide.getStepZ() * 5 + inward.getStepZ() * along;
			for (int dy = 1; dy <= 3; dy++) level.setBlock(new BlockPos(fx, y0 + dy, fz), fence, 2);
		}
		// Forge Quench Lava Pit behind Iron Bars + Anvil + Blast Furnace + Grindstone cleanly along the porch!
		int lavaX = cx + porchSide.getStepX() * 4 - inward.getStepX();
		int lavaZ = cz + porchSide.getStepZ() * 4 - inward.getStepZ();
		level.setBlock(new BlockPos(lavaX, y0, lavaZ), Blocks.LAVA.defaultBlockState(), 2);
		level.setBlock(new BlockPos(lavaX + porchSide.getStepX(), y0 + 1, lavaZ + porchSide.getStepZ()), Blocks.IRON_BARS.defaultBlockState(), 2);
		int anvilX = cx + porchSide.getStepX() * 4 + inward.getStepX();
		int anvilZ = cz + porchSide.getStepZ() * 4 + inward.getStepZ();
		level.setBlock(new BlockPos(anvilX, y0 + 1, anvilZ), Blocks.BLAST_FURNACE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(anvilX + porchSide.getStepX(), y0 + 1, anvilZ + porchSide.getStepZ()), Blocks.ANVIL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + porchSide.getStepX() * 4 - inward.getStepX() * 2, y0 + 1, cz + porchSide.getStepZ() * 4 - inward.getStepZ() * 2), Blocks.GRINDSTONE.defaultBlockState(), 2);

		// Smith's loot chest safely in back-right corner inside
		int chestX = cx + inward.getStepX() * 2 + porchSide.getStepX() * 2;
		int chestZ = cz + inward.getStepZ() * 2 + porchSide.getStepZ() * 2;
		placeRuinLootChest(level, new BlockPos(chestX, y0 + 1, chestZ), cfg, r);
	}

	/**
	 * Real 3-Story Walkable Watchtower / Bell Tower (door-relative interior so ladder NEVER crowds the door!):
	 * - Floor 1 (y0+1..4): Hinged Door, Guard/Cleric station, back-corner interior Ladder
	 * - Floor 2 (y0+5..8): Wooden Deck, Guard Bunk Bed, Arrow-Slit Windows, Supply Chest
	 * - Floor 3 (y0+9..12): Open-Air Roofed Belfry & Lookout Deck with Hanging Bell & Beacon Lantern!
	 */
	private static void buildVillageSpire(
		ServerLevel level, int cx, int y0, int cz, Direction doorFacing,
		AgePalette.BlockPalette pal, VillageStyle style, AgeConfig cfg, BlockState banner, boolean villagers, boolean groundFoundation, Random r
	) {
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState pillar = pal.buildPillar().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState light = pal.lightBlock().defaultBlockState();
		boolean dni = (style == VillageStyle.DNI_MONOLITHIC);
		int h = 12;

		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (groundFoundation) fillFoundationDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 14);
				else level.setBlock(new BlockPos(cx + dx, y0 - 1, cz + dz), pal.primaryStoneState(), 2);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), pal.buildPolished().defaultBlockState(), 2);
				boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
				boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
				for (int dy = 1; dy <= h + 2; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == h + 2) {
						level.setBlock(p, (Math.abs(dx) <= 1 && Math.abs(dz) <= 1)
							? (dni ? Blocks.CUT_COPPER_SLAB.waxed().unaffected().defaultBlockState() : pal.buildSlab().defaultBlockState())
							: Blocks.AIR.defaultBlockState(), 2);
					} else if (dy == h + 1) {
						level.setBlock(p, (wall && (corner || ((dx + dz) & 1) == 0)) ? stone : (corner ? pillar : Blocks.AIR.defaultBlockState()), 2);
					} else if (dy == 4 || dy == 8) {
						level.setBlock(p, wall ? pal.buildPolished().defaultBlockState() : plank, 2);
					} else if (!wall) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (corner) {
						level.setBlock(p, pillar, 2);
					} else if (dy == 9 || dy == 10) {
						level.setBlock(p, (dx == 0 || dz == 0) ? Blocks.AIR.defaultBlockState() : stone, 2);
					} else if (dy == 6 && (dx == 0 || dz == 0)) {
						level.setBlock(p, dni ? pal.glassBlock().defaultBlockState() : Blocks.IRON_BARS.defaultBlockState(), 2);
					} else {
						level.setBlock(p, stone, 2);
					}
				}
			}
		}

		// Real Hinged Door + Banner
		Direction inward = doorFacing.getOpposite();
		Direction sideDir = doorFacing.getClockWise();
		int doorX = cx + doorFacing.getStepX() * 2;
		int doorZ = cz + doorFacing.getStepZ() * 2;
		placeDoor(level, new BlockPos(doorX, y0 + 1, doorZ), inward, pal.doorBlock());
		level.setBlock(new BlockPos(doorX, y0 + 3, doorZ), banner, 2);

		// Continuous Interior Ladder placed strictly in the BACK-LEFT corner (never crowding the doorway!)
		int lx = cx + inward.getStepX() - sideDir.getStepX();
		int lz = cz + inward.getStepZ() - sideDir.getStepZ();
		for (int dy = 1; dy <= 8; dy++) {
			level.setBlock(new BlockPos(lx, y0 + dy, lz), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, doorFacing), 2);
		}
		level.setBlock(new BlockPos(lx, y0 + 9, lz), Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true), 2);

		// Floor 1: Cleric/Guard prep station in back-right corner
		int rx = cx + inward.getStepX() + sideDir.getStepX();
		int rz = cz + inward.getStepZ() + sideDir.getStepZ();
		level.setBlock(new BlockPos(rx, y0 + 1, rz), villagers ? Blocks.BREWING_STAND.defaultBlockState() : Blocks.BARREL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx, y0 + 3, cz), light, 2);

		// Floor 2: Watchman's quarters (Bed + Supply Chest + Lantern!)
		placeBed(level, new BlockPos(cx + 1, y0 + 5, cz + 1), Direction.NORTH);
		placeRuinLootChest(level, new BlockPos(rx, y0 + 5, rz), cfg, r);
		level.setBlock(new BlockPos(cx, y0 + 7, cz), light, 2);

		// Floor 3: Belfry Bell & High Lookout Beacon!
		level.setBlock(new BlockPos(cx, y0 + 9, cz), Blocks.BELL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx, y0 + 11, cz), light, 2);

		// Guarantee clear entry vestibule!
		StructureNodeGraph.enforceDoorwayClearZone(level, doorX, y0, doorZ, doorFacing, false, pal.buildPolished().defaultBlockState(), stone);
	}

	/**
	 * Biome-matched REAL USABLE Minecraft Farms:
	 * - Temperate/Plains/Island: Wheat, Carrots, Potatoes & Beetroot
	 * - Exotic/Alien/Nocturnal: Glow Berry Trellises (real food + light!) + Red/Brown Mushrooms + Bamboo
	 * - Nether/Volcanic: Nether Wart on Soul Sand
	 * - Post-Civilization (Ruined): Overgrown fallow coarse dirt with scattered wild crops!
	 */
	private static void buildFarmPlot(ServerLevel level, int cx, int y0, int cz, AgePalette.BlockPalette pal, AgeConfig cfg, boolean villagers, boolean groundFoundation, Random r) {
		BlockState border = pal.logBlock().defaultBlockState();
		boolean ruined = cfg.isRuinedCivilization();
		boolean netherFarm = (cfg.worldStyle() == WorldStyle.NETHER || cfg.primaryBiome() == PrimaryBiome.VOLCANIC_ASH);
		boolean exoticFarm = (cfg.primaryBiome() == PrimaryBiome.SPIRAL_FEN || cfg.primaryBiome() == PrimaryBiome.VIOLET_CANOPY
			|| cfg.primaryBiome() == PrimaryBiome.ROSE_CHASM || cfg.primaryBiome() == PrimaryBiome.KADISH_TITANWOOD
			|| cfg.primaryBiome() == PrimaryBiome.TELEDAHN_LAGOON || cfg.primaryBiome() == PrimaryBiome.LUMINOUS_GLADE);

		if (exoticFarm) {
			// Real usable Glow Berry Hanging Trellises + Harvestable Mushroom Beds!
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					if (groundFoundation) fillFoundationDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 12);
					else level.setBlock(new BlockPos(cx + dx, y0 - 1, cz + dz), pal.primaryStoneState(), 2);
					for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
					boolean edge = Math.abs(dx) == 4 || Math.abs(dz) == 3;
					if (edge) {
						level.setBlock(new BlockPos(cx + dx, y0, cz + dz), border, 2);
					} else {
						level.setBlock(new BlockPos(cx + dx, y0, cz + dz), Blocks.PODZOL.defaultBlockState(), 2);
						if (!ruined || r.nextInt(3) == 0) {
							level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz),
								((dx + dz) & 1) == 0 ? Blocks.BROWN_MUSHROOM.defaultBlockState() : Blocks.RED_MUSHROOM.defaultBlockState(), 2);
						}
					}
				}
			}
			// Overhead full-plank pergola trellis with hanging real Glow Berry vines (full block guarantees vines NEVER pop!)
			for (int dx : new int[]{-3, 0, 3}) {
				for (int dz : new int[]{-2, 2}) {
					for (int dy = 1; dy <= 3; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), pal.fenceBlock().defaultBlockState(), 2);
				}
				for (int dz = -2; dz <= 2; dz++) {
					level.setBlock(new BlockPos(cx + dx, y0 + 4, cz + dz), dz == 0 ? pal.plankBlock().defaultBlockState() : pal.buildSlab().defaultBlockState(), 2);
					if (dz == 0 && (!ruined || r.nextBoolean())) {
						level.setBlock(new BlockPos(cx + dx, y0 + 3, cz + dz), Blocks.CAVE_VINES.defaultBlockState(), 2);
					}
				}
			}
			if (villagers) level.setBlock(new BlockPos(cx - 4, y0 + 1, cz), Blocks.COMPOSTER.defaultBlockState(), 2);
			return;
		}

		BlockState soil = netherFarm ? Blocks.SOUL_SAND.defaultBlockState()
			: (ruined ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.FARMLAND.defaultBlockState());
		BlockState crop = netherFarm ? Blocks.NETHER_WART.defaultBlockState()
			: switch (r.nextInt(4)) {
				case 0 -> Blocks.CARROTS.defaultBlockState();
				case 1 -> Blocks.POTATOES.defaultBlockState();
				case 2 -> Blocks.BEETROOTS.defaultBlockState();
				default -> Blocks.WHEAT.defaultBlockState();
			};

		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				if (groundFoundation) fillFoundationDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 12);
				else level.setBlock(new BlockPos(cx + dx, y0 - 1, cz + dz), pal.primaryStoneState(), 2);
				for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				boolean edge = Math.abs(dx) == 4 || Math.abs(dz) == 3;
				if (edge) {
					level.setBlock(new BlockPos(cx + dx, y0, cz + dz), border, 2);
				} else if (dz == 0 && !netherFarm) {
					// Flush waterlogged top slab hydrates all crops while staying 100% walkable for villagers!
					level.setBlock(new BlockPos(cx + dx, y0, cz + dz),
						Blocks.OAK_SLAB.defaultBlockState()
							.setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP)
							.setValue(net.minecraft.world.level.block.SlabBlock.WATERLOGGED, true), 2);
				} else {
					level.setBlock(new BlockPos(cx + dx, y0, cz + dz), soil, 2);
					if (!ruined) {
						level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz), crop, 2);
					} else if (r.nextInt(4) == 0) {
						level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz), Blocks.SHORT_GRASS.defaultBlockState(), 2);
					}
				}
			}
		}
		if (villagers) {
			level.setBlock(new BlockPos(cx - 4, y0 + 1, cz), Blocks.COMPOSTER.defaultBlockState(), 2);
		}
		// Warm farm corner lantern post
		level.setBlock(new BlockPos(cx + 4, y0 + 1, cz + 3), pal.fenceBlock().defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 4, y0 + 2, cz + 3), pal.lightBlock().defaultBlockState(), 2);
	}

	private static void buildAnimalPen(ServerLevel level, int cx, int y0, int cz, Direction gateFacing, AgePalette.BlockPalette pal, boolean spawnLivestock, boolean groundFoundation) {
		BlockState fence = pal.fenceBlock().defaultBlockState();
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				if (groundFoundation) fillFoundationDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 12);
				else level.setBlock(new BlockPos(cx + dx, y0 - 1, cz + dz), pal.primaryStoneState(), 2);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
				for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				if (Math.abs(dx) == 4 || Math.abs(dz) == 3) {
					level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz), fence, 2);
				}
			}
		}
		int gx = cx + gateFacing.getStepX() * (gateFacing.getAxis() == Direction.Axis.X ? 4 : 3);
		int gz = cz + gateFacing.getStepZ() * (gateFacing.getAxis() == Direction.Axis.X ? 4 : 3);
		level.setBlock(new BlockPos(gx, y0 + 1, gz), Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, gateFacing), 2);
		level.setBlock(new BlockPos(cx - 2, y0 + 1, cz - 1), Blocks.HAY_BLOCK.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 2, y0 + 1, cz), Blocks.HAY_BLOCK.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 2, y0, cz + 1),
			Blocks.OAK_SLAB.defaultBlockState()
				.setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.BOTTOM)
				.setValue(net.minecraft.world.level.block.SlabBlock.WATERLOGGED, true), 2);

		if (spawnLivestock) {
			var sheep1 = net.minecraft.world.entity.EntityTypes.SHEEP.create(level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
			if (sheep1 != null) { sheep1.snapTo(cx - 0.5, y0 + 1, cz - 0.5, 0, 0); sheep1.setPersistenceRequired(); level.addFreshEntity(sheep1); }
			var sheep2 = net.minecraft.world.entity.EntityTypes.SHEEP.create(level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
			if (sheep2 != null) { sheep2.snapTo(cx + 1.5, y0 + 1, cz - 1.0, 90, 0); sheep2.setPersistenceRequired(); level.addFreshEntity(sheep2); }
			var cow = net.minecraft.world.entity.EntityTypes.COW.create(level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
			if (cow != null) { cow.snapTo(cx + 0.5, y0 + 1, cz + 1.5, 180, 0); cow.setPersistenceRequired(); level.addFreshEntity(cow); }
			var pig = net.minecraft.world.entity.EntityTypes.PIG.create(level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
			if (pig != null) { pig.snapTo(cx - 1.5, y0 + 1, cz + 1.5, 270, 0); pig.setPersistenceRequired(); level.addFreshEntity(pig); }
		}
	}

	private static void buildMarketStalls(ServerLevel level, int cx, int y0, int cz, AgePalette.BlockPalette pal, BlockState banner, boolean villagers, boolean groundFoundation) {
		BlockState floor = pal.buildStone().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState awning = pal.buildSlab().defaultBlockState();
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (groundFoundation) fillFoundationDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 12);
				else level.setBlock(new BlockPos(cx + dx, y0 - 1, cz + dz), pal.primaryStoneState(), 2);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), floor, 2);
				for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		for (int sx : new int[]{-2, 2}) {
			for (int px : new int[]{sx - 1, sx + 1}) {
				for (int pz : new int[]{-1, 1}) {
					level.setBlock(new BlockPos(cx + px, y0 + 1, cz + pz), fence, 2);
					level.setBlock(new BlockPos(cx + px, y0 + 2, cz + pz), fence, 2);
				}
			}
			for (int ax = sx - 1; ax <= sx + 1; ax++) {
				for (int az = -1; az <= 1; az++) {
					level.setBlock(new BlockPos(cx + ax, y0 + 3, cz + az), awning, 2);
				}
			}
			level.setBlock(new BlockPos(cx + sx, y0 + 1, cz - 1), Blocks.BARREL.defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx + sx, y0 + 2, cz + 1), banner, 2);
		}
		if (villagers) {
			level.setBlock(new BlockPos(cx, y0 + 1, cz - 1), Blocks.CAULDRON.defaultBlockState(), 2);
		}
	}

	/**
	 * Polished Channelwood-Style Tree-Fort Canopy Village:
	 * - ZERO stone pillars underneath treehouses! Every cabin rests cleanly on wooden log stilts & angled branch struts!
	 * - Wrap-around fenced treetop balconies + pitched wooden roofs + cozy interiors + real hinged doors
	 * - Continuous walkable perimeter spiral staircase + vertical ladder backup on the Great Anchor Tree
	 * - Smooth slab/stair railed canopy sky-bridges with zero pinched walkway blocks!
	 */
	private static void buildTreeFortSettlement(
		ServerLevel level, int cx, int groundY, int cz,
		AgeConfig cfg, AgePalette.BlockPalette pal, AgeConfig.TribeInfo tribe,
		StructureNodeGraph.WorldLayout layout
	) {
		int baseDeckY = Math.max(groundY, AgeChunkGenerator.SEA_LEVEL + 1);
		int canopyY = baseDeckY + 12;
		BlockState log = pal.logBlock().defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState stair = pal.woodStairBlock().defaultBlockState();
		BlockState leaves = pal.leavesBlock().defaultBlockState();
		BlockState light = pal.lanternBlock().defaultBlockState();
		BlockState banner = getFactionBanner(tribe.emblem());
		Random rand = new Random(cfg.seed() ^ (tribe.tribeId() * 0x4B1D2C3EL));

		// 1. Cleared Surround Yard + Ground/Water Arrival Landing Dock at the base of the Great Anchor Tree!
		Direction towardDais = directionToward(cx, cz, 0, 0);
		StructureNodeGraph.ConnectionNode groundHubNode = StructureNodeGraph.prepareSurroundPlot(
			level, cx, baseDeckY, cz, 4, 4, 3, 14, towardDais, true, cfg, pal, layout, tribe.tribeId(), "tree_anchor_" + tribe.tribeId(), rand
		);
		if (layout != null) {
			layout.tribeHubNodes.put(tribe.tribeId(), groundHubNode);
		}
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				if (Math.abs(dx) == 4 || Math.abs(dz) == 4) {
					fillFoundationDown(level, cx + dx, baseDeckY, cz + dz, log, 16);
				}
				level.setBlock(new BlockPos(cx + dx, baseDeckY, cz + dz), plank, 2);
				for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(cx + dx, baseDeckY + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		level.setBlock(new BlockPos(cx + 4, baseDeckY + 1, cz + 4), light, 2);
		level.setBlock(new BlockPos(cx - 4, baseDeckY + 1, cz + 4), light, 2);

		// 2. Central Great Anchor Tree (3x3 trunk from below dock up above canopy + lush foliage umbrella!)
		for (int y = baseDeckY - 6; y <= canopyY + 9; y++) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					level.setBlock(new BlockPos(cx + dx, y, cz + dz), log, 2);
				}
			}
		}
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				if (dx * dx + dz * dz <= 50) {
					level.setBlock(new BlockPos(cx + dx, canopyY + 9, cz + dz), leaves, 2);
					if (dx * dx + dz * dz <= 30) level.setBlock(new BlockPos(cx + dx, canopyY + 10, cz + dz), leaves, 2);
				}
			}
		}

		// 3. Central Treetop Shrine Plaza Deck (radius 6) with wooden support struts underneath!
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				int d2 = dx * dx + dz * dz;
				if (d2 > 38) continue;
				if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) continue;
				level.setBlock(new BlockPos(cx + dx, canopyY, cz + dz), plank, 2);
				for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(cx + dx, canopyY + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				if (d2 >= 28) level.setBlock(new BlockPos(cx + dx, canopyY + 1, cz + dz), fence, 2);
			}
		}

		// 4. Continuous Walkable Perimeter Spiral Staircase around the 3x3 trunk
		int[][] ring = {
			{2, -2}, {2, -1}, {2, 0}, {2, 1}, {2, 2},
			{1, 2}, {0, 2}, {-1, 2}, {-2, 2},
			{-2, 1}, {-2, 0}, {-2, -1}, {-2, -2},
			{-1, -2}, {0, -2}, {1, -2}
		};
		Direction[] stepDirs = {
			Direction.SOUTH, Direction.SOUTH, Direction.SOUTH, Direction.SOUTH, Direction.SOUTH,
			Direction.WEST, Direction.WEST, Direction.WEST, Direction.WEST,
			Direction.NORTH, Direction.NORTH, Direction.NORTH, Direction.NORTH,
			Direction.EAST, Direction.EAST, Direction.EAST
		};

		int climbSteps = canopyY - baseDeckY;
		for (int i = 0; i < climbSteps; i++) {
			int idx = i % ring.length;
			int sx = cx + ring[idx][0];
			int sz = cz + ring[idx][1];
			int sy = baseDeckY + 1 + i;

			level.setBlock(new BlockPos(sx, sy - 1, sz), plank, 2);
			level.setBlock(new BlockPos(sx, sy, sz), stair.setValue(StairBlock.FACING, stepDirs[idx]), 2);
			for (int clear = 1; clear <= 4; clear++) {
				level.setBlock(new BlockPos(sx, sy + clear, sz), Blocks.AIR.defaultBlockState(), 2);
			}
			if (sy < canopyY) {
				int outX = sx + Integer.compare(ring[idx][0], 0);
				int outZ = sz + Integer.compare(ring[idx][1], 0);
				level.setBlock(new BlockPos(outX, sy, outZ), plank, 2);
				level.setBlock(new BlockPos(outX, sy + 1, outZ), fence, 2);
				for (int clear = 2; clear <= 4; clear++) {
					level.setBlock(new BlockPos(outX, sy + clear, outZ), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		// Continuous Vertical Ladder Backup on North trunk face
		for (int y = baseDeckY + 1; y <= canopyY; y++) {
			level.setBlock(new BlockPos(cx, y, cz - 2), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH), 2);
		}
		level.setBlock(new BlockPos(cx, canopyY + 1, cz - 2), Blocks.AIR.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx, canopyY + 2, cz - 2), Blocks.AIR.defaultBlockState(), 2);

		// Offering Shrine, Resource Stockpile Chest & Banners on Central Treetop Plaza
		BlockPos shrinePos = new BlockPos(cx + 3, canopyY + 1, cz);
		level.setBlock(shrinePos, ReltoBlocks.OFFERING_SHRINE.defaultBlockState(), 3);
		if (level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity be) {
			be.configureTribe(tribe.tribeId(), tribe.name());
		}
		com.relto.gameplay.VillagerJobEngine.placeVillageStockpileChest(level, new BlockPos(cx + 3, canopyY + 1, cz + 1), cfg, pal, rand);
		level.setBlock(new BlockPos(cx + 3, canopyY + 2, cz + 2), banner, 2);
		level.setBlock(new BlockPos(cx + 3, canopyY + 3, cz - 2), light, 2);

		// 5. 5–7 Asymmetric Canopy Treehouses with PASS-THROUGH Verandas & Ring Node Bridges!
		int treeCount = (cfg.developmentTier() == DevelopmentTier.TRIBAL) ? 5 : 7;
		Block[] stations = {
			Blocks.LECTERN, Blocks.SMITHING_TABLE, Blocks.LOOM, Blocks.CARTOGRAPHY_TABLE,
			Blocks.FLETCHING_TABLE, Blocks.COMPOSTER, Blocks.BARREL
		};
		double startAng = rand.nextDouble() * Math.PI * 2.0;
		int[][] treeCoords = new int[treeCount][4]; // {tx, ty, tz, hW}

		for (int i = 0; i < treeCount; i++) {
			double ang = startAng + (i * (Math.PI * 2.0 / treeCount)) + (rand.nextDouble() - 0.5) * 0.25;
			int dist = 17 + rand.nextInt(5);
			int tx = cx + (int) Math.round(Math.cos(ang) * dist);
			int tz = cz + (int) Math.round(Math.sin(ang) * dist);
			int ty = canopyY + (rand.nextInt(3) - 1);
			int hW = (i == 0) ? 3 : (2 + (i % 2));
			treeCoords[i] = new int[]{tx, ty, tz, hW};

			// 1. Anchor solid 2x2 wooden tree trunk cleanly up to the treehouse underside (NEVER protruding through floor!)
			for (int y = baseDeckY - 6; y <= ty - 1; y++) {
				for (int dx = 0; dx <= 1; dx++) {
					for (int dz = 0; dz <= 1; dz++) {
						level.setBlock(new BlockPos(tx + dx, y, tz + dz), log, 2);
					}
				}
			}
			// 2. Angled wooden branch struts fanning out underneath the wrap-around balcony deck!
			for (int[] s : new int[][]{{-2, 0}, {3, 0}, {0, -2}, {0, 3}}) {
				level.setBlock(new BlockPos(tx + s[0] / 2, ty - 2, tz + s[1] / 2), log, 2);
				level.setBlock(new BlockPos(tx + s[0], ty - 1, tz + s[1]), log, 2);
			}
			// 3. Generous wrap-around fenced timber Surround Balcony Deck (2-block veranda around cabin!)
			int deckR = hW + 2;
			for (int dx = -deckR; dx <= deckR; dx++) {
				for (int dz = -deckR; dz <= deckR; dz++) {
					level.setBlock(new BlockPos(tx + dx, ty, tz + dz), plank, 2);
					for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(tx + dx, ty + dy, tz + dz), Blocks.AIR.defaultBlockState(), 2);
					if (Math.abs(dx) == deckR || Math.abs(dz) == deckR) {
						level.setBlock(new BlockPos(tx + dx, ty + 1, tz + dz), fence, 2);
					}
				}
			}

			Direction towardCenter = directionToward(tx, tz, cx, cz);
			Block ws = (cfg.indigenousType() == IndigenousType.VILLAGERS) ? stations[i % stations.length] : Blocks.BARREL;
			buildEnclosedBuilding(level, tx, ty, tz, hW, hW, 4, false, false, towardCenter, pal,
				VillageStyle.CLASSIC_VILLAGE, i == 0 ? BuildingRole.LIBRARY : BuildingRole.MEDIUM_HOUSE,
				ws, banner, i == 0, false, false);

			// Add a PASS-THROUGH rear exit door so players can walk straight through the treehouse out onto the far balcony!
			Direction rearExit = towardCenter.getOpposite();
			int rearDoorX = tx + rearExit.getStepX() * hW;
			int rearDoorZ = tz + rearExit.getStepZ() * hW;
			placeDoor(level, new BlockPos(rearDoorX, ty + 1, rearDoorZ), towardCenter, pal.doorBlock());
			StructureNodeGraph.enforceDoorwayClearZone(level, rearDoorX, ty, rearDoorZ, rearExit, false, plank, plank);

			// Clear balcony rail gates on Entry side + Side ring-bridge connections so paths flow cleanly!
			for (Direction gateDir : new Direction[]{towardCenter, towardCenter.getClockWise(), towardCenter.getCounterClockWise()}) {
				int gx = tx + gateDir.getStepX() * deckR;
				int gz = tz + gateDir.getStepZ() * deckR;
				Direction gPerp = gateDir.getClockWise();
				for (int w = -1; w <= 1; w++) {
					level.setBlock(new BlockPos(gx + gPerp.getStepX() * w, ty + 1, gz + gPerp.getStepZ() * w), Blocks.AIR.defaultBlockState(), 2);
				}
			}

			// Foliage canopy shading above the roof
			for (int dx = -5; dx <= 5; dx++) {
				for (int dz = -5; dz <= 5; dz++) {
					if (dx * dx + dz * dz <= 24) {
						BlockPos lp = new BlockPos(tx + dx, ty + 9, tz + dz);
						if (level.getBlockState(lp).isAir()) level.setBlock(lp, leaves, 2);
					}
				}
			}

			// Connect Central Anchor Plaza -> this Treehouse Entry Node!
			buildCanopyBridge(level, cx, canopyY, cz, tx, ty, tz, deckR, pal);
		}

		// 6. Connect adjacent Treehouses around the outer Canopy Ring (pass-through node-to-node network!)
		for (int i = 0; i < treeCount; i++) {
			int[] a = treeCoords[i];
			int[] b = treeCoords[(i + 1) % treeCount];
			double d = Math.hypot(b[0] - a[0], b[2] - a[2]);
			if (d >= 11.0 && d <= 30.0) {
				buildCanopyBridge(level, a[0], a[1], a[2], b[0], b[1], b[2], Math.max(a[3], b[3]) + 2, pal);
			}
		}
		refreshConnectedBlocks(level, cx - 32, baseDeckY, cz - 32, cx + 32, canopyY + 12, cz + 32);
	}

	private static void buildCanopyBridge(ServerLevel level, int x1, int y1, int z1, int x2, int y2, int z2, int targetHalfW, AgePalette.BlockPalette pal) {
		double dist = Math.hypot(x2 - x1, z2 - z1);
		int steps = Math.max(1, (int) Math.ceil(dist * 1.4)); // Oversample so diagonal walkways have ZERO gaps!
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState fence = pal.fenceBlock().defaultBlockState();
		BlockState light = pal.lanternBlock().defaultBlockState();

		double perpX = -(z2 - z1) / Math.max(1.0, dist);
		double perpZ = (x2 - x1) / Math.max(1.0, dist);

		int startStep = (int) Math.ceil(5.5 * 1.4);
		int endStep = Math.max(startStep + 1, (int) Math.floor((dist - targetHalfW) * 1.4));

		// Pass 1: Lay clean solid 3-wide walkway floor & clear headroom
		for (int s = startStep; s <= endStep; s++) {
			double frac = s / (double) steps;
			double t = (double) (s - startStep) / Math.max(1.0, endStep - startStep);
			int bx = x1 + (int) Math.round((x2 - x1) * frac);
			int bz = z1 + (int) Math.round((z2 - z1) * frac);
			int by = y1 + (int) Math.round(t * (y2 - y1));

			for (int w = -1; w <= 1; w++) {
				int rx = bx + (int) Math.round(perpX * w);
				int rz = bz + (int) Math.round(perpZ * w);
				level.setBlock(new BlockPos(rx, by, rz), plank, 2);
				for (int dy = 1; dy <= 3; dy++) level.setBlock(new BlockPos(rx, by + dy, rz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		// Pass 2: Place outer rails strictly outside the 3-wide walkway so fences NEVER block walking!
		for (int s = startStep + 1; s <= endStep - 1; s++) {
			double frac = s / (double) steps;
			double t = (double) (s - startStep) / Math.max(1.0, endStep - startStep);
			int bx = x1 + (int) Math.round((x2 - x1) * frac);
			int bz = z1 + (int) Math.round((z2 - z1) * frac);
			int by = y1 + (int) Math.round(t * (y2 - y1));
			for (int w : new int[]{-2, 2}) {
				int rx = bx + (int) Math.round(perpX * w);
				int rz = bz + (int) Math.round(perpZ * w);
				if (level.getBlockState(new BlockPos(rx, by, rz)).isAir()) {
					level.setBlock(new BlockPos(rx, by, rz), plank, 2);
					level.setBlock(new BlockPos(rx, by + 1, rz), fence, 2);
				}
			}
			if (s == (startStep + endStep) / 2) {
				int lx = bx + (int) Math.round(perpX * 2);
				int lz = bz + (int) Math.round(perpZ * 2);
				level.setBlock(new BlockPos(lx, by + 2, lz), light, 2);
			}
		}
	}

	// =========================================================================
	// 4. WILD BIOME-APPROPRIATE ANCIENT RUINS (GROUNDED WITH INTERIORS & LOOT)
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
		for (int dy = 1; dy <= 3; dy++) {
			level.setBlock(base.offset(0, dy, 7), Blocks.AIR.defaultBlockState(), 2);
			level.setBlock(base.offset(0, dy, 6), Blocks.AIR.defaultBlockState(), 2);
		}
		level.setBlock(base.offset(0, 1, 0), pal.lightBlock().defaultBlockState(), 2);
		placeRuinLootChest(level, base.offset(0, 1, -2), cfg, r);
	}

	private static void buildWeatheredWatchtowerRuin(ServerLevel level, BlockPos base, AgePalette.BlockPalette pal, AgeConfig cfg, Random r) {
		BlockState stone = pal.buildStone().defaultBlockState();
		BlockState polished = pal.buildPolished().defaultBlockState();
		BlockState pillar = pal.buildPillar().defaultBlockState();
		int towerH = 11;

		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				fillFoundationDown(level, base.getX() + dx, base.getY(), base.getZ() + dz, pal.primaryStoneState(), 12);
				level.setBlock(base.offset(dx, 0, dz), polished, 2);
				boolean wall = Math.abs(dx) == 3 || Math.abs(dz) == 3;
				boolean corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
				for (int dy = 1; dy <= towerH + 1; dy++) {
					if (!wall) {
						level.setBlock(base.offset(dx, dy, dz), (dy == 5 || dy == towerH) ? pal.plankBlock().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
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
		placeDoor(level, base.offset(0, 1, 3), Direction.NORTH, pal.doorBlock());
		// Continuous Interior Ladder climbing cleanly Floor 1 -> Floor 2 -> Crenellated Rooftop!
		for (int dy = 1; dy <= towerH; dy++) {
			level.setBlock(base.offset(-2, dy, -2), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST), 2);
		}
		level.setBlock(base.offset(-2, towerH + 1, -2), Blocks.AIR.defaultBlockState(), 2);
		level.setBlock(base.offset(0, 4, 0), pal.lightBlock().defaultBlockState(), 2);
		level.setBlock(base.offset(0, towerH + 1, 0), pal.lightBlock().defaultBlockState(), 2);
		placeRuinLootChest(level, base.offset(1, 6, -1), cfg, r); // Reward waiting upstairs on Floor 2!
		applyPostCivWeathering(level, base.getX(), base.getY(), base.getZ(), 5, towerH + 2, r);
	}

	/**
	 * URU Ae'gura / D'ni Cavern Inspired Split-Slit Monolithic Tower (Photo 3!):
	 * Tall tapered monolithic stone tower split down the middle by a glowing vertical skylight slit,
	 * approached by a cyan-lantern bollard promenade!
	 */
	private static void buildDniSplitMonolithRuin(ServerLevel level, BlockPos base, AgePalette.BlockPalette pal, AgeConfig cfg, Random r) {
		BlockState stone = Blocks.TUFF_BRICKS.defaultBlockState();
		BlockState trim = Blocks.POLISHED_TUFF.defaultBlockState();
		BlockState copper = Blocks.COPPER_BLOCK.waxed().weathered().defaultBlockState();
		BlockState glow = pal.lightBlock().defaultBlockState();
		BlockState glassFloor = pal.glassBlock().defaultBlockState();
		int towerH = 22;

		for (int y = 0; y <= towerH; y++) {
			int halfW = (y < 6) ? 5 : (y < 14 ? 4 : 3);
			int halfD = (y < 8) ? 4 : 3;
			boolean isFloorLevel = (y == 0 || y == 8 || y == 15 || y == towerH);
			for (int dx = -halfW; dx <= halfW; dx++) {
				for (int dz = -halfD; dz <= halfD; dz++) {
					if (y == 0) fillFoundationDown(level, base.getX() + dx, base.getY(), base.getZ() + dz, Blocks.DEEPSLATE.defaultBlockState(), 14);
					boolean wall = Math.abs(dx) == halfW || Math.abs(dz) == halfD;
					// Iconic dramatic split-in-half vertical skylight running up the center facade!
					boolean centerSlit = (dx == 0 && y >= 1 && y <= towerH - 3);
					if (isFloorLevel) {
						// SOLID WALKABLE FLOORS! World-tinted glass bridges the central split so players NEVER fall through!
						if (dx == 0) {
							level.setBlock(base.offset(dx, y, dz), (y == towerH && Math.abs(dz) == halfD) ? copper : glassFloor, 2);
						} else {
							level.setBlock(base.offset(dx, y, dz), (y == towerH && Math.abs(dx) <= 1) ? copper : trim, 2);
						}
					} else if (centerSlit) {
						// Keep open glass-lit skylight on exterior walls while keeping doorway (y=1..3, dz=halfD) completely open!
						boolean frontDoorway = (dz == halfD && y >= 1 && y <= 3);
						if (frontDoorway) {
							level.setBlock(base.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), 2);
						} else if (wall) {
							level.setBlock(base.offset(dx, y, dz), (y % 4 == 0) ? glow : glassFloor, 2);
						} else {
							level.setBlock(base.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), 2);
						}
					} else if (wall) {
						level.setBlock(base.offset(dx, y, dz), (y % 5 == 0) ? trim : stone, 2);
					} else {
						level.setBlock(base.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		// Ensure ground floor entrance is wide (3-wide) and completely open!
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = 1; dy <= 3; dy++) {
				level.setBlock(base.offset(dx, dy, 4), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		// Interior ladder up through all 3 vaulted chambers + glass-bridged skylight balconies + Relic Chest on Floor 2!
		for (int dy = 1; dy <= 15; dy++) {
			level.setBlock(base.offset(-2, dy, -2), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST), 2);
		}
		level.setBlock(base.offset(-2, 16, -2), Blocks.AIR.defaultBlockState(), 2);
		level.setBlock(base.offset(-2, 17, -2), Blocks.AIR.defaultBlockState(), 2);
		// Warm interior glow lamps on every chamber
		level.setBlock(base.offset(0, 7, 0), glow, 2);
		level.setBlock(base.offset(0, 14, 0), glow, 2);
		level.setBlock(base.offset(0, 21, 0), glow, 2);
		placeRuinLootChest(level, base.offset(2, 9, 0), cfg, r);

		// Curved lantern bollard approach promenade!
		for (int dz = 5; dz <= 12; dz++) {
			for (int dx = -2; dx <= 2; dx++) {
				fillFoundationDown(level, base.getX() + dx, base.getY(), base.getZ() + dz, Blocks.DEEPSLATE.defaultBlockState(), 10);
				level.setBlock(base.offset(dx, 0, dz), dx == 0 ? glassFloor : trim, 2);
				for (int dy = 1; dy <= 5; dy++) level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
			}
			if (dz % 3 == 0) {
				level.setBlock(base.offset(-2, 1, dz), stone, 2);
				level.setBlock(base.offset(-2, 2, dz), glow, 2);
				level.setBlock(base.offset(2, 1, dz), stone, 2);
				level.setBlock(base.offset(2, 2, dz), glow, 2);
			}
		}
		if (cfg.isRuinedCivilization()) {
			applyPostCivWeathering(level, base.getX(), base.getY(), base.getZ(), 8, towerH + 1, r);
		}
	}

	/**
	 * URU Gahreesen Inspired Tapered Brutalist Fortress Bastion (Photo 4!):
	 * Heavy sloped stone silhouette, copper roof finials, mirrored entrance doors, interior 2-story vault!
	 */
	private static void buildGahreesenBastionRuin(ServerLevel level, BlockPos base, AgePalette.BlockPalette pal, AgeConfig cfg, Random r) {
		BlockState stone = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
		BlockState brick = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
		BlockState copper = Blocks.COPPER_BLOCK.waxed().unaffected().defaultBlockState();
		int h = 13;

		for (int y = 0; y <= h; y++) {
			int rad = (y < 4) ? 5 : (y < 9 ? 4 : 3);
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					if (y == 0) fillFoundationDown(level, base.getX() + dx, base.getY(), base.getZ() + dz, Blocks.DEEPSLATE.defaultBlockState(), 12);
					boolean wall = Math.abs(dx) == rad || Math.abs(dz) == rad;
					boolean corner = Math.abs(dx) == rad && Math.abs(dz) == rad;
					if (y == 0 || y == 6 || y == h) {
						level.setBlock(base.offset(dx, y, dz), (y == h && corner) ? copper : stone, 2);
					} else if (wall) {
						level.setBlock(base.offset(dx, y, dz), corner ? stone : brick, 2);
					} else {
						level.setBlock(base.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		// Mirrored heavy double doors on South entrance + recessed stone frame
		placeDoubleDoor(level, base.offset(0, 1, 5), Direction.NORTH, pal.doorBlock());
		// Clean interior ladder up to Upper Observatory Vault & Roof Deck!
		for (int dy = 1; dy <= h; dy++) {
			level.setBlock(base.offset(-2, dy, -2), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST), 2);
		}
		level.setBlock(base.offset(-2, h + 1, -2), Blocks.AIR.defaultBlockState(), 2);
		// Copper lightning-rod / finial crowns on roof corners (Photo 4!)
		for (int[] c : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
			level.setBlock(base.offset(c[0], h + 1, c[1]), copper, 2);
			level.setBlock(base.offset(c[0], h + 2, c[1]), Blocks.LIGHTNING_ROD.waxed().unaffected().defaultBlockState(), 2);
		}
		level.setBlock(base.offset(0, 5, 0), pal.lightBlock().defaultBlockState(), 2);
		level.setBlock(base.offset(0, 11, 0), pal.lightBlock().defaultBlockState(), 2);
		placeRuinLootChest(level, base.offset(0, 7, -1), cfg, r);
		if (cfg.isRuinedCivilization()) {
			applyPostCivWeathering(level, base.getX(), base.getY(), base.getZ(), 7, h + 2, r);
		}
	}

	private static void buildObservatoryDomeRuin(ServerLevel level, BlockPos base, AgePalette.BlockPalette pal, AgeConfig cfg, Random r) {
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
						if (dy <= 2 && Math.abs(dx) <= 1 && dz > 0) continue;
						boolean rib = (dx == 0 || dz == 0 || dy == 1);
						level.setBlock(base.offset(dx, dy, dz), rib ? stone : glass, 2);
					}
				}
			}
		}
		level.setBlock(base.offset(0, 1, 0), pal.buildPillar().defaultBlockState(), 2);
		level.setBlock(base.offset(0, 2, 0), light, 2);
		placeRuinLootChest(level, base.offset(0, 1, -2), cfg, r);
	}

	static void placeRuinLootChest(ServerLevel level, BlockPos chestPos, AgeConfig cfg, Random r) {
		level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
			chest.setItem(0, new ItemStack(Items.LAPIS_LAZULI, 4 + r.nextInt(6)));
			chest.setItem(1, new ItemStack(Items.GOLD_INGOT, 2 + r.nextInt(4)));
			chest.setItem(2, new ItemStack(ReltoItems.BLANK_LINKING_BOOK, 1));
			if (cfg.resourceAbundance() >= 55) {
				chest.setItem(3, new ItemStack(Items.AMETHYST_SHARD, 3 + r.nextInt(5)));
				chest.setItem(4, new ItemStack(Items.DIAMOND, 1 + r.nextInt(2)));
			}
			AgeConfig.DiscoverySite disc = cfg.resolveMajorDiscovery();
			if (disc != null && r.nextFloat() < 0.70f) {
				chest.setItem(5, com.relto.registry.BookDataHelper.createExplorerNote(disc));
			}
			if (r.nextFloat() < 0.30f) {
				chest.setItem(6, com.relto.registry.BookDataHelper.createReltoPage(ReltoPageType.randomPage(r)));
			}
		}
	}

	/**
	 * Post-Civilization Decay & Overgrowth Engine:
	 * Ages intact towns, monoliths, harbors, mines, and bridges with cracked/mossy stone,
	 * missing roof tiles, hanging cobwebs, mossy overgrowth, and extinguished fires!
	 */
	public static void applyPostCivWeathering(ServerLevel level, int cx, int baseY, int cz, int radius, int maxH, Random r) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				if (dx * dx + dz * dz > radius * radius) continue;
				for (int dy = 0; dy <= maxH; dy++) {
					p.set(cx + dx, baseY + dy, cz + dz);
					BlockState st = level.getBlockState(p);
					if (st.isAir()) continue;
					if (st.is(Blocks.STONE_BRICKS)) {
						int roll = r.nextInt(10);
						if (roll < 3) level.setBlock(p, Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 2);
						else if (roll < 5) level.setBlock(p, Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 2);
					} else if (st.is(Blocks.DEEPSLATE_BRICKS) && r.nextInt(4) == 0) {
						level.setBlock(p, Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState(), 2);
					} else if (st.is(Blocks.COBBLESTONE) && r.nextInt(3) == 0) {
						level.setBlock(p, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
					} else if (st.is(Blocks.TUFF_BRICKS) && r.nextInt(5) == 0) {
						level.setBlock(p, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
					} else if (st.is(Blocks.CAMPFIRE)) {
						// Dead cold chimneys & hearths in abandoned Post-Civ worlds!
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (dy >= 4 && (st.getBlock() instanceof StairBlock) && r.nextInt(9) == 0) {
						// Occasional weathered hole in roofs!
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (dy >= 2 && dy <= 4 && st.isSolidRender() && r.nextInt(38) == 0) {
						BlockPos beside = p.below();
						if (level.getBlockState(beside).isAir()) {
							level.setBlock(beside, Blocks.COBWEB.defaultBlockState(), 2);
						}
					} else if (dy >= 1 && st.isSolidRender() && r.nextInt(28) == 0 && level.getBlockState(p.above()).isAir()) {
						level.setBlock(p.above(), Blocks.MOSS_CARPET.defaultBlockState(), 2);
					}
				}
			}
		}
	}

	// =========================================================================
	// HELPERS
	// =========================================================================

	static void placeDoor(ServerLevel level, BlockPos lowerPos, Direction facing, Block doorBlock) {
		BlockState base = doorBlock.defaultBlockState().setValue(DoorBlock.FACING, facing);
		level.setBlock(lowerPos, base.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2);
		level.setBlock(lowerPos.above(), base.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
	}

	/**
	 * Places a true mirrored double door (LEFT hinge on leftPos, RIGHT hinge on leftPos.relative(facing.getClockWise()))
	 * so both handles meet cleanly in the center and swing open symmetrically!
	 */
	public static void placeDoubleDoor(ServerLevel level, BlockPos leftPos, Direction facing, Block doorBlock) {
		BlockPos rightPos = leftPos.relative(facing.getClockWise());
		BlockState left = doorBlock.defaultBlockState()
			.setValue(DoorBlock.FACING, facing)
			.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
		BlockState right = doorBlock.defaultBlockState()
			.setValue(DoorBlock.FACING, facing)
			.setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT);
		level.setBlock(leftPos, left.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2);
		level.setBlock(leftPos.above(), left.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
		level.setBlock(rightPos, right.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2);
		level.setBlock(rightPos.above(), right.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
	}

	private static void placeBed(ServerLevel level, BlockPos footPos, Direction facing) {
		BlockPos headPos = footPos.relative(facing);
		if (level.getBlockState(footPos).isAir() && level.getBlockState(headPos).isAir()) {
			BlockState bed = Blocks.BED.blue().defaultBlockState().setValue(BedBlock.FACING, facing);
			level.setBlock(footPos, bed.setValue(BedBlock.PART, BedPart.FOOT), 2);
			level.setBlock(headPos, bed.setValue(BedBlock.PART, BedPart.HEAD), 2);
		}
	}

	private static boolean overlapsAny(Box2D c, List<Box2D> existing, int pad) {
		for (Box2D b : existing) {
			if (c.overlaps(b, pad)) return true;
		}
		return false;
	}

	static Direction directionFromDelta(int dx, int dz) {
		if (Math.abs(dx) >= Math.abs(dz)) return dx >= 0 ? Direction.EAST : Direction.WEST;
		return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
	}

	private static Direction directionToward(int fromX, int fromZ, int toX, int toZ) {
		return directionFromDelta(toX - fromX, toZ - fromZ);
	}

	public static int computeSafeGroundY(ServerLevel level, int x, int z) {
		if (level.getChunkSource().getGenerator() instanceof AgeChunkGenerator gen) {
			return Math.max(AgeChunkGenerator.SEA_LEVEL + 2, gen.computeSurfaceY(x, z));
		}
		int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		return Math.max(AgeChunkGenerator.SEA_LEVEL + 2, h);
	}

	static void fillFoundationDown(ServerLevel level, int x, int topY, int z, BlockState fill, int maxDepth) {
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
