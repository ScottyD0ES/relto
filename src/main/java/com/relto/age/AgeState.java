package com.relto.age;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.relto.age.AgeEnums.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Live, mutable runtime state of a created Age (persisted in ReltoSavedData).
 */
public final class AgeState {
	// 4 Minecraft days (96,000 ticks) per season => 16 days per planetary year
	public static final long TICKS_PER_SEASON = 96_000L;

	public static final Codec<AgeState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.INT.fieldOf("age_id").forGetter(AgeState::getAgeId),
		AgeConfig.CODEC.fieldOf("config").forGetter(AgeState::getConfig),
		Codec.FLOAT.fieldOf("stability").forGetter(AgeState::getStability),
		Codec.LONG.fieldOf("age_time").forGetter(AgeState::getAgeTimeTicks),
		Codec.LONG.fieldOf("last_visited").forGetter(AgeState::getLastVisitedGameTime),
		Codec.BOOL.fieldOf("collapsed").forGetter(AgeState::isCollapsed),
		Codec.BOOL.fieldOf("dais_built").forGetter(AgeState::isDaisBuilt),
		Codec.BOOL.fieldOf("settlements_built").forGetter(AgeState::areSettlementsBuilt),
		Codec.INT.fieldOf("weather_slot").forGetter(AgeState::getActiveWeatherSlot),
		Codec.INT.fieldOf("weather_timer").forGetter(AgeState::getWeatherTimer),
		Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("tribe_standings").forGetter(AgeState::getSerializedStandings),
		Codec.BOOL.optionalFieldOf("discovery_found", false).forGetter(AgeState::isDiscoveryFound)
	).apply(instance, AgeState::new));

	private final int ageId;
	private final AgeConfig config;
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

	public AgeState(int ageId, AgeConfig config, long currentGameTime) {
		this(ageId, config, config.initialStability(), config.dayLength().fixed ? config.dayLength().fixedTime : 1000L,
			currentGameTime, false, false, false, 0, 6000, Map.of(), false);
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
		boolean discoveryFound
	) {
		this.ageId = ageId;
		this.config = config;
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
	}

	public int getAgeId() { return ageId; }
	public AgeConfig getConfig() { return config; }
	public float getStability() { return stability; }
	public long getAgeTimeTicks() { return ageTimeTicks; }
	public long getLastVisitedGameTime() { return lastVisitedGameTime; }
	public boolean isCollapsed() { return collapsed; }
	public boolean isDaisBuilt() { return daisBuilt; }
	public boolean areSettlementsBuilt() { return settlementsBuilt; }
	public int getActiveWeatherSlot() { return activeWeatherSlot; }
	public int getWeatherTimer() { return weatherTimer; }
	public boolean isDiscoveryFound() { return discoveryFound; }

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
		// Fragility multiplier: higher resource abundance, forced rare ores & drift accelerate degradation
		float focusMod = Math.max(-0.20f, config.resourceFocus().stabilityPenalty / 60.0f);
		float fragility = 0.75f + (config.resourceAbundance() / 100.0f) * 0.9f + focusMod
			+ ((config.landscapeDrift() + config.cosmosDrift() + config.climateDrift()) / 300.0f) * 0.5f;
		setStability(this.stability - amount * Math.max(0.45f, fragility));
	}

	public void setCollapsed(boolean collapsed) {
		this.collapsed = collapsed;
		if (collapsed) this.stability = 0.0f;
	}

	public void advanceTime(long ticks) {
		if (config.dayLength().fixed) {
			// Even on fixed day-of-time skies, advance planetary year counter slowly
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

	/**
	 * Returns effective celestial time-of-day (0..24000) accounting for DayLength and Seasonal day/night shift.
	 */
	public long getEffectiveSkyTime() {
		if (config.dayLength().fixed) {
			return config.dayLength().fixedTime;
		}
		long raw = Math.floorMod(ageTimeTicks, 24000L);
		// Seasonal day/night ratio warp: Summer stretches daylight, Winter stretches night
		Season s = getCurrentSeason();
		if (s == Season.SUMMER) {
			// Stretch 0..12000 into 0..14500 of the cycle
			return raw < 14500 ? (raw * 12000L) / 14500L : 12000L + ((raw - 14500L) * 12000L) / 9500L;
		} else if (s == Season.WINTER) {
			// Compress daylight to 0..9500, lengthen night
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
		// In Winter, Rain naturally shifts into Snowfall!
		if (getCurrentSeason() == Season.WINTER && base == WeatherType.RAIN) {
			return WeatherType.SNOWFALL;
		}
		return base;
	}

	public CollapseStage getCollapseStage() {
		return collapsed ? CollapseStage.COLLAPSED : CollapseStage.fromStability(stability);
	}

	/**
	 * Standing per tribe:
	 * < -10: Hostile, -10..19: Wary, 20..59: Friendly (trading open), >= 60: Revered (brings offerings!)
	 */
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
