package com.relto.world;

import com.relto.registry.ReltoBlocks;
import com.relto.registry.ReltoItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BlastFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LoomBlock;
import net.minecraft.world.level.block.SmokerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;

/**
 * Builds the default modern Smooth-Quartz Relto Sanctuary Residence at (0, ISLAND_SURFACE_Y, 0):
 * - Cross-shaped residence: Coffered Central Atrium + South Entry Gallery + East Workshop/Smelting Wing
 *   + West Storage Vault & Level-30 Enchanting Sanctuary + North Bedroom & Armory Suite
 * - 4 Corner Courtyard Crop Gardens (lush green wheat/carrots with End Rod posts)
 * - Radiating Smooth-Quartz walkways + 4 Outer 4-Pillar Cantilevered Quartz Gazebos with
 *   stepped coffered ceilings tapering to centered Sea Lanterns and crowning Soul-Fire braziers.
 * - Clean modern design: zero command blocks, zero atrium floor pressure plates.
 */
public final class ReltoSanctuaryBuilder {
	private ReltoSanctuaryBuilder() {}

	public static void buildSanctuaryResidence(ServerLevel level) {
		int y0 = ReltoChunkGenerator.ISLAND_SURFACE_Y;

		// Remove any decorative entities inside the residence footprint so /relto rebuild_relto is idempotent
		AABB bounds = new AABB(-34, y0 - 2, -34, 34, y0 + 18, 34);
		for (Entity e : level.getEntitiesOfClass(Entity.class, bounds,
			ent -> ent instanceof ItemFrame || ent instanceof ArmorStand || ent instanceof Painting)) {
			e.discard();
		}

		// Ensure the entire flat courtyard & gazebo apron (-31..31) sits cleanly on cobalt grass with air above
		for (int x = -31; x <= 31; x++) {
			for (int z = -31; z <= 31; z++) {
				if (Math.hypot(x, z) > 33.5) continue;
				level.setBlock(new BlockPos(x, y0, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
				for (int dy = 1; dy <= 13; dy++) {
					level.setBlock(new BlockPos(x, y0 + dy, z), Blocks.AIR.defaultBlockState(), 2);
				}
				if (level.getBlockState(new BlockPos(x, y0 - 1, z)).isAir()) {
					level.setBlock(new BlockPos(x, y0 - 1, z), Blocks.DIRT.defaultBlockState(), 2);
					level.setBlock(new BlockPos(x, y0 - 2, z), Blocks.STONE.defaultBlockState(), 2);
				}
			}
		}

		buildCentralAtrium(level, y0);
		buildSouthEntryWing(level, y0);
		buildEastWorkshopWing(level, y0);
		buildWestStorageAndEnchantingWing(level, y0);
		buildNorthBedroomAndArmoryWing(level, y0);
		buildCornerCropGardens(level, y0);
		buildWalkwaysAndFourGazebos(level, y0);

		// Final neighbor-shape refresh so all glass panes & slabs connect seamlessly with zero half-panes!
		AgeStructureGenerator.refreshConnectedBlocks(level, -32, y0, -32, 32, y0 + 14, 32);

		// Convert any legacy pre-v1.0.16 non-tintable leaves on the main Relto island (leaving Garden Isle cherry blossoms pink!)
		convertLegacyNonTintableLeaves(level, y0);
	}

	private static void convertLegacyNonTintableLeaves(ServerLevel level, int y0) {
		BlockState oakLeaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
		BlockState darkOakLeaves = Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
		BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
		for (int x = -66; x <= 66; x++) {
			for (int z = -66; z <= 66; z++) {
				// Keep the East Garden Isle cherry grove untouched
				if (x > 46 && Math.abs(z) < 28) continue;
				for (int y = y0; y <= y0 + 28; y++) {
					mpos.set(x, y, z);
					BlockState st = level.getBlockState(mpos);
					if (st.is(Blocks.SPRUCE_LEAVES) || st.is(Blocks.AZALEA_LEAVES)) {
						level.setBlock(mpos, darkOakLeaves, 2);
					} else if (st.is(Blocks.BIRCH_LEAVES) || st.is(Blocks.FLOWERING_AZALEA_LEAVES)) {
						level.setBlock(mpos, oakLeaves, 2);
					}
				}
			}
		}
	}

	private static void buildCentralAtrium(ServerLevel level, int y0) {
		BlockState sq = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		BlockState qb = Blocks.QUARTZ_BRICKS.defaultBlockState();
		BlockState cq = Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
		BlockState qp = Blocks.QUARTZ_PILLAR.defaultBlockState();
		BlockState sqSlab = Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
		BlockState po = Blocks.PALE_OAK_PLANKS.defaultBlockState();
		BlockState glass = Blocks.GLASS.defaultBlockState();
		BlockState whitePane = Blocks.STAINED_GLASS_PANE.white().defaultBlockState();

		// Floor (-6..6)
		for (int x = -6; x <= 6; x++) {
			for (int z = -6; z <= 6; z++) {
				int ax = Math.abs(x), az = Math.abs(z);
				BlockState fl = sq;
				if (ax == 6 || az == 6) fl = qb;
				else if (ax == 3 && az <= 3 || az == 3 && ax <= 3) fl = qp;
				else if (ax == 0 && az == 0) fl = cq;
				level.setBlock(new BlockPos(x, y0, z), fl, 2);
			}
		}

		// Perimeter walls (-6..6, height y0+1..y0+6) with wide 3-wide doorways & pale-oak recessed moldings
		for (int x = -6; x <= 6; x++) {
			for (int z = -6; z <= 6; z++) {
				int ax = Math.abs(x), az = Math.abs(z);
				if (ax != 6 && az != 6) continue;
				boolean inDoorway = (ax == 6 && az <= 1) || (az == 6 && ax <= 1);
				boolean isDoorTrim = (ax == 6 && az == 2) || (az == 6 && ax == 2);
				boolean isCornerWindow = (ax == 6 && az == 4) || (az == 6 && ax == 4);
				for (int dy = 1; dy <= 6; dy++) {
					BlockPos p = new BlockPos(x, y0 + dy, z);
					if (inDoorway && dy <= 4) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					} else if (inDoorway && dy == 5) {
						level.setBlock(p, po, 2);
					} else if (isDoorTrim && dy <= 5) {
						level.setBlock(p, po, 2);
					} else if (isCornerWindow && dy >= 2 && dy <= 5) {
						level.setBlock(p, whitePane, 2);
					} else if (ax == 6 && az == 6) {
						level.setBlock(p, qp, 2);
					} else {
						level.setBlock(p, sq, 2);
					}
				}
			}
		}

		// Coffered stepped ceiling + central skylight (y0+6..y0+8)
		for (int x = -6; x <= 6; x++) {
			for (int z = -6; z <= 6; z++) {
				int m = Math.max(Math.abs(x), Math.abs(z));
				if (m >= 5) {
					level.setBlock(new BlockPos(x, y0 + 6, z), sq, 2);
					if (m == 5) level.setBlock(new BlockPos(x, y0 + 7, z), sq, 2);
				} else if (m == 4) {
					level.setBlock(new BlockPos(x, y0 + 7, z), sq, 2);
					level.setBlock(new BlockPos(x, y0 + 8, z), sqSlab, 2);
				} else if (m == 3) {
					// Clerestory glass band around raised skylight
					level.setBlock(new BlockPos(x, y0 + 7, z), glass, 2);
					level.setBlock(new BlockPos(x, y0 + 8, z), sq, 2);
				} else {
					level.setBlock(new BlockPos(x, y0 + 8, z), glass, 2);
				}
			}
		}

		// 4 Hanging Chain + End Rod Chandeliers at (±3, y0+6..y0+4, ±3)
		for (int sx : new int[]{-3, 3}) {
			for (int sz : new int[]{-3, 3}) {
				level.setBlock(new BlockPos(sx, y0 + 7, sz), sq, 2);
				level.setBlock(new BlockPos(sx, y0 + 6, sz), Blocks.IRON_CHAIN.defaultBlockState(), 2);
				level.setBlock(new BlockPos(sx, y0 + 5, sz), Blocks.IRON_CHAIN.defaultBlockState(), 2);
				level.setBlock(new BlockPos(sx, y0 + 4, sz),
					Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.DOWN), 2);
			}
		}

		// 4 Corner Terracotta Pedestals with Potted Torchflowers
		for (int sx : new int[]{-4, 4}) {
			for (int sz : new int[]{-4, 4}) {
				level.setBlock(new BlockPos(sx, y0 + 1, sz), Blocks.TERRACOTTA.defaultBlockState(), 2);
				level.setBlock(new BlockPos(sx, y0 + 2, sz), Blocks.POTTED_TORCHFLOWER.defaultBlockState(), 2);
			}
		}

		// Subtle flush corner Sea Lanterns hidden cleanly under quartz carpet/inlay edges for bright mob-free interior
		for (int sx : new int[]{-3, 3}) {
			for (int sz : new int[]{-3, 3}) {
				level.setBlock(new BlockPos(sx, y0, sz), Blocks.SEA_LANTERN.defaultBlockState(), 2);
			}
		}

		// 4 Nether-Star Item Frames mounted cleanly above each interior cardinal doorway
		placeFramedItem(level, new BlockPos(0, y0 + 5, -5), Direction.SOUTH, new ItemStack(Items.NETHER_STAR), false);
		placeFramedItem(level, new BlockPos(0, y0 + 5, 5), Direction.NORTH, new ItemStack(Items.NETHER_STAR), false);
		placeFramedItem(level, new BlockPos(5, y0 + 5, 0), Direction.WEST, new ItemStack(Items.NETHER_STAR), false);
		placeFramedItem(level, new BlockPos(-5, y0 + 5, 0), Direction.EAST, new ItemStack(Items.NETHER_STAR), false);

		// Gallery Paintings on interior walls flanking doorways
		placePainting(level, new BlockPos(-3, y0 + 3, -5), Direction.SOUTH);
		placePainting(level, new BlockPos(3, y0 + 3, -5), Direction.SOUTH);
		placePainting(level, new BlockPos(-3, y0 + 3, 5), Direction.NORTH);
		placePainting(level, new BlockPos(3, y0 + 3, 5), Direction.NORTH);

		// Hero Overworld Return Bookstand centered cleanly inside the Atrium
		BlockPos owStandPos = new BlockPos(0, y0 + 1, -2);
		level.setBlock(owStandPos, ReltoBlocks.BOOKSTAND.defaultBlockState()
			.setValue(ReltoBlocks.BookstandBlock.FACING, Direction.SOUTH)
			.setValue(ReltoBlocks.BookstandBlock.HAS_BOOK, true), 3);
		if (level.getBlockEntity(owStandPos) instanceof ReltoBlocks.BookstandBlockEntity be) {
			be.setBook(new ItemStack(ReltoItems.OVERWORLD_BOOK));
		}
	}

