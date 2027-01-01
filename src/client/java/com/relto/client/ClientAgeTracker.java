package com.relto.client;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import com.relto.registry.ReltoNetworking;

/**
 * Holds live client-synced atmospheric state, Relto Page toggles,
 * Myst Linking Flash timer, and Arrival/Discovery title banners.
 */
public final class ClientAgeTracker {
	private static int activeAgeId = -1;
	private static boolean inRelto = false;
	private static AgeConfig activeConfig = null;
	private static float stability = 100.0f;
	private static Season season = Season.SUMMER;
	private static long effectiveSkyTime = 6000L;
	private static WeatherType activeWeather = WeatherType.CLEAR;
	private static float tremorStrength = 0.0f;
	private static long clientAnimTicks = 0L;
	private static int reltoUnlockedMask = 0;
	private static int reltoEnabledMask = 0;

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

		// Whenever Age/Relto/season/stability tint colors change, flush cached block tints & remesh chunks immediately!
		AgePalette.VisualColors vc = getActiveColors();
		long sig = ((long) activeAgeId << 40)
			^ (inRelto ? 0x100000000L : 0L)
			^ ((long) season.ordinal() << 24)
			^ (vc != null ? (vc.grassRgb() ^ (vc.foliageRgb() * 31L) ^ (vc.waterRgb() * 131L)) : 0L);
		if (sig != lastTintSignature) {
			lastTintSignature = sig;
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			if (mc != null) {
				mc.execute(() -> {
					net.minecraft.client.multiplayer.ClientLevel lvl = mc.level;
					if (lvl != null) {
						lvl.clearTintCaches();
						if (mc.levelRenderer != null && mc.gameRenderer != null) {
							mc.levelRenderer.invalidateCompiledGeometry(lvl, mc.options, mc.gameRenderer.mainCamera(), mc.getBlockColors());
						}
					}
				});
			}
		}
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
		if (activeConfig == null) return null;
		return AgePalette.resolveColors(activeConfig, season, stability);
	}
}
