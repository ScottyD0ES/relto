package com.relto.world;

import com.relto.Relto;
import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums;
import com.relto.age.AgeState;
import com.relto.age.ReltoSavedData;
import com.relto.gameplay.CollapseEngine;
import com.relto.gameplay.TribeManager;
import com.relto.mixin.MinecraftServerAccessor;
import com.relto.registry.BookDataHelper;
import com.relto.registry.ReltoItems;
import com.relto.registry.ReltoNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Manages the Relto sanctuary dimension, runtime dynamic Age creation/reloading,
 * safe linking & Overworld return tracking, and permanent collapsed Age disk cleanup.
 */
public final class AgeManager {
	public static final ResourceKey<Level> RELTO_DIM = ResourceKey.create(Registries.DIMENSION, Relto.id("relto"));

	public static final ResourceKey<DimensionType> DT_RELTO = ResourceKey.create(Registries.DIMENSION_TYPE, Relto.id("relto_sanctuary"));
	public static final ResourceKey<DimensionType> DT_AGE_OVERWORLD = ResourceKey.create(Registries.DIMENSION_TYPE, Relto.id("age_overworld"));
	public static final ResourceKey<DimensionType> DT_AGE_FLOATING = ResourceKey.create(Registries.DIMENSION_TYPE, Relto.id("age_floating"));
	public static final ResourceKey<DimensionType> DT_AGE_WILD = ResourceKey.create(Registries.DIMENSION_TYPE, Relto.id("age_wild"));
	public static final ResourceKey<DimensionType> DT_AGE_NETHER = ResourceKey.create(Registries.DIMENSION_TYPE, Relto.id("age_nether"));
	public static final ResourceKey<DimensionType> DT_AGE_END = ResourceKey.create(Registries.DIMENSION_TYPE, Relto.id("age_end"));

	private AgeManager() {}

	public static ResourceKey<Level> ageKey(int ageId) {
		return ResourceKey.create(Registries.DIMENSION, Relto.id("age_" + ageId));
	}

	public static boolean isRelto(Level level) {
		return level.dimension().equals(RELTO_DIM);
	}

