package com.relto.age;

import com.mojang.serialization.Codec;
import com.relto.age.AgeEnums.*;
import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.Map;

/**
 * Live, mutable runtime state of a created Age (persisted in ReltoSavedData).
 */
public final class AgeState {
	// 4 Minecraft days (96,000 ticks) per season => 16 days per planetary year
	public static final long TICKS_PER_SEASON = 96_000L;

	public static final Codec<AgeState> CODEC = CompoundTag.CODEC.xmap(AgeState::fromTag, AgeState::toTag);

	public CompoundTag toTag() {
		CompoundTag t = new CompoundTag();
		t.putInt("age_id", ageId);
		t.put("config", config.toTag());
		t.put("origin_config", originConfig.toTag());
		t.putFloat("stability", stability);
		t.putLong("age_time", ageTimeTicks);
		t.putLong("last_visited", lastVisitedGameTime);
		t.putBoolean("collapsed", collapsed);
		t.putBoolean("dais_built", daisBuilt);
		t.putBoolean("settlements_built", settlementsBuilt);
		t.putInt("weather_slot", activeWeatherSlot);
		t.putInt("weather_timer", weatherTimer);
		CompoundTag standTag = new CompoundTag();
		for (var e : tribeStandings.entrySet()) {
			standTag.putInt(String.valueOf(e.getKey()), e.getValue());
		}
		t.put("tribe_standings", standTag);
		t.putBoolean("discovery_found", discoveryFound);
		t.putInt("revision_count", revisionCount);
		t.putInt("mined_coal_iron", minedCoalIron);
		t.putInt("mined_copper_redstone", minedCopperRedstone);
		t.putInt("mined_gold_lapis", minedGoldLapis);
		t.putInt("mined_diamond_emerald", minedDiamondEmerald);
		t.putInt("mined_timber", minedTimber);
		return t;
	}

	public static AgeState fromTag(CompoundTag t) {
		int id = t.getIntOr("age_id", 1);
		AgeConfig cfg = AgeConfig.fromTag(t.getCompoundOrEmpty("config"));
		java.util.Optional<AgeConfig> orig = t.contains("origin_config")
			? java.util.Optional.of(AgeConfig.fromTag(t.getCompoundOrEmpty("origin_config")))
			: java.util.Optional.empty();
		Map<String, Integer> standings = new HashMap<>();
		CompoundTag st = t.getCompoundOrEmpty("tribe_standings");
		for (String k : st.keySet()) {
			standings.put(k, st.getIntOr(k, 0));
		}
		return new AgeState(
			id,
			cfg,
			t.getFloatOr("stability", cfg.initialStability()),
			t.getLongOr("age_time", 1000L),
			t.getLongOr("last_visited", 0L),
			t.getBooleanOr("collapsed", false),
			t.getBooleanOr("dais_built", false),
			t.getBooleanOr("settlements_built", false),
			t.getIntOr("weather_slot", 0),
			t.getIntOr("weather_timer", 6000),
			standings,
			t.getBooleanOr("discovery_found", false),
			orig,
			t.getIntOr("revision_count", 0),
			t.getIntOr("mined_coal_iron", 0),
			t.getIntOr("mined_copper_redstone", 0),
			t.getIntOr("mined_gold_lapis", 0),
			t.getIntOr("mined_diamond_emerald", 0),
			t.getIntOr("mined_timber", 0)
		);
	}

	private final int ageId;
	private AgeConfig config;
	private final AgeConfig originConfig;
	private float stability;
	private long ageTimeTicks;
	private long lastVisitedGameTime;
	private boolean collapsed;
	private boolean daisBuilt;
	private boolean settlementsBuilt;
	private int activeWeatherSlot;
	private int weatherTimer;
	private final Map<Integer, Integer> tribeStandings = new HashMap<>();
	private boolean discoveryFound;
	private int revisionCount;
	private int minedCoalIron;
	private int minedCopperRedstone;
	private int minedGoldLapis;
	private int minedDiamondEmerald;
	private int minedTimber;

