package com.relto.client;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import com.relto.registry.ReltoNetworking;
import com.relto.world.AgeManager;

/**
 * Holds live client-synced atmospheric state, Relto Page toggles,
 * thread-safe volatile biome tint overrides (Vanilla, Sodium & Iris compatible),
 * Myst Linking Flash timer, and Arrival/Discovery title banners.
 */
public final class ClientAgeTracker {
	public static final int RELTO_GRASS_ARGB = 0xFF1652CC;
	public static final int RELTO_FOLIAGE_ARGB = 0xFF1F65E0;
	public static final int RELTO_WATER_ARGB = 0xFF2E7CE8;

	private static volatile int activeAgeId = -1;
	private static volatile boolean inRelto = false;
	private static volatile AgeConfig activeConfig = null;
	private static volatile float stability = 100.0f;
	private static volatile Season season = Season.SUMMER;
	private static long effectiveSkyTime = 6000L;
	private static WeatherType activeWeather = WeatherType.CLEAR;
	private static float tremorStrength = 0.0f;
	private static long clientAnimTicks = 0L;
	private static int reltoUnlockedMask = 0;
	private static int reltoEnabledMask = 0;

	// Thread-safe precomputed ARGB tints read by BiomeMixin / BiomeColorsMixin / ClientLevelMixin
	// from both the render thread and Sodium/Vanilla chunk-meshing worker threads.
	// Value 0 means "no custom tint override active" (e.g. Overworld/Nether/End).
	private static volatile int liveGrassArgb = 0;
	private static volatile int liveFoliageArgb = 0;
	private static volatile int liveWaterArgb = 0;

	// Myst Linking Flash & Cinematic Title Banner state
	private static int linkingFlashTicks = 0;
	private static final int MAX_FLASH_TICKS = 22;
	private static String bannerTitle = "";
	private static String bannerSubtitle = "";
	private static int bannerAccentRgb = 0xF0C860;
	private static int bannerTicksLeft = 0;
	private static final int MAX_BANNER_TICKS = 95;

	private static long lastTintSignature = Long.MIN_VALUE;

	private ClientAgeTracker() {}

	public static void applySync(ReltoNetworking.AgeSyncPayload p) {
		activeAgeId = p.ageId();
		inRelto = p.isRelto();
		activeConfig = p.hasConfig() ? p.config() : null;
		stability = p.stability();
		season = Season.byOrdinal(p.seasonOrdinal());
		effectiveSkyTime = p.effectiveSkyTime();
		activeWeather = WeatherType.byOrdinal(p.weatherOrdinal());
		reltoUnlockedMask = p.reltoUnlockedMask();
		reltoEnabledMask = p.reltoEnabledMask();
		if (p.tremorIntensity() > tremorStrength) {
			tremorStrength = p.tremorIntensity();
		}
		refreshLiveTintColors(true);
	}

	private static void refreshLiveTintColors(boolean triggerChunkReload) {
		int grass = 0;
		int foliage = 0;
		int water = 0;
		boolean reltoNow = inRelto;
		if (!reltoNow) {
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			if (mc != null && mc.level != null && mc.level.dimension().equals(AgeManager.RELTO_DIM)) {
				reltoNow = true;
			}
		}

		if (reltoNow) {
			grass = RELTO_GRASS_ARGB;
			foliage = RELTO_FOLIAGE_ARGB;
			water = RELTO_WATER_ARGB;
		} else if (activeAgeId > 0 && activeConfig != null) {
			AgePalette.VisualColors vc = AgePalette.resolveColors(activeConfig, season, stability);
			if (vc != null) {
				grass = 0xFF000000 | (vc.grassRgb() & 0xFFFFFF);
				foliage = 0xFF000000 | (vc.foliageRgb() & 0xFFFFFF);
				water = 0xFF000000 | (vc.waterRgb() & 0xFFFFFF);
			}
		}

		liveGrassArgb = grass;
		liveFoliageArgb = foliage;
		liveWaterArgb = water;

		long sig = ((long) activeAgeId << 40)
			^ (reltoNow ? 0x100000000L : 0L)
			^ ((long) grass * 31L)
			^ ((long) foliage * 131L)
			^ ((long) water * 997L);
		if (sig != lastTintSignature) {
			lastTintSignature = sig;
			if (triggerChunkReload) {
				scheduleTintChunkReload();
			}
		}
	}