	public static int extractAgeId(ResourceKey<Level> key) {
		Identifier id = key.identifier();
		if (!id.getNamespace().equals(Relto.MOD_ID)) return -1;
		String p = id.getPath();
		if (!p.startsWith("age_")) return -1;
		try {
			return Integer.parseInt(p.substring(4));
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	public static Optional<AgeState> getAgeForLevel(ServerLevel level) {
		int id = extractAgeId(level.dimension());
		if (id <= 0) return Optional.empty();
		return ReltoSavedData.get(level.getServer()).getAge(id);
	}

	/**
	 * Reloads all active (non-collapsed) player-created Ages when a save loads!
	 */
	public static void onServerStarted(MinecraftServer server) {
		ServerLevel relto = server.getLevel(RELTO_DIM);
		if (relto != null) {
			relto.getChunkSource().setSpawnSettings(false);
		}
		ReltoSavedData data = ReltoSavedData.get(server);
		for (AgeState age : data.getAllAges()) {
			if (!age.isCollapsed()) {
				getOrCreateAgeLevel(server, age);
			}
		}
	}

	public static ServerLevel getOrCreateAgeLevel(MinecraftServer server, AgeState state) {
		ResourceKey<Level> key = ageKey(state.getAgeId());
		ServerLevel existing = server.getLevel(key);
		if (existing != null) {
			existing.getChunkSource().setSpawnSettings(false);
			return existing;
		}

		AgeConfig cfg = state.getConfig();
		Registry<DimensionType> dtReg = server.registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE);
		ResourceKey<DimensionType> dtKey = switch (cfg.worldStyle()) {
			case NETHER -> DT_AGE_NETHER;
			case END -> DT_AGE_END;
			case OVERWORLD -> (cfg.terrainRelief() == AgeEnums.TerrainRelief.FLOATING_ISLES)
				? DT_AGE_FLOATING
				: (cfg.compassSpins() ? DT_AGE_WILD : DT_AGE_OVERWORLD);
		};
		Holder<DimensionType> dimType = dtReg.get(dtKey)
			.or(() -> dtReg.get(DT_AGE_OVERWORLD))
			.orElseThrow();

		Registry<Biome> biomeReg = server.registryAccess().lookupOrThrow(Registries.BIOME);
		Holder<Biome> baseBiome = biomeReg.get(pickVanillaBiomeKey(cfg))
			.or(() -> biomeReg.get(Biomes.PLAINS))
			.orElseThrow();

		AgeChunkGenerator generator = new AgeChunkGenerator(new FixedBiomeSource(baseBiome), cfg);
		LevelStem stem = new LevelStem(dimType, generator);

		MinecraftServerAccessor acc = (MinecraftServerAccessor) server;
		DerivedLevelData derivedData = new DerivedLevelData(acc.relto$getWorldData(), acc.relto$getWorldData().overworldData());

		ServerLevel created = new ServerLevel(
			server,
			acc.relto$getExecutor(),
			acc.relto$getStorageSource(),
			derivedData,
			key,
			stem,
			List.of(),
			false
		);
		created.getChunkSource().setSpawnSettings(false);
		acc.relto$getLevels().put(key, created);
		Relto.LOGGER.info("Loaded dynamic Relto Age {} ({})", state.getAgeId(), cfg.name());
		return created;
	}

	private static ResourceKey<Biome> pickVanillaBiomeKey(AgeConfig cfg) {
		return switch (cfg.primaryBiome()) {
			case LUSH_FOREST -> Biomes.FOREST;
			case HIGHLAND_PEAKS -> Biomes.MEADOW;
			case AMBER_CANOPY -> Biomes.SWAMP;
			case CRIMSON_SAVANNA -> Biomes.SAVANNA;
			case LUMINOUS_GLADE -> Biomes.PALE_GARDEN;
			case VIOLET_CANOPY -> Biomes.DARK_FOREST;
			case RED_WASTELAND -> Biomes.BADLANDS;
			case GLACIAL_TUNDRA -> Biomes.SNOWY_PLAINS;
			case VOLCANIC_ASH -> Biomes.BASALT_DELTAS;
			case OPEN_MEADOW -> Biomes.PLAINS;
			case GOLDEN_DESERT -> Biomes.DESERT;
			case STONY_BARRENS -> Biomes.STONY_PEAKS;
			case CRIMSON_SPIRES -> Biomes.JAGGED_PEAKS;
			case SPIRAL_FEN -> Biomes.WARPED_FOREST;
			case ROSE_CHASM -> Biomes.CRIMSON_FOREST;
			case KADISH_TITANWOOD -> Biomes.DARK_FOREST;
			case TELEDAHN_LAGOON -> Biomes.SWAMP;
		};
	}

	// =========================================================================
	// BOOK OPENERS (S2C SCREEN LAUNCH)
	// =========================================================================

	public static void openBookBuilder(ServerPlayer player, boolean mainHand) {
		ServerLevel sl = (ServerLevel) player.level();
		String realm = sl.dimension().identifier().toString();
		long time = sl.getGameTime() % 24000L;
		BlockPos bp = player.blockPosition();
		ServerPlayNetworking.send(player, new ReltoNetworking.OpenBookBuilderPayload(
			mainHand, realm, time, bp.getX(), bp.getY(), bp.getZ()
		));
	}

	public static void openBindLocation(ServerPlayer player, boolean mainHand) {
		ServerLevel sl = (ServerLevel) player.level();
		BlockPos bp = player.blockPosition();
		String realmDisplay;
		Optional<AgeState> age = getAgeForLevel(sl);
		if (age.isPresent()) {
			realmDisplay = age.get().getConfig().name();
		} else if (isRelto(sl)) {
			realmDisplay = "Relto Sanctuary";
		} else if (sl.dimension().equals(Level.OVERWORLD)) {
			realmDisplay = "Overworld";
		} else if (sl.dimension().equals(Level.NETHER)) {
			realmDisplay = "The Nether";
		} else if (sl.dimension().equals(Level.END)) {
			realmDisplay = "The End";
		} else {
			realmDisplay = sl.dimension().identifier().toString();
		}
		String defLabel = realmDisplay + " (" + bp.getX() + ", " + bp.getZ() + ")";
		ServerPlayNetworking.send(player, new ReltoNetworking.OpenBindLocationPayload(
			mainHand, realmDisplay, defLabel, bp.getX(), bp.getY(), bp.getZ()
		));
	}

	public static void openBookFromStack(ServerPlayer player, ItemStack stack) {
		MinecraftServer server = ((ServerLevel) player.level()).getServer();
		ReltoSavedData data = ReltoSavedData.get(server);

		if (stack.is(ReltoItems.RELTO_BOOK)) {
			ServerPlayNetworking.send(player, new ReltoNetworking.OpenLinkingBookPayload(
				0, -1, "Relto — Personal Sanctuary", RELTO_DIM.identifier().toString(),
				false, 0, ReltoChunkGenerator.ISLAND_SURFACE_Y + 1, 0, 0, 0,
				false, 100.0f, 1, false, null,
				-1.0f, 0, false, 100, 100, 100, 100, 100, 0, ""
			));
			return;
		}
		if (stack.is(ReltoItems.OVERWORLD_BOOK)) {
			ServerPlayNetworking.send(player, new ReltoNetworking.OpenLinkingBookPayload(
				1, -1, "Overworld — Return", Level.OVERWORLD.identifier().toString(),
				false, 0, 80, 0, 0, 0,
				false, 100.0f, 1, false, null,
				-1.0f, 0, false, 100, 100, 100, 100, 100, 0, ""
			));
			return;
		}

		int ageId = BookDataHelper.getAgeId(stack);
		String title = BookDataHelper.getTitle(stack);
		String dimId = BookDataHelper.getDimensionId(stack);
		int kind = stack.is(ReltoItems.DESCRIPTIVE_BOOK) ? 2 : 3;
		double[] pos = BookDataHelper.getExplicitPos(stack).orElse(new double[]{0, 80, 0, 0, 0});
		boolean hasPos = BookDataHelper.hasExplicitPos(stack);

		boolean collapsed = BookDataHelper.isCollapsed(stack);
		float stability = 100.0f;
		int seasonOrd = 1;
		AgeConfig cfg = null;
		float daysToCollapse = -1.0f;
		int revisionCount = 0;
		boolean canRevise = false;
		int[] res = {50, 50, 50, 25, 50};
		int totalMined = 0;
		StringBuilder tribeSummary = new StringBuilder();

		if (ageId > 0) {
			Optional<AgeState> opt = data.getAge(ageId);
			if (opt.isEmpty() || opt.get().isCollapsed()) {
				collapsed = true;
				stability = 0.0f;
				daysToCollapse = 0.0f;
				BookDataHelper.markCollapsed(stack);
				if (opt.isPresent()) cfg = opt.get().getConfig();
			} else {
				AgeState st = opt.get();
				CollapseEngine.applyOfflineCatchup(st, server.overworld().getGameTime());
				data.setDirty();
				stability = st.getStability();
				seasonOrd = st.getCurrentSeason().ordinal();
				cfg = st.getConfig();
				daysToCollapse = st.estimateDaysToCollapse();
				revisionCount = st.getRevisionCount();
				int curAge = extractAgeId(player.level().dimension());
				canRevise = (kind == 2 && !cfg.isLostAge() && curAge != ageId);
				res = st.computeResourcePercentages();
				totalMined = st.getTotalMinedBlocks();
				BookDataHelper.applyWorldCover(stack, cfg);

				List<AgeConfig.TribeInfo> tribes = cfg.resolveTribes();
				for (int i = 0; i < tribes.size(); i++) {
					AgeConfig.TribeInfo t = tribes.get(i);
					int stand = st.getTribeStanding(t.tribeId());
					String stance = stand >= 60 ? "Revered" : (stand >= 20 ? "Allied" : (stand < -10 ? "Hostile" : t.baseDisposition().displayName));
					if (i > 0) tribeSummary.append("|");
					tribeSummary.append(t.name()).append(" [").append(stance).append(" ").append(stand).append("]");
				}
			}
		}

		ServerPlayNetworking.send(player, new ReltoNetworking.OpenLinkingBookPayload(
			kind, ageId, title, dimId, hasPos, pos[0], pos[1], pos[2], (float) pos[3], (float) pos[4],
			collapsed, stability, seasonOrd, cfg != null, cfg,
			daysToCollapse, revisionCount, canRevise,
			res[0], res[1], res[2], res[3], res[4], totalMined, tribeSummary.toString()
		));
	}

	// =========================================================================
	// BOOK WRITING, LIVE REVISION, LOCATION BINDING & BOOKSHELF HOVER SYNC
	// =========================================================================

	public static void handleCreateAge(ServerPlayer player, ReltoNetworking.CreateAgePayload payload) {
		InteractionHand hand = payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
		ItemStack held = player.getItemInHand(hand);
		if (!held.is(ReltoItems.BLANK_DESCRIPTIVE_BOOK)) return;

		MinecraftServer server = ((ServerLevel) player.level()).getServer();
		ReltoSavedData data = ReltoSavedData.get(server);
		AgeConfig cfg = payload.config();
		AgeState state = data.createAge(cfg, server.overworld().getGameTime());

		getOrCreateAgeLevel(server, state);

		ItemStack bound = BookDataHelper.createDescriptiveBook(state.getAgeId(), cfg);
		if (!player.getAbilities().instabuild) {
			held.shrink(1);
		}
		if (held.isEmpty()) {
			player.setItemInHand(hand, bound);
		} else if (!player.getInventory().add(bound)) {
			net.minecraft.world.Containers.dropItemStack(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), bound);
		}

		player.level().playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9f, 1.15f);
		player.sendSystemMessage(Component.literal("§6[Relto] §fWrote Age: §e" + cfg.name() + " §7[" + cfg.seedSeal() + "] (Stability: " + Math.round(state.getStability()) + "%)"));
	}

	/**
	 * Handles Atrus/Gehn Book Revision from outside the Age:
	 * mode 0 = Soft Live Edit (keeps player builds/terrain; applies Atrus/Gehn stability delta)
	 * mode 1 = Same-Seed Structural Rewrite (preserves Seed Seal; regenerates world with revised settings + tampering penalty)
	 * mode 2 = Penalty-Free Baseline Regeneration (restores original Seed Seal & Origin Config with 0 penalty)
	 */
	public static void handleReviseAge(ServerPlayer player, ReltoNetworking.ReviseAgePayload payload) {
		MinecraftServer server = ((ServerLevel) player.level()).getServer();
		ReltoSavedData data = ReltoSavedData.get(server);
		Optional<AgeState> opt = data.getAge(payload.ageId());
		if (opt.isEmpty()) return;
		AgeState state = opt.get();

		if (state.isCollapsed()) {
			player.sendSystemMessage(Component.literal("§c[Relto] That Age has collapsed and can no longer be revised."));
			return;
		}
		if (extractAgeId(player.level().dimension()) == state.getAgeId()) {
			player.sendSystemMessage(Component.literal("§e[Relto] Return to Relto or the Overworld before revising this book."));
			return;
		}

		if (payload.mode() == 2) {
			// Penalty-Free Baseline Reset back to Origin Config & Origin Seed Seal!
			state.resetToOrigin();
			data.setDirty();
			resetAgeDimensionOnDisk(server, state);
			getOrCreateAgeLevel(server, state);
			player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.25f);
			player.sendSystemMessage(Component.literal("§a[Relto] §fRegenerated §e" + state.getConfig().name() + " §fback to its original baseline (" + state.getConfig().seedSeal() + ") — §a0% Penalty!"));
			return;
		}

		boolean structural = (payload.mode() == 1);
		AgeEnums.IndigenousType oldFolk = state.getConfig().indigenousType();
		float delta = state.applyRevision(payload.config(), structural);
		data.setDirty();

		if (structural) {
			resetAgeDimensionOnDisk(server, state);
			getOrCreateAgeLevel(server, state);
		} else {
			// Soft Live Edit: update living indigenous population if added or removed!
			ServerLevel ageLevel = server.getLevel(ageKey(state.getAgeId()));
			if (ageLevel != null) {
				AgeEnums.IndigenousType newFolk = state.getConfig().indigenousType();
				if (oldFolk != newFolk) {
					for (var m : ageLevel.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
						new net.minecraft.world.phys.AABB(-260, -64, -260, 260, 256, 260),
						TribeManager::hasTribeTag)) {
						m.discard();
					}
					if (state.getConfig().hasLivingInhabitants()) {
						TribeManager.spawnInitialTribes(ageLevel, state);
					}
				}
			}
		}

		String deltaStr = (delta >= 0.0f ? "§a+" : "§c") + Math.round(delta) + "%";
		String modeLabel = structural ? "Rewrote Age (Same Seed)" : "Applied Live Revisions";
		player.level().playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.85f, delta >= 0 ? 1.25f : 0.78f);
		player.sendSystemMessage(Component.literal("§6[Relto] §f" + modeLabel + " to §e" + state.getConfig().name()
			+ " §7[" + state.getConfig().seedSeal() + "] • Stability " + deltaStr + " §7(Now " + Math.round(state.getStability()) + "%)"));
	}

	private static void resetAgeDimensionOnDisk(MinecraftServer server, AgeState state) {
		ResourceKey<Level> key = ageKey(state.getAgeId());
		ServerLevel level = server.getLevel(key);
		if (level != null) {
			for (ServerPlayer sp : List.copyOf(level.players())) {
				castThroughStarFissure(sp);
			}
			try {
				level.close();
			} catch (IOException e) {
				Relto.LOGGER.warn("Error closing Age {} during rewrite: {}", state.getAgeId(), e.getMessage());
			}
			Map<ResourceKey<Level>, ServerLevel> levels = ((MinecraftServerAccessor) server).relto$getLevels();
			levels.remove(key);
		}
		Path dimFolder = ((MinecraftServerAccessor) server).relto$getStorageSource().getDimensionPath(key);
		if (Files.exists(dimFolder)) {
			try (Stream<Path> walk = Files.walk(dimFolder)) {
				walk.sorted(Comparator.reverseOrder()).forEach(p -> {
					try { Files.deleteIfExists(p); } catch (IOException ignored) {}
				});
			} catch (IOException e) {
				Relto.LOGGER.warn("Failed to reset Age folder {}: {}", dimFolder, e.getMessage());
			}
		}
	}

	/**
	 * Replies to the client's hover query when aiming at a Chiseled Bookshelf slot or Vanilla Lectern!
	 */
	public static void handleQueryShelfBook(ServerPlayer player, ReltoNetworking.QueryShelfBookPayload payload) {
		ServerLevel level = (ServerLevel) player.level();
		BlockPos pos = payload.pos();
		if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 100.0) return;

		ItemStack stack = ItemStack.EMPTY;
		String hint = "";
		var be = level.getBlockEntity(pos);
		if (be instanceof net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity shelf) {
			int slot = payload.slot();
			if (slot >= 0 && slot < shelf.getContainerSize()) {
				stack = shelf.getItem(slot);
				hint = "Shelf Slot " + (slot + 1) + "  •  [Use] Open & Link  •  [Sneak+Use] Take";
			}
		} else if (be instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern) {
			stack = lectern.getBook();
			hint = "Lectern  •  [Use] Open & Link  •  [Sneak+Use] Take Book";
		}

		if (stack.isEmpty() || !BookDataHelper.isLinkableBook(stack)) {
			ServerPlayNetworking.send(player, new ReltoNetworking.ShelfBookInfoPayload(pos, payload.slot(), false, "", "", "", 0xFFFFFFFF));
			return;
		}

		ReltoSavedData data = ReltoSavedData.get(level.getServer());
		String title;
		String sub;
		int col;
		if (stack.is(ReltoItems.RELTO_BOOK)) {
			title = "Relto Sanctuary";
			sub = "Permanent Floating Sanctuary";
			col = 0xFF7CE8FF;
		} else if (stack.is(ReltoItems.OVERWORLD_BOOK)) {
			title = "The Overworld";
			sub = "Returns to Last Footsteps";
			col = 0xFF88EE88;
		} else if (BookDataHelper.isCollapsed(stack)) {
			title = BookDataHelper.getTitle(stack);
			sub = "Shattered — Collapsed into Star Fissure";
			col = 0xFFFF6666;
		} else {
			title = BookDataHelper.getTitle(stack);
			int ageId = BookDataHelper.getAgeId(stack);
			Optional<AgeState> opt = (ageId > 0) ? data.getAge(ageId) : Optional.empty();
			if (opt.isPresent()) {
				AgeState st = opt.get();
				float days = st.estimateDaysToCollapse();
				String warn = (days > 0.0f) ? String.format(" • ⚠ %.1fd", days) : "";
				sub = st.getConfig().seedSeal() + "  •  Stability " + Math.round(st.getStability()) + "%" + warn;
				col = st.getConfig().isLostAge() ? 0xFF66F0FF : (st.getConfig().storylineEnabled() ? 0xFFFFE066 : 0xFFFFD878);
			} else if (stack.is(ReltoItems.LINKING_BOOK)) {
				sub = "Location Linking Book";
				col = 0xFFE0A8FF;
			} else {
				sub = "Descriptive Book";
				col = 0xFFFFD878;
			}
		}

		ServerPlayNetworking.send(player, new ReltoNetworking.ShelfBookInfoPayload(pos, payload.slot(), true, title, sub, hint, col));
	}

	public static void handleBindLocation(ServerPlayer player, ReltoNetworking.BindLocationPayload payload) {
		InteractionHand hand = payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
		ItemStack held = player.getItemInHand(hand);
		if (!held.is(ReltoItems.BLANK_LINKING_BOOK)) return;

		ServerLevel sl = (ServerLevel) player.level();
		int ageId = extractAgeId(sl.dimension());
		AgeConfig cfgOrNull = getAgeForLevel(sl).map(AgeState::getConfig).orElse(null);
		String label = payload.label().isBlank() ? ("Link: " + sl.dimension().identifier().getPath()) : payload.label().trim();

		ItemStack bound = BookDataHelper.createLocationLinkingBook(
			label, sl.dimension().identifier().toString(), ageId, cfgOrNull,
			player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()
		);
		if (!player.getAbilities().instabuild) {
			held.shrink(1);
		}
		if (held.isEmpty()) {
			player.setItemInHand(hand, bound);
		} else if (!player.getInventory().add(bound)) {
			net.minecraft.world.Containers.dropItemStack(sl, player.getX(), player.getY() + 0.5, player.getZ(), bound);
		}

		sl.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.25f);
		player.sendSystemMessage(Component.literal("§d[Relto] §fBound Linking Book to §e" + label));
	}

	// =========================================================================
	// LINKING & TELEPORTATION
	// =========================================================================

	public static void handleLinkRequest(ServerPlayer player, ReltoNetworking.LinkRequestPayload req) {
		MinecraftServer server = ((ServerLevel) player.level()).getServer();
		ReltoSavedData data = ReltoSavedData.get(server);

		// Save player's last Overworld location whenever leaving the Overworld!
		if (player.level().dimension().equals(Level.OVERWORLD)) {
			data.saveOverworldReturn(player.getStringUUID(), player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
		}

		// 0 = Relto Sanctuary
		if (req.linkKindOrdinal() == 0) {
			linkToRelto(player);
			return;
		}

		// 1 = Overworld Return (returns to last saved Overworld position!)
		if (req.linkKindOrdinal() == 1) {
			linkToOverworld(player);
			return;
		}

		// 2 = Descriptive Book (Age Arrival Dais at 0, Y, 0) or 3 = Location Linking Book
		if (req.ageId() > 0) {
			Optional<AgeState> opt = data.getAge(req.ageId());
			if (opt.isEmpty() || opt.get().isCollapsed()) {
				player.sendSystemMessage(Component.literal("§cThe Linking Panel is cold and shattered — that Age has collapsed into the Star Fissure."));
				return;
			}
			AgeState state = opt.get();
			CollapseEngine.applyOfflineCatchup(state, server.overworld().getGameTime());
			data.setDirty();

			ServerLevel target = getOrCreateAgeLevel(server, state);

			// Build Arrival Dais (0, Y, 0) on first visit
			int daisFloorY;
			if (!state.isDaisBuilt()) {
				daisFloorY = AgeStructureGenerator.buildArrivalDais(target, state);
				state.setDaisBuilt(true);
				data.setDirty();
			} else {
				daisFloorY = AgeStructureGenerator.computeSafeGroundY(target, 0, 0) + 3;
			}

			// Build Settlements, Ancient Ruins & Spawn Tribes on first visit
			if (!state.areSettlementsBuilt()) {
				AgeStructureGenerator.buildSettlementsAndRuins(target, state);
				TribeManager.spawnInitialTribes(target, state);
				state.setSettlementsBuilt(true);
				data.setDirty();
			}

			Vec3 dest = req.hasExplicitPos()
				? new Vec3(req.x(), req.y(), req.z())
				: new Vec3(0.5, daisFloorY + 1.0, 0.5);
			float yaw = req.hasExplicitPos() ? req.yaw() : 0.0f;
			float pitch = req.hasExplicitPos() ? req.pitch() : 0.0f;

			teleportWithChime(player, target, dest, yaw, pitch);
			applyAgeGravity(player, state.getConfig().resolvedGravity());
			syncAgeToPlayer(player, target, 0.0f);
			String subtitle = state.getConfig().isLostAge()
				? state.getConfig().lostAgePreset().subtitle
				: (state.getCurrentSeason().displayName + " • " + state.getConfig().primaryBiome().displayName);
			int accent = state.getConfig().isLostAge() ? 0x66EEFF : 0xF0C860;
			ServerPlayNetworking.send(player, new ReltoNetworking.BannerPayload(
				state.getConfig().name(), subtitle, accent, true
			));
			return;
		}

		// Location Linking Book targeting a vanilla dimension (Overworld / Nether / End / Relto)
		Identifier dimIdent = Identifier.tryParse(req.dimId());
		if (dimIdent != null) {
			ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, dimIdent);
			ServerLevel target = server.getLevel(key);
			if (target != null) {
				teleportWithChime(player, target, new Vec3(req.x(), req.y(), req.z()), req.yaw(), req.pitch());
				applyAgeGravity(player, 0.08f);
				syncAgeToPlayer(player, target, 0.0f);
				ServerPlayNetworking.send(player, new ReltoNetworking.BannerPayload(
					target.dimension().identifier().getPath().toUpperCase(), "Linked Location", 0x90D8FF, true
				));
			}
		}
	}

	public static void linkToRelto(ServerPlayer player) {
		MinecraftServer server = ((ServerLevel) player.level()).getServer();
		ReltoSavedData data = ReltoSavedData.get(server);
		if (player.level().dimension().equals(Level.OVERWORLD)) {
			data.saveOverworldReturn(player.getStringUUID(), player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
		}

		ServerLevel relto = server.getLevel(RELTO_DIM);
		if (relto == null) {
			player.sendSystemMessage(Component.literal("§cRelto dimension could not be found!"));
			return;
		}
		if (!data.isReltoInitialized()) {
			AgeStructureGenerator.buildReltoPavilion(relto);
			data.setReltoInitialized(true);
		}
		AgeStructureGenerator.applyReltoPageStructures(relto, data);
		data.setVisitedRelto(true);

		Vec3 dest = new Vec3(0.5, ReltoChunkGenerator.ISLAND_SURFACE_Y + 1.0, 2.5);
		teleportWithChime(player, relto, dest, 180.0f, 0.0f);
		applyAgeGravity(player, 0.08f);
		syncAgeToPlayer(player, relto, 0.0f);
		ServerPlayNetworking.send(player, new ReltoNetworking.BannerPayload(
			"RELTO", "Your Floating Sanctuary Above the Clouds", 0x7ED8FF, true
		));
	}

	public static void linkToOverworld(ServerPlayer player) {
		MinecraftServer server = ((ServerLevel) player.level()).getServer();
		ReltoSavedData data = ReltoSavedData.get(server);
		ServerLevel ow = server.overworld();

		Vec3 dest;
		float yaw = 0.0f, pitch = 0.0f;
		Optional<ReltoSavedData.ReturnPoint> saved = data.getOverworldReturn(player.getStringUUID());
		if (saved.isPresent()) {
			ReltoSavedData.ReturnPoint rp = saved.get();
			dest = new Vec3(rp.x(), rp.y(), rp.z());
			yaw = rp.yaw();
			pitch = rp.pitch();
		} else {
			BlockPos sp = ow.getRespawnData().pos();
			dest = new Vec3(sp.getX() + 0.5, sp.getY() + 1.0, sp.getZ() + 0.5);
		}

		teleportWithChime(player, ow, dest, yaw, pitch);
		applyAgeGravity(player, 0.08f);
		syncAgeToPlayer(player, ow, 0.0f);
		ServerPlayNetworking.send(player, new ReltoNetworking.BannerPayload(
			"THE OVERWORLD", "Returned to Your Last Footsteps", 0x8CE678, true
		));
	}

	public static void unlockReltoPage(ServerPlayer player, AgeEnums.ReltoPageType page) {
		MinecraftServer server = ((ServerLevel) player.level()).getServer();
		ReltoSavedData data = ReltoSavedData.get(server);
		boolean fresh = data.unlockReltoPage(page);
		ServerLevel relto = server.getLevel(RELTO_DIM);
		if (relto != null) {
			AgeStructureGenerator.applyReltoPageStructures(relto, data);
		}
		player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85f, 1.25f);
		ServerPlayNetworking.send(player, new ReltoNetworking.BannerPayload(
			"✦ " + page.title,
			fresh ? page.description : "Already bound into your Relto Book — enabled!",
			0xFFD966, false
		));
		player.sendSystemMessage(Component.literal("§6✦ [Relto Book] §fBound §e" + page.title + "§f! Open your Relto Book anytime to toggle pages."));
		if (player.level() instanceof ServerLevel sl) {
			syncAgeToPlayer(player, sl, 0.0f);
		}
	}

	public static void handleToggleReltoPage(ServerPlayer player, int pageOrdinal) {
		MinecraftServer server = ((ServerLevel) player.level()).getServer();
		ReltoSavedData data = ReltoSavedData.get(server);
		AgeEnums.ReltoPageType page = AgeEnums.ReltoPageType.byOrdinal(pageOrdinal);
		if (!data.isReltoPageUnlocked(page)) return;
		boolean nowOn = data.toggleReltoPage(page);
		ServerLevel relto = server.getLevel(RELTO_DIM);
		if (relto != null && nowOn) {
			AgeStructureGenerator.applyReltoPageStructures(relto, data);
		}
		player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.9f, nowOn ? 1.15f : 0.85f);
		if (player.level() instanceof ServerLevel sl) {
			syncAgeToPlayer(player, sl, 0.0f);
		}
	}

	/**
	 * Casts a player safely back to Relto (if visited) or Overworld when falling into a Star Fissure or collapsing Age!
	 */
	public static void castThroughStarFissure(ServerPlayer player) {
		MinecraftServer server = ((ServerLevel) player.level()).getServer();
		ReltoSavedData data = ReltoSavedData.get(server);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.sendSystemMessage(Component.literal("§b✦ You tumble through the Star Fissure and emerge safely back home..."));
		if (data.hasVisitedRelto() && server.getLevel(RELTO_DIM) != null) {
			linkToRelto(player);
		} else {
			linkToOverworld(player);
		}
	}

	/**
	 * Permanently collapses an Age (0% stability): evacuates players, closes & removes ServerLevel from memory,
	 * and deletes its saved chunk/region files from disk!
	 */
	public static void collapseAndPurgeAge(MinecraftServer server, AgeState state) {
		state.setCollapsed(true);
		ReltoSavedData data = ReltoSavedData.get(server);
		data.setDirty();

		ResourceKey<Level> key = ageKey(state.getAgeId());
		ServerLevel level = server.getLevel(key);
		if (level != null) {
			for (ServerPlayer sp : List.copyOf(level.players())) {
				sp.sendSystemMessage(Component.literal("§c§l✦ " + state.getConfig().name() + " has collapsed into the Star Fissure!"));
				castThroughStarFissure(sp);
			}
			try {
				level.close();
			} catch (IOException e) {
				Relto.LOGGER.warn("Error closing collapsed Age {}: {}", state.getAgeId(), e.getMessage());
			}
			Map<ResourceKey<Level>, ServerLevel> levels = ((MinecraftServerAccessor) server).relto$getLevels();
			levels.remove(key);
		}

		// Delete dimension folder from disk so Steam Deck storage stays completely clean!
		Path dimFolder = ((MinecraftServerAccessor) server).relto$getStorageSource().getDimensionPath(key);
		if (Files.exists(dimFolder)) {
			try (Stream<Path> walk = Files.walk(dimFolder)) {
				walk.sorted(Comparator.reverseOrder()).forEach(p -> {
					try { Files.deleteIfExists(p); } catch (IOException ignored) {}
				});
				Relto.LOGGER.info("Purged collapsed Age {} storage from disk: {}", state.getAgeId(), dimFolder);
			} catch (IOException e) {
				Relto.LOGGER.warn("Failed to purge collapsed Age folder {}: {}", dimFolder, e.getMessage());
			}
		}
	}

	public static void teleportWithChime(ServerPlayer player, ServerLevel target, Vec3 dest, float yaw, float pitch) {
		player.level().playSound(null, player.blockPosition(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.45f, 1.45f);
		player.teleport(new TeleportTransition(target, dest, Vec3.ZERO, yaw, pitch, TeleportTransition.DO_NOTHING));
		target.playSound(null, BlockPos.containing(dest), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.1f);
		player.resetFallDistance();
	}

	public static void applyAgeGravity(ServerPlayer player, float gravity) {
		AttributeInstance attr = player.getAttribute(Attributes.GRAVITY);
		if (attr != null) {
			attr.setBaseValue(gravity);
		}
	}

	public static void syncAgeToPlayer(ServerPlayer player, ServerLevel level, float tremorIntensity) {
		ReltoSavedData data = ReltoSavedData.get(level.getServer());
		int unlocked = data.getUnlockedReltoPages();
		int enabled = data.getEnabledReltoPages();
		if (isRelto(level)) {
			ServerPlayNetworking.send(player, new ReltoNetworking.AgeSyncPayload(
				-1, true, false, null, 100.0f, 1, 6000L, AgeEnums.WeatherType.CLEAR.ordinal(), 0.0f,
				unlocked, enabled
			));
			return;
		}
		Optional<AgeState> opt = getAgeForLevel(level);
		if (opt.isPresent()) {
			AgeState st = opt.get();
			ServerPlayNetworking.send(player, new ReltoNetworking.AgeSyncPayload(
				st.getAgeId(), false, true, st.getConfig(),
				st.getStability(), st.getCurrentSeason().ordinal(),
				st.getEffectiveSkyTime(), st.getActiveWeather().ordinal(), tremorIntensity,
				unlocked, enabled
			));
		} else {
			ServerPlayNetworking.send(player, new ReltoNetworking.AgeSyncPayload(
				-1, false, false, null, 100.0f, 1, 6000L, AgeEnums.WeatherType.CLEAR.ordinal(), 0.0f,
				unlocked, enabled
			));
		}
	}
}