	public AgeState(int ageId, AgeConfig config, long currentGameTime) {
		this(ageId, config, config.initialStability(), config.dayLength().fixed ? config.dayLength().fixedTime : 1000L,
			currentGameTime, false, false, false, 0, 6000, Map.of(), false,
			java.util.Optional.of(config), 0, 0, 0, 0, 0, 0);
	}

	public AgeState(
		int ageId,
		AgeConfig config,
		float stability,
		long ageTimeTicks,
		long lastVisitedGameTime,
		boolean collapsed,
		boolean daisBuilt,
		boolean settlementsBuilt,
		int activeWeatherSlot,
		int weatherTimer,
		Map<String, Integer> serializedStandings,
		boolean discoveryFound,
		java.util.Optional<AgeConfig> originConfigOpt,
		int revisionCount,
		int minedCoalIron,
		int minedCopperRedstone,
		int minedGoldLapis,
		int minedDiamondEmerald,
		int minedTimber
	) {
		this.ageId = ageId;
		this.config = config;
		this.originConfig = originConfigOpt.orElse(config);
		this.stability = stability;
		this.ageTimeTicks = ageTimeTicks;
		this.lastVisitedGameTime = lastVisitedGameTime;
		this.collapsed = collapsed;
		this.daisBuilt = daisBuilt;
		this.settlementsBuilt = settlementsBuilt;
		this.activeWeatherSlot = activeWeatherSlot;
		this.weatherTimer = weatherTimer;
		for (var e : serializedStandings.entrySet()) {
			try {
				this.tribeStandings.put(Integer.parseInt(e.getKey()), e.getValue());
			} catch (NumberFormatException ignored) {}
		}
		this.discoveryFound = discoveryFound;
		this.revisionCount = revisionCount;
		this.minedCoalIron = minedCoalIron;
		this.minedCopperRedstone = minedCopperRedstone;
		this.minedGoldLapis = minedGoldLapis;
		this.minedDiamondEmerald = minedDiamondEmerald;
		this.minedTimber = minedTimber;
	}

	public int getAgeId() { return ageId; }
	public AgeConfig getConfig() { return config; }
	public AgeConfig getOriginConfig() { return originConfig; }
	public float getStability() { return stability; }
	public long getAgeTimeTicks() { return ageTimeTicks; }
	public long getLastVisitedGameTime() { return lastVisitedGameTime; }
	public boolean isCollapsed() { return collapsed; }
	public boolean isDaisBuilt() { return daisBuilt; }
	public boolean areSettlementsBuilt() { return settlementsBuilt; }
	public int getActiveWeatherSlot() { return activeWeatherSlot; }
	public int getWeatherTimer() { return weatherTimer; }
	public boolean isDiscoveryFound() { return discoveryFound; }
	public int getRevisionCount() { return revisionCount; }
	public int getTotalMinedBlocks() { return minedCoalIron + minedCopperRedstone + minedGoldLapis + minedDiamondEmerald + minedTimber; }

	public void setDaisBuilt(boolean built) { this.daisBuilt = built; }
	public void setSettlementsBuilt(boolean built) { this.settlementsBuilt = built; }
	public void setDiscoveryFound(boolean found) { this.discoveryFound = found; }
	public void setLastVisitedGameTime(long gameTime) { this.lastVisitedGameTime = gameTime; }
	public void setActiveWeatherSlot(int slot) { this.activeWeatherSlot = Math.floorMod(slot, 3); }
	public void setWeatherTimer(int timer) { this.weatherTimer = timer; }

	public void setStability(float value) {
		this.stability = Math.max(0.0f, Math.min(100.0f, value));
		if (this.stability <= 0.0f) {
			this.collapsed = true;
		}
	}

