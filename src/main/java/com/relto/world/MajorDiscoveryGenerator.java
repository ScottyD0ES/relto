package com.relto.world;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import com.relto.age.AgeState;
import com.relto.age.ReltoSavedData;
import com.relto.registry.BookDataHelper;
import com.relto.registry.ReltoBlocks;
import com.relto.registry.ReltoItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.Random;

/**
 * Generates rare, environment-matched Major Discoveries (dungeons & vaults) and Lost Age landmarks:
 * 1. Forsaken Citadel (walled stone castle with 4 corner towers, gatehouse, courtyard, 3-story Keep & Evoker/Brute boss)
 * 2. Sunken Ziggurat (stepped desert/volcanic pyramid with torchlit sanctum & Wither/Blaze warden)
 * 3. Sea Bastion (prismarine ocean fortress with corner beacons, Guardians & Elder Guardian boss)
 * 4. Astral Keep (floating purpur/obsidian sky-citadel with Shulkers & Endermen)
 * 5. Abandoned Scribe's Vault (peaceful moss-draped D'ni scholar archive for Sanctuary Ages)
 *
 * Every Major Discovery houses a Vault Bookstand holding a Pre-Defined Lost Age Descriptive Book
 * plus a Boss Treasury Chest containing an Age Stabilizer Crystal and high-tier treasure!
 */
public final class MajorDiscoveryGenerator {
	private MajorDiscoveryGenerator() {}

	public static void buildDiscoveryOrLostLandmarks(ServerLevel level, AgeState state) {
		AgeConfig cfg = state.getConfig();
		AgePalette.BlockPalette pal = AgePalette.resolveBlocks(cfg);

		// If the player IS inside a Pre-Defined Lost Age, build its signature thematic treasure vaults!
		if (cfg.isLostAge()) {
			buildLostAgeSignatureLandmarks(level, cfg, pal);
			return;
		}

		// Otherwise check whether this Age's environment rolled a rare Major Discovery!
		AgeConfig.DiscoverySite site = cfg.resolveMajorDiscovery();
		if (site == null || site.type() == MajorDiscoveryType.NONE) return;

		Random rand = new Random(cfg.seed() ^ 0xCAFEBABE1337L);
		ItemStack rewardBook = mintLostAgeBook(level, site.rewardBook(), cfg.seed() ^ 0x7777AAAA1111L);

		switch (site.type()) {
			case FORSAKEN_CITADEL -> buildForsakenCitadel(level, site.x(), site.z(), cfg, pal, rewardBook, rand);
			case SUNKEN_ZIGGURAT -> buildSunkenZiggurat(level, site.x(), site.z(), cfg, pal, rewardBook, rand);
			case SEA_BASTION -> buildSeaBastion(level, site.x(), site.z(), cfg, pal, rewardBook, rand);
			case ASTRAL_KEEP -> buildAstralKeep(level, site.x(), site.z(), cfg, pal, rewardBook, rand);
			case SCRIBES_VAULT -> buildScribesVault(level, site.x(), site.z(), cfg, pal, rewardBook, rand);
			case NONE -> {}
		}
	}

	/**
	 * Registers a brand-new Lost Age in ReltoSavedData and mints its ornate Descriptive Book ready to pick up!
	 */
	private static ItemStack mintLostAgeBook(ServerLevel level, LostAgePreset preset, long seed) {
		ReltoSavedData data = ReltoSavedData.get(level.getServer());
		AgeConfig lostCfg = AgeConfig.createLostAge(preset, seed);
		AgeState lostState = data.createAge(lostCfg, level.getServer().overworld().getGameTime());
		AgeManager.getOrCreateAgeLevel(level.getServer(), lostState);
		return BookDataHelper.createDescriptiveBook(lostState.getAgeId(), lostCfg);
	}

	// =========================================================================
	// 1. FORSAKEN CITADEL — 29x29 Walled Castle, 4 Corner Towers & 3-Story Keep
	// =========================================================================

