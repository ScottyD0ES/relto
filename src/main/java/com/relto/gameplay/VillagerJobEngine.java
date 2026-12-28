package com.relto.gameplay;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import com.relto.age.AgeState;
import com.relto.age.ReltoSavedData;
import com.relto.registry.ReltoBlocks;
import com.relto.registry.ReltoItems;
import com.relto.world.AgeChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Real-World Villager Job & Resource Harvesting Engine (Relto v1.0.15):
 * - Assigns authentic biome-matched VillagerTypes, vanilla VillagerProfessions (preserving trading!),
 *   and visible held work tools tailored to each Age's Industry, Resource Focus & Village Style.
 * - Drives an active 1Hz work/harvest/haul loop for nearby village workers:
 *     * FARMER     — Walks to real village CropBlocks, harvests mature crops & replants them, fertilizes growing crops.
 *     * MINER      — Walks to exposed ore blocks / quarry veins / mineheads / blast furnaces, chips real local ores.
 *     * LUMBERJACK — Walks to natural outdoor tree trunks (with leaves overhead) or sawmills, chops real logs & replants saplings.
 *     * FISHERMAN  — Walks to dry docks/piers/shorelines bordering water, casts with splash particles & hauls real fish/kelp/prismarine.
 *     * BLACKSMITH — Works at Blast Furnaces, Anvils & Grindstones forging real ingots, torches, rails & iron gear.
 *     * SCHOLAR    — Works at Lecterns, Bookshelves & Shrines producing paper, books, lapis, ink & rare Stabilizer Crystals.
 * - Workers physically carry their harvested ItemStacks back to town and deposit them into Village Stockpile Chests
 *   (or straight into the Offering Shrine once the player is Revered!).
 */
public final class VillagerJobEngine {
	public static final String JOB_TAG_PREFIX = "relto_job_";

	public enum WorkerRole {
		FARMER("farmer", VillagerProfession.FARMER, Items.IRON_HOE),
		MINER("miner", VillagerProfession.MASON, Items.IRON_PICKAXE),
		LUMBERJACK("lumberjack", VillagerProfession.FLETCHER, Items.IRON_AXE),
		FISHERMAN("fisherman", VillagerProfession.FISHERMAN, Items.FISHING_ROD),
		BLACKSMITH("blacksmith", VillagerProfession.TOOLSMITH, Items.IRON_PICKAXE),
		SCHOLAR("scholar", VillagerProfession.LIBRARIAN, Items.BOOK);

		public final String id;
		public final ResourceKey<VillagerProfession> profession;
		public final Item defaultTool;

		WorkerRole(String id, ResourceKey<VillagerProfession> profession, Item defaultTool) {
			this.id = id;
			this.profession = profession;
			this.defaultTool = defaultTool;
		}

		public static WorkerRole fromId(String id) {
			for (WorkerRole r : values()) {
				if (r.id.equals(id)) return r;
			}
			return null;
		}
	}

	private enum Phase {
		SEEK_WORK,
		MOVING_TO_WORK,
		WORKING,
		DELIVERING
	}

	private static final class WorkerState {
		Phase phase = Phase.SEEK_WORK;
		BlockPos workTarget = null;
		BlockPos standPos = null;
		BlockPos dropoffPos = null;
		int ticksInPhase = 0;
		int workTicks = 0;
		int harvestsCompleted = 0;
		final List<ItemStack> carried = new ArrayList<>();
	}

	private static final Map<UUID, WorkerState> WORKER_STATES = new HashMap<>();

	private VillagerJobEngine() {}

	/**
	 * Maps an Age's PrimaryBiome to the best matching vanilla VillagerType outfit.
	 */
	public static ResourceKey<VillagerType> resolveVillagerType(AgeConfig cfg) {
		return switch (cfg.primaryBiome()) {
			case GOLDEN_DESERT, RED_WASTELAND -> VillagerType.DESERT;
			case CRIMSON_SAVANNA, AMBER_CANOPY -> VillagerType.SAVANNA;
			case GLACIAL_TUNDRA, HIGHLAND_PEAKS -> VillagerType.SNOW;
			case TELEDAHN_LAGOON, SPIRAL_FEN, ROSE_CHASM -> VillagerType.SWAMP;
			case KADISH_TITANWOOD, VIOLET_CANOPY -> VillagerType.JUNGLE;
			case STONY_BARRENS, VOLCANIC_ASH, CRIMSON_SPIRES -> VillagerType.TAIGA;
			default -> VillagerType.PLAINS;
		};
	}

	/**
	 * Picks a balanced, civilization-appropriate WorkerRole for villager #index in an Age.
	 */
	public static WorkerRole pickRoleForIndex(AgeConfig cfg, int index) {
		VillageStyle vStyle = cfg.resolvedVillageStyle();
		IndustryType industry = cfg.resolvedIndustry();
		ResourceFocus focus = cfg.resourceFocus();

		// Tailor crew composition to the world's actual geography and industry!
		WorkerRole[] roster;
		if (vStyle == VillageStyle.CHANNELWOOD_BOG || vStyle == VillageStyle.SEA_CITADEL || industry == IndustryType.HARBOR_FISHERY) {
			roster = new WorkerRole[]{
				WorkerRole.FISHERMAN, WorkerRole.FISHERMAN, WorkerRole.LUMBERJACK,
				WorkerRole.FARMER, WorkerRole.BLACKSMITH, WorkerRole.SCHOLAR, WorkerRole.FISHERMAN
			};
		} else if (vStyle == VillageStyle.CANYON_SANCTUARY || vStyle == VillageStyle.UNDERGROUND_CAVERN
			|| industry == IndustryType.MINEHEAD || industry == IndustryType.CRYSTAL_QUARRY
			|| focus == ResourceFocus.DIAMOND_RICH || focus == ResourceFocus.GOLD_EMERALD
			|| focus == ResourceFocus.IRON_COAL || focus == ResourceFocus.CRYSTAL_LAPIS || focus == ResourceFocus.ANCIENT_DEBRIS) {
			roster = new WorkerRole[]{
				WorkerRole.MINER, WorkerRole.MINER, WorkerRole.BLACKSMITH,
				WorkerRole.FARMER, WorkerRole.SCHOLAR, WorkerRole.MINER, WorkerRole.LUMBERJACK
			};
		} else if (industry == IndustryType.LUMBER_MILL || focus == ResourceFocus.TIMBER_HARVEST || vStyle == VillageStyle.TREE_FORT) {
			roster = new WorkerRole[]{
				WorkerRole.LUMBERJACK, WorkerRole.LUMBERJACK, WorkerRole.FARMER,
				WorkerRole.BLACKSMITH, WorkerRole.MINER, WorkerRole.SCHOLAR, WorkerRole.LUMBERJACK
			};
		} else {
			// Balanced settled town / Walled Compound / Windmill Granary crew
			roster = new WorkerRole[]{
				WorkerRole.FARMER, WorkerRole.FARMER, WorkerRole.MINER,
				WorkerRole.BLACKSMITH, WorkerRole.LUMBERJACK, WorkerRole.FISHERMAN, WorkerRole.SCHOLAR
			};
		}
		return roster[Math.floorMod(index, roster.length)];
	}