	public void drainStability(float amount) {
		if (collapsed || amount <= 0.0f) return;
		float focusMod = Math.max(-0.20f, config.resourceFocus().stabilityPenalty / 60.0f);
		float fragility = 0.75f + (config.resourceAbundance() / 100.0f) * 0.9f + focusMod
			+ ((config.landscapeDrift() + config.cosmosDrift() + config.climateDrift()) / 300.0f) * 0.5f;
		setStability(this.stability - amount * Math.max(0.45f, fragility));
	}

	public void recordMinedResource(int category, int count) {
		switch (category) {
			case 0 -> minedCoalIron += count;
			case 1 -> minedCopperRedstone += count;
			case 2 -> minedGoldLapis += count;
			case 3 -> minedDiamondEmerald += count;
			case 4 -> minedTimber += count;
			default -> {}
		}
	}

	/**
	 * Computes live remaining resource percentages [0..100] across 5 real Minecraft categories:
	 * [0] Coal & Iron, [1] Copper & Redstone, [2] Gold & Lapis, [3] Diamond/Emerald/Debris, [4] Timber & Flora.
	 * Percentages reflect the Age's geological richness and visibly fall as the player mines or logs!
	 */
	public int[] computeResourcePercentages() {
		float scale = 0.35f + (config.resourceAbundance() / 100.0f) * 0.65f;
		int baseCoalIron = Math.round(78 * scale);
		int baseCopperRed = Math.round(64 * scale);
		int baseGoldLapis = Math.round(48 * scale);
		int baseDiamEm = Math.round(28 * scale);
		int baseTimber = (config.resolvedFloraTheme() == FloraTheme.NONE) ? 6
			: (config.resolvedFloraTheme() == FloraTheme.WILDFLOWER_MEADOW ? 28 : Math.round(82 * scale));

		switch (config.resourceFocus()) {
			case IRON_COAL -> baseCoalIron = Math.min(100, baseCoalIron + 25);
			case CRYSTAL_LAPIS -> { baseGoldLapis = Math.min(100, baseGoldLapis + 28); baseCopperRed = Math.min(100, baseCopperRed + 15); }
			case GOLD_EMERALD -> { baseGoldLapis = Math.min(100, baseGoldLapis + 32); baseDiamEm = Math.min(100, baseDiamEm + 28); }
			case DIAMOND_RICH, ANCIENT_DEBRIS -> baseDiamEm = Math.min(100, baseDiamEm + 58);
			case TIMBER_HARVEST -> baseTimber = Math.min(100, baseTimber + 24);
			default -> {}
		}
		if (config.lostAgePreset().isOreCavern()) {
			baseCoalIron = 92; baseCopperRed = 88; baseGoldLapis = 96; baseDiamEm = 100; baseTimber = 12;
		}

		int p0 = Math.max(0, baseCoalIron - (minedCoalIron * 2 / 3));
		int p1 = Math.max(0, baseCopperRed - (minedCopperRedstone * 2 / 3));
		int p2 = Math.max(0, baseGoldLapis - minedGoldLapis);
		int p3 = Math.max(0, baseDiamEm - (minedDiamondEmerald * 2));
		int p4 = Math.max(0, baseTimber - (minedTimber / 2));
		return new int[]{p0, p1, p2, p3, p4};
	}

	public int computeOverallReservePercent() {
		int[] p = computeResourcePercentages();
		return Math.round((p[0] + p[1] + p[2] + p[3] + p[4]) / 5.0f);
	}

	/**
	 * Estimates remaining Minecraft days until Star Fissure collapse when an Age is actively degrading.
	 * Returns -1.0f if the Age is currently stable and not actively decaying.
	 */
	public float estimateDaysToCollapse() {
		if (collapsed) return 0.0f;
		float dailyDrain = 0.0f;
		if (config.indigenousType() != IndigenousType.NONE && config.developmentTier() == DevelopmentTier.INDUSTRIAL_CITY) {
			dailyDrain += 3.5f;
		}
		if (stability < 50.0f) {
			dailyDrain += (stability < 25.0f) ? 6.0f : 2.2f;
		}
		if (revisionCount >= 2 && stability < 75.0f) {
			dailyDrain += 1.4f * Math.min(4, revisionCount - 1);
		}
		if (dailyDrain <= 0.1f) return -1.0f;
		return Math.max(0.2f, stability / dailyDrain);
	}

