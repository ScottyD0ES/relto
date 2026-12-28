package com.relto.gameplay;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import com.relto.age.AgeState;
import com.relto.age.ReltoSavedData;
import com.relto.registry.ReltoBlocks;
import com.relto.world.AgeChunkGenerator;
import com.relto.world.AgeStructureGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Random;

/**
 * Manages Indigenous Tribes (Villagers with intact vanilla professions & trading, or Piglins & Hoglins
 * immune to zombification):
 * - Visible Faction Dress/Armor (dyed leather or metal)
 * - 4-State Player Recognition (Rival emblem -> hostile; Neutral -> base disposition; Own emblem -> calm/trust; Offerings -> Revered)
 * - Cooperative vs. Warring inter-tribal encounters
 * - Voluntary Offering Shrine refills with local Age resources once Revered
 */
public final class TribeManager {
	public static final String TAG_PREFIX = "relto_tribe_";
	public static final String TAG_EMBLEM_PREFIX = "relto_emblem_";

	private TribeManager() {}

	public static void spawnInitialTribes(ServerLevel level, AgeState state) {
		AgeConfig cfg = state.getConfig();
		if (!cfg.hasLivingInhabitants()) return;

		List<AgeConfig.TribeInfo> tribes = cfg.resolveTribes();
		int popPerTribe = switch (cfg.developmentTier()) {
			case TRIBAL -> 7;
			case TOWN -> 11;
			case INDUSTRIAL_CITY -> 15;
		};

		VillageStyle vStyle = cfg.resolvedVillageStyle();
		for (AgeConfig.TribeInfo tribe : tribes) {
			int spawnCx = tribe.centerX();
			int spawnCz = tribe.centerZ();
			int baseY;
			double spawnRadius = tribe.treetop() ? 4.0 : 5.5;
			if (vStyle == VillageStyle.CANYON_SANCTUARY) {
				// Spawn cleanly on the dry East Mid-Cliff Pavilion Terrace (NEVER in the canyon river at x=0!)
				spawnCx = 19;
				spawnCz = 62;
				baseY = AgeChunkGenerator.SEA_LEVEL + 10;
				spawnRadius = 3.5;
			} else if (vStyle == VillageStyle.SEA_CITADEL) {
				// Spawn inside the dry Sea Citadel Grand Hall!
				spawnCx = 0;
				spawnCz = 48;
				baseY = AgeChunkGenerator.SEA_LEVEL + 5;
				spawnRadius = 5.0;
			} else if (vStyle == VillageStyle.CHANNELWOOD_BOG) {
				// Spawn cleanly on the dry Central Shrine Plaza Deck!
				spawnCx = 0;
				spawnCz = 56;
				baseY = AgeChunkGenerator.SEA_LEVEL + 2;
				spawnRadius = 3.2;
			} else {
				int groundY = AgeStructureGenerator.computeSafeGroundY(level, spawnCx, spawnCz);
				baseY = tribe.underground() ? 26
					: (tribe.treetop() ? Math.max(groundY, 65) + 13
					: groundY + 1);
			}

			for (int i = 0; i < popPerTribe; i++) {
				double angle = (i / (double) popPerTribe) * Math.PI * 2.0;
				double rx = spawnCx + Math.cos(angle) * spawnRadius;
				double rz = spawnCz + Math.sin(angle) * spawnRadius;

				if (cfg.indigenousType() == IndigenousType.VILLAGERS) {
					Villager v = EntityTypes.VILLAGER.create(level, EntitySpawnReason.STRUCTURE);
					if (v != null) {
						v.snapTo(rx, baseY, rz, (float) (angle * 57.3), 0.0f);
						v.setPersistenceRequired();
						v.addTag(TAG_PREFIX + tribe.tribeId());
						v.addTag(TAG_EMBLEM_PREFIX + tribe.emblem().ordinal());
						equipFactionDress(v, tribe.emblem(), true);
						VillagerJobEngine.assignVillagerJob(level, v, cfg, VillagerJobEngine.pickRoleForIndex(cfg, i));
						level.addFreshEntity(v);
					}
				} else {
					boolean spawnHoglin = (i % 3 == 2);
					if (spawnHoglin) {
						Hoglin h = EntityTypes.HOGLIN.create(level, EntitySpawnReason.STRUCTURE);
						if (h != null) {
							h.snapTo(rx, baseY, rz, 0.0f, 0.0f);
							h.setImmuneToZombification(true);
							h.setPersistenceRequired();
							h.addTag(TAG_PREFIX + tribe.tribeId());
							h.addTag(TAG_EMBLEM_PREFIX + tribe.emblem().ordinal());
							level.addFreshEntity(h);
						}
					} else {
						Piglin p = EntityTypes.PIGLIN.create(level, EntitySpawnReason.STRUCTURE);
						if (p != null) {
							p.snapTo(rx, baseY, rz, 0.0f, 0.0f);
							p.setImmuneToZombification(true);
							p.setPersistenceRequired();
							p.addTag(TAG_PREFIX + tribe.tribeId());
							p.addTag(TAG_EMBLEM_PREFIX + tribe.emblem().ordinal());
							equipFactionDress(p, tribe.emblem(), false);
							level.addFreshEntity(p);
						}
					}
				}
			}

			// Settled Towns & Industrial Villager Cities also have an Iron Golem defender on dry plaza ground!
			if (cfg.indigenousType() == IndigenousType.VILLAGERS && cfg.developmentTier() != DevelopmentTier.TRIBAL) {
				IronGolem golem = EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.STRUCTURE);
				if (golem != null) {
					golem.snapTo(spawnCx + 2.0, baseY, spawnCz + 2.0, 0.0f, 0.0f);
					golem.setPersistenceRequired();
					golem.addTag(TAG_PREFIX + tribe.tribeId());
					level.addFreshEntity(golem);
				}
			}
		}
	}

	private static void equipFactionDress(Mob mob, TribeEmblem emblem, boolean isVillager) {
		if (emblem.metalMaterial) {
			boolean gold = (emblem == TribeEmblem.GOLD);
			mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(gold ? Items.GOLDEN_HELMET : Items.IRON_HELMET));
			if (!isVillager) {
				mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(gold ? Items.GOLDEN_CHESTPLATE : Items.IRON_CHESTPLATE));
				mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(gold ? Items.GOLDEN_SWORD : Items.IRON_AXE));
			}
		} else {
			ItemStack cap = makeDyedArmor(Items.LEATHER_HELMET, emblem.rgb);
			mob.setItemSlot(EquipmentSlot.HEAD, cap);
			if (!isVillager) {
				mob.setItemSlot(EquipmentSlot.CHEST, makeDyedArmor(Items.LEATHER_CHESTPLATE, emblem.rgb));
				mob.setItemSlot(EquipmentSlot.LEGS, makeDyedArmor(Items.LEATHER_LEGGINGS, emblem.rgb));
				mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
			}
		}
		mob.setDropChance(EquipmentSlot.HEAD, 0.05f);
		mob.setDropChance(EquipmentSlot.CHEST, 0.05f);
	}

	private static ItemStack makeDyedArmor(Item armor, int rgb) {
		ItemStack s = new ItemStack(armor);
		s.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
		return s;
	}

	/**
	 * Checks whether a player is visibly wearing or holding a tribe's signature color/material emblem!
	 */
	public static boolean isPlayerShowingEmblem(ServerPlayer player, TribeEmblem emblem) {
		ItemStack[] wornAndHeld = {
			player.getItemBySlot(EquipmentSlot.HEAD),
			player.getItemBySlot(EquipmentSlot.CHEST),
			player.getItemBySlot(EquipmentSlot.LEGS),
			player.getItemBySlot(EquipmentSlot.FEET),
			player.getMainHandItem(),
			player.getOffhandItem()
		};

		for (ItemStack stack : wornAndHeld) {
			if (stack.isEmpty()) continue;
			if (stack.is(emblem.bannerItem())) return true;

			if (emblem == TribeEmblem.GOLD) {
				if (stack.is(Items.GOLDEN_HELMET) || stack.is(Items.GOLDEN_CHESTPLATE)
					|| stack.is(Items.GOLDEN_LEGGINGS) || stack.is(Items.GOLDEN_BOOTS)
					|| stack.is(Items.GOLD_INGOT)) return true;
			} else if (emblem == TribeEmblem.IRON) {
				if (stack.is(Items.IRON_HELMET) || stack.is(Items.IRON_CHESTPLATE)
					|| stack.is(Items.IRON_LEGGINGS) || stack.is(Items.IRON_BOOTS)
					|| stack.is(Items.IRON_INGOT)) return true;
			} else {
				DyedItemColor dyed = stack.get(DataComponents.DYED_COLOR);
				if (dyed != null && isCloseColor(dyed.rgb(), emblem.rgb)) return true;
			}
		}
		return false;
	}

	private static boolean isCloseColor(int a, int b) {
		int dr = ((a >> 16) & 0xFF) - ((b >> 16) & 0xFF);
		int dg = ((a >> 8) & 0xFF) - ((b >> 8) & 0xFF);
		int db = (a & 0xFF) - (b & 0xFF);
		return (dr * dr + dg * dg + db * db) < 16000;
	}

	/**
	 * Resolves the 3 signature prized items a specific tribe desires (matched to what's scarce or culturally prized in their Age!).
	 */
	public static Item[] resolveDesiredOfferings(AgeConfig cfg, AgeConfig.TribeInfo tribe) {
		VillageStyle vStyle = cfg.resolvedVillageStyle();
		IndustryType ind = cfg.resolvedIndustry();
		if (cfg.indigenousType() == IndigenousType.PIGLINS_HOGLINS || cfg.worldStyle() == WorldStyle.NETHER
			|| cfg.primaryBiome() == PrimaryBiome.VOLCANIC_ASH || cfg.primaryBiome() == PrimaryBiome.RED_WASTELAND) {
			return new Item[]{Items.GOLD_INGOT, Items.GOLDEN_APPLE, Items.DIAMOND};
		}
		if (ind == IndustryType.HARBOR_FISHERY || vStyle == VillageStyle.CHANNELWOOD_BOG || vStyle == VillageStyle.SEA_CITADEL) {
			return new Item[]{Items.IRON_INGOT, Items.LANTERN, Items.SPYGLASS};
		}
		if (ind == IndustryType.MINEHEAD || ind == IndustryType.CRYSTAL_QUARRY
			|| vStyle == VillageStyle.UNDERGROUND_CAVERN || vStyle == VillageStyle.CANYON_SANCTUARY) {
			return new Item[]{Items.GOLDEN_CARROT, Items.PUMPKIN_PIE, Items.HONEY_BOTTLE};
		}
		if (ind == IndustryType.LUMBER_MILL || vStyle == VillageStyle.TREE_FORT) {
			return new Item[]{Items.GOLD_INGOT, Items.EMERALD, Items.AMETHYST_SHARD};
		}
		return new Item[]{Items.EMERALD, Items.DIAMOND, Items.GOLDEN_APPLE};
	}

	private static String formatDesiredList(Item[] desired) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < desired.length; i++) {
			if (i > 0) sb.append(", ");
			sb.append(new ItemStack(desired[i]).getHoverName().getString());
		}
		return sb.toString();
	}

	/**
	 * Displays the tribe's current Standing rank and Signature Desired Offerings when opening an Offering Shrine.
	 */
	public static void onShrineOpened(ServerLevel level, ServerPlayer player, ReltoBlocks.OfferingShrineBlockEntity shrine) {
		var opt = com.relto.world.AgeManager.getAgeForLevel(level);
		if (opt.isEmpty()) return;
		AgeState state = opt.get();
		AgeConfig cfg = state.getConfig();
		List<AgeConfig.TribeInfo> tribes = cfg.resolveTribes();
		int tid = shrine.getTribeId();
		AgeConfig.TribeInfo tribe = (tid >= 0 && tid < tribes.size()) ? tribes.get(tid) : null;
		int standing = state.getTribeStanding(tid);
		String rank = standing >= 60 ? "§6Revered Master" : (standing >= 20 ? "§aFriendly" : "§7Wary");
		Item[] desired = resolveDesiredOfferings(cfg, tribe);
		String emblemHint = (tribe != null) ? (" §8+ §f" + tribe.emblem().displayName + " Emblem") : "";
		player.sendSystemMessage(Component.literal(
			"§6✦ " + shrine.getTribeName() + " §8| §7Standing: §f" + standing + "/60 (" + rank + "§f)\n"
			+ "§e  Prized Tributes: §f" + formatDesiredList(desired) + emblemHint
		));
	}

	/**
	 * Evaluates ONLY newly added player items when closing an Offering Shrine:
	 * - Rejects junk (dirt, cobble, sticks, seeds, etc.) with 0 standing and leaves them unconsumed.
	 * - Penalizes insulting items (rotten flesh, poisonous potato, spider eye).
	 * - Basic staples (cooked food, coal, copper) only help earn initial Friendly trust (capped at standing 25).
	 * - Valued goods & the tribe's Signature Desired Tributes are CONSUMED to build genuine trust up to Revered Master (60+)!
	 */
	public static void evaluateAndConsumeShrineOfferings(
		ServerLevel level, ServerPlayer player, ReltoBlocks.OfferingShrineBlockEntity shrine, ItemStack[] openSnapshot
	) {
		var opt = com.relto.world.AgeManager.getAgeForLevel(level);
		if (opt.isEmpty()) return;
		AgeState state = opt.get();
		AgeConfig cfg = state.getConfig();
		List<AgeConfig.TribeInfo> tribes = cfg.resolveTribes();
		int tid = shrine.getTribeId();
		AgeConfig.TribeInfo tribe = (tid >= 0 && tid < tribes.size()) ? tribes.get(tid) : null;
		Item[] desired = resolveDesiredOfferings(cfg, tribe);

		int before = state.getTribeStanding(tid);
		int workingStanding = before;
		int totalGain = 0;
		int insultPenalty = 0;
		int acceptedItems = 0;
		int rejectedJunk = 0;
		int staplesCapped = 0;
		boolean matchedSignature = false;

		for (int slot = 0; slot < shrine.getContainerSize(); slot++) {
			ItemStack now = shrine.getItem(slot);
			if (now.isEmpty()) continue;
			ItemStack prev = (openSnapshot != null && slot < openSnapshot.length) ? openSnapshot[slot] : ItemStack.EMPTY;

			int added;
			if (prev.isEmpty()) {
				added = now.getCount();
			} else if (ItemStack.isSameItemSameComponents(prev, now)) {
				added = Math.max(0, now.getCount() - prev.getCount());
			} else {
				added = now.getCount();
			}
			if (added <= 0) continue;

			Item item = now.getItem();
			if (isInsultingOffering(item)) {
				insultPenalty += 3;
				rejectedJunk += added;
				continue;
			}

			int tier = classifyOfferingTier(item, desired, tribe);
			if (tier == 0) {
				rejectedJunk += added;
				continue;
			}

			if (tier == 1) {
				// Basic staples only help win initial Friendly trust (up to standing 25)!
				if (workingStanding >= 25) {
					staplesCapped += added;
					continue;
				}
				int maxRoom = Math.max(0, 25 - workingStanding);
				int usable = Math.min(added, maxRoom * 2);
				int pts = Math.max(1, usable / 2);
				pts = Math.min(pts, maxRoom);
				now.shrink(usable);
				shrine.setItem(slot, now.isEmpty() ? ItemStack.EMPTY : now);
				workingStanding += pts;
				totalGain += pts;
				acceptedItems += usable;
			} else if (tier == 2) {
				// Valued trade goods: +3 per item, capped sensibly per visit
				int usable = Math.min(added, 8);
				int pts = usable * 3;
				now.shrink(usable);
				shrine.setItem(slot, now.isEmpty() ? ItemStack.EMPTY : now);
				workingStanding += pts;
				totalGain += pts;
				acceptedItems += usable;
			} else {
				// Tier 3 — Signature Desired Tribute or Rare Relic: +9 per item!
				int usable = Math.min(added, 4);
				int pts = usable * 9;
				now.shrink(usable);
				shrine.setItem(slot, now.isEmpty() ? ItemStack.EMPTY : now);
				workingStanding += pts;
				totalGain += pts;
				acceptedItems += usable;
				matchedSignature = true;
			}
		}

		// Territorial tribes are harder to win over (75% standing rate, max +32 per deposit)
		if (totalGain > 0) {
			if (tribe != null && tribe.baseDisposition() == TribeDisposition.TERRITORIAL_HOSTILE) {
				totalGain = Math.max(1, (int) Math.round(totalGain * 0.75));
			}
			totalGain = Math.min(32, totalGain);
		}

		if (insultPenalty > 0) {
			state.addTribeStanding(tid, -insultPenalty);
			ReltoSavedData.get(level.getServer()).setDirty();
			level.playSound(null, shrine.getBlockPos(), SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.9f, 0.85f);
			player.sendSystemMessage(Component.literal(
				"§c✖ " + shrine.getTribeName() + " are insulted by your offering! (-" + insultPenalty
				+ " Standing). They desire: §f" + formatDesiredList(desired)
			));
			return;
		}

		if (acceptedItems == 0) {
			if (staplesCapped > 0) {
				level.playSound(null, shrine.getBlockPos(), SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.75f, 1.0f);
				player.sendSystemMessage(Component.literal(
					"§e✦ " + shrine.getTribeName() + " already trust you — basic staples won't impress them further. Bring prized tributes: §f"
					+ formatDesiredList(desired)
				));
			} else if (rejectedJunk > 0) {
				level.playSound(null, shrine.getBlockPos(), SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.8f, 0.95f);
				player.sendSystemMessage(Component.literal(
					"§7✖ " + shrine.getTribeName() + " ignored your unwanted items. They value: §f"
					+ formatDesiredList(desired) + "§7 (or gems, ingots & crafted goods)."
				));
			}
			return;
		}

		state.addTribeStanding(tid, totalGain);
		int after = state.getTribeStanding(tid);
		shrine.setChanged();
		ReltoSavedData.get(level.getServer()).setDirty();

		level.playSound(null, shrine.getBlockPos(),
			matchedSignature ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE.value() : SoundEvents.EXPERIENCE_ORB_PICKUP,
			SoundSource.BLOCKS, 0.8f, matchedSignature ? 1.1f : 1.2f);
		if (before < 20 && after >= 20) {
			player.sendSystemMessage(Component.literal(
				"§e✦ " + shrine.getTribeName() + " accepted your tribute and now trust you! (Friendly — Standing: " + after + "/60)"
			));
		} else if (before < 60 && after >= 60) {
			player.sendSystemMessage(Component.literal(
				"§6✦ " + shrine.getTribeName() + " now revere you as Master! Their workers will bring harvested tributes directly to this Shrine."
			));
		} else {
			String flavor = matchedSignature ? "§6delighted by your prized tribute" : "§apleased with your offering";
			player.sendSystemMessage(Component.literal(
				"§a✦ " + shrine.getTribeName() + " are " + flavor + " §7(+" + totalGain + " -> Standing: §f" + after + "/60§7)"
			));
		}
	}

	private static boolean isInsultingOffering(Item item) {
		return item == Items.ROTTEN_FLESH || item == Items.POISONOUS_POTATO
			|| item == Items.SPIDER_EYE || item == Items.FERMENTED_SPIDER_EYE;
	}

	private static int classifyOfferingTier(Item item, Item[] desired, AgeConfig.TribeInfo tribe) {
		// Tier 3: Tribe's Signature Desired Tributes & Rare Relics / Metal Blocks
		for (Item d : desired) {
			if (item == d) return 3;
		}
		if (item == com.relto.registry.ReltoItems.STABILIZER_CRYSTAL
			|| item == Items.ENCHANTED_GOLDEN_APPLE || item == Items.NETHERITE_INGOT
			|| item == Items.DIAMOND_BLOCK || item == Items.EMERALD_BLOCK || item == Items.GOLD_BLOCK
			|| item == Items.HEART_OF_THE_SEA || item == Items.TOTEM_OF_UNDYING) {
			return 3;
		}
		// Tier 2: Valued Minecraft trade goods & faction emblem banner
		if (tribe != null && item == tribe.emblem().bannerItem()) return 2;
		if (item == Items.DIAMOND || item == Items.EMERALD || item == Items.GOLD_INGOT || item == Items.IRON_INGOT
			|| item == Items.NETHERITE_SCRAP || item == Items.AMETHYST_SHARD || item == Items.LAPIS_LAZULI
			|| item == Items.ENDER_PEARL || item == Items.BLAZE_ROD || item == Items.EXPERIENCE_BOTTLE
			|| item == Items.GOLDEN_APPLE || item == Items.GOLDEN_CARROT || item == Items.HONEY_BOTTLE
			|| item == Items.CAKE || item == Items.PUMPKIN_PIE || item == Items.BOOK || item == Items.WRITABLE_BOOK
			|| item == Items.LANTERN || item == Items.SPYGLASS || item == Items.COMPASS || item == Items.CLOCK
			|| item == Items.NAUTILUS_SHELL || item == Items.BLUE_ICE || item == Items.PACKED_ICE) {
			return 2;
		}
		// Tier 1: Basic staples (only accepted while standing < 25)
		if (item == Items.BREAD || item == Items.COOKED_BEEF || item == Items.COOKED_PORKCHOP
			|| item == Items.COOKED_SALMON || item == Items.COOKED_COD || item == Items.COOKED_MUTTON
			|| item == Items.COOKED_CHICKEN || item == Items.COAL || item == Items.CHARCOAL
			|| item == Items.COPPER_INGOT || item == Items.QUARTZ || item == Items.REDSTONE
			|| item == Items.LEATHER || item == Items.IRON_NUGGET || item == Items.GOLD_NUGGET) {
			return 1;
		}
		return 0; // Unwanted junk (dirt, cobble, gravel, sticks, seeds, etc.)
	}

	/**
	 * Lightweight per-second server tick driving:
	 * - 4-state Faction Emblem reactions (Rival color -> attack; Neutral -> flee/hostile; Own emblem -> calm; Revered -> greet)
	 * - Warring Factions clashing when rival tribes encounter each other
	 * - Periodic voluntary Offering Shrine refills when Revered
	 */
	public static void tickAgeTribes(ServerLevel level, AgeState state) {
		AgeConfig cfg = state.getConfig();
		if (!cfg.hasLivingInhabitants()) return;
		List<AgeConfig.TribeInfo> tribes = cfg.resolveTribes();
		if (tribes.isEmpty()) return;

		boolean warring = (cfg.resolvedTribeRelation() == TribeRelation.WARRING && tribes.size() > 1);
		boolean unstableUnrest = (state.getStability() < 55.0f || cfg.resourceFocus().unrestBonus >= 0.30f);
		boolean severePanic = (state.getStability() < 35.0f);
		long gameTime = level.getGameTime();
		AgePalette.BlockPalette pal = AgePalette.resolveBlocks(cfg);
		java.util.Set<java.util.UUID> tickedWorkers = new java.util.HashSet<>();

		for (ServerPlayer player : level.players()) {
			AABB box = player.getBoundingBox().inflate(36.0);
			List<Mob> nearby = level.getEntitiesOfClass(Mob.class, box, m -> hasTribeTag(m));

			// During severe instability or strained greedy worlds, town bells toll in alarm!
			if (unstableUnrest && !nearby.isEmpty() && gameTime % 260L == 0L) {
				level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.7f, severePanic ? 0.85f : 1.0f);
			}

			for (Mob mob : nearby) {
				int tid = getTribeId(mob);
				if (tid < 0 || tid >= tribes.size()) continue;
				AgeConfig.TribeInfo tribe = tribes.get(tid);
				int standing = state.getTribeStanding(tid);
				boolean busyFleeing = false;

				boolean wearsOwn = isPlayerShowingEmblem(player, tribe.emblem());
				boolean wearsRival = false;
				if (warring) {
					for (AgeConfig.TribeInfo other : tribes) {
						if (other.tribeId() != tid && isPlayerShowingEmblem(player, other.emblem())) {
							wearsRival = true;
							break;
						}
					}
				}

				if (severePanic && standing < 50 && mob.distanceToSqr(player) < 169.0) {
					// Severe ecological crisis sparks open unrest unless deeply trusted!
					if (mob instanceof Piglin || mob instanceof Hoglin || mob instanceof IronGolem) {
						mob.setTarget(player);
					} else if (mob instanceof Villager) {
						fleeFrom(mob, player.position(), 1.2);
						busyFleeing = true;
					}
				} else if (wearsRival && standing < 60 && mob.distanceToSqr(player) < 576.0) {
					if (mob instanceof Piglin || mob instanceof Hoglin) {
						mob.setTarget(player);
					} else if (mob instanceof Villager) {
						fleeFrom(mob, player.position(), 1.15);
						busyFleeing = true;
					}
				} else if ((wearsOwn && !unstableUnrest) || standing >= (unstableUnrest ? 40 : 20)) {
					if (mob.getTarget() == player) mob.setTarget(null);
					if (standing >= 60 && mob.distanceToSqr(player) < 36.0) {
						mob.getLookControl().setLookAt(player, 30.0f, 30.0f);
					}
				} else {
					if (tribe.baseDisposition() == TribeDisposition.TERRITORIAL_HOSTILE && mob.distanceToSqr(player) < 144.0) {
						if (mob instanceof Piglin || mob instanceof Hoglin) {
							mob.setTarget(player);
						} else if (mob instanceof Villager && mob.distanceToSqr(player) < 64.0) {
							fleeFrom(mob, player.position(), 1.1);
							busyFleeing = true;
						}
					} else if (mob.distanceToSqr(player) < 81.0) {
						fleeFrom(mob, player.position(), 1.05);
						busyFleeing = true;
					}
				}

				// Active Real-World Villager Job & Resource Harvesting Loop!
				if (mob instanceof Villager v && tickedWorkers.add(v.getUUID())) {
					VillagerJobEngine.tickVillagerWorker(level, state, cfg, pal, tribe, v, standing, busyFleeing, gameTime);
				}

				if (warring && mob.getTarget() == null && (mob instanceof Piglin || mob instanceof Hoglin)) {
					for (Mob other : nearby) {
						int otid = getTribeId(other);
						if (otid >= 0 && otid != tid && other.isAlive() && mob.distanceToSqr(other) < 196.0) {
							mob.setTarget(other);
							break;
						}
					}
				}
			}
		}

		if (gameTime % 900L == 0L) {
			Random rand = new Random(gameTime ^ cfg.seed());
			for (AgeConfig.TribeInfo tribe : tribes) {
				if (state.getTribeStanding(tribe.tribeId()) < 60) continue;
				BlockPos shrinePos = VillagerJobEngine.findOfferingShrine(level, tribe, cfg);
				if (shrinePos != null && level.getBlockEntity(shrinePos) instanceof ReltoBlocks.OfferingShrineBlockEntity shrine) {
					ItemStack gift = rollLocalTribute(cfg, rand);
					if (shrine.depositTribute(gift)) {
						float strain = (cfg.developmentTier() == DevelopmentTier.INDUSTRIAL_CITY) ? 0.55f : 0.18f;
						state.drainStability(strain);
						ReltoSavedData.get(level.getServer()).setDirty();
					}
				}
			}
		}
	}

	private static final java.util.Map<Integer, Integer> STRIP_MINE_HEAT = new java.util.HashMap<>();

	/**
	 * When the player heavily strip-mines precious veins near a living settlement on an unstable/greedy Age,
	 * the inhabitants feel the tremors and grow distrustful & restless (requires sustained extraction, not 1-2 blocks!).
	 */
	public static void onStripMineUnrest(ServerLevel level, AgeState state, ServerPlayer player, BlockPos pos) {
		AgeConfig cfg = state.getConfig();
		if (!cfg.hasLivingInhabitants()) return;
		if (state.getStability() > 70.0f && cfg.resourceFocus().unrestBonus < 0.25f) return;

		int heat = STRIP_MINE_HEAT.merge(state.getAgeId(), 1, Integer::sum);
		// Require at least 12 rare ore blocks mined (then warn every 10 blocks) so casual mining stays peaceful!
		if (heat < 12 || (heat % 10 != 2)) return;

		for (AgeConfig.TribeInfo tribe : cfg.resolveTribes()) {
			if (Math.hypot(pos.getX() - tribe.centerX(), pos.getZ() - tribe.centerZ()) <= 72.0) {
				state.addTribeStanding(tribe.tribeId(), -3);
				ReltoSavedData.get(level.getServer()).setDirty();
				player.sendOverlayMessage(Component.literal("§c" + tribe.name() + " grow restless as you strip their veins... (Use Stabilizer Crystals)"));
				level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.55f, 0.85f);
				break;
			}
		}
	}

	private static void fleeFrom(Mob mob, Vec3 threat, double speed) {
		Vec3 away = mob.position().subtract(threat);
		if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
		Vec3 dest = mob.position().add(away.normalize().scale(8.0));
		mob.getNavigation().moveTo(dest.x, dest.y, dest.z, speed);
	}

	private static ItemStack rollLocalTribute(AgeConfig cfg, Random r) {
		AgeConfig.DiscoverySite disc = cfg.resolveMajorDiscovery();
		if (disc != null && r.nextInt(5) == 0) {
			return com.relto.registry.BookDataHelper.createExplorerNote(disc);
		}
		if (r.nextInt(9) == 0) {
			return com.relto.registry.BookDataHelper.createReltoPage(ReltoPageType.randomPage(r));
		}
		if (r.nextInt(14) == 0) {
			return new ItemStack(com.relto.registry.ReltoItems.STABILIZER_CRYSTAL, 1);
		}

		// 1. Match ResourceFocus & Planet Industry with 100% real useful Minecraft resources!
		switch (cfg.resourceFocus()) {
			case DIAMOND_RICH -> {
				return r.nextInt(3) == 0 ? new ItemStack(Items.DIAMOND, 1 + r.nextInt(2))
					: (r.nextBoolean() ? new ItemStack(Items.LAPIS_LAZULI, 5 + r.nextInt(6)) : new ItemStack(Items.IRON_INGOT, 4 + r.nextInt(4)));
			}
			case GOLD_EMERALD -> {
				return r.nextBoolean() ? new ItemStack(Items.GOLD_INGOT, 3 + r.nextInt(5)) : new ItemStack(Items.EMERALD, 2 + r.nextInt(3));
			}
			case ANCIENT_DEBRIS -> {
				return r.nextInt(5) == 0 ? new ItemStack(Items.NETHERITE_SCRAP, 1) : new ItemStack(Items.GOLD_INGOT, 4 + r.nextInt(4));
			}
			case CRYSTAL_LAPIS -> {
				return switch (r.nextInt(4)) {
					case 0 -> new ItemStack(Items.LAPIS_LAZULI, 5 + r.nextInt(6));
					case 1 -> new ItemStack(Items.AMETHYST_SHARD, 4 + r.nextInt(6));
					case 2 -> new ItemStack(Items.QUARTZ, 6 + r.nextInt(6));
					default -> new ItemStack(Items.EMERALD, 1 + r.nextInt(3));
				};
			}
			case IRON_COAL -> {
				return switch (r.nextInt(3)) {
					case 0 -> new ItemStack(Items.IRON_INGOT, 4 + r.nextInt(5));
					case 1 -> new ItemStack(Items.COAL, 8 + r.nextInt(8));
					default -> new ItemStack(Items.COPPER_INGOT, 6 + r.nextInt(6));
				};
			}
			case TIMBER_HARVEST -> {
				return switch (r.nextInt(3)) {
					case 0 -> new ItemStack(Items.BREAD, 4 + r.nextInt(5));
					case 1 -> new ItemStack(Items.HONEY_BOTTLE, 2 + r.nextInt(2));
					default -> new ItemStack(Items.OAK_LOG, 12 + r.nextInt(8));
				};
			}
			default -> {}
		}

		// 2. Match coastal / island Fishery societies with real seafood & sea resources!
		if (cfg.resolvedIndustry() == IndustryType.HARBOR_FISHERY) {
			return switch (r.nextInt(4)) {
				case 0 -> new ItemStack(Items.COOKED_SALMON, 4 + r.nextInt(5));
				case 1 -> new ItemStack(Items.DRIED_KELP_BLOCK, 3 + r.nextInt(4));
				case 2 -> new ItemStack(Items.PRISMARINE_SHARD, 4 + r.nextInt(5));
				default -> new ItemStack(Items.INK_SAC, 4 + r.nextInt(4));
			};
		}

		int rich = cfg.resourceAbundance();
		if (cfg.worldStyle() == WorldStyle.NETHER || cfg.primaryBiome() == PrimaryBiome.VOLCANIC_ASH) {
			if (rich >= 75 && r.nextInt(10) == 0) return new ItemStack(Items.NETHERITE_SCRAP, 1);
			return switch (r.nextInt(4)) {
				case 0 -> new ItemStack(Items.GOLD_INGOT, 2 + r.nextInt(4));
				case 1 -> new ItemStack(Items.QUARTZ, 4 + r.nextInt(8));
				case 2 -> new ItemStack(Items.PORKCHOP, 3 + r.nextInt(4));
				default -> new ItemStack(Items.GLOWSTONE_DUST, 4 + r.nextInt(6));
			};
		}
		if (rich >= 65 && r.nextInt(7) == 0) return new ItemStack(Items.DIAMOND, 1 + r.nextInt(2));
		return switch (r.nextInt(6)) {
			case 0 -> new ItemStack(Items.EMERALD, 1 + r.nextInt(3));
			case 1 -> new ItemStack(Items.IRON_INGOT, 2 + r.nextInt(4));
			case 2 -> new ItemStack(Items.BREAD, 3 + r.nextInt(5));
			case 3 -> new ItemStack(Items.LAPIS_LAZULI, 3 + r.nextInt(5));
			case 4 -> new ItemStack(Items.AMETHYST_SHARD, 2 + r.nextInt(4));
			default -> new ItemStack(Items.GOLD_INGOT, 1 + r.nextInt(3));
		};
	}

	public static boolean hasTribeTag(LivingEntity entity) {
		for (String tag : entity.entityTags()) {
			if (tag.startsWith(TAG_PREFIX)) return true;
		}
		return false;
	}

	public static int getTribeId(LivingEntity entity) {
		for (String tag : entity.entityTags()) {
			if (tag.startsWith(TAG_PREFIX)) {
				try { return Integer.parseInt(tag.substring(TAG_PREFIX.length())); } catch (NumberFormatException ignored) {}
			}
		}
		return -1;
	}
}