	/**
	 * Equips a villager with their biome attire, locked vanilla profession (for trading!), job tag, and visible work tool.
	 */
	public static void assignVillagerJob(ServerLevel level, Villager v, AgeConfig cfg, WorkerRole role) {
		v.addTag(JOB_TAG_PREFIX + role.id);
		var reg = level.registryAccess();
		ResourceKey<VillagerType> vType = resolveVillagerType(cfg);
		v.setVillagerData(v.getVillagerData()
			.withType(reg, vType)
			.withProfession(reg, role.profession)
			.withLevel(Math.max(2, v.getVillagerData().level())));
		// Ensure XP >= 10 so vanilla AI keeps their assigned profession permanently while keeping vanilla trades active!
		if (v.getVillagerXp() < 10) {
			v.setVillagerXp(10);
		}
		Item tool = role.defaultTool;
		if (role == WorkerRole.MINER && cfg.resourceFocus() == ResourceFocus.DIAMOND_RICH) {
			tool = Items.DIAMOND_PICKAXE;
		}
		v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(tool));
		v.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
	}

	public static WorkerRole getVillagerRole(Villager v) {
		for (String tag : v.entityTags()) {
			if (tag.startsWith(JOB_TAG_PREFIX)) {
				return WorkerRole.fromId(tag.substring(JOB_TAG_PREFIX.length()));
			}
		}
		return null;
	}

	/**
	 * 1Hz server-side tick driving real-world villager harvesting & chest delivery around loaded players.
	 * Skips any villager currently fleeing/panicking from hostile threats or rival players.
	 */
	public static void tickVillagerWorker(
		ServerLevel level, AgeState state, AgeConfig cfg, AgePalette.BlockPalette pal,
		AgeConfig.TribeInfo tribe, Villager v, int standing, boolean busyFleeing, long gameTime
	) {
		// Seamlessly enroll existing villagers from older saves into active jobs on first tick!
		WorkerRole role = getVillagerRole(v);
		if (role == null) {
			role = pickRoleForIndex(cfg, Math.abs(v.getUUID().hashCode()));
			assignVillagerJob(level, v, cfg, role);
		}
		if (busyFleeing || v.isSleeping() || v.isBaby() || !v.isAlive()) return;

		// Keep tool visibly held during active work shifts
		if (v.getMainHandItem().isEmpty()) {
			Item tool = (role == WorkerRole.MINER && cfg.resourceFocus() == ResourceFocus.DIAMOND_RICH)
				? Items.DIAMOND_PICKAXE : role.defaultTool;
			v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(tool));
		}

		// Periodically prune dead/unloaded states to keep memory tiny
		if (WORKER_STATES.size() > 256 && gameTime % 400L == 0L) {
			WORKER_STATES.clear();
		}

		WorkerState ws = WORKER_STATES.computeIfAbsent(v.getUUID(), id -> new WorkerState());
		ws.ticksInPhase++;
		Random rand = new Random(gameTime ^ v.getUUID().getLeastSignificantBits());

		// Give up & re-search if stuck in any movement phase for > 18 seconds
		if ((ws.phase == Phase.MOVING_TO_WORK || ws.phase == Phase.DELIVERING) && ws.ticksInPhase > 18) {
			if (ws.phase == Phase.DELIVERING && !ws.carried.isEmpty() && ws.dropoffPos != null) {
				// Fallback: deliver cleanly if close enough or deposit into tribe storage
				tryDepositAt(level, v, ws.dropoffPos, ws, state, cfg);
			}
			ws.phase = ws.carried.isEmpty() ? Phase.SEEK_WORK : Phase.DELIVERING;
			ws.ticksInPhase = 0;
			ws.workTarget = null;
			ws.standPos = null;
		}

		switch (ws.phase) {
			case SEEK_WORK -> {
				// Stagger searches so not all villagers scan blocks on the exact same second
				if ((gameTime / 20L + Math.abs(v.getId())) % 3L != 0L) return;
				BlockPos[] found = findWorkTarget(level, v, role, cfg, rand);
				if (found != null) {
					ws.workTarget = found[0];
					ws.standPos = found[1];
					ws.phase = Phase.MOVING_TO_WORK;
					ws.ticksInPhase = 0;
					ws.workTicks = 0;
					v.getNavigation().moveTo(ws.standPos.getX() + 0.5, ws.standPos.getY(), ws.standPos.getZ() + 0.5, 0.72);
				}
			}

			case MOVING_TO_WORK -> {
				if (ws.workTarget == null || ws.standPos == null) {
					ws.phase = Phase.SEEK_WORK;
					ws.ticksInPhase = 0;
					return;
				}
				double distSq = v.blockPosition().distSqr(ws.standPos);
				if (distSq <= 6.25 || v.blockPosition().distSqr(ws.workTarget) <= 9.0) {
					v.getNavigation().stop();
					ws.phase = Phase.WORKING;
					ws.ticksInPhase = 0;
					ws.workTicks = 0;
				} else if (ws.ticksInPhase % 3 == 0) {
					v.getNavigation().moveTo(ws.standPos.getX() + 0.5, ws.standPos.getY(), ws.standPos.getZ() + 0.5, 0.72);
				}
			}

			case WORKING -> {
				if (ws.workTarget == null) {
					ws.phase = Phase.SEEK_WORK;
					ws.ticksInPhase = 0;
					return;
				}
				v.getLookControl().setLookAt(
					ws.workTarget.getX() + 0.5, ws.workTarget.getY() + 0.5, ws.workTarget.getZ() + 0.5,
					30.0f, 30.0f
				);
				v.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
				ws.workTicks++;

				emitWorkFeedback(level, ws.workTarget, role, false);

				// After 3 seconds of active work, harvest real world resources!
				if (ws.workTicks >= 3) {
					List<ItemStack> yield = performRealHarvest(level, v, ws.workTarget, role, cfg, pal, state, rand);
					for (ItemStack s : yield) {
						if (!s.isEmpty()) ws.carried.add(s);
					}
					ws.harvestsCompleted++;
					emitWorkFeedback(level, ws.workTarget, role, true);

					// After 2 harvests (or once carrying >= 3 stacks), walk back to village storage chest / Offering Shrine!
					if (ws.carried.size() >= 2 || ws.harvestsCompleted >= 2) {
						ws.dropoffPos = findDropoffContainer(level, v.blockPosition(), tribe, cfg, standing >= 60);
						if (ws.dropoffPos != null) {
							ws.phase = Phase.DELIVERING;
							ws.ticksInPhase = 0;
							v.getNavigation().moveTo(ws.dropoffPos.getX() + 0.5, ws.dropoffPos.getY(), ws.dropoffPos.getZ() + 0.5, 0.75);
						} else {
							// No chest in range yet; keep working & cap carried list cleanly
							while (ws.carried.size() > 6) ws.carried.remove(0);
							ws.phase = Phase.SEEK_WORK;
							ws.ticksInPhase = 0;
						}
					} else {
						ws.phase = Phase.SEEK_WORK;
						ws.ticksInPhase = 0;
					}
					ws.workTarget = null;
					ws.standPos = null;
				}
			}

			case DELIVERING -> {
				if (ws.dropoffPos == null || ws.carried.isEmpty()) {
					ws.phase = Phase.SEEK_WORK;
					ws.ticksInPhase = 0;
					return;
				}
				double distSq = v.blockPosition().distSqr(ws.dropoffPos);
				if (distSq <= 10.0) {
					v.getNavigation().stop();
					v.getLookControl().setLookAt(
						ws.dropoffPos.getX() + 0.5, ws.dropoffPos.getY() + 0.5, ws.dropoffPos.getZ() + 0.5,
						30.0f, 30.0f
					);
					v.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
					tryDepositAt(level, v, ws.dropoffPos, ws, state, cfg);
					ws.harvestsCompleted = 0;
					ws.dropoffPos = null;
					ws.phase = Phase.SEEK_WORK;
					ws.ticksInPhase = 0;
				} else if (ws.ticksInPhase % 3 == 0) {
					v.getNavigation().moveTo(ws.dropoffPos.getX() + 0.5, ws.dropoffPos.getY(), ws.dropoffPos.getZ() + 0.5, 0.75);
				}
			}
		}
	}

	/**
	 * Scans nearby loaded blocks around the villager for a genuine real-world work site matching their profession.
	 * Returns [targetBlockPos, safeDryStandPos], or null if none found this pulse.
	 */
	private static BlockPos[] findWorkTarget(ServerLevel level, Villager v, WorkerRole role, AgeConfig cfg, Random rand) {
		BlockPos origin = v.blockPosition();
		int radH = 26;
		int radV = 7;

		// Sample candidate offsets deterministically-randomly for ultra-fast O(1) per tick CPU footprint!
		BlockPos fallbackTarget = null;
		BlockPos fallbackStand = null;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

		for (int attempt = 0; attempt < 95; attempt++) {
			int dx = rand.nextInt(radH * 2 + 1) - radH;
			int dz = rand.nextInt(radH * 2 + 1) - radH;
			int dy = rand.nextInt(radV * 2 + 1) - radV;
			p.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
			if (!level.isLoaded(p)) continue;
			BlockState st = level.getBlockState(p);
			if (st.isAir()) continue;

			switch (role) {
				case FARMER -> {
					if (st.getBlock() instanceof CropBlock crop) {
						BlockPos stand = findDryStandAdjacent(level, p, true);
						if (stand != null) {
							if (crop.isMaxAge(st)) {
								return new BlockPos[]{p.immutable(), stand};
							}
							if (fallbackTarget == null) {
								fallbackTarget = p.immutable();
								fallbackStand = stand;
							}
						}
					} else if (st.is(Blocks.COMPOSTER) && fallbackTarget == null) {
						BlockPos stand = findDryStandAdjacent(level, p, false);
						if (stand != null) {
							fallbackTarget = p.immutable();
							fallbackStand = stand;
						}
					}
				}

				case MINER -> {
					if (isHarvestableOreBlock(st)) {
						BlockPos stand = findDryStandAdjacent(level, p, false);
						if (stand != null) return new BlockPos[]{p.immutable(), stand};
					} else if ((st.is(Blocks.BLAST_FURNACE) || st.is(Blocks.STONECUTTER) || st.is(Blocks.AMETHYST_BLOCK)
						|| st.is(Blocks.RAW_IRON_BLOCK) || st.is(Blocks.RAW_GOLD_BLOCK) || st.is(Blocks.RAIL)) && fallbackTarget == null) {
						BlockPos stand = findDryStandAdjacent(level, p, false);
						if (stand != null) {
							fallbackTarget = p.immutable();
							fallbackStand = stand;
						}
					}
				}

				case LUMBERJACK -> {
					if (isNaturalOutdoorTreeLog(level, p, st)) {
						BlockPos stand = findDryStandAdjacent(level, p, false);
						if (stand != null) return new BlockPos[]{p.immutable(), stand};
					} else if ((st.is(Blocks.STONECUTTER) || st.is(Blocks.FLETCHING_TABLE)) && fallbackTarget == null) {
						BlockPos stand = findDryStandAdjacent(level, p, false);
						if (stand != null) {
							fallbackTarget = p.immutable();
							fallbackStand = stand;
						}
					}
				}

				case FISHERMAN -> {
					if (st.is(Blocks.WATER) && level.getBlockState(p.above()).isAir()) {
						// Require a dry dock/shoreline block right beside water so Fishermen NEVER walk into the water!
						BlockPos stand = findDryStandAdjacent(level, p, false);
						if (stand != null && stand.getY() >= p.getY()) {
							return new BlockPos[]{p.immutable(), stand};
						}
					} else if ((st.is(Blocks.SMOKER) || st.is(Blocks.BARREL)) && fallbackTarget == null) {
						BlockPos stand = findDryStandAdjacent(level, p, false);
						if (stand != null) {
							fallbackTarget = p.immutable();
							fallbackStand = stand;
						}
					}
				}

				case BLACKSMITH -> {
					if (st.is(Blocks.BLAST_FURNACE) || st.is(Blocks.ANVIL) || st.is(Blocks.GRINDSTONE) || st.is(Blocks.SMITHING_TABLE)) {
						BlockPos stand = findDryStandAdjacent(level, p, false);
						if (stand != null) return new BlockPos[]{p.immutable(), stand};
					} else if (st.is(Blocks.FURNACE) && fallbackTarget == null) {
						BlockPos stand = findDryStandAdjacent(level, p, false);
						if (stand != null) {
							fallbackTarget = p.immutable();
							fallbackStand = stand;
						}
					}
				}

				case SCHOLAR -> {
					if (st.is(Blocks.LECTERN) || st.is(Blocks.BREWING_STAND) || st.is(ReltoBlocks.OFFERING_SHRINE)) {
						BlockPos stand = findDryStandAdjacent(level, p, false);
						if (stand != null) return new BlockPos[]{p.immutable(), stand};
					} else if (st.is(Blocks.BOOKSHELF) && fallbackTarget == null) {
						BlockPos stand = findDryStandAdjacent(level, p, false);
						if (stand != null) {
							fallbackTarget = p.immutable();
							fallbackStand = stand;
						}
					}
				}
			}
		}

		if (fallbackTarget != null && fallbackStand != null) {
			return new BlockPos[]{fallbackTarget, fallbackStand};
		}
		return null;
	}

	/**
	 * Finds a safe, dry, passable standing position adjacent to (or directly on, for crops) the target block.
	 */
	private static BlockPos findDryStandAdjacent(ServerLevel level, BlockPos target, boolean allowSelf) {
		if (allowSelf && isSafeDryStand(level, target)) {
			return target.immutable();
		}
		for (Direction dir : Direction.Plane.HORIZONTAL) {
			for (int dy : new int[]{0, 1, -1}) {
				BlockPos cand = target.relative(dir).offset(0, dy, 0);
				if (isSafeDryStand(level, cand)) {
					return cand.immutable();
				}
			}
		}
		return null;
	}

	private static boolean isSafeDryStand(ServerLevel level, BlockPos pos) {
		BlockState feet = level.getBlockState(pos);
		BlockState head = level.getBlockState(pos.above());
		BlockState floor = level.getBlockState(pos.below());
		if (feet.liquid() || head.liquid() || floor.liquid()) return false;
		if (!floor.isSolidRender() && !floor.is(Blocks.FARMLAND)) return false;
		boolean feetClear = feet.isAir() || feet.getBlock() instanceof CropBlock;
		return feetClear && head.isAir();
	}

	private static boolean isHarvestableOreBlock(BlockState st) {
		return st.is(Blocks.COAL_ORE) || st.is(Blocks.DEEPSLATE_COAL_ORE)
			|| st.is(Blocks.IRON_ORE) || st.is(Blocks.DEEPSLATE_IRON_ORE)
			|| st.is(Blocks.COPPER_ORE) || st.is(Blocks.DEEPSLATE_COPPER_ORE)
			|| st.is(Blocks.GOLD_ORE) || st.is(Blocks.DEEPSLATE_GOLD_ORE)
			|| st.is(Blocks.LAPIS_ORE) || st.is(Blocks.DEEPSLATE_LAPIS_ORE)
			|| st.is(Blocks.REDSTONE_ORE) || st.is(Blocks.DEEPSLATE_REDSTONE_ORE)
			|| st.is(Blocks.DIAMOND_ORE) || st.is(Blocks.DEEPSLATE_DIAMOND_ORE)
			|| st.is(Blocks.EMERALD_ORE) || st.is(Blocks.DEEPSLATE_EMERALD_ORE)
			|| st.is(Blocks.NETHER_QUARTZ_ORE) || st.is(Blocks.NETHER_GOLD_ORE)
			|| st.is(Blocks.AMETHYST_CLUSTER);
	}

	/**
	 * Verifies a log block belongs to a natural outdoor tree (not a house corner post, pier stilt, or 3x3 giant anchor tree!).
	 */
	private static boolean isNaturalOutdoorTreeLog(ServerLevel level, BlockPos pos, BlockState st) {
		if (!st.is(BlockTags.LOGS)) return false;
		// Reject logs sitting on planks/stone bricks (building beams & piers)
		BlockState below = level.getBlockState(pos.below());
		if (below.is(BlockTags.PLANKS) || below.is(Blocks.STONE_BRICKS) || below.is(Blocks.COBBLESTONE)) return false;
		// Reject 3x3 giant anchor trees by checking if 2+ horizontal neighbors are also logs!
		int adjLogs = 0;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (level.getBlockState(pos.relative(d)).is(BlockTags.LOGS)) adjLogs++;
		}
		if (adjLogs >= 2) return false;
		// Confirm genuine tree canopy leaves overhead within 2..10 blocks!
		for (int dy = 2; dy <= 10; dy++) {
			BlockState up = level.getBlockState(pos.above(dy));
			if (up.is(BlockTags.LEAVES)) return true;
			if (!up.is(BlockTags.LOGS) && !up.isAir()) return false;
		}
		return false;
	}

	/**
	 * Executes the real-world harvest action for the villager's job and returns real Minecraft ItemStacks!
	 */
	private static List<ItemStack> performRealHarvest(
		ServerLevel level, Villager v, BlockPos target, WorkerRole role,
		AgeConfig cfg, AgePalette.BlockPalette pal, AgeState state, Random rand
	) {
		List<ItemStack> drops = new ArrayList<>();
		BlockState st = level.getBlockState(target);

		switch (role) {
			case FARMER -> {
				if (st.getBlock() instanceof CropBlock crop) {
					if (crop.isMaxAge(st)) {
						// Actually harvest the real crop block and immediately replant at age 0!
						level.setBlock(target, crop.getStateForAge(0), 3);
						level.playSound(null, target, SoundEvents.CROP_BREAK.value(), SoundSource.BLOCKS, 0.55f, 1.0f);
						if (st.is(Blocks.WHEAT)) {
							drops.add(new ItemStack(Items.WHEAT, 2 + rand.nextInt(3)));
							if (rand.nextInt(3) == 0) drops.add(new ItemStack(Items.BREAD, 1 + rand.nextInt(2)));
						} else if (st.is(Blocks.CARROTS)) {
							drops.add(new ItemStack(Items.CARROT, 2 + rand.nextInt(3)));
						} else if (st.is(Blocks.POTATOES)) {
							drops.add(new ItemStack(Items.POTATO, 2 + rand.nextInt(3)));
						} else if (st.is(Blocks.BEETROOTS)) {
							drops.add(new ItemStack(Items.BEETROOT, 2 + rand.nextInt(2)));
						} else {
							drops.add(new ItemStack(Items.WHEAT, 2));
						}
					} else {
						// Tend & accelerate growing crop by +1..+2 stages so village farms visibly flourish!
						int newAge = Math.min(crop.getMaxAge(), crop.getAge(st) + 1 + rand.nextInt(2));
						level.setBlock(target, crop.getStateForAge(newAge), 3);
						level.playSound(null, target, SoundEvents.CROP_PLANTED.value(), SoundSource.BLOCKS, 0.45f, 1.15f);
						if (rand.nextBoolean()) {
							drops.add(new ItemStack(Items.BONE_MEAL, 1 + rand.nextInt(2)));
						}
					}
				} else {
					// Working at Composter -> yields fresh bread / wheat / bonemeal
					drops.add(new ItemStack(rand.nextBoolean() ? Items.BREAD : Items.WHEAT, 2 + rand.nextInt(3)));
				}
			}

			case MINER -> {
				if (isHarvestableOreBlock(st)) {
					// Chip real ore from the world block (replace with cobblestone/deepslate so terrain stays solid & hole-free!)
					BlockState replacement = st.is(Blocks.DEEPSLATE_COAL_ORE) || st.is(Blocks.DEEPSLATE_IRON_ORE)
						|| st.is(Blocks.DEEPSLATE_DIAMOND_ORE) || st.is(Blocks.DEEPSLATE_GOLD_ORE)
						|| st.is(Blocks.DEEPSLATE_LAPIS_ORE) || st.is(Blocks.DEEPSLATE_EMERALD_ORE)
						? Blocks.COBBLED_DEEPSLATE.defaultBlockState()
						: (st.is(Blocks.AMETHYST_CLUSTER) ? Blocks.AIR.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
					level.setBlock(target, replacement, 3);
					drops.add(itemForOreBlock(st, rand));
				} else {
					// Prospecting/smelting at Minehead, Quarry, Raw Ore Pile, or Blast Furnace yields real Age-matched ores!
					drops.add(rollAgeMineralYield(cfg, rand));
				}
				// Heavy industrial mining in greedy/high-strain worlds gently taps the Age's resource reserves
				if (cfg.developmentTier() == DevelopmentTier.INDUSTRIAL_CITY && cfg.resourceFocus().unrestBonus >= 0.25f) {
					state.drainStability(0.06f);
					ReltoSavedData.get(level.getServer()).setDirty();
				}
			}

			case LUMBERJACK -> {
				if (isNaturalOutdoorTreeLog(level, target, st)) {
					Item logItem = st.getBlock().asItem();
					// Check if cutting the base log above dirt/grass -> replant a matching sapling for sustainable forestry!
					BlockState below = level.getBlockState(target.below());
					boolean isBase = below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.DIRT) || below.is(Blocks.PODZOL)
						|| below.is(Blocks.MOSS_BLOCK) || below.is(Blocks.MUD);
					// Cut top-down 1-2 logs so trees don't leave floating bases; if base, replace with matching sapling!
					BlockPos topLog = target;
					while (level.getBlockState(topLog.above()).is(BlockTags.LOGS) && topLog.getY() - target.getY() < 7) {
						topLog = topLog.above();
					}
					if (topLog.equals(target) && isBase) {
						level.setBlock(target, resolveSaplingForLog(st.getBlock()), 3);
					} else {
						level.setBlock(topLog, Blocks.AIR.defaultBlockState(), 3);
					}
					drops.add(new ItemStack(logItem != Items.AIR ? logItem : pal.logBlock().asItem(), 2 + rand.nextInt(3)));
				} else {
					// Working at Sawmill Stonecutter / Fletching Table -> fresh native logs, planks & charcoal!
					drops.add(new ItemStack(pal.logBlock().asItem(), 3 + rand.nextInt(4)));
					if (rand.nextInt(3) == 0) drops.add(new ItemStack(Items.CHARCOAL, 2 + rand.nextInt(3)));
				}
			}

			case FISHERMAN -> {
				boolean nearSmoker = st.is(Blocks.SMOKER);
				int roll = rand.nextInt(10);
				if (roll < 4) {
					drops.add(new ItemStack(nearSmoker ? Items.COOKED_SALMON : Items.SALMON, 1 + rand.nextInt(3)));
				} else if (roll < 7) {
					drops.add(new ItemStack(nearSmoker ? Items.COOKED_COD : Items.COD, 2 + rand.nextInt(3)));
				} else if (roll == 7) {
					drops.add(new ItemStack(Items.KELP, 3 + rand.nextInt(4)));
				} else if (roll == 8) {
					drops.add(new ItemStack(Items.INK_SAC, 2 + rand.nextInt(2)));
				} else {
					drops.add(new ItemStack(Items.PRISMARINE_SHARD, 1 + rand.nextInt(3)));
				}
			}

			case BLACKSMITH -> {
				int roll = rand.nextInt(6);
				if (roll == 0) drops.add(new ItemStack(Items.IRON_INGOT, 2 + rand.nextInt(3)));
				else if (roll == 1) drops.add(new ItemStack(Items.COPPER_INGOT, 3 + rand.nextInt(4)));
				else if (roll == 2) drops.add(new ItemStack(Items.COAL, 4 + rand.nextInt(5)));
				else if (roll == 3) drops.add(new ItemStack(Items.TORCH, 6 + rand.nextInt(6)));
				else if (roll == 4) drops.add(new ItemStack(Items.RAIL, 4 + rand.nextInt(4)));
				else drops.add(new ItemStack(cfg.resourceFocus() == ResourceFocus.GOLD_EMERALD ? Items.GOLD_INGOT : Items.IRON_INGOT, 2));
			}

			case SCHOLAR -> {
				int roll = rand.nextInt(8);
				if (roll < 2) drops.add(new ItemStack(Items.PAPER, 3 + rand.nextInt(4)));
				else if (roll < 4) drops.add(new ItemStack(Items.BOOK, 1 + rand.nextInt(2)));
				else if (roll == 4) drops.add(new ItemStack(Items.LAPIS_LAZULI, 2 + rand.nextInt(4)));
				else if (roll == 5) drops.add(new ItemStack(Items.GLASS, 3 + rand.nextInt(4)));
				else if (roll == 6) drops.add(new ItemStack(Items.GLOWSTONE_DUST, 2 + rand.nextInt(3)));
				else drops.add(new ItemStack(rand.nextInt(3) == 0 ? ReltoItems.STABILIZER_CRYSTAL : Items.EMERALD, 1));
			}
		}

		return drops;
	}

	private static ItemStack itemForOreBlock(BlockState st, Random rand) {
		if (st.is(Blocks.DIAMOND_ORE) || st.is(Blocks.DEEPSLATE_DIAMOND_ORE)) return new ItemStack(Items.DIAMOND, 1);
		if (st.is(Blocks.EMERALD_ORE) || st.is(Blocks.DEEPSLATE_EMERALD_ORE)) return new ItemStack(Items.EMERALD, 1 + rand.nextInt(2));
		if (st.is(Blocks.GOLD_ORE) || st.is(Blocks.DEEPSLATE_GOLD_ORE) || st.is(Blocks.NETHER_GOLD_ORE)) return new ItemStack(Items.RAW_GOLD, 1 + rand.nextInt(2));
		if (st.is(Blocks.LAPIS_ORE) || st.is(Blocks.DEEPSLATE_LAPIS_ORE)) return new ItemStack(Items.LAPIS_LAZULI, 3 + rand.nextInt(4));
		if (st.is(Blocks.REDSTONE_ORE) || st.is(Blocks.DEEPSLATE_REDSTONE_ORE)) return new ItemStack(Items.REDSTONE, 3 + rand.nextInt(4));
		if (st.is(Blocks.COPPER_ORE) || st.is(Blocks.DEEPSLATE_COPPER_ORE)) return new ItemStack(Items.RAW_COPPER, 2 + rand.nextInt(3));
		if (st.is(Blocks.COAL_ORE) || st.is(Blocks.DEEPSLATE_COAL_ORE)) return new ItemStack(Items.COAL, 2 + rand.nextInt(3));
		if (st.is(Blocks.NETHER_QUARTZ_ORE)) return new ItemStack(Items.QUARTZ, 2 + rand.nextInt(3));
		if (st.is(Blocks.AMETHYST_CLUSTER)) return new ItemStack(Items.AMETHYST_SHARD, 2 + rand.nextInt(3));
		return new ItemStack(Items.RAW_IRON, 1 + rand.nextInt(2));
	}

	private static ItemStack rollAgeMineralYield(AgeConfig cfg, Random rand) {
		return switch (cfg.resourceFocus()) {
			case DIAMOND_RICH -> rand.nextInt(4) == 0
				? new ItemStack(Items.DIAMOND, 1)
				: new ItemStack(Items.RAW_IRON, 2 + rand.nextInt(3));
			case GOLD_EMERALD -> rand.nextBoolean()
				? new ItemStack(Items.RAW_GOLD, 2 + rand.nextInt(3))
				: new ItemStack(Items.EMERALD, 1 + rand.nextInt(2));
			case ANCIENT_DEBRIS -> rand.nextInt(7) == 0
				? new ItemStack(Items.NETHERITE_SCRAP, 1)
				: new ItemStack(Items.RAW_GOLD, 2 + rand.nextInt(3));
			case CRYSTAL_LAPIS -> switch (rand.nextInt(3)) {
				case 0 -> new ItemStack(Items.LAPIS_LAZULI, 3 + rand.nextInt(4));
				case 1 -> new ItemStack(Items.AMETHYST_SHARD, 3 + rand.nextInt(3));
				default -> new ItemStack(Items.QUARTZ, 3 + rand.nextInt(4));
			};
			case IRON_COAL -> rand.nextBoolean()
				? new ItemStack(Items.RAW_IRON, 2 + rand.nextInt(3))
				: new ItemStack(Items.COAL, 3 + rand.nextInt(4));
			default -> switch (rand.nextInt(4)) {
				case 0 -> new ItemStack(Items.RAW_IRON, 2 + rand.nextInt(2));
				case 1 -> new ItemStack(Items.COAL, 3 + rand.nextInt(3));
				case 2 -> new ItemStack(Items.RAW_COPPER, 2 + rand.nextInt(3));
				default -> new ItemStack(Items.COBBLESTONE, 4 + rand.nextInt(5));
			};
		};
	}

	private static BlockState resolveSaplingForLog(Block log) {
		if (log == Blocks.SPRUCE_LOG) return Blocks.SPRUCE_SAPLING.defaultBlockState();
		if (log == Blocks.BIRCH_LOG) return Blocks.BIRCH_SAPLING.defaultBlockState();
		if (log == Blocks.JUNGLE_LOG) return Blocks.JUNGLE_SAPLING.defaultBlockState();
		if (log == Blocks.ACACIA_LOG) return Blocks.ACACIA_SAPLING.defaultBlockState();
		if (log == Blocks.DARK_OAK_LOG) return Blocks.DARK_OAK_SAPLING.defaultBlockState();
		if (log == Blocks.CHERRY_LOG) return Blocks.CHERRY_SAPLING.defaultBlockState();
		if (log == Blocks.MANGROVE_LOG) return Blocks.MANGROVE_PROPAGULE.defaultBlockState();
		if (log == Blocks.CRIMSON_STEM) return Blocks.CRIMSON_FUNGUS.defaultBlockState();
		if (log == Blocks.WARPED_STEM) return Blocks.WARPED_FUNGUS.defaultBlockState();
		return Blocks.OAK_SAPLING.defaultBlockState();
	}

	private static void emitWorkFeedback(ServerLevel level, BlockPos pos, WorkerRole role, boolean finished) {
		double x = pos.getX() + 0.5;
		double y = pos.getY() + 0.9;
		double z = pos.getZ() + 0.5;
		switch (role) {
			case FARMER -> {
				if (finished) {
					level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z, 4, 0.3, 0.25, 0.3, 0.02);
				} else {
					level.playSound(null, pos, SoundEvents.VILLAGER_WORK_FARMER, SoundSource.NEUTRAL, 0.35f, 1.0f);
				}
			}
			case MINER -> {
				level.sendParticles(ParticleTypes.CRIT, x, y, z, finished ? 6 : 3, 0.25, 0.25, 0.25, 0.05);
				level.playSound(null, pos, finished ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.VILLAGER_WORK_MASON, SoundSource.NEUTRAL, 0.35f, 1.0f);
			}
			case LUMBERJACK -> {
				level.sendParticles(ParticleTypes.CRIT, x, y, z, finished ? 5 : 2, 0.25, 0.25, 0.25, 0.04);
				level.playSound(null, pos, SoundEvents.VILLAGER_WORK_FLETCHER, SoundSource.NEUTRAL, 0.35f, 0.95f);
			}
			case FISHERMAN -> {
				level.sendParticles(ParticleTypes.SPLASH, x, pos.getY() + 1.05, z, finished ? 10 : 5, 0.35, 0.1, 0.35, 0.08);
				level.sendParticles(ParticleTypes.FISHING, x, pos.getY() + 1.05, z, 4, 0.3, 0.05, 0.3, 0.04);
				if (finished) {
					level.playSound(null, pos, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.45f, 1.05f);
				}
			}
			case BLACKSMITH -> {
				level.sendParticles(ParticleTypes.FLAME, x, y + 0.2, z, 3, 0.2, 0.15, 0.2, 0.01);
				level.sendParticles(ParticleTypes.SMOKE, x, y + 0.4, z, 3, 0.15, 0.2, 0.15, 0.01);
				level.playSound(null, pos, finished ? SoundEvents.ANVIL_USE : SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.NEUTRAL, 0.3f, 1.1f);
			}
			case SCHOLAR -> {
				level.sendParticles(ParticleTypes.ENCHANT, x, y + 0.4, z, finished ? 8 : 4, 0.35, 0.35, 0.35, 0.15);
				if (finished) {
					level.playSound(null, pos, SoundEvents.VILLAGER_WORK_LIBRARIAN, SoundSource.NEUTRAL, 0.35f, 1.05f);
				}
			}
		}
	}

	/**
	 * Locates the tribe's Offering Shrine (works across Organic Villages, Walled Compounds, Canyon Sanctuary,
	 * Flooded Canopy, Sea Citadel, Tree Forts & Underground Caverns!).
	 */
	public static BlockPos findOfferingShrine(ServerLevel level, AgeConfig.TribeInfo tribe, AgeConfig cfg) {
		VillageStyle vStyle = cfg.resolvedVillageStyle();
		int cx = tribe.centerX();
		int cz = tribe.centerZ();
		int cy;
		if (vStyle == VillageStyle.CANYON_SANCTUARY) {
			cx = 18; cz = 62; cy = AgeChunkGenerator.SEA_LEVEL + 10;
		} else if (vStyle == VillageStyle.CHANNELWOOD_BOG) {
			cx = 0; cz = 56; cy = AgeChunkGenerator.SEA_LEVEL + 2;
		} else if (vStyle == VillageStyle.SEA_CITADEL) {
			cx = 0; cz = 48; cy = AgeChunkGenerator.SEA_LEVEL + 5;
		} else {
			int groundY = com.relto.world.AgeStructureGenerator.computeSafeGroundY(level, cx, cz);
			cy = tribe.underground() ? 26 : (tribe.treetop() ? Math.max(groundY, 65) + 13 : groundY + 1);
		}

		// Quick direct hit check first, then a tight scan around the plaza center
		BlockPos direct = new BlockPos(cx, cy, cz);
		if (level.isLoaded(direct) && level.getBlockEntity(direct) instanceof ReltoBlocks.OfferingShrineBlockEntity) {
			return direct;
		}
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -8; dx <= 8; dx++) {
			for (int dz = -8; dz <= 8; dz++) {
				for (int dy = -4; dy <= 5; dy++) {
					p.set(cx + dx, cy + dy, cz + dz);
					if (level.isLoaded(p) && level.getBlockEntity(p) instanceof ReltoBlocks.OfferingShrineBlockEntity) {
						return p.immutable();
					}
				}
			}
		}
		return null;
	}

	/**
	 * Finds the nearest valid drop-off Container for harvested resources:
	 * - When the player is Revered (standing >= 60): prefers the Offering Shrine directly!
	 * - Otherwise: prefers a nearby Village Stockpile Chest or Barrel (or Offering Shrine as fallback).
	 */
	private static BlockPos findDropoffContainer(
		ServerLevel level, BlockPos from, AgeConfig.TribeInfo tribe, AgeConfig cfg, boolean preferShrine
	) {
		BlockPos shrinePos = findOfferingShrine(level, tribe, cfg);
		if (preferShrine && shrinePos != null) {
			return shrinePos;
		}
		// Scan around the Shrine/plaza first for the Village Stockpile Chest or Barrel!
		BlockPos searchCenter = (shrinePos != null) ? shrinePos : from;
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -16; dx <= 16; dx += 1) {
			for (int dz = -16; dz <= 16; dz += 1) {
				for (int dy = -3; dy <= 4; dy++) {
					p.set(searchCenter.getX() + dx, searchCenter.getY() + dy, searchCenter.getZ() + dz);
					if (!level.isLoaded(p)) continue;
					BlockEntity be = level.getBlockEntity(p);
					if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) {
						double d = p.distSqr(from);
						if (d < bestDist) {
							bestDist = d;
							best = p.immutable();
						}
					}
				}
			}
		}
		return best != null ? best : shrinePos;
	}

	/**
	 * Deposits carried harvested ItemStacks into an OfferingShrineBlockEntity, ChestBlockEntity, or BarrelBlockEntity!
	 */
	private static void tryDepositAt(
		ServerLevel level, Villager v, BlockPos pos, WorkerState ws, AgeState state, AgeConfig cfg
	) {
		if (!level.isLoaded(pos)) return;
		BlockEntity be = level.getBlockEntity(pos);
		int deposited = 0;

		if (be instanceof ReltoBlocks.OfferingShrineBlockEntity shrine) {
			for (ItemStack stack : ws.carried) {
				if (shrine.depositTribute(stack)) deposited++;
			}
		} else if (be instanceof Container container) {
			for (ItemStack stack : ws.carried) {
				if (insertIntoContainer(container, stack)) deposited++;
			}
		}

		if (deposited > 0) {
			ws.carried.clear();
			level.playSound(null, pos, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.45f, 1.15f);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
				pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5, 5, 0.3, 0.25, 0.3, 0.02);
		}
	}

	/**
	 * Places a dedicated Village Resource Stockpile Chest beside a settlement's Offering Shrine,
	 * pre-seeded with starter local goods and actively refilled by working villagers!
	 */
	public static void placeVillageStockpileChest(
		ServerLevel level, BlockPos pos, AgeConfig cfg, AgePalette.BlockPalette pal, Random rand
	) {
		level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
		if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
			chest.setItem(0, new ItemStack(Items.BREAD, 4 + rand.nextInt(4)));
			chest.setItem(1, new ItemStack(pal.logBlock().asItem(), 8 + rand.nextInt(8)));
			chest.setItem(2, rollAgeMineralYield(cfg, rand));
			if (cfg.resolvedIndustry() == IndustryType.HARBOR_FISHERY
				|| cfg.resolvedVillageStyle() == VillageStyle.CHANNELWOOD_BOG
				|| cfg.resolvedVillageStyle() == VillageStyle.SEA_CITADEL) {
				chest.setItem(3, new ItemStack(Items.COOKED_SALMON, 4 + rand.nextInt(4)));
			} else {
				chest.setItem(3, new ItemStack(Items.COAL, 6 + rand.nextInt(6)));
			}
		}
	}

	/**
	 * Cleanly inserts or merges an ItemStack into any vanilla Container (Chest/Barrel).
	 */
	public static boolean insertIntoContainer(Container container, ItemStack stack) {
		if (stack.isEmpty()) return false;
		ItemStack remaining = stack.copy();
		int size = container.getContainerSize();
		// Pass 1: stack onto matching items
		for (int i = 0; i < size && !remaining.isEmpty(); i++) {
			ItemStack cur = container.getItem(i);
			if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, remaining) && cur.getCount() < cur.getMaxStackSize()) {
				int add = Math.min(remaining.getCount(), cur.getMaxStackSize() - cur.getCount());
				cur.grow(add);
				remaining.shrink(add);
			}
		}
		// Pass 2: fill empty slots
		for (int i = 0; i < size && !remaining.isEmpty(); i++) {
			if (container.getItem(i).isEmpty()) {
				container.setItem(i, remaining.copy());
				remaining.setCount(0);
			}
		}
		if (remaining.getCount() < stack.getCount()) {
			container.setChanged();
			return true;
		}
		return false;
	}
}