	/**
	 * Intent-based Atrus vs. Gehn Revision Stability Calculator:
	 * - Greedy/drastic tampering (boosting ores, forcing peaceful/eternal day, removing tribes) penalizes stability!
	 * - Harmonious stewardship (reducing volatile ores, calming storms/factions) stabilizes the Age!
	 */
	public static float computeRevisionStabilityDelta(AgeConfig before, AgeConfig after, int priorRevisions, boolean structuralRewrite) {
		float delta = structuralRewrite ? -8.0f : -2.0f;

		// Cumulative Revision Fatigue when tampering repeatedly
		if (priorRevisions >= 1) {
			delta -= Math.min(18.0f, priorRevisions * 4.5f);
		}

		// Resource Abundance & Focus greed vs. moderation
		int resDiff = after.resourceAbundance() - before.resourceAbundance();
		if (resDiff > 0) delta -= (resDiff * 0.22f);
		else if (resDiff < 0) delta += Math.min(8.0f, (-resDiff) * 0.14f);

		float focusDiff = after.resourceFocus().stabilityPenalty - before.resourceFocus().stabilityPenalty;
		if (focusDiff > 0.1f) delta -= (focusDiff * 0.65f);
		else if (focusDiff < -0.1f) delta += Math.min(12.0f, (-focusDiff) * 0.35f);

		// Forcing Peaceful or Eternal Day on a previously wild Age
		if (after.hostilityLevel() == HostilityLevel.SANCTUARY && before.hostilityLevel() != HostilityLevel.SANCTUARY) {
			delta -= 8.0f;
		}
		if (after.dayLength() == DayLength.ETERNAL_DAY && before.dayLength() != DayLength.ETERNAL_DAY) {
			delta -= 7.0f;
		} else if (!after.dayLength().fixed && before.dayLength().fixed) {
			delta += 5.0f; // Restoring natural day/night rhythm!
		}

		// Removing an established living society carries a steep moral/ecological shock
		if (before.indigenousType() != IndigenousType.NONE && after.indigenousType() == IndigenousType.NONE) {
			delta -= 14.0f;
		}

		return Math.max(-42.0f, Math.min(15.0f, delta));
	}

	/**
	 * Applies a Soft Live Edit (keeps terrain & player builds) or Same-Seed Structural Rewrite,
	 * preserving the exact Origin Seed Seal and applying the Atrus/Gehn Stability delta!
	 */
	public float applyRevision(AgeConfig revised, boolean structuralRewrite) {
		// Always preserve the original Age's immutable seed unless explicitly unchanged
		AgeConfig anchored = new AgeConfig(
			revised.name(), this.config.seed(),
			revised.worldStyle(), revised.worldScope(), revised.terrainRelief(),
			revised.primaryBiome(), revised.subterraneanType(), revised.dayLength(),
			revised.sunsChoice(), revised.moonsChoice(),
			revised.primaryWeather(), revised.secondaryWeather(), revised.tertiaryWeather(),
			revised.indigenousType(), revised.developmentTier(), revised.villageStyle(), revised.hostilityLevel(),
			revised.landWaterRatio(), revised.landscapeDrift(), revised.cosmosDrift(), revised.climateDrift(), revised.resourceAbundance(),
			this.config.writingRealm(), this.config.writingTimeOfDay(), this.config.writingX(), this.config.writingY(), this.config.writingZ(),
			this.config.lostAgePreset(), revised.civilizationEra(), revised.resourceFocus(),
			revised.floraTheme(), revised.geologyFeature(), revised.ruinCause(), revised.storylineEnabled()
		);
		float delta = computeRevisionStabilityDelta(this.config, anchored, this.revisionCount, structuralRewrite);
		this.config = anchored;
		this.revisionCount++;
		// Keep a live revised Age at >= 8% so the player witnesses consequences rather than instant silent deletion
		if (!this.collapsed) {
			this.stability = Math.max(8.0f, Math.min(100.0f, this.stability + delta));
		}
		if (structuralRewrite) {
			this.daisBuilt = false;
			this.settlementsBuilt = false;
		}
		return delta;
	}