	private static void buildSouthEntryWing(ServerLevel level, int y0) {
		BlockState sq = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		BlockState qb = Blocks.QUARTZ_BRICKS.defaultBlockState();
		BlockState qp = Blocks.QUARTZ_PILLAR.defaultBlockState();
		BlockState sqSlab = Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
		BlockState po = Blocks.PALE_OAK_PLANKS.defaultBlockState();
		BlockState glass = Blocks.GLASS.defaultBlockState();
		BlockState whitePane = Blocks.STAINED_GLASS_PANE.white().defaultBlockState();

		// Footprint x = -4..4, z = 7..14
		for (int x = -4; x <= 4; x++) {
			for (int z = 7; z <= 14; z++) {
				int ax = Math.abs(x);
				level.setBlock(new BlockPos(x, y0, z), (ax == 4 || z == 14) ? qb : sq, 2);
				boolean sideWall = (ax == 4);
				boolean frontWall = (z == 14);
				for (int dy = 1; dy <= 5; dy++) {
					BlockPos p = new BlockPos(x, y0 + dy, z);
					if (frontWall) {
						if (ax <= 1 && dy <= 4) {
							level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
						} else if (ax == 2 && dy <= 5) {
							level.setBlock(p, po, 2);
						} else if (ax <= 1 && dy == 5) {
							level.setBlock(p, po, 2);
						} else {
							level.setBlock(p, (ax == 4) ? qp : sq, 2);
						}
					} else if (sideWall) {
						if ((z == 9 || z == 10 || z == 11 || z == 12) && dy >= 2 && dy <= 4) {
							level.setBlock(p, whitePane, 2);
						} else {
							level.setBlock(p, sq, 2);
						}
					}
				}
				// Roof with sleek skylight
				boolean sky = (ax <= 1 && z >= 8 && z <= 12);
				level.setBlock(new BlockPos(x, y0 + 6, z), sky ? glass : sq, 2);
				if (ax == 4 || z == 14) {
					level.setBlock(new BlockPos(x, y0 + 7, z), sqSlab, 2);
				}
			}
		}

		// Exterior paired Smooth-Quartz Monolith Portals framing the South Grand Entrance (z = 15..16)
		for (int sx : new int[]{-3, 3}) {
			for (int dy = 1; dy <= 7; dy++) {
				level.setBlock(new BlockPos(sx, y0 + dy, 15), sq, 2);
			}
			level.setBlock(new BlockPos(sx, y0 + 8, 15), sqSlab, 2);
			level.setBlock(new BlockPos(sx, y0 + 3, 16),
				Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.SOUTH), 2);
		}
		// Horizontal End Rod accent lights inside gallery
		for (int z = 9; z <= 12; z++) {
			level.setBlock(new BlockPos(-3, y0 + 5, z),
				Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.EAST), 2);
			level.setBlock(new BlockPos(3, y0 + 5, z),
				Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.WEST), 2);
		}
	}

	private static void buildEastWorkshopWing(ServerLevel level, int y0) {
		BlockState sq = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		BlockState qb = Blocks.QUARTZ_BRICKS.defaultBlockState();
		BlockState qp = Blocks.QUARTZ_PILLAR.defaultBlockState();
		BlockState sqSlab = Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
		BlockState woodTrim = Blocks.OAK_PLANKS.defaultBlockState();
		BlockState glass = Blocks.GLASS.defaultBlockState();
		BlockState whitePane = Blocks.STAINED_GLASS_PANE.white().defaultBlockState();

		// Footprint x = 7..16, z = -5..5
		for (int x = 7; x <= 16; x++) {
			for (int z = -5; z <= 5; z++) {
				int az = Math.abs(z);
				// Crisp wooden border strip beneath workstation rows (z = ±4)
				BlockState fl = (az == 5 || x == 16) ? qb : (az == 4 && x <= 15 ? woodTrim : sq);
				level.setBlock(new BlockPos(x, y0, z), fl, 2);

				boolean outer = (az == 5 || x == 16);
				if (outer) {
					for (int dy = 1; dy <= 5; dy++) {
						BlockPos p = new BlockPos(x, y0 + dy, z);
						boolean window = (x == 16 && az <= 2 && dy >= 2 && dy <= 4)
							|| (az == 5 && x >= 9 && x <= 14 && dy >= 3 && dy <= 4);
						if (window) level.setBlock(p, whitePane, 2);
						else if (x == 16 && az == 5) level.setBlock(p, qp, 2);
						else level.setBlock(p, sq, 2);
					}
				}
				boolean sky = (x >= 9 && x <= 14 && az <= 1);
				level.setBlock(new BlockPos(x, y0 + 6, z), sky ? glass : sq, 2);
				if (outer) level.setBlock(new BlockPos(x, y0 + 7, z), sqSlab, 2);
			}
		}

		// South Workstation Wall (z = 4, facing NORTH):
		// 2x3 Furnace bank (x = 8..10, y0+1..y0+2)
		for (int x = 8; x <= 10; x++) {
			for (int dy = 1; dy <= 2; dy++) {
				level.setBlock(new BlockPos(x, y0 + dy, 4),
					Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.NORTH), 2);
			}
		}
		// 2 Barrels topped with Brewing Stands (x = 11..12, z = 4)
		for (int x = 11; x <= 12; x++) {
			level.setBlock(new BlockPos(x, y0 + 1, 4),
				Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH), 2);
			level.setBlock(new BlockPos(x, y0 + 2, 4), Blocks.BREWING_STAND.defaultBlockState(), 2);
		}
		// Crafting Table + 2 Water Cauldrons (x = 13..15, z = 4)
		level.setBlock(new BlockPos(13, y0 + 1, 4), Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(14, y0 + 1, 4),
			Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3), 2);
		level.setBlock(new BlockPos(15, y0 + 1, 4),
			Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3), 2);

		// East End Wall (x = 15, facing WEST): 1x3 Smokers (z = 1..3) + 1x3 Blast Furnaces (z = -3..-1)
		for (int z = 1; z <= 3; z++) {
			level.setBlock(new BlockPos(15, y0 + 1, z),
				Blocks.SMOKER.defaultBlockState().setValue(SmokerBlock.FACING, Direction.WEST), 2);
		}
		for (int z = -3; z <= -1; z++) {
			level.setBlock(new BlockPos(15, y0 + 1, z),
				Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlastFurnaceBlock.FACING, Direction.WEST), 2);
		}

		// North Workstation Wall (z = -4, facing SOUTH): 2x3 Barrels + Utility Stations + 2x2 Barrels
		for (int x = 8; x <= 10; x++) {
			for (int dy = 1; dy <= 2; dy++) {
				level.setBlock(new BlockPos(x, y0 + dy, -4),
					Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.SOUTH), 2);
			}
		}
		level.setBlock(new BlockPos(11, y0 + 1, -4), Blocks.CARTOGRAPHY_TABLE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(12, y0 + 1, -4),
			Blocks.LOOM.defaultBlockState().setValue(LoomBlock.FACING, Direction.SOUTH), 2);
		level.setBlock(new BlockPos(13, y0 + 1, -4),
			Blocks.STONECUTTER.defaultBlockState().setValue(StonecutterBlock.FACING, Direction.SOUTH), 2);
		level.setBlock(new BlockPos(14, y0 + 1, -4), Blocks.ANVIL.defaultBlockState(), 2);
		level.setBlock(new BlockPos(15, y0 + 1, -4),
			Blocks.GRINDSTONE.defaultBlockState()
				.setValue(GrindstoneBlock.FACE, AttachFace.FLOOR)
				.setValue(GrindstoneBlock.FACING, Direction.SOUTH), 2);

		// Horizontal End Rod ceiling light rails running cleanly down the workshop
		for (int x = 8; x <= 14; x++) {
			level.setBlock(new BlockPos(x, y0 + 5, -3),
				Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.EAST), 2);
			level.setBlock(new BlockPos(x, y0 + 5, 3),
				Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.EAST), 2);
		}
	}

	private static void buildWestStorageAndEnchantingWing(ServerLevel level, int y0) {
		BlockState sq = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		BlockState qb = Blocks.QUARTZ_BRICKS.defaultBlockState();
		BlockState qp = Blocks.QUARTZ_PILLAR.defaultBlockState();
		BlockState sqSlab = Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
		BlockState po = Blocks.PALE_OAK_PLANKS.defaultBlockState();
		BlockState glass = Blocks.GLASS.defaultBlockState();
		BlockState whitePane = Blocks.STAINED_GLASS_PANE.white().defaultBlockState();

		// Footprint x = -17..-7, z = -6..6
		for (int x = -17; x <= -7; x++) {
			for (int z = -6; z <= 6; z++) {
				int az = Math.abs(z);
				level.setBlock(new BlockPos(x, y0, z), (az == 6 || x == -17) ? qb : sq, 2);
				boolean outer = (az == 6 || x == -17);
				if (outer) {
					for (int dy = 1; dy <= 5; dy++) {
						BlockPos p = new BlockPos(x, y0 + dy, z);
						boolean window = (x == -17 && az <= 2 && dy >= 4 && dy <= 5)
							|| (az == 6 && x >= -15 && x <= -9 && dy == 5);
						if (window) level.setBlock(p, whitePane, 2);
						else if (x == -17 && az == 6) level.setBlock(p, qp, 2);
						else level.setBlock(p, sq, 2);
					}
				}
				boolean sky = (x >= -14 && x <= -9 && az <= 2);
				level.setBlock(new BlockPos(x, y0 + 6, z), sky ? glass : sq, 2);
				if (outer) level.setBlock(new BlockPos(x, y0 + 7, z), sqSlab, 2);
			}
		}

		// North & South Storage Walls: 3-tier Double Chests (z = -5 facing SOUTH, z = 5 facing NORTH)
		for (int dy = 1; dy <= 3; dy++) {
			for (int x = -15; x <= -9; x += 2) {
				// North wall facing SOUTH: LEFT is east (x+1), RIGHT is west (x)
				level.setBlock(new BlockPos(x, y0 + dy, -5),
					Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH).setValue(ChestBlock.TYPE, ChestType.RIGHT), 2);
				level.setBlock(new BlockPos(x + 1, y0 + dy, -5),
					Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH).setValue(ChestBlock.TYPE, ChestType.LEFT), 2);

				// South wall facing NORTH: LEFT is west (x), RIGHT is east (x+1)
				level.setBlock(new BlockPos(x, y0 + dy, 5),
					Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT), 2);
				level.setBlock(new BlockPos(x + 1, y0 + dy, 5),
					Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT), 2);
			}
		}
		// Glow Item Frames labeling chest columns cleanly along y0+4 quartz fascia
		ItemStack[] northIcons = {
			new ItemStack(Items.DIAMOND), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.OAK_LOG), new ItemStack(Items.REDSTONE)
		};
		ItemStack[] southIcons = {
			new ItemStack(Items.BOOK), new ItemStack(Items.AMETHYST_SHARD), new ItemStack(Items.STONE_BRICKS), new ItemStack(Items.GOLDEN_APPLE)
		};
		int idx = 0;
		for (int x = -15; x <= -9; x += 2) {
			placeFramedItem(level, new BlockPos(x, y0 + 4, -5), Direction.SOUTH, northIcons[idx % northIcons.length], true);
			placeFramedItem(level, new BlockPos(x, y0 + 4, 5), Direction.NORTH, southIcons[idx % southIcons.length], true);
			idx++;
		}

		// Ender Chest tucked neatly by the north entry
		level.setBlock(new BlockPos(-7, y0 + 1, -5),
			Blocks.ENDER_CHEST.defaultBlockState().setValue(EnderChestBlock.FACING, Direction.SOUTH), 2);

		// West Archive Wall (x = -16, z = -4..4, y0+1..y0+3): Chiseled Bookshelves ready for Linking Books! (NO command blocks!)
		for (int z = -4; z <= 4; z++) {
			for (int dy = 1; dy <= 3; dy++) {
				level.setBlock(new BlockPos(-16, y0 + dy, z),
					Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(ChiseledBookShelfBlock.FACING, Direction.EAST), 2);
			}
		}

		// Freestanding Level-30 Enchanting Sanctuary centered at (-11, y0+1, 0) wrapped in Pale Oak + Quartz canopy
		int ex = -11, ez = 0;
		level.setBlock(new BlockPos(ex, y0, ez), Blocks.SEA_LANTERN.defaultBlockState(), 2);
		level.setBlock(new BlockPos(ex, y0 + 1, ez), Blocks.ENCHANTING_TABLE.defaultBlockState(), 2);
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (Math.abs(dx) < 2 && Math.abs(dz) < 2) continue;
				if (dx == 2 && Math.abs(dz) <= 1) continue; // Open east entry doorway into enchanting alcove
				for (int dy = 1; dy <= 2; dy++) {
					level.setBlock(new BlockPos(ex + dx, y0 + dy, ez + dz), Blocks.BOOKSHELF.defaultBlockState(), 2);
				}
				level.setBlock(new BlockPos(ex + dx, y0 + 3, ez + dz), po, 2);
			}
		}
		// Overhead canopy framing the enchanting chamber
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
					level.setBlock(new BlockPos(ex + dx, y0 + 3, ez + dz), po, 2);
				}
			}
		}
		// Twin Lecterns flanking the Enchanting Chamber entrance
		level.setBlock(new BlockPos(-8, y0 + 1, -2),
			Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.EAST), 2);
		level.setBlock(new BlockPos(-8, y0 + 1, 2),
			Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.EAST), 2);

		// Horizontal End Rod light rails
		for (int x = -15; x <= -8; x++) {
			level.setBlock(new BlockPos(x, y0 + 5, -4),
				Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.EAST), 2);
			level.setBlock(new BlockPos(x, y0 + 5, 4),
				Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.EAST), 2);
		}
	}

	private static void buildNorthBedroomAndArmoryWing(ServerLevel level, int y0) {
		BlockState sq = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		BlockState qb = Blocks.QUARTZ_BRICKS.defaultBlockState();
		BlockState qp = Blocks.QUARTZ_PILLAR.defaultBlockState();
		BlockState sqSlab = Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
		BlockState po = Blocks.PALE_OAK_PLANKS.defaultBlockState();
		BlockState glass = Blocks.GLASS.defaultBlockState();
		BlockState whitePane = Blocks.STAINED_GLASS_PANE.white().defaultBlockState();

		// Footprint x = -5..5, z = -15..-7
		for (int x = -5; x <= 5; x++) {
			for (int z = -15; z <= -7; z++) {
				int ax = Math.abs(x);
				level.setBlock(new BlockPos(x, y0, z), (ax == 5 || z == -15) ? qb : sq, 2);
				boolean outer = (ax == 5 || z == -15);
				if (outer) {
					for (int dy = 1; dy <= 5; dy++) {
						BlockPos p = new BlockPos(x, y0 + dy, z);
						boolean window = (ax == 5 && z >= -13 && z <= -9 && dy >= 2 && dy <= 4);
						if (window) {
							level.setBlock(p, whitePane, 2);
						} else if (z == -15 && ax <= 3 && dy >= 1 && dy <= 4) {
							// Recessed pale-oak armory showcase wall
							level.setBlock(p, po, 2);
						} else if (ax == 5 && z == -15) {
							level.setBlock(p, qp, 2);
						} else {
							level.setBlock(p, sq, 2);
						}
					}
				}
				boolean sky = (ax <= 2 && z >= -13 && z <= -9);
				level.setBlock(new BlockPos(x, y0 + 6, z), sky ? glass : sq, 2);
				if (outer) level.setBlock(new BlockPos(x, y0 + 7, z), sqSlab, 2);
			}
		}

		// 3 Armory Display Plinths & Armor Stands against the North Pale-Oak Wall (facing SOUTH)
		for (int ax : new int[]{-2, 0, 2}) {
			level.setBlock(new BlockPos(ax, y0, -13), Blocks.SEA_LANTERN.defaultBlockState(), 2);
			ArmorStand stand = new ArmorStand(EntityTypes.ARMOR_STAND, level);
			stand.snapTo(ax + 0.5, y0 + 1.0, -13.0 + 0.5, 0.0f, 0.0f);
			level.addFreshEntity(stand);
		}

		// Crisp White Bed along the East Alcove (facing EAST against east wall) + Nightstand
		BlockState bedFoot = Blocks.BED.white().defaultBlockState()
			.setValue(BedBlock.FACING, Direction.EAST)
			.setValue(BedBlock.PART, BedPart.FOOT);
		BlockState bedHead = Blocks.BED.white().defaultBlockState()
			.setValue(BedBlock.FACING, Direction.EAST)
			.setValue(BedBlock.PART, BedPart.HEAD);
		level.setBlock(new BlockPos(3, y0 + 1, -10), bedFoot, 2);
		level.setBlock(new BlockPos(4, y0 + 1, -10), bedHead, 2);
		level.setBlock(new BlockPos(4, y0 + 1, -11), sq, 2);
		level.setBlock(new BlockPos(4, y0 + 2, -11), Blocks.LANTERN.defaultBlockState(), 2);
		level.setBlock(new BlockPos(4, y0 + 1, -9), sq, 2);
		level.setBlock(new BlockPos(4, y0 + 2, -9), Blocks.POTTED_TORCHFLOWER.defaultBlockState(), 2);

		// Gallery Paintings on the West Wall facing EAST
		placePainting(level, new BlockPos(-4, y0 + 3, -11), Direction.EAST);
		// End Rod cornice lights
		for (int z = -13; z <= -9; z++) {
			level.setBlock(new BlockPos(-4, y0 + 5, z),
				Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.EAST), 2);
			level.setBlock(new BlockPos(4, y0 + 5, z),
				Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.WEST), 2);
		}
	}

	private static void buildCornerCropGardens(ServerLevel level, int y0) {
		BlockState curb = Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
		BlockState farm = Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7);
		BlockState wheat = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7);
		BlockState carrots = Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 7);

		// 4 crisp 7x7 corner courtyard gardens tucked cleanly between the wings!
		int[][] centers = {{-11, -11}, {11, -11}, {-11, 11}, {11, 11}};
		for (int i = 0; i < centers.length; i++) {
			int cx = centers[i][0], cz = centers[i][1];
			boolean useWheat = (i % 2 == 0);
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					BlockPos floorPos = new BlockPos(cx + dx, y0, cz + dz);
					BlockPos topPos = floorPos.above();
					boolean edge = (Math.abs(dx) == 3 || Math.abs(dz) == 3);
					if (edge) {
						level.setBlock(floorPos, Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
						level.setBlock(topPos, curb, 2);
					} else if (dx == 0 && dz == 0) {
						level.setBlock(floorPos.below(), Blocks.SEA_LANTERN.defaultBlockState(), 2);
						level.setBlock(floorPos, Blocks.WATER.defaultBlockState(), 2);
						level.setBlock(topPos, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState(), 2);
						level.setBlock(topPos.above(),
							Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP), 2);
					} else {
						level.setBlock(floorPos, farm, 2);
						level.setBlock(topPos, useWheat ? wheat : carrots, 2);
					}
				}
			}
		}
	}

	private static void buildWalkwaysAndFourGazebos(ServerLevel level, int y0) {
		BlockState sq = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		BlockState qb = Blocks.QUARTZ_BRICKS.defaultBlockState();

		// 1. Radiating cardinal white Smooth-Quartz walkways from the residence out to the perimeter ring
		// South Entry Promenade (z = 15..25)
		for (int z = 15; z <= 25; z++) {
			for (int x = -1; x <= 1; x++) {
				level.setBlock(new BlockPos(x, y0, z), (x == 0 ? sq : qb), 2);
			}
		}
		// Perimeter ring walkway connecting all 4 outer corner gazebos cleanly at ±24!
		for (int c = -24; c <= 24; c++) {
			for (int w = -1; w <= 1; w++) {
				// South & North connecting paths (z = ±24)
				level.setBlock(new BlockPos(c, y0, 24 + w), (w == 0 ? sq : qb), 2);
				level.setBlock(new BlockPos(c, y0, -24 + w), (w == 0 ? sq : qb), 2);
				// East & West connecting paths (x = ±24)
				level.setBlock(new BlockPos(24 + w, y0, c), (w == 0 ? sq : qb), 2);
				level.setBlock(new BlockPos(-24 + w, y0, c), (w == 0 ? sq : qb), 2);
			}
		}

		// 2. Build the 4 Outer 4-Pillar Cantilevered Smooth-Quartz Gazebos at (±24, ±24)
		for (int gx : new int[]{-24, 24}) {
			for (int gz : new int[]{-24, 24}) {
				buildQuartzGazebo(level, gx, y0, gz);
			}
		}
	}

	/**
	 * Builds a 9x9 Cantilevered Smooth-Quartz Gazebo with:
	 * - Raised Smooth-Quartz deck + stepped inward-facing entry stairs
	 * - Connected white stained-glass balustrades
	 * - 4 corner Quartz Pillar columns
	 * - Coffered stepped interior ceiling tapering up to a centered Sea Lantern
	 * - Stepped Smooth-Quartz pyramid roof crowned by a burning Soul-Fire blue brazier!
	 */
	public static void buildQuartzGazebo(ServerLevel level, int cx, int y0, int cz) {
		BlockState sq = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		BlockState qb = Blocks.QUARTZ_BRICKS.defaultBlockState();
		BlockState qp = Blocks.QUARTZ_PILLAR.defaultBlockState();
		BlockState sqSlab = Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
		BlockState sqStair = Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState();
		BlockState whitePane = Blocks.STAINED_GLASS_PANE.white().defaultBlockState();

		// Clear headroom & lay raised deck (y0+1, -4..4)
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				int ax = Math.abs(dx), az = Math.abs(dz);
				for (int dy = 1; dy <= 11; dy++) {
					level.setBlock(new BlockPos(cx + dx, y0 + dy, cz + dz), Blocks.AIR.defaultBlockState(), 2);
				}
				level.setBlock(new BlockPos(cx + dx, y0, cz + dz), sq, 2);
				if (ax <= 3 && az <= 3) {
					boolean rim = (ax == 3 || az == 3);
					level.setBlock(new BlockPos(cx + dx, y0 + 1, cz + dz), rim ? qb : sq, 2);
				}
			}
		}

		// Wide 3-wide entry stairs along the two inward-facing promenade edges
		Direction inwardX = (cx > 0) ? Direction.WEST : Direction.EAST;
		Direction inwardZ = (cz > 0) ? Direction.NORTH : Direction.SOUTH;
		for (int w = -1; w <= 1; w++) {
			level.setBlock(new BlockPos(cx + inwardX.getStepX() * 4, y0 + 1, cz + w),
				sqStair.setValue(StairBlock.FACING, inwardX.getOpposite()), 2);
			level.setBlock(new BlockPos(cx + w, y0 + 1, cz + inwardZ.getStepZ() * 4),
				sqStair.setValue(StairBlock.FACING, inwardZ.getOpposite()), 2);
		}

		// Connected white-glass balustrades on the perimeter (open on the two inward entry sides!)
		for (int d = -2; d <= 2; d++) {
			if (cx > 0) level.setBlock(new BlockPos(cx + 3, y0 + 2, cz + d), whitePane, 2);
			else level.setBlock(new BlockPos(cx - 3, y0 + 2, cz + d), whitePane, 2);
			if (cz > 0) level.setBlock(new BlockPos(cx + d, y0 + 2, cz + 3), whitePane, 2);
			else level.setBlock(new BlockPos(cx + d, y0 + 2, cz - 3), whitePane, 2);
		}

		// 4 Corner Quartz Pillar Columns (y0+2..y0+5)
		for (int sx : new int[]{-3, 3}) {
			for (int sz : new int[]{-3, 3}) {
				for (int dy = 2; dy <= 5; dy++) {
					level.setBlock(new BlockPos(cx + sx, y0 + dy, cz + sz), qp, 2);
				}
			}
		}

		// Signature Coffered Stepped Interior Ceiling + Stepped Cantilevered Pyramid Roof (y0+6..y0+9)
		// Tier 1: Outer cantilevered cornice ring at y0+6 (-4..4 perimeter & -3..3 outer coffer)
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				int m = Math.max(Math.abs(dx), Math.abs(dz));
				if (m == 4) {
					level.setBlock(new BlockPos(cx + dx, y0 + 6, cz + dz), sqSlab, 2);
				} else if (m == 3) {
					level.setBlock(new BlockPos(cx + dx, y0 + 6, cz + dz), sq, 2);
				}
			}
		}
		// Tier 2: Stepped coffer ring at y0+7 (-2..2 hollow ring) + stepped roof ledge at m==3
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				int m = Math.max(Math.abs(dx), Math.abs(dz));
				if (m == 3) {
					level.setBlock(new BlockPos(cx + dx, y0 + 7, cz + dz), sqSlab, 2);
				} else if (m == 2) {
					level.setBlock(new BlockPos(cx + dx, y0 + 7, cz + dz), sq, 2);
				}
			}
		}
		// Tier 3: Inner coffer taper at y0+8 (-1..1 ring around centered Sea Lantern!)
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				int m = Math.max(Math.abs(dx), Math.abs(dz));
				if (m == 2) {
					level.setBlock(new BlockPos(cx + dx, y0 + 8, cz + dz), sqSlab, 2);
				} else if (m == 1) {
					level.setBlock(new BlockPos(cx + dx, y0 + 8, cz + dz), sq, 2);
				}
			}
		}
		// Centered glowing apex block inside the stepped coffered ceiling!
		level.setBlock(new BlockPos(cx, y0 + 8, cz), Blocks.SEA_LANTERN.defaultBlockState(), 2);

		// Crowning Soul-Fire Brazier perched directly atop the pyramid roof (y0+9..y0+10)!
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) {
					level.setBlock(new BlockPos(cx, y0 + 9, cz), Blocks.SOUL_SAND.defaultBlockState(), 2);
					level.setBlock(new BlockPos(cx, y0 + 10, cz), Blocks.SOUL_FIRE.defaultBlockState(), 2);
				} else {
					level.setBlock(new BlockPos(cx + dx, y0 + 9, cz + dz),
						sqSlab.setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.BOTTOM), 2);
				}
			}
		}
	}

	private static void placeFramedItem(ServerLevel level, BlockPos pos, Direction facing, ItemStack item, boolean glow) {
		try {
			ItemFrame frame = glow ? new GlowItemFrame(level, pos, facing) : new ItemFrame(level, pos, facing);
			frame.setItem(item, false);
			level.addFreshEntity(frame);
		} catch (Exception ignored) {
		}
	}

	private static void placePainting(ServerLevel level, BlockPos pos, Direction facing) {
		try {
			Painting.create(level, pos, facing).ifPresent(level::addFreshEntity);
		} catch (Exception ignored) {
		}
	}
}