	private static void buildForsakenCitadel(
		ServerLevel level, int cx, int cz, AgeConfig cfg, AgePalette.BlockPalette pal, ItemStack rewardBook, Random r
	) {
		int y0 = AgeStructureGenerator.computeSafeGroundY(level, cx, cz);
		BlockState stone = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
		BlockState stoneAlt = Blocks.STONE_BRICKS.defaultBlockState();
		BlockState cracked = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
		BlockState polished = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
		BlockState floor = Blocks.COBBLESTONE.defaultBlockState();
		BlockState plank = pal.plankBlock().defaultBlockState();
		BlockState bars = Blocks.IRON_BARS.defaultBlockState();
		BlockState lantern = Blocks.SOUL_LANTERN.defaultBlockState();
		BlockState banner = Blocks.BANNER.red().defaultBlockState();

		// 1. Level & Ground the 29x29 Courtyard Footprint
		for (int dx = -14; dx <= 14; dx++) {
			for (int dz = -14; dz <= 14; dz++) {
				fillDown(level, cx + dx, y0, cz + dz, Blocks.DEEPSLATE.defaultBlockState(), 18);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), ((dx + dz) & 1) == 0 ? floor : stoneAlt, 2);
				for (int dy = 1; dy <= 18; dy++) {
					level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		// 2. Outer Curtain Wall (radius 13..14, height 7) with walkable battlements & crenellations
		for (int dx = -14; dx <= 14; dx++) {
			for (int dz = -14; dz <= 14; dz++) {
				int ax = Math.abs(dx), az = Math.abs(dz);
				boolean outer = (ax == 14 || az == 14);
				boolean walkway = (ax == 13 || az == 13);
				if (!outer && !walkway) continue;

				// South Gatehouse Arch opening (dx in -2..2, dz in 13..14, dy in 1..4)
				boolean gateOpening = (dz >= 13 && ax <= 2);

				for (int dy = 1; dy <= 7; dy++) {
					if (gateOpening && dy <= 4) {
						if (dz == 14 && dy == 4) {
							level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), bars, 2);
						}
						continue;
					}
					if (outer || dy <= 6) {
						BlockState b = (r.nextInt(7) == 0) ? cracked : (dy == 6 ? polished : stone);
						level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), b, 2);
					}
				}
				// Crenellations on outer rim
				if (outer && ((dx + dz) & 1) == 0) {
					level.setBlock(new BlockPos(cx + dx, y0 + 8, cz + dz), stone, 2);
				}
			}
		}

		// Gatehouse flanking pillars, torches & weathered stone entry causeway!
		for (int sx : new int[]{-3, 3}) {
			for (int dy = 1; dy <= 10; dy++) {
				level.setBlock(new BlockPos(cx + sx, y0 + dy, cz + 14), polished, 2);
			}
			level.setBlock(new BlockPos(cx + sx, y0 + 11, cz + 14), lantern, 2);
			level.setBlock(new BlockPos(cx + sx, y0 + 4, cz + 15), banner, 2);
		}
		for (int dz = 15; dz <= 20; dz++) {
			for (int dx = -2; dx <= 2; dx++) {
				fillDown(level, cx + dx, y0, cz + dz, Blocks.COBBLESTONE.defaultBlockState(), 14);
				BlockState road = (Math.abs(dx) == 2) ? polished : (r.nextInt(4) == 0 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : floor);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), road, 2);
				for (int dy = 1; dy <= 5; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
			if (dz == 17 || dz == 20) {
				level.setBlock(new BlockPos(cx - 2, y0 + 1, cz + dz), Blocks.STONE_BRICK_WALL.defaultBlockState(), 2);
				level.setBlock(new BlockPos(cx + 2, y0 + 1, cz + dz), Blocks.STONE_BRICK_WALL.defaultBlockState(), 2);
				level.setBlock(new BlockPos(cx - 2, y0 + 2, cz + dz), lantern, 2);
				level.setBlock(new BlockPos(cx + 2, y0 + 2, cz + dz), lantern, 2);
			}
		}
		// Subtle ancient cobwebs tucked in courtyard corners
		level.setBlock(new BlockPos(cx - 10, y0 + 1, cz - 10), Blocks.COBWEB.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 10, y0 + 1, cz - 10), Blocks.COBWEB.defaultBlockState(), 2);

		// 3. Four 5x5 Crenellated Corner Watchtowers (height 12) — FULLY CONNECTED to outer wall-walk & courtyard!
		int[][] corners = {{-13, -13}, {13, -13}, {-13, 13}, {13, 13}};
		for (int[] c : corners) {
			int inX = -Integer.signum(c[0]); // +1 for West towers, -1 for East towers (points toward castle center)
			int inZ = -Integer.signum(c[1]); // +1 for North towers, -1 for South towers

			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
					for (int dy = 1; dy <= 12; dy++) {
						BlockPos p = new BlockPos(cx + c[0] + dx, y0 + dy, cz + c[1] + dz);
						if (dy == 6 || dy == 11) {
							level.setBlock(p, wall ? polished : plank, 2);
						} else if (dy == 12) {
							if (wall && ((dx + dz) & 1) == 0) level.setBlock(p, stone, 2);
						} else if (wall) {
							boolean slit = (dy == 3 || dy == 8) && (dx == 0 || dz == 0);
							level.setBlock(p, slit ? bars : stone, 2);
						} else {
							level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
						}
					}
				}
			}
			level.setBlock(new BlockPos(cx + c[0], y0 + 12, cz + c[1]), lantern, 2);

			// Real Hinged Doors at Battlement Level (y0 + 7..8) on BOTH outer curtain wall sides so you can walk 360° around the entire castle wall!
			Direction dirAlongX = (inX > 0) ? Direction.EAST : Direction.WEST;
			Direction dirAlongZ = (inZ > 0) ? Direction.SOUTH : Direction.NORTH;
			BlockPos wallDoorX = new BlockPos(cx + c[0] + inX * 2, y0 + 7, cz + c[1]);
			BlockPos wallDoorZ = new BlockPos(cx + c[0], y0 + 7, cz + c[1] + inZ * 2);
			placeDoor(level, wallDoorX, dirAlongX.getOpposite(), pal.doorBlock());
			placeDoor(level, wallDoorZ, dirAlongZ.getOpposite(), pal.doorBlock());
			// Ensure seamless walkable floor & headroom right outside both battlement doors!
			level.setBlock(wallDoorX.below(), polished, 2);
			level.setBlock(wallDoorZ.below(), polished, 2);
			level.setBlock(wallDoorX.relative(dirAlongX), Blocks.AIR.defaultBlockState(), 2);
			level.setBlock(wallDoorX.relative(dirAlongX).above(), Blocks.AIR.defaultBlockState(), 2);
			level.setBlock(wallDoorZ.relative(dirAlongZ), Blocks.AIR.defaultBlockState(), 2);
			level.setBlock(wallDoorZ.relative(dirAlongZ).above(), Blocks.AIR.defaultBlockState(), 2);

			// Real Hinged Ground-Floor Door facing the Courtyard so you can walk straight into every corner turret!
			BlockPos groundDoor = new BlockPos(cx + c[0] + inX * 2, y0 + 1, cz + c[1]);
			placeDoor(level, groundDoor, dirAlongX.getOpposite(), pal.doorBlock());
			level.setBlock(groundDoor.relative(dirAlongX), Blocks.AIR.defaultBlockState(), 2);
			level.setBlock(groundDoor.relative(dirAlongX).above(), Blocks.AIR.defaultBlockState(), 2);

			// Interior Tower Ladder tucked neatly in the outer corner (never blocking doors!) with clean floor hatches!
			int lx = cx + c[0] - inX;
			int lz = cz + c[1] - inZ;
			Direction ladderFace = (inZ > 0) ? Direction.SOUTH : Direction.NORTH;
			for (int dy = 1; dy <= 11; dy++) {
				level.setBlock(new BlockPos(lx, y0 + dy, lz),
					Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, ladderFace), 2);
			}
			level.setBlock(new BlockPos(lx, y0 + 12, lz), Blocks.AIR.defaultBlockState(), 2);

			// Give every corner watchtower real guardroom purpose (guard supply barrels, firing bench, hanging lantern & roof brazier!)
			level.setBlock(new BlockPos(cx + c[0] + inX, y0 + 1, cz + c[1] - inZ), Blocks.BARREL.defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx + c[0], y0 + 4, cz + c[1]), lantern, 2);
			level.setBlock(new BlockPos(cx + c[0] + inX, y0 + 7, cz + c[1] - inZ), Blocks.BARREL.defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx + c[0], y0 + 9, cz + c[1]), lantern, 2);
			level.setBlock(new BlockPos(cx + c[0], y0 + 12, cz + c[1]), Blocks.SOUL_CAMPFIRE.defaultBlockState(), 2);
		}

		// Ensure unbroken wall-walk passage above the South Gatehouse (dz == 13, y0 + 7..8)
		for (int dx = -10; dx <= 10; dx++) {
			level.setBlock(new BlockPos(cx + dx, y0 + 6, cz + 13), polished, 2);
			level.setBlock(new BlockPos(cx + dx, y0 + 7, cz + 13), Blocks.AIR.defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx + dx, y0 + 8, cz + 13), Blocks.AIR.defaultBlockState(), 2);
		}

		// Courtyard Stone Staircases up to the West & East Protection Walls (so you can run right up onto the battlements!)
		for (int step = 1; step <= 6; step++) {
			int sz = cz - 3 + step;
			// West courtyard wall-stair
			level.setBlock(new BlockPos(cx - 12, y0 + step, sz),
				Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH), 2);
			for (int fillY = 1; fillY < step; fillY++) level.setBlock(new BlockPos(cx - 12, y0 + fillY, sz), stone, 2);
			for (int clr = 1; clr <= 3; clr++) level.setBlock(new BlockPos(cx - 12, y0 + step + clr, sz), Blocks.AIR.defaultBlockState(), 2);
			// East courtyard wall-stair
			level.setBlock(new BlockPos(cx + 12, y0 + step, sz),
				Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH), 2);
			for (int fillY = 1; fillY < step; fillY++) level.setBlock(new BlockPos(cx + 12, y0 + fillY, sz), stone, 2);
			for (int clr = 1; clr <= 3; clr++) level.setBlock(new BlockPos(cx + 12, y0 + step + clr, sz), Blocks.AIR.defaultBlockState(), 2);
		}

		// 4. Grand 11x11 3-Story Central Keep (height 15)
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				boolean wall = Math.abs(dx) == 5 || Math.abs(dz) == 5;
				boolean corner = Math.abs(dx) == 5 && Math.abs(dz) == 5;
				for (int dy = 1; dy <= 15; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == 5 || dy == 10 || dy == 14) {
						level.setBlock(p, wall ? polished : plank, 2);
					} else if (dy == 15) {
						if (wall && ((dx + dz) & 1) == 0) level.setBlock(p, stone, 2);
					} else if (wall) {
						boolean window = (dy == 3 || dy == 7 || dy == 12) && (Math.abs(dx) == 2 || Math.abs(dz) == 2);
						level.setBlock(p, corner ? polished : (window ? bars : (r.nextInt(6) == 0 ? cracked : stone)), 2);
					} else {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}

		// Properly Mirrored Keep Double Entrance Doors (LEFT + RIGHT hinges!) facing South toward Gatehouse!
		placeDoubleDoor(level, new BlockPos(cx, y0 + 1, cz + 5), Direction.NORTH, pal.doorBlock());
		level.setBlock(new BlockPos(cx - 2, y0 + 3, cz + 6), banner, 2);
		level.setBlock(new BlockPos(cx + 3, y0 + 3, cz + 6), banner, 2);

		// Interior Walkable Staircases climbing Floor 1 -> Floor 2 -> Floor 3 with FULL 4-block headroom stairwell cutouts!
		for (int step = 1; step <= 5; step++) {
			int z1 = cz - 3 + step;
			// Clear full 4-block stairwell opening cleanly through Floor 2 deck (y0 + 5) so stairs are NEVER blocked!
			for (int clr = step + 1; clr <= 8; clr++) {
				level.setBlock(new BlockPos(cx - 4, y0 + clr, z1), Blocks.AIR.defaultBlockState(), 2);
			}
			level.setBlock(new BlockPos(cx - 4, y0 + step, z1),
				Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH), 2);
			for (int fillY = 1; fillY < step; fillY++) {
				level.setBlock(new BlockPos(cx - 4, y0 + fillY, z1), stone, 2);
			}

			int z2 = cz + 3 - step;
			// Clear full 4-block stairwell opening cleanly through Floor 3 deck (y0 + 10)!
			for (int clr = 5 + step + 1; clr <= 13; clr++) {
				level.setBlock(new BlockPos(cx + 4, y0 + clr, z2), Blocks.AIR.defaultBlockState(), 2);
			}
			level.setBlock(new BlockPos(cx + 4, y0 + 5 + step, z2),
				Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH), 2);
			for (int fillY = 6; fillY < 5 + step; fillY++) {
				level.setBlock(new BlockPos(cx + 4, y0 + fillY, z2), stone, 2);
			}
		}
		// Keep interior chandeliers
		level.setBlock(new BlockPos(cx, y0 + 4, cz), lantern, 2);
		level.setBlock(new BlockPos(cx, y0 + 9, cz), lantern, 2);
		level.setBlock(new BlockPos(cx, y0 + 13, cz), Blocks.SEA_LANTERN.defaultBlockState(), 2);

		// Floor 1 Multi-Room Layout: Central Great Hall corridor + Partitioned East Armory & Guardroom!
		for (int dz = -3; dz <= 4; dz++) {
			level.setBlock(new BlockPos(cx, y0 + 1, cz + dz), Blocks.CARPET.red().defaultBlockState(), 2);
		}
		// Interior stone partition wall dividing East Armory Wing (dx == 2, dz = -4..2) with open arched doorway at dz == 0
		for (int dz = -4; dz <= 2; dz++) {
			for (int dy = 1; dy <= 4; dy++) {
				if (dz == 0 && dy <= 3) continue;
				level.setBlock(new BlockPos(cx + 2, y0 + dy, cz + dz), (dy == 4 ? polished : stoneAlt), 2);
			}
		}
		level.setBlock(new BlockPos(cx + 4, y0 + 1, cz - 3), Blocks.ANVIL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 4, y0 + 1, cz - 2), Blocks.GRINDSTONE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 4, y0 + 1, cz - 1), Blocks.BLAST_FURNACE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 4, y0 + 1, cz + 1), Blocks.BARREL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 4, y0 + 1, cz + 2), Blocks.BARREL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 3, y0 + 4, cz - 1), lantern, 2);
		// North Hearth inside Great Hall
		level.setBlock(new BlockPos(cx, y0 + 1, cz - 4), Blocks.CAMPFIRE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 1, y0 + 1, cz - 4), polished, 2);
		level.setBlock(new BlockPos(cx + 1, y0 + 1, cz - 4), polished, 2);

		// Floor 2 Multi-Room Layout: Warlord Throne Hall + Partitioned West Scholar Archive!
		for (int dz = -2; dz <= 3; dz++) {
			level.setBlock(new BlockPos(cx, y0 + 6, cz + dz), Blocks.CARPET.red().defaultBlockState(), 2);
		}
		// Partition dividing West Scholar Study (dx == -2, dz = -4..0) with open arched doorway at dz == -1
		for (int dz = -4; dz <= 0; dz++) {
			for (int dy = 6; dy <= 9; dy++) {
				if (dz == -1 && dy <= 8) continue;
				level.setBlock(new BlockPos(cx - 2, y0 + dy, cz + dz), (dy == 9 ? polished : stoneAlt), 2);
			}
		}
		level.setBlock(new BlockPos(cx, y0 + 6, cz - 4), Blocks.GOLD_BLOCK.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx, y0 + 7, cz - 4), pal.buildStair().defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH), 2);
		level.setBlock(new BlockPos(cx - 1, y0 + 6, cz - 4), polished, 2);
		level.setBlock(new BlockPos(cx + 1, y0 + 6, cz - 4), polished, 2);
		level.setBlock(new BlockPos(cx - 1, y0 + 7, cz - 4), banner, 2);
		level.setBlock(new BlockPos(cx + 1, y0 + 7, cz - 4), banner, 2);
		for (int dz = -4; dz <= -2; dz++) {
			level.setBlock(new BlockPos(cx - 4, y0 + 6, cz + dz), Blocks.BOOKSHELF.defaultBlockState(), 2);
			level.setBlock(new BlockPos(cx - 4, y0 + 7, cz + dz), Blocks.BOOKSHELF.defaultBlockState(), 2);
		}
		level.setBlock(new BlockPos(cx - 3, y0 + 6, cz - 3), Blocks.CARTOGRAPHY_TABLE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx - 3, y0 + 8, cz - 2), lantern, 2);

		// Floor 3 Vault Sanctum + Rooftop Battlement Ladder Access!
		level.setBlock(new BlockPos(cx, y0 + 10, cz), Blocks.GOLD_BLOCK.defaultBlockState(), 2);
		placeVaultBookstand(level, new BlockPos(cx, y0 + 11, cz), Direction.SOUTH, rewardBook);
		placeBossTreasuryChest(level, new BlockPos(cx, y0 + 11, cz - 3), MajorDiscoveryType.FORSAKEN_CITADEL, r);
		placeBossTreasuryChest(level, new BlockPos(cx - 3, y0 + 1, cz - 3), MajorDiscoveryType.FORSAKEN_CITADEL, r);
		for (int dy = 11; dy <= 14; dy++) {
			level.setBlock(new BlockPos(cx - 4, y0 + dy, cz - 4),
				Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), 2);
		}
		level.setBlock(new BlockPos(cx - 4, y0 + 15, cz - 4), Blocks.AIR.defaultBlockState(), 2);

		// Refresh all iron bars, walls & fences across the Citadel so zero arrow-slits or portcullis bars float half-connected!
		AgeStructureGenerator.refreshConnectedBlocks(level, cx - 16, y0, cz - 16, cx + 16, y0 + 16, cz + 21);

		// 5. Garrison & Citadel Warlord Boss!
		boolean netherStyle = (cfg.worldStyle() == WorldStyle.NETHER || cfg.primaryBiome() == PrimaryBiome.VOLCANIC_ASH);
		if (netherStyle) {
			spawnDungeonMob(level, EntityTypes.PIGLIN_BRUTE, cx, y0 + 6, cz - 2, "§6Citadel Brute Warlord", true);
			for (int[] p : new int[][]{{-7, 8}, {7, 8}, {-7, -8}, {7, -8}}) {
				spawnDungeonMob(level, EntityTypes.PIGLIN_BRUTE, cx + p[0], y0 + 1, cz + p[1], null, false);
			}
			for (int[] c : corners) {
				spawnDungeonMob(level, EntityTypes.BLAZE, cx + c[0], y0 + 12, cz + c[1], null, false);
			}
			spawnDungeonMob(level, EntityTypes.WITHER_SKELETON, cx, y0 + 11, cz + 2, null, false);
		} else {
			spawnDungeonMob(level, EntityTypes.EVOKER, cx, y0 + 6, cz - 2, "§5Citadel Warlord", true);
			for (int[] p : new int[][]{{-8, 8}, {8, 8}, {-3, 2}, {3, 2}}) {
				spawnDungeonMob(level, EntityTypes.VINDICATOR, cx + p[0], y0 + 1, cz + p[1], null, false);
			}
			for (int[] c : corners) {
				spawnDungeonMob(level, EntityTypes.PILLAGER, cx + c[0], y0 + 12, cz + c[1], null, false);
			}
			spawnDungeonMob(level, EntityTypes.SKELETON, cx - 8, y0 + 1, cz - 8, null, false);
			spawnDungeonMob(level, EntityTypes.SKELETON, cx + 8, y0 + 1, cz - 8, null, false);
			spawnDungeonMob(level, EntityTypes.VINDICATOR, cx, y0 + 11, cz + 2, "§cVault Champion", true);
		}
	}

	// =========================================================================
	// 2. SUNKEN ZIGGURAT — 27x27 Stepped Desert / Martian / Volcanic Temple
	// =========================================================================

	private static void buildSunkenZiggurat(
		ServerLevel level, int cx, int cz, AgeConfig cfg, AgePalette.BlockPalette pal, ItemStack rewardBook, Random r
	) {
		int y0 = AgeStructureGenerator.computeSafeGroundY(level, cx, cz);
		boolean dark = (cfg.worldStyle() == WorldStyle.NETHER || cfg.primaryBiome() == PrimaryBiome.VOLCANIC_ASH);
		BlockState main = dark ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState();
		BlockState trim = dark ? Blocks.GILDED_BLACKSTONE.defaultBlockState() : Blocks.CHISELED_RED_SANDSTONE.defaultBlockState();
		BlockState stair = dark ? Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState() : Blocks.RED_SANDSTONE_STAIRS.defaultBlockState();
		BlockState light = Blocks.SHROOMLIGHT.defaultBlockState();

		for (int dx = -14; dx <= 14; dx++) {
			for (int dz = -14; dz <= 14; dz++) {
				fillDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 18);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), main, 2);
				for (int dy = 1; dy <= 16; dy++) {
					level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		// Stepped 11-tier Ziggurat shell with vaulted interior sanctum (radius 7, height 6)
		for (int tier = 1; tier <= 11; tier++) {
			int rad = 14 - tier;
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					boolean insideVault = (tier <= 6 && Math.abs(dx) <= 6 && Math.abs(dz) <= 6);
					if (insideVault) continue;
					boolean rim = (Math.abs(dx) == rad || Math.abs(dz) == rad);
					level.setBlock(new BlockPos(cx + dx, y0 + tier, cz + dz), (rim && tier % 3 == 0) ? trim : main, 2);
				}
			}
		}

		// Grand South Entrance Corridor straight into the inner Sanctum (100% unobstructed!)
		for (int dz = 6; dz <= 14; dz++) {
			for (int dx = -2; dx <= 2; dx++) {
				for (int dy = 1; dy <= 4; dy++) {
					level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
			if (dz % 3 == 0) {
				level.setBlock(new BlockPos(cx - 2, y0 + 3, cz + dz), light, 2);
				level.setBlock(new BlockPos(cx + 2, y0 + 3, cz + dz), light, 2);
			}
		}
		// Exterior Ceremonial Stairs up the EAST & WEST faces (leading cleanly to the summit treasure without blocking the South doorway!)
		for (int tier = 1; tier <= 11; tier++) {
			int sx = 14 - tier;
			for (int dz = -1; dz <= 1; dz++) {
				level.setBlock(new BlockPos(cx + sx, y0 + tier, cz + dz), stair.setValue(StairBlock.FACING, Direction.WEST), 2);
				level.setBlock(new BlockPos(cx - sx, y0 + tier, cz + dz), stair.setValue(StairBlock.FACING, Direction.EAST), 2);
			}
		}

		// Inner Sanctum Pillars, Golden Altar, Lost Age Bookstand & Boss Treasury
		for (int[] p : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
			for (int dy = 1; dy <= 6; dy++) level.setBlock(new BlockPos(cx + p[0], y0 + dy, cz + p[1]), trim, 2);
			level.setBlock(new BlockPos(cx + p[0], y0 + 3, cz + p[1]), light, 2);
		}
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz), Blocks.GOLD_BLOCK.defaultBlockState(), 2);
			}
		}
		placeVaultBookstand(level, new BlockPos(cx, y0 + 2, cz), Direction.SOUTH, rewardBook);
		placeBossTreasuryChest(level, new BlockPos(cx, y0 + 2, cz - 2), MajorDiscoveryType.SUNKEN_ZIGGURAT, r);
		placeBossTreasuryChest(level, new BlockPos(cx, y0 + 12, cz), MajorDiscoveryType.SUNKEN_ZIGGURAT, r);

		// Defenders: Wither Skeleton Warden, Blazes & Husks!
		spawnDungeonMob(level, EntityTypes.WITHER_SKELETON, cx, y0 + 2, cz + 2, "§6Ziggurat Warden", true);
		spawnDungeonMob(level, EntityTypes.BLAZE, cx - 4, y0 + 2, cz, null, false);
		spawnDungeonMob(level, EntityTypes.BLAZE, cx + 4, y0 + 2, cz, null, false);
		for (int[] p : new int[][]{{-3, 8}, {3, 8}, {-4, -2}, {4, -2}}) {
			spawnDungeonMob(level, EntityTypes.HUSK, cx + p[0], y0 + 1, cz + p[1], null, false);
		}
	}

	// =========================================================================
	// 3. SEA BASTION — 25x25 Prismarine Fortress Rising Out of Ocean Ages
	// =========================================================================

	private static void buildSeaBastion(
		ServerLevel level, int cx, int cz, AgeConfig cfg, AgePalette.BlockPalette pal, ItemStack rewardBook, Random r
	) {
		int y0 = Math.max(AgeChunkGenerator.SEA_LEVEL + 1, AgeStructureGenerator.computeSafeGroundY(level, cx, cz));
		BlockState pris = Blocks.PRISMARINE_BRICKS.defaultBlockState();
		BlockState dark = Blocks.DARK_PRISMARINE.defaultBlockState();
		BlockState seaLight = Blocks.SEA_LANTERN.defaultBlockState();

		for (int dx = -12; dx <= 12; dx++) {
			for (int dz = -12; dz <= 12; dz++) {
				fillDown(level, cx + dx, y0, cz + dz, Blocks.PRISMARINE.defaultBlockState(), 24);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), ((dx + dz) & 1) == 0 ? pris : dark, 2);
				for (int dy = 1; dy <= 14; dy++) {
					level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		// Outer Prismarine Walls & 4 Glowing Beacon Towers
		for (int dx = -12; dx <= 12; dx++) {
			for (int dz = -12; dz <= 12; dz++) {
				boolean wall = Math.abs(dx) == 12 || Math.abs(dz) == 12;
				if (!wall) continue;
				if (dz == 12 && Math.abs(dx) <= 2) continue; // Boat/swim entry arch
				for (int dy = 1; dy <= 6; dy++) {
					level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), dy == 6 ? dark : pris, 2);
				}
			}
		}
		for (int[] c : new int[][]{{-11, -11}, {11, -11}, {-11, 11}, {11, 11}}) {
			for (int dy = 1; dy <= 11; dy++) {
				for (int ox = -1; ox <= 1; ox++) {
					for (int oz = -1; oz <= 1; oz++) {
						level.setBlock(new BlockPos(cx + c[0] + ox, y0 + dy, cz + c[1] + oz),
							(ox == 0 && oz == 0 && dy >= 9) ? seaLight : dark, 2);
					}
				}
			}
		}

		// Inner Water Moat & Dry Central Vault Chamber
		for (int dx = -9; dx <= 9; dx++) {
			for (int dz = -9; dz <= 9; dz++) {
				if (Math.abs(dx) > 5 || Math.abs(dz) > 5) {
					level.setBlock(new BlockPos(cx + dx, y0, cz + dz), Blocks.WATER.defaultBlockState(), 2);
					level.setBlock(new BlockPos(cx + dx, y0 - 1, cz + dz), Blocks.WATER.defaultBlockState(), 2);
				}
			}
		}
		// Stone Bridge from South Gate to Central Vault
		for (int dz = 6; dz <= 12; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), pris, 2);
			}
		}
		// Central Vault Temple (11x11)
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				boolean wall = Math.abs(dx) == 5 || Math.abs(dz) == 5;
				for (int dy = 1; dy <= 8; dy++) {
					if (dy == 8) {
						level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) ? seaLight : dark, 2);
					} else if (wall) {
						boolean win = (dy == 3 || dy == 4) && (dx == 0 || dz == 0);
						level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), win ? seaLight : pris, 2);
					}
				}
			}
		}
		placeDoor(level, new BlockPos(cx, y0 + 1, cz + 5), Direction.NORTH, pal.doorBlock());
		placeVaultBookstand(level, new BlockPos(cx, y0 + 1, cz), Direction.SOUTH, rewardBook);
		placeBossTreasuryChest(level, new BlockPos(cx, y0 + 1, cz - 3), MajorDiscoveryType.SEA_BASTION, r);

		// Defenders: Elder Guardian Sentinel, Guardians in moat & Drowned!
		spawnDungeonMob(level, EntityTypes.ELDER_GUARDIAN, cx, y0 + 2, cz + 8, "§3Abyssal Sentinel", true);
		for (int[] p : new int[][]{{-7, 0}, {7, 0}, {0, -7}}) {
			spawnDungeonMob(level, EntityTypes.GUARDIAN, cx + p[0], y0, cz + p[1], null, false);
		}
		for (int[] p : new int[][]{{-3, 2}, {3, 2}, {-3, -2}, {3, -2}}) {
			spawnDungeonMob(level, EntityTypes.DROWNED, cx + p[0], y0 + 1, cz + p[1], null, false);
		}
	}

	// =========================================================================
	// 4. ASTRAL KEEP — 23x23 Floating Purpur / Obsidian Sky-Citadel
	// =========================================================================

	private static void buildAstralKeep(
		ServerLevel level, int cx, int cz, AgeConfig cfg, AgePalette.BlockPalette pal, ItemStack rewardBook, Random r
	) {
		int y0 = Math.max(92, AgeStructureGenerator.computeSafeGroundY(level, cx, cz));
		BlockState endBrick = Blocks.END_STONE_BRICKS.defaultBlockState();
		BlockState purpur = Blocks.PURPUR_BLOCK.defaultBlockState();
		BlockState pillar = Blocks.PURPUR_PILLAR.defaultBlockState();
		BlockState obs = Blocks.CRYING_OBSIDIAN.defaultBlockState();
		BlockState light = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();

		// Sculpt tapered floating citadel island base underneath so it looks majestic in the sky!
		for (int dx = -11; dx <= 11; dx++) {
			for (int dz = -11; dz <= 11; dz++) {
				double dist = Math.hypot(dx, dz);
				if (dist > 13.5) continue;
				int depth = (int) Math.max(2, Math.round((1.0 - dist / 14.0) * 10.0));
				for (int dy = 1; dy <= depth; dy++) {
					level.setBlock(new BlockPos(cx + dx, y0 - dy, cz + dz), dy == depth ? obs : Blocks.OBSIDIAN.defaultBlockState(), 2);
				}
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), ((dx + dz) & 1) == 0 ? endBrick : purpur, 2);
				for (int dy = 1; dy <= 16; dy++) {
					level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		// 4 Astral Spires
		for (int[] c : new int[][]{{-8, -8}, {8, -8}, {-8, 8}, {8, 8}}) {
			for (int dy = 1; dy <= 13; dy++) {
				level.setBlock(new BlockPos(cx + c[0], y0 + dy, cz + c[1]), dy % 4 == 0 ? obs : pillar, 2);
			}
			level.setBlock(new BlockPos(cx + c[0], y0 + 14, cz + c[1]), light, 2);
		}

		// Central Sanctum (9x9)
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				boolean wall = Math.abs(dx) == 4 || Math.abs(dz) == 4;
				for (int dy = 1; dy <= 9; dy++) {
					if (dy == 9) {
						level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) ? light : purpur, 2);
					} else if (wall) {
						boolean arch = (dy <= 3 && dz == 4 && Math.abs(dx) <= 1);
						if (!arch) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), dy == 1 ? obs : endBrick, 2);
					}
				}
			}
		}

		placeVaultBookstand(level, new BlockPos(cx, y0 + 1, cz), Direction.SOUTH, rewardBook);
		placeBossTreasuryChest(level, new BlockPos(cx, y0 + 1, cz - 2), MajorDiscoveryType.ASTRAL_KEEP, r);

		// Defenders: Shulkers on pillars, Endermen & Wither Champion
		for (int[] c : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}}) {
			spawnDungeonMob(level, EntityTypes.SHULKER, cx + c[0], y0 + 1, cz + c[1], null, false);
		}
		spawnDungeonMob(level, EntityTypes.WITHER_SKELETON, cx, y0 + 1, cz + 2, "§dAstral Gatekeeper", true);
		spawnDungeonMob(level, EntityTypes.ENDERMAN, cx - 5, y0 + 1, cz, null, false);
		spawnDungeonMob(level, EntityTypes.ENDERMAN, cx + 5, y0 + 1, cz, null, false);
	}

	// =========================================================================
	// 5. ABANDONED SCRIBE'S VAULT — Peaceful 19x19 D'ni Archive (Sanctuary Ages)
	// =========================================================================

	private static void buildScribesVault(
		ServerLevel level, int cx, int cz, AgeConfig cfg, AgePalette.BlockPalette pal, ItemStack rewardBook, Random r
	) {
		int y0 = AgeStructureGenerator.computeSafeGroundY(level, cx, cz);
		BlockState quartz = Blocks.QUARTZ_BRICKS.defaultBlockState();
		BlockState smooth = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		BlockState pillar = Blocks.QUARTZ_PILLAR.defaultBlockState();
		BlockState glass = Blocks.STAINED_GLASS.lightBlue().defaultBlockState();
		BlockState light = Blocks.SEA_LANTERN.defaultBlockState();

		for (int dx = -9; dx <= 9; dx++) {
			for (int dz = -9; dz <= 9; dz++) {
				fillDown(level, cx + dx, y0, cz + dz, pal.primaryStoneState(), 16);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), ((dx + dz) & 1) == 0 ? smooth : quartz, 2);
				for (int dy = 1; dy <= 10; dy++) {
					level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		// Grand Hall Walls + Skylight Atrium Roof
		for (int dx = -8; dx <= 8; dx++) {
			for (int dz = -8; dz <= 8; dz++) {
				boolean wall = Math.abs(dx) == 8 || Math.abs(dz) == 8;
				boolean corner = Math.abs(dx) == 8 && Math.abs(dz) == 8;
				for (int dy = 1; dy <= 8; dy++) {
					if (dy == 8) {
						boolean skylight = Math.abs(dx) <= 4 && Math.abs(dz) <= 4;
						level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), skylight ? glass : smooth, 2);
					} else if (wall) {
						boolean window = (dy >= 3 && dy <= 5) && (Math.abs(dx) % 4 == 0 || Math.abs(dz) % 4 == 0);
						level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), corner ? pillar : (window ? glass : quartz), 2);
					}
				}
			}
		}
		// Towering Archive Bookshelves along East & West walls
		for (int dz = -6; dz <= 6; dz++) {
			if (Math.abs(dz) <= 1) continue;
			for (int dy = 1; dy <= 5; dy++) {
				level.setBlock(new BlockPos(cx - 7, y0 + dy, cz + dz), Blocks.BOOKSHELF.defaultBlockState(), 2);
				level.setBlock(new BlockPos(cx + 7, y0 + dy, cz + dz), Blocks.BOOKSHELF.defaultBlockState(), 2);
			}
		}
		// Properly Mirrored Double Entrance Doors + Moss accents
		placeDoubleDoor(level, new BlockPos(cx, y0 + 1, cz + 8), Direction.NORTH, pal.doorBlock());
		for (int[] l : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
			level.setBlock(new BlockPos(cx + l[0], y0, cz + l[1]), light, 2);
		}

		// Central Illuminated Pedestal with Lost Age Book + Scribe's Treasury!
		level.setBlock(new BlockPos(cx, y0, cz), light, 2);
		placeVaultBookstand(level, new BlockPos(cx, y0 + 1, cz), Direction.SOUTH, rewardBook);
		placeBossTreasuryChest(level, new BlockPos(cx, y0 + 1, cz - 4), MajorDiscoveryType.SCRIBES_VAULT, r);
	}

	// =========================================================================
	// 6. SIGNATURE TREASURE LANDMARKS INSIDE PRE-DEFINED POCKET VAULT LOST AGES!
	// =========================================================================

	private static void buildLostAgeSignatureLandmarks(ServerLevel level, AgeConfig cfg, AgePalette.BlockPalette pal) {
		Random r = new Random(cfg.seed() ^ 0x55AA99BB33CCL);
		boolean oreCavern = cfg.lostAgePreset().isOreCavern();
		for (int i = 0; i < 3; i++) {
			double ang = (i * (Math.PI * 2.0 / 3.0)) + r.nextDouble() * 0.45;
			int dist = oreCavern ? (36 + r.nextInt(22)) : (42 + r.nextInt(24));
			int lx = (int) Math.round(Math.cos(ang) * dist);
			int lz = (int) Math.round(Math.sin(ang) * dist);

			if (oreCavern) {
				// Unified Sparkling Bioluminescent Multi-Ore Cavern treasure shrines right on the y=48 cavern floor!
				buildDiamondGeodeSanctum(level, lx, 52, lz, i, r);
			} else if (cfg.lostAgePreset() == LostAgePreset.EVERBLOOM_SANCTUARY) {
				buildEverbloomGazebo(level, lx, lz, pal);
			}
		}
	}

	private static void buildDiamondGeodeSanctum(ServerLevel level, int cx, int cy, int cz, int variant, Random r) {
		// Open-arched sparkling bioluminescent crystal shrine on the cavern floor (y=48) packed with rich ores!
		int floorY = cy - 4; // 48
		int rad = 7;
		BlockState primaryOre = switch (variant % 3) {
			case 0 -> Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
			case 1 -> Blocks.DEEPSLATE_EMERALD_ORE.defaultBlockState();
			default -> Blocks.RAW_GOLD_BLOCK.defaultBlockState();
		};
		BlockState pedestalBlock = switch (variant % 3) {
			case 0 -> Blocks.DIAMOND_BLOCK.defaultBlockState();
			case 1 -> Blocks.EMERALD_BLOCK.defaultBlockState();
			default -> Blocks.GOLD_BLOCK.defaultBlockState();
		};
		BlockState glow = (variant % 2 == 0) ? Blocks.VERDANT_FROGLIGHT.defaultBlockState() : Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();

		for (int dx = -rad; dx <= rad; dx++) {
			for (int dy = -4; dy <= rad; dy++) {
				for (int dz = -rad; dz <= rad; dz++) {
					double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
					BlockPos p = new BlockPos(cx + dx, cy + dy, cz + dz);
					if (dy == -4 && Math.hypot(dx, dz) <= rad) {
						level.setBlock(p, (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState(), 2);
					} else if (dy > -4 && d <= rad - 1.3) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (dy > -4 && d <= rad + 0.4) {
						// Leave crisp walk-in cardinal arches open at floor level!
						if (dy <= 0 && (Math.abs(dx) <= 2 || Math.abs(dz) <= 2)) {
							level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
						} else {
							float roll = r.nextFloat();
							BlockState b = roll < 0.22f ? primaryOre
								: (roll < 0.28f ? Blocks.ANCIENT_DEBRIS.defaultBlockState()
								: (roll < 0.38f ? glow : Blocks.AMETHYST_BLOCK.defaultBlockState()));
							level.setBlock(p, b, 2);
						}
					}
				}
			}
		}
		level.setBlock(new BlockPos(cx, floorY + 1, cz), pedestalBlock, 2);
		placeLostAgeCacheChest(level, new BlockPos(cx, floorY + 2, cz), LostAgePreset.DIAMOND_HOLLOWS, r);
	}

	private static void buildGildedSunTemple(ServerLevel level, int cx, int cz, Random r) {
		int y0 = AgeStructureGenerator.computeSafeGroundY(level, cx, cz);
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				fillDown(level, cx + dx, y0, cz + dz, Blocks.GILDED_BLACKSTONE.defaultBlockState(), 12);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), ((dx + dz) & 1) == 0 ? Blocks.GILDED_BLACKSTONE.defaultBlockState() : Blocks.SMOOTH_SANDSTONE.defaultBlockState(), 2);
				for (int dy = 1; dy <= 7; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		for (int[] c : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
			for (int dy = 1; dy <= 6; dy++) {
				level.setBlock(new BlockPos(cx + c[0], y0 + dy, cz + c[1]), dy == 3 ? Blocks.GOLD_BLOCK.defaultBlockState() : Blocks.GILDED_BLACKSTONE.defaultBlockState(), 2);
			}
			level.setBlock(new BlockPos(cx + c[0], y0 + 7, cz + c[1]), Blocks.OCHRE_FROGLIGHT.defaultBlockState(), 2);
		}
		level.setBlock(new BlockPos(cx, y0 + 1, cz), Blocks.RAW_GOLD_BLOCK.defaultBlockState(), 2);
		placeLostAgeCacheChest(level, new BlockPos(cx, y0 + 2, cz), LostAgePreset.GILDED_REACH, r);
		spawnDungeonMob(level, EntityTypes.PIGLIN_BRUTE, cx + 2, y0 + 1, cz + 2, "§6Gilded Guardian", false);
		spawnDungeonMob(level, EntityTypes.PIGLIN_BRUTE, cx - 2, y0 + 1, cz - 2, null, false);
	}

	private static void buildObsidianForgeSpire(ServerLevel level, int cx, int cz, Random r) {
		int y0 = Math.max(92, AgeStructureGenerator.computeSafeGroundY(level, cx, cz));
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				if (dx * dx + dz * dz > 18) continue;
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), Blocks.OBSIDIAN.defaultBlockState(), 2);
				level.setBlock(new BlockPos(cx + dx, y0 - 1, cz + dz), Blocks.CRYING_OBSIDIAN.defaultBlockState(), 2);
				for (int dy = 1; dy <= 7; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		level.setBlock(new BlockPos(cx, y0 + 1, cz), Blocks.ANCIENT_DEBRIS.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx + 1, y0 + 1, cz), Blocks.ANCIENT_DEBRIS.defaultBlockState(), 2);
		placeLostAgeCacheChest(level, new BlockPos(cx, y0 + 2, cz), LostAgePreset.ASTRAL_FORGE, r);
		spawnDungeonMob(level, EntityTypes.BLAZE, cx - 2, y0 + 2, cz + 2, null, false);
		spawnDungeonMob(level, EntityTypes.WITHER_SKELETON, cx + 2, y0 + 1, cz - 2, null, false);
	}

	private static void buildSubmergedEmeraldVault(ServerLevel level, int cx, int cz, Random r) {
		int y0 = AgeChunkGenerator.SEA_LEVEL - 10;
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				boolean wall = Math.abs(dx) == 4 || Math.abs(dz) == 4;
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), Blocks.PRISMARINE_BRICKS.defaultBlockState(), 2);
				for (int dy = 1; dy <= 5; dy++) {
					BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
					if (dy == 5) level.setBlock(p, (dx == 0 && dz == 0) ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.DARK_PRISMARINE.defaultBlockState(), 2);
					else if (wall && !(dz == 4 && Math.abs(dx) <= 1 && dy <= 2)) level.setBlock(p, Blocks.PRISMARINE_BRICKS.defaultBlockState(), 2);
					else level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
				}
			}
		}
		level.setBlock(new BlockPos(cx, y0 + 1, cz), Blocks.EMERALD_BLOCK.defaultBlockState(), 2);
		placeLostAgeCacheChest(level, new BlockPos(cx, y0 + 2, cz), LostAgePreset.SUNKEN_TREASURY, r);
		spawnDungeonMob(level, EntityTypes.GUARDIAN, cx, y0 + 2, cz + 6, null, false);
	}

	private static void buildEverbloomGazebo(ServerLevel level, int cx, int cz, AgePalette.BlockPalette pal) {
		int y0 = AgeStructureGenerator.computeSafeGroundY(level, cx, cz);
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				fillDown(level, cx + dx, y0, cz + dz, Blocks.MOSS_BLOCK.defaultBlockState(), 10);
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
				for (int dy = 1; dy <= 6; dy++) level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
			}
		}
		for (int[] c : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
			for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(cx + c[0], y0 + dy, cz + c[1]), Blocks.CHERRY_LOG.defaultBlockState(), 2);
		}
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				level.setBlock(new BlockPos(cx + dx, y0 + 5, cz + dz), Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState(), 2);
			}
		}
		level.setBlock(new BlockPos(cx, y0 + 4, cz), Blocks.LANTERN.defaultBlockState(), 2);
		level.setBlock(new BlockPos(cx, y0 + 1, cz), Blocks.BEEHIVE.defaultBlockState(), 2);
	}

	// =========================================================================
	// SHARED VAULT & MOB HELPERS
	// =========================================================================

	private static void placeVaultBookstand(ServerLevel level, BlockPos pos, Direction facing, ItemStack lostBook) {
		level.setBlock(pos, ReltoBlocks.BOOKSTAND.defaultBlockState()
			.setValue(ReltoBlocks.BookstandBlock.FACING, facing)
			.setValue(ReltoBlocks.BookstandBlock.HAS_BOOK, true), 3);
		if (level.getBlockEntity(pos) instanceof ReltoBlocks.BookstandBlockEntity be) {
			be.setBook(lostBook);
		}
	}

	private static void placeBossTreasuryChest(ServerLevel level, BlockPos pos, MajorDiscoveryType type, Random r) {
		level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
			chest.setItem(0, new ItemStack(ReltoItems.STABILIZER_CRYSTAL, type == MajorDiscoveryType.SCRIBES_VAULT ? 1 : 1 + r.nextInt(2)));
			chest.setItem(1, new ItemStack(Items.DIAMOND, 4 + r.nextInt(5)));
			chest.setItem(2, new ItemStack(Items.GOLD_INGOT, 8 + r.nextInt(9)));
			chest.setItem(3, new ItemStack(ReltoItems.BLANK_LINKING_BOOK, 2));
			if (type == MajorDiscoveryType.FORSAKEN_CITADEL) {
				chest.setItem(4, new ItemStack(Items.TOTEM_OF_UNDYING, 1));
				chest.setItem(5, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
			} else if (type == MajorDiscoveryType.SUNKEN_ZIGGURAT) {
				chest.setItem(4, new ItemStack(Items.NETHERITE_SCRAP, 2 + r.nextInt(2)));
				chest.setItem(5, new ItemStack(Items.GOLDEN_APPLE, 3));
			} else if (type == MajorDiscoveryType.SEA_BASTION) {
				chest.setItem(4, new ItemStack(Items.HEART_OF_THE_SEA, 1));
				chest.setItem(5, new ItemStack(Items.EMERALD, 10 + r.nextInt(8)));
			} else if (type == MajorDiscoveryType.ASTRAL_KEEP) {
				chest.setItem(4, new ItemStack(Items.ANCIENT_DEBRIS, 2 + r.nextInt(2)));
				chest.setItem(5, new ItemStack(Items.ENDER_PEARL, 6 + r.nextInt(6)));
			} else {
				chest.setItem(4, new ItemStack(ReltoItems.BLANK_DESCRIPTIVE_BOOK, 1));
				chest.setItem(5, new ItemStack(Items.LAPIS_LAZULI, 12));
			}
			// Every conquered Major Discovery rewards a rare Uru Relto Page to permanently upgrade your Relto island!
			chest.setItem(6, BookDataHelper.createReltoPage(ReltoPageType.randomPage(r)));
		}
	}

	private static void placeLostAgeCacheChest(ServerLevel level, BlockPos pos, LostAgePreset preset, Random r) {
		level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
			switch (preset) {
				case DIAMOND_HOLLOWS -> {
					chest.setItem(0, new ItemStack(Items.DIAMOND, 6 + r.nextInt(6)));
					chest.setItem(1, new ItemStack(Items.AMETHYST_SHARD, 12));
					chest.setItem(2, new ItemStack(ReltoItems.STABILIZER_CRYSTAL, 1));
				}
				case GILDED_REACH -> {
					chest.setItem(0, new ItemStack(Items.GOLD_BLOCK, 2 + r.nextInt(3)));
					chest.setItem(1, new ItemStack(Items.GOLDEN_APPLE, 3));
					chest.setItem(2, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
				}
				case ASTRAL_FORGE -> {
					chest.setItem(0, new ItemStack(Items.ANCIENT_DEBRIS, 2 + r.nextInt(3)));
					chest.setItem(1, new ItemStack(Items.NETHERITE_SCRAP, 2));
					chest.setItem(2, new ItemStack(ReltoItems.STABILIZER_CRYSTAL, 1));
				}
				case SUNKEN_TREASURY -> {
					chest.setItem(0, new ItemStack(Items.EMERALD_BLOCK, 2 + r.nextInt(2)));
					chest.setItem(1, new ItemStack(Items.SPONGE, 6));
					chest.setItem(2, new ItemStack(Items.TRIDENT, 1));
				}
				default -> {}
			}
		}
	}

	private static <T extends Mob> void spawnDungeonMob(
		ServerLevel level, EntityType<T> type, int x, int y, int z, String customName, boolean boss
	) {
		T mob = type.create(level, EntitySpawnReason.STRUCTURE);
		if (mob == null) return;
		mob.snapTo(x + 0.5, y, z + 0.5, 0.0f, 0.0f);
		mob.setPersistenceRequired();
		if (mob instanceof PiglinBrute brute) {
			brute.setImmuneToZombification(true);
		}
		if (customName != null) {
			mob.setCustomName(Component.literal(customName));
			mob.setCustomNameVisible(true);
		}
		if (boss) {
			mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
			mob.setDropChance(EquipmentSlot.HEAD, 0.25f);
		}
		level.addFreshEntity(mob);
	}

	private static void placeDoor(ServerLevel level, BlockPos lowerPos, Direction facing, Block doorBlock) {
		BlockState base = doorBlock.defaultBlockState().setValue(DoorBlock.FACING, facing);
		level.setBlock(lowerPos, base.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2);
		level.setBlock(lowerPos.above(), base.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
	}

	/**
	 * Places a true mirrored double door (LEFT hinge on leftPos, RIGHT hinge on leftPos.relative(facing.getClockWise()))
	 * so both handles meet in the middle and swing open symmetrically!
	 */
	private static void placeDoubleDoor(ServerLevel level, BlockPos leftPos, Direction facing, Block doorBlock) {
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

	private static void fillDown(ServerLevel level, int x, int topY, int z, BlockState fill, int maxDepth) {
		for (int dy = 1; dy <= maxDepth; dy++) {
			BlockPos p = new BlockPos(x, topY - dy, z);
			BlockState cur = level.getBlockState(p);
			if (cur.isSolidRender() && !cur.is(Blocks.WATER) && !cur.is(Blocks.LAVA)) break;
			level.setBlock(p, fill, 2);
		}
	}
}