	/**
	 * Penalty-Free Baseline Regeneration: cleanly resets the Age back to its untouched Origin Seed & Origin Config!
	 */
	public void resetToOrigin() {
		this.config = this.originConfig;
		this.stability = this.originConfig.initialStability();
		this.collapsed = false;
		this.daisBuilt = false;
		this.settlementsBuilt = false;
		this.revisionCount = 0;
		this.minedCoalIron = 0;
		this.minedCopperRedstone = 0;
		this.minedGoldLapis = 0;
		this.minedDiamondEmerald = 0;
		this.minedTimber = 0;
		this.tribeStandings.clear();
	}

	public void setCollapsed(boolean collapsed) {
		this.collapsed = collapsed;
		if (collapsed) this.stability = 0.0f;
	}

	public void advanceTime(long ticks) {
		if (config.dayLength().fixed) {
			this.ageTimeTicks += ticks;
		} else {
			long scaled = Math.max(1L, Math.round(ticks * config.dayLength().timeRate));
			this.ageTimeTicks += scaled;
		}
	}

	public void setSeason(Season season) {
		long inSeason = Math.floorMod(ageTimeTicks, TICKS_PER_SEASON);
		this.ageTimeTicks = season.ordinal() * TICKS_PER_SEASON + inSeason;
	}

	public Season getCurrentSeason() {
		int idx = (int) Math.floorMod(ageTimeTicks / TICKS_PER_SEASON, 4L);
		return Season.byOrdinal(idx);
	}

	public long getEffectiveSkyTime() {
		if (config.dayLength().fixed) {
			return config.dayLength().fixedTime;
		}
		long raw = Math.floorMod(ageTimeTicks, 24000L);
		Season s = getCurrentSeason();
		if (s == Season.SUMMER) {
			return raw < 14500 ? (raw * 12000L) / 14500L : 12000L + ((raw - 14500L) * 12000L) / 9500L;
		} else if (s == Season.WINTER) {
			return raw < 9500 ? (raw * 12000L) / 9500L : 12000L + ((raw - 9500L) * 12000L) / 14500L;
		}
		return raw;
	}

	public WeatherType getActiveWeather() {
		WeatherType base = switch (activeWeatherSlot) {
			case 1 -> config.secondaryWeather();
			case 2 -> config.tertiaryWeather();
			default -> config.primaryWeather();
		};
		if (getCurrentSeason() == Season.WINTER && base == WeatherType.RAIN) {
			return WeatherType.SNOWFALL;
		}
		return base;
	}

	public CollapseStage getCollapseStage() {
		return collapsed ? CollapseStage.COLLAPSED : CollapseStage.fromStability(stability);
	}

	public int getTribeStanding(int tribeId) {
		return tribeStandings.getOrDefault(tribeId, 0);
	}

	public void addTribeStanding(int tribeId, int delta) {
		int next = Math.max(-100, Math.min(100, getTribeStanding(tribeId) + delta));
		tribeStandings.put(tribeId, next);
	}

	public Map<String, Integer> getSerializedStandings() {
		Map<String, Integer> map = new HashMap<>();
		for (var e : tribeStandings.entrySet()) {
			map.put(Integer.toString(e.getKey()), e.getValue());
		}
		return map;
	}
}
