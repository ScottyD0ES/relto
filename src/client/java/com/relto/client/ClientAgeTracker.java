package com.relto.client;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import com.relto.registry.ReltoNetworking;

/**
 * Holds live client-synced atmospheric state for the player's current Age or Relto sanctuary.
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

	private ClientAgeTracker() {}

	public static void applySync(ReltoNetworking.AgeSyncPayload p) {
		activeAgeId = p.ageId();
		inRelto = p.isRelto();
		activeConfig = p.hasConfig() ? p.config() : null;
		stability = p.stability();
		season = Season.byOrdinal(p.seasonOrdinal());
		effectiveSkyTime = p.effectiveSkyTime();
		activeWeather = WeatherType.byOrdinal(p.weatherOrdinal());
		if (p.tremorIntensity() > tremorStrength) {
			tremorStrength = p.tremorIntensity();
		}
	}

	public static void tickClient() {
		clientAnimTicks++;
		if (tremorStrength > 0.005f) {
			tremorStrength *= 0.92f;
		} else {
			tremorStrength = 0.0f;
		}
		if (hasActiveAge() && activeConfig != null && !activeConfig.dayLength().fixed) {
			effectiveSkyTime = (effectiveSkyTime + Math.max(1L, Math.round(activeConfig.dayLength().timeRate))) % 24000L;
		}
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

	public static AgePalette.VisualColors getActiveColors() {
		if (activeConfig == null) return null;
		return AgePalette.resolveColors(activeConfig, season, stability);
	}
}