	private static void scheduleTintChunkReload() {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc == null) return;
		mc.execute(() -> {
			net.minecraft.client.multiplayer.ClientLevel lvl = mc.level;
			if (lvl != null) {
				lvl.clearTintCaches();
				// MC 26.4.1's official F3+A chunk reload hook (also intercepted by Sodium & Iris!)
				if (mc.levelExtractor != null) {
					mc.levelExtractor.allChanged();
				}
				if (mc.levelRenderer != null && mc.gameRenderer != null) {
					mc.levelRenderer.invalidateCompiledGeometry(lvl, mc.options, mc.gameRenderer.mainCamera(), mc.getBlockColors());
				}
			}
		});
	}

	/** Thread-safe live grass tint ARGB (0 when no Relto/Age override applies). */
	public static int resolveLiveGrassArgb() {
		int c = liveGrassArgb;
		if (c != 0) return c;
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc != null && mc.level != null && mc.level.dimension().equals(AgeManager.RELTO_DIM)) {
			return RELTO_GRASS_ARGB;
		}
		return 0;
	}

	/** Thread-safe live foliage / dry-foliage tint ARGB (0 when no Relto/Age override applies). */
	public static int resolveLiveFoliageArgb() {
		int c = liveFoliageArgb;
		if (c != 0) return c;
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc != null && mc.level != null && mc.level.dimension().equals(AgeManager.RELTO_DIM)) {
			return RELTO_FOLIAGE_ARGB;
		}
		return 0;
	}

	/** Thread-safe live water tint ARGB (0 when no Relto/Age override applies). */
	public static int resolveLiveWaterArgb() {
		int c = liveWaterArgb;
		if (c != 0) return c;
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc != null && mc.level != null && mc.level.dimension().equals(AgeManager.RELTO_DIM)) {
			return RELTO_WATER_ARGB;
		}
		return 0;
	}

	public static void triggerBanner(ReltoNetworking.BannerPayload p) {
		bannerTitle = p.title();
		bannerSubtitle = p.subtitle();
		bannerAccentRgb = p.accentRgb();
		bannerTicksLeft = MAX_BANNER_TICKS;
		if (p.linkingFlash()) {
			linkingFlashTicks = MAX_FLASH_TICKS;
		}
	}

	public static void tickClient() {
		clientAnimTicks++;
		// Keep live tint state in sync even on the first tick entering Relto or leaving back to Overworld!
		if ((clientAnimTicks & 3L) == 0L) {
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			if (mc != null && mc.level != null) {
				boolean onReltoDim = mc.level.dimension().equals(AgeManager.RELTO_DIM);
				if (onReltoDim && liveGrassArgb != RELTO_GRASS_ARGB) {
					inRelto = true;
					refreshLiveTintColors(true);
				} else if (!onReltoDim && !hasActiveAge() && liveGrassArgb != 0) {
					inRelto = false;
					refreshLiveTintColors(true);
				}
			}
		}
		if (tremorStrength > 0.005f) {
			tremorStrength *= 0.92f;
		} else {
			tremorStrength = 0.0f;
		}
		if (linkingFlashTicks > 0) linkingFlashTicks--;
		if (bannerTicksLeft > 0) bannerTicksLeft--;
		if (hasActiveAge() && activeConfig != null && !activeConfig.dayLength().fixed) {
			effectiveSkyTime = (effectiveSkyTime + Math.max(1L, Math.round(activeConfig.dayLength().timeRate))) % 24000L;
		}
	}

	// Chiseled Bookshelf / Lectern live slot hover cache
	private static net.minecraft.core.BlockPos lastQueriedShelfPos = null;
	private static int lastQueriedShelfSlot = -1;
	private static long lastShelfQueryTick = -100L;
	private static ReltoNetworking.ShelfBookInfoPayload cachedShelfInfo = null;

	public static void applyShelfBookInfo(ReltoNetworking.ShelfBookInfoPayload info) {
		cachedShelfInfo = info;
	}

	public static ReltoNetworking.ShelfBookInfoPayload getOrQueryShelfBook(net.minecraft.core.BlockPos pos, int slot) {
		boolean changed = (lastQueriedShelfPos == null || !lastQueriedShelfPos.equals(pos) || lastQueriedShelfSlot != slot);
		if (changed || (clientAnimTicks - lastShelfQueryTick >= 20L)) {
			lastQueriedShelfPos = pos.immutable();
			lastQueriedShelfSlot = slot;
			lastShelfQueryTick = clientAnimTicks;
			net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
				new ReltoNetworking.QueryShelfBookPayload(pos, slot)
			);
		}
		if (cachedShelfInfo != null && cachedShelfInfo.pos().equals(pos) && cachedShelfInfo.slot() == slot && cachedShelfInfo.hasBook()) {
			return cachedShelfInfo;
		}
		return null;
	}

	public static void reset() {
		activeAgeId = -1;
		inRelto = false;
		activeConfig = null;
		stability = 100.0f;
		season = Season.SUMMER;
		effectiveSkyTime = 6000L;
		activeWeather = WeatherType.CLEAR;
		tremorStrength = 0.0f;
		reltoUnlockedMask = 0;
		reltoEnabledMask = 0;
		liveGrassArgb = 0;
		liveFoliageArgb = 0;
		liveWaterArgb = 0;
		linkingFlashTicks = 0;
		bannerTicksLeft = 0;
		lastQueriedShelfPos = null;
		lastQueriedShelfSlot = -1;
		cachedShelfInfo = null;
		lastTintSignature = Long.MIN_VALUE;
	}

	public static boolean hasActiveAge() { return activeAgeId > 0 && activeConfig != null; }
	public static boolean isInRelto() { return inRelto; }
	public static AgeConfig getActiveConfig() { return activeConfig; }
	public static float getStability() { return stability; }
	public static Season getSeason() { return season; }
	public static long getEffectiveSkyTime() { return effectiveSkyTime; }
	public static WeatherType getActiveWeather() { return activeWeather; }
	public static float getTremorStrength() { return tremorStrength; }
	public static long getAnimTicks() { return clientAnimTicks; }

	public static int getReltoUnlockedMask() { return reltoUnlockedMask; }
	public static int getReltoEnabledMask() { return reltoEnabledMask; }
	public static boolean isReltoPageUnlocked(ReltoPageType p) { return (reltoUnlockedMask & p.bit()) != 0; }
	public static boolean isReltoPageEnabled(ReltoPageType p) { return (reltoEnabledMask & p.bit()) != 0; }

	public static float getLinkingFlashAlpha() {
		if (linkingFlashTicks <= 0) return 0.0f;
		float f = linkingFlashTicks / (float) MAX_FLASH_TICKS;
		return f * f * 0.88f;
	}

	public static boolean hasActiveBanner() { return bannerTicksLeft > 0 && !bannerTitle.isEmpty(); }
	public static String getBannerTitle() { return bannerTitle; }
	public static String getBannerSubtitle() { return bannerSubtitle; }
	public static int getBannerAccentRgb() { return bannerAccentRgb; }

	public static float getBannerAlpha() {
		if (bannerTicksLeft <= 0) return 0.0f;
		int elapsed = MAX_BANNER_TICKS - bannerTicksLeft;
		if (elapsed < 12) return elapsed / 12.0f;
		if (bannerTicksLeft < 20) return bannerTicksLeft / 20.0f;
		return 1.0f;
	}

	public static AgePalette.VisualColors getActiveColors() {
		AgeConfig cfg = activeConfig;
		if (cfg == null) return null;
		return AgePalette.resolveColors(cfg, season, stability);
	}
}
