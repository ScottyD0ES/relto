package com.relto.age;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.relto.age.AgeEnums.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Immutable blueprint defining everything about a player-written Age.
 */
public record AgeConfig(
	String name,
	long seed,
	WorldStyle worldStyle,
	WorldScope worldScope,
	TerrainRelief terrainRelief,
	PrimaryBiome primaryBiome,
	SubterraneanType subterraneanType,
	DayLength dayLength,
	int sunsChoice,       // 0 = Auto, 1..4 => 0..3 suns
	int moonsChoice,      // 0 = Auto, 1..4 => 0..3 moons
	WeatherType primaryWeather,
	WeatherType secondaryWeather,
	WeatherType tertiaryWeather,
	IndigenousType indigenousType,
	DevelopmentTier developmentTier,
	VillageStyle villageStyle,
	HostilityLevel hostilityLevel,
	int landWaterRatio,   // 0 (water world) .. 100 (dry land)
	int landscapeDrift,   // 0 .. 100
	int cosmosDrift,      // 0 .. 100
	int climateDrift,     // 0 .. 100
	int resourceAbundance,// 0 .. 100
	String writingRealm,
	long writingTimeOfDay,
	int writingX,
	int writingY,
	int writingZ,
	LostAgePreset lostAgePreset,
	CivilizationEra civilizationEra,
	ResourceFocus resourceFocus,
	FloraTheme floraTheme,
	GeologyFeature geologyFeature,
	RuinCause ruinCause,
	boolean storylineEnabled
) {
	public record TribeInfo(
		int tribeId,
		String name,
		TribeEmblem emblem,
		TribeDisposition baseDisposition,
		int centerX,
		int centerZ,
		boolean underground,
		boolean treetop
	) {}

	public record DiscoverySite(
		MajorDiscoveryType type,
		int x,
		int z,
		LostAgePreset rewardBook
	) {}

	public record SecretFarIsland(
		int x,
		int z,
		int radius,
		PrimaryBiome contrastBiome
	) {}

	public static final Codec<AgeConfig> CODEC = CompoundTag.CODEC.xmap(AgeConfig::fromTag, AgeConfig::toTag);

	public CompoundTag toTag() {
		CompoundTag t = new CompoundTag();
		t.putString("name", name);
		t.putLong("seed", seed);
		t.putInt("world_style", worldStyle.ordinal());
		t.putInt("world_scope", worldScope.ordinal());
		t.putInt("terrain_relief", terrainRelief.ordinal());
		t.putInt("primary_biome", primaryBiome.ordinal());
		t.putInt("subterranean", subterraneanType.ordinal());
		t.putInt("day_length", dayLength.ordinal());
		t.putInt("suns_choice", sunsChoice);
		t.putInt("moons_choice", moonsChoice);
		t.putInt("w1", primaryWeather.ordinal());
		t.putInt("w2", secondaryWeather.ordinal());
		t.putInt("w3", tertiaryWeather.ordinal());
		t.putInt("indigenous", indigenousType.ordinal());
		t.putInt("dev_tier", developmentTier.ordinal());
		t.putInt("village_style", villageStyle.ordinal());
		t.putInt("hostility", hostilityLevel.ordinal());
		t.putInt("land_water", landWaterRatio);
		t.putInt("landscape_drift", landscapeDrift);
		t.putInt("cosmos_drift", cosmosDrift);
		t.putInt("climate_drift", climateDrift);
		t.putInt("resources", resourceAbundance);
		t.putString("writing_realm", writingRealm);
		t.putLong("writing_time", writingTimeOfDay);
		t.putInt("wx", writingX);
		t.putInt("wy", writingY);
		t.putInt("wz", writingZ);
		t.putInt("lost_age_preset", lostAgePreset.ordinal());
		t.putInt("civ_era", civilizationEra.ordinal());
		t.putInt("resource_focus", resourceFocus.ordinal());
		t.putInt("flora_theme", floraTheme.ordinal());
		t.putInt("geology_feature", geologyFeature.ordinal());
		t.putInt("ruin_cause", ruinCause.ordinal());
		t.putBoolean("storyline_enabled", storylineEnabled);
		return t;
	}

	public static AgeConfig fromTag(CompoundTag t) {
		IndigenousType ind = IndigenousType.byOrdinal(t.getIntOr("indigenous", 0));
		int defaultEra = (ind == IndigenousType.NONE)
			? CivilizationEra.UNINHABITED.ordinal()
			: CivilizationEra.FRONTIER.ordinal();
		return new AgeConfig(
			t.getStringOr("name", "Age"),
			t.getLongOr("seed", 1L),
			WorldStyle.byOrdinal(t.getIntOr("world_style", 0)),
			WorldScope.byOrdinal(t.getIntOr("world_scope", 3)),
			TerrainRelief.byOrdinal(t.getIntOr("terrain_relief", 0)),
			PrimaryBiome.byOrdinal(t.getIntOr("primary_biome", 0)),
			SubterraneanType.byOrdinal(t.getIntOr("subterranean", 0)),
			DayLength.byOrdinal(t.getIntOr("day_length", 0)),
			t.getIntOr("suns_choice", 0),
			t.getIntOr("moons_choice", 0),
			WeatherType.byOrdinal(t.getIntOr("w1", 0)),
			WeatherType.byOrdinal(t.getIntOr("w2", 1)),
			WeatherType.byOrdinal(t.getIntOr("w3", 3)),
			ind,
			DevelopmentTier.byOrdinal(t.getIntOr("dev_tier", 1)),
			VillageStyle.byOrdinal(t.getIntOr("village_style", 0)),
			HostilityLevel.byOrdinal(t.getIntOr("hostility", 1)),
			t.getIntOr("land_water", 55),
			t.getIntOr("landscape_drift", 25),
			t.getIntOr("cosmos_drift", 30),
			t.getIntOr("climate_drift", 20),
			t.getIntOr("resources", 45),
			t.getStringOr("writing_realm", "minecraft:overworld"),
			t.getLongOr("writing_time", 6000L),
			t.getIntOr("wx", 0),
			t.getIntOr("wy", 70),
			t.getIntOr("wz", 0),
			LostAgePreset.byOrdinal(t.getIntOr("lost_age_preset", 0)),
			CivilizationEra.byOrdinal(t.getIntOr("civ_era", defaultEra)),
			ResourceFocus.byOrdinal(t.getIntOr("resource_focus", 0)),
			FloraTheme.byOrdinal(t.getIntOr("flora_theme", 0)),
			GeologyFeature.byOrdinal(t.getIntOr("geology_feature", 0)),
			RuinCause.byOrdinal(t.getIntOr("ruin_cause", 0)),
			t.getBooleanOr("storyline_enabled", false)
		);
	}

	public static final StreamCodec<FriendlyByteBuf, AgeConfig> STREAM_CODEC = StreamCodec.of(
		AgeConfig::writeBuf,
		AgeConfig::readBuf
	);

	public static void writeBuf(FriendlyByteBuf buf, AgeConfig c) {
		buf.writeUtf(c.name, 64);
		buf.writeLong(c.seed);
		buf.writeVarInt(c.worldStyle.ordinal());
		buf.writeVarInt(c.worldScope.ordinal());
		buf.writeVarInt(c.terrainRelief.ordinal());
		buf.writeVarInt(c.primaryBiome.ordinal());
		buf.writeVarInt(c.subterraneanType.ordinal());
		buf.writeVarInt(c.dayLength.ordinal());
		buf.writeVarInt(c.sunsChoice);
		buf.writeVarInt(c.moonsChoice);
		buf.writeVarInt(c.primaryWeather.ordinal());
		buf.writeVarInt(c.secondaryWeather.ordinal());
		buf.writeVarInt(c.tertiaryWeather.ordinal());
		buf.writeVarInt(c.indigenousType.ordinal());
		buf.writeVarInt(c.developmentTier.ordinal());
		buf.writeVarInt(c.villageStyle.ordinal());
		buf.writeVarInt(c.hostilityLevel.ordinal());
		buf.writeVarInt(c.landWaterRatio);
		buf.writeVarInt(c.landscapeDrift);
		buf.writeVarInt(c.cosmosDrift);
		buf.writeVarInt(c.climateDrift);
		buf.writeVarInt(c.resourceAbundance);
		buf.writeUtf(c.writingRealm, 64);
		buf.writeLong(c.writingTimeOfDay);
		buf.writeInt(c.writingX);
		buf.writeInt(c.writingY);
		buf.writeInt(c.writingZ);
		buf.writeVarInt(c.lostAgePreset.ordinal());
		buf.writeVarInt(c.civilizationEra.ordinal());
		buf.writeVarInt(c.resourceFocus.ordinal());
		buf.writeVarInt(c.floraTheme.ordinal());
		buf.writeVarInt(c.geologyFeature.ordinal());
		buf.writeVarInt(c.ruinCause.ordinal());
		buf.writeBoolean(c.storylineEnabled);
	}

	public static AgeConfig readBuf(FriendlyByteBuf buf) {
		return new AgeConfig(
			buf.readUtf(64),
			buf.readLong(),
			WorldStyle.byOrdinal(buf.readVarInt()),
			WorldScope.byOrdinal(buf.readVarInt()),
			TerrainRelief.byOrdinal(buf.readVarInt()),
			PrimaryBiome.byOrdinal(buf.readVarInt()),
			SubterraneanType.byOrdinal(buf.readVarInt()),
			DayLength.byOrdinal(buf.readVarInt()),
			buf.readVarInt(),
			buf.readVarInt(),
			WeatherType.byOrdinal(buf.readVarInt()),
			WeatherType.byOrdinal(buf.readVarInt()),
			WeatherType.byOrdinal(buf.readVarInt()),
			IndigenousType.byOrdinal(buf.readVarInt()),
			DevelopmentTier.byOrdinal(buf.readVarInt()),
			VillageStyle.byOrdinal(buf.readVarInt()),
			HostilityLevel.byOrdinal(buf.readVarInt()),
			buf.readVarInt(),
			buf.readVarInt(),
			buf.readVarInt(),
			buf.readVarInt(),
			buf.readVarInt(),
			buf.readUtf(64),
			buf.readLong(),
			buf.readInt(),
			buf.readInt(),
			buf.readInt(),
			LostAgePreset.byOrdinal(buf.readVarInt()),
			CivilizationEra.byOrdinal(buf.readVarInt()),
			ResourceFocus.byOrdinal(buf.readVarInt()),
			FloraTheme.byOrdinal(buf.readVarInt()),
			GeologyFeature.byOrdinal(buf.readVarInt()),
			RuinCause.byOrdinal(buf.readVarInt()),
			buf.readBoolean()
		);
	}

	private static final String[] SEED_GLYPHS = {"◈", "⟁", "☉", "❖", "✦", "⬡", "⏣", "⌬"};

	/**
	 * Formats the 64-bit world seed into a compact, Myst/D'ni 4-Glyph Seed Seal (e.g. "◈ ⟁ ☉ ❖").
	 */
	public String seedSeal() {
		return formatSeedSeal(this.seed);
	}

	public static String formatSeedSeal(long seed) {
		long h = seed ^ (seed >>> 29) ^ 0x5A3C91E7L;
		int g0 = (int) Math.floorMod(h, SEED_GLYPHS.length);
		int g1 = (int) Math.floorMod(h >>> 6, SEED_GLYPHS.length);
		int g2 = (int) Math.floorMod(h >>> 12, SEED_GLYPHS.length);
		int g3 = (int) Math.floorMod(h >>> 18, SEED_GLYPHS.length);
		return SEED_GLYPHS[g0] + " " + SEED_GLYPHS[g1] + " " + SEED_GLYPHS[g2] + " " + SEED_GLYPHS[g3];
	}

	public FloraTheme resolvedFloraTheme() {
		if (floraTheme != FloraTheme.AUTO) return floraTheme;
		return switch (primaryBiome) {
			case RED_WASTELAND, VOLCANIC_ASH, GOLDEN_DESERT, STONY_BARRENS -> FloraTheme.NONE;
			case OPEN_MEADOW -> FloraTheme.WILDFLOWER_MEADOW;
			case LUMINOUS_GLADE, VIOLET_CANOPY -> FloraTheme.BIOLUMINESCENT_ARCADIA;
			case KADISH_TITANWOOD -> FloraTheme.KADISH_TITANWOOD;
			case TELEDAHN_LAGOON, AMBER_CANOPY -> FloraTheme.GIANT_TOADSTOOLS;
			case CRIMSON_SAVANNA -> FloraTheme.SWOOPING_SAVANNA;
			case CRIMSON_SPIRES -> FloraTheme.CRIMSON_SPIRES;
			case SPIRAL_FEN -> FloraTheme.SPIRAL_FERNS;
			default -> FloraTheme.CLASSIC_FOREST;
		};
	}

	public GeologyFeature resolvedGeologyFeature() {
		if (geologyFeature != GeologyFeature.AUTO) return geologyFeature;
		if (primaryBiome == PrimaryBiome.ROSE_CHASM) return GeologyFeature.CORAL_TENDRILS;
		if (primaryBiome == PrimaryBiome.CRIMSON_SPIRES) return GeologyFeature.ALPINE_BRIDGES;
		if (primaryBiome == PrimaryBiome.RED_WASTELAND) return GeologyFeature.HOODOO_SPIRES;
		if (primaryBiome == PrimaryBiome.LUMINOUS_GLADE || primaryBiome == PrimaryBiome.SPIRAL_FEN) return GeologyFeature.CRYSTAL_OUTCROPS;
		if (terrainRelief == TerrainRelief.CANYONS_MESAS) return GeologyFeature.CANYON_MESAS;
		if (terrainRelief == TerrainRelief.MOUNTAIN_SPIRES || landscapeDrift >= 62) return GeologyFeature.STONE_ARCHES;
		return GeologyFeature.ROLLING;
	}

	public RuinCause resolvedRuinCause() {
		if (!isRuinedCivilization() && civilizationEra != CivilizationEra.FRONTIER) return RuinCause.NONE;
		if (ruinCause != RuinCause.AUTO && ruinCause != RuinCause.NONE) return ruinCause;
		if (resourceFocus.stabilityPenalty >= 20.0f || resourceAbundance >= 75) return RuinCause.OVER_MINING_COLLAPSE;
		if (resolvedTribeRelation() == TribeRelation.WARRING || hostilityLevel == HostilityLevel.PERILOUS) return RuinCause.FACTION_WAR;
		if (primaryBiome.harshSurface || primaryWeather == WeatherType.DUST_ASH || primaryWeather == WeatherType.THUNDERSTORM) return RuinCause.CLIMATE_CATACLYSM;
		return RuinCause.MYSTERIOUS_VANISHING;
	}

	public int resolvedSuns() {
		if (sunsChoice > 0) return Math.min(3, sunsChoice - 1);
		if (worldStyle == WorldStyle.END || dayLength == DayLength.ETERNAL_NIGHT) {
			return cosmosDrift > 65 ? 1 : 0;
		}
		if (cosmosDrift >= 72) return 3;
		if (cosmosDrift >= 38 || primaryBiome == PrimaryBiome.CRIMSON_SAVANNA || writingRealm.contains("nether")) return 2;
		return 1;
	}

	public int resolvedMoons() {
		if (moonsChoice > 0) return Math.min(3, moonsChoice - 1);
		long wt = Math.floorMod(writingTimeOfDay, 24000L);
		boolean nightWritten = wt >= 13000 && wt <= 23000;
		if (nightWritten) return cosmosDrift > 50 ? 3 : 2;
		if (cosmosDrift >= 68) return 2;
		return 1;
	}

	public SubterraneanType resolvedSubterranean() {
		if (subterraneanType != SubterraneanType.AUTO) return subterraneanType;
		if (primaryBiome == PrimaryBiome.RED_WASTELAND) {
			return SubterraneanType.LUSH_OASIS; // Mars settlements shelter inside carved underground caverns!
		}
		if (primaryBiome.harshSurface && indigenousType != IndigenousType.NONE && resourceAbundance <= 55) {
			return SubterraneanType.LUSH_OASIS;
		}
		if (primaryBiome == PrimaryBiome.VOLCANIC_ASH || worldStyle == WorldStyle.NETHER) {
			return SubterraneanType.MAGMA_DEPTHS;
		}
		if (primaryBiome == PrimaryBiome.VIOLET_CANOPY || primaryBiome == PrimaryBiome.LUMINOUS_GLADE || worldStyle == WorldStyle.END) {
			return SubterraneanType.CRYSTAL_HOLLOWS;
		}
		return SubterraneanType.STANDARD_CAVES;
	}

	public boolean hasLivingInhabitants() {
		if (isLostAge()) return false;
		return (civilizationEra == CivilizationEra.LIVING_SOCIETY || civilizationEra == CivilizationEra.FRONTIER)
			&& indigenousType != IndigenousType.NONE;
	}

	public boolean isRuinedCivilization() {
		return !isLostAge() && civilizationEra == CivilizationEra.POST_CIVILIZATION;
	}

	public boolean hasCivilizationStructures() {
		if (isLostAge()) return false;
		if (villageStyle == VillageStyle.SEA_CITADEL) return true;
		return hasLivingInhabitants() || isRuinedCivilization();
	}

	public boolean shouldGenerateWildRuins() {
		if (isLostAge()) return false;
		if (primaryBiome == PrimaryBiome.RED_WASTELAND) return true; // Mars surface always bears degraded ruins!
		return civilizationEra == CivilizationEra.POST_CIVILIZATION || civilizationEra == CivilizationEra.FRONTIER;
	}

	public boolean isSeafaringWorld() {
		if (primaryBiome == PrimaryBiome.RED_WASTELAND) return false; // Mars has zero water!
		return worldStyle == WorldStyle.OVERWORLD
			&& terrainRelief != TerrainRelief.FLOATING_ISLES
			&& (landWaterRatio <= 42 || primaryBiome == PrimaryBiome.TELEDAHN_LAGOON
				|| worldScope == WorldScope.SINGLE_ISLAND || worldScope == WorldScope.MULTI_BIOME_CONTINENT);
	}

	public IndustryType resolvedIndustry() {
		if (resourceFocus == ResourceFocus.IRON_COAL || resourceFocus == ResourceFocus.GOLD_EMERALD
			|| resourceFocus == ResourceFocus.DIAMOND_RICH || resourceFocus == ResourceFocus.ANCIENT_DEBRIS) {
			return IndustryType.MINEHEAD;
		}
		if (resourceFocus == ResourceFocus.CRYSTAL_LAPIS) return IndustryType.CRYSTAL_QUARRY;
		if (resourceFocus == ResourceFocus.TIMBER_HARVEST) {
			return (primaryBiome == PrimaryBiome.OPEN_MEADOW || primaryBiome == PrimaryBiome.GOLDEN_DESERT)
				? IndustryType.WINDMILL_GRANARY : IndustryType.LUMBER_MILL;
		}
		if (isSeafaringWorld()) return IndustryType.HARBOR_FISHERY;
		return switch (primaryBiome) {
			case HIGHLAND_PEAKS, STONY_BARRENS, RED_WASTELAND, VOLCANIC_ASH, CRIMSON_SPIRES -> IndustryType.MINEHEAD;
			case LUMINOUS_GLADE, SPIRAL_FEN, ROSE_CHASM -> IndustryType.CRYSTAL_QUARRY;
			case LUSH_FOREST, AMBER_CANOPY, VIOLET_CANOPY, KADISH_TITANWOOD, TELEDAHN_LAGOON -> IndustryType.LUMBER_MILL;
			case OPEN_MEADOW, GOLDEN_DESERT, CRIMSON_SAVANNA -> IndustryType.WINDMILL_GRANARY;
			case GLACIAL_TUNDRA -> IndustryType.MINEHEAD;
		};
	}

	public VillageStyle resolvedVillageStyle() {
		if (primaryBiome == PrimaryBiome.RED_WASTELAND) {
			return VillageStyle.UNDERGROUND_CAVERN; // Martian villages ALWAYS shelter underground from dust storms & lightning!
		}
		if (villageStyle != VillageStyle.AUTO) return villageStyle;

		// Minecraft-First Smart Pairing:
		// Favor playable, expansive Minecraft towns, walled compounds, tree forts, mountain-cut & monolith settlements
		// (only rolling the 3 bespoke set-pieces occasionally ~25% when terrain matches, or whenever explicitly selected!)
		long variant = Math.floorMod(seed >>> 8, 4L);
		if (worldStyle == WorldStyle.OVERWORLD && terrainRelief != TerrainRelief.FLOATING_ISLES && landWaterRatio <= 24) {
			return (variant == 0L) ? VillageStyle.SEA_CITADEL : VillageStyle.WALLED_COMPOUND;
		}
		if (primaryBiome == PrimaryBiome.TELEDAHN_LAGOON || (primaryBiome == PrimaryBiome.AMBER_CANOPY && landWaterRatio <= 58)) {
			return (variant == 0L) ? VillageStyle.CHANNELWOOD_BOG : VillageStyle.TREE_FORT;
		}
		if ((terrainRelief == TerrainRelief.CANYONS_MESAS || terrainRelief == TerrainRelief.MOUNTAIN_SPIRES)
			&& primaryBiome != PrimaryBiome.ROSE_CHASM && primaryBiome != PrimaryBiome.VOLCANIC_ASH) {
			return (variant == 0L) ? VillageStyle.CANYON_SANCTUARY : VillageStyle.MOUNTAIN_CUT;
		}
		if (primaryBiome == PrimaryBiome.KADISH_TITANWOOD || primaryBiome == PrimaryBiome.ROSE_CHASM
			|| primaryBiome == PrimaryBiome.LUMINOUS_GLADE || primaryBiome == PrimaryBiome.SPIRAL_FEN) {
			return (variant < 2L) ? VillageStyle.DNI_MONOLITHIC : VillageStyle.CLASSIC_VILLAGE;
		}
		if (resolvedSubterranean() == SubterraneanType.LUSH_OASIS && primaryBiome.harshSurface) {
			return VillageStyle.UNDERGROUND_CAVERN;
		}
		if (primaryBiome == PrimaryBiome.VIOLET_CANOPY || (primaryBiome == PrimaryBiome.LUSH_FOREST && landWaterRatio <= 35)) {
			return VillageStyle.TREE_FORT;
		}
		if (terrainRelief == TerrainRelief.FLOATING_ISLES || worldStyle == WorldStyle.END) {
			return VillageStyle.WALLED_COMPOUND;
		}
		// Balanced Minecraft mix: Walled Compound, Medieval Stone, Classic Node Town & Tribal Shanty
		if (developmentTier == DevelopmentTier.INDUSTRIAL_CITY) return VillageStyle.WALLED_COMPOUND;
		if (developmentTier == DevelopmentTier.TRIBAL) return (variant == 0L) ? VillageStyle.CLASSIC_VILLAGE : VillageStyle.PRIMITIVE_SHANTY;
		return switch ((int) variant) {
			case 0 -> VillageStyle.WALLED_COMPOUND;
			case 1 -> VillageStyle.MEDIEVAL_STONE;
			default -> VillageStyle.CLASSIC_VILLAGE;
		};
	}

	public DaisStyle resolvedDaisStyle() {
		if (lostAgePreset.isOreCavern()) return DaisStyle.COLONNADE; // Glittering dais right inside the bioluminescent cavern!
		if (primaryBiome == PrimaryBiome.RED_WASTELAND) return DaisStyle.CAVERN_SHRINE;
		if (resolvedVillageStyle() == VillageStyle.UNDERGROUND_CAVERN) return DaisStyle.CAVERN_SHRINE;
		if (primaryBiome == PrimaryBiome.VOLCANIC_ASH) return DaisStyle.ZIGGURAT;
		if (primaryBiome == PrimaryBiome.LUMINOUS_GLADE || primaryBiome == PrimaryBiome.VIOLET_CANOPY
			|| primaryBiome == PrimaryBiome.KADISH_TITANWOOD || primaryBiome == PrimaryBiome.TELEDAHN_LAGOON
			|| resolvedVillageStyle() == VillageStyle.SEA_CITADEL
			|| resolvedVillageStyle() == VillageStyle.CHANNELWOOD_BOG
			|| terrainRelief == TerrainRelief.FLOATING_ISLES) {
			return DaisStyle.COLONNADE;
		}
		return DaisStyle.CANTILEVERED;
	}

	public boolean daisHasPools() {
		if (primaryBiome == PrimaryBiome.RED_WASTELAND) return false;
		if (worldStyle == WorldStyle.END || terrainRelief == TerrainRelief.FLOATING_ISLES) return false;
		if (landWaterRatio >= 85 && worldStyle == WorldStyle.OVERWORLD) return false;
		return resolvedDaisStyle() == DaisStyle.CANTILEVERED && (seed & 3L) != 0L;
	}

	public boolean compassSpins() {
		return worldStyle != WorldStyle.OVERWORLD || cosmosDrift >= 70;
	}

	public float resolvedGravity() {
		if (worldStyle == WorldStyle.END || terrainRelief == TerrainRelief.FLOATING_ISLES) {
			return 0.048f;
		}
		if (primaryBiome == PrimaryBiome.RED_WASTELAND && climateDrift >= 30) {
			return 0.052f;
		}
		if (climateDrift >= 78) {
			return ((seed & 1L) == 0L) ? 0.050f : 0.095f;
		}
		return 0.08f;
	}

	public float initialStability() {
		if (lostAgePreset.isOreCavern()) return 82.0f;
		if (lostAgePreset == LostAgePreset.EVERBLOOM_SANCTUARY) return 100.0f;

		float driftAvg = (landscapeDrift + cosmosDrift + climateDrift) / 3.0f;
		float stab = 100.0f - (driftAvg * 0.08f + resourceAbundance * 0.09f + resourceFocus.stabilityPenalty * 0.45f);
		if (worldStyle == WorldStyle.NETHER) stab -= 2.0f;
		if (worldStyle == WorldStyle.END) stab -= 3.0f;
		if (developmentTier == DevelopmentTier.INDUSTRIAL_CITY && hasLivingInhabitants()) stab -= 3.0f;
		if (isRuinedCivilization() && resourceFocus.stabilityPenalty >= 20.0f) stab -= 6.0f;
		float floor = (resourceFocus.stabilityPenalty >= 20.0f) ? 78.0f : 84.0f;
		return Math.max(floor, Math.min(100.0f, stab));
	}

	public boolean isLostAge() {
		return lostAgePreset != LostAgePreset.NONE;
	}

	/**
	 * Resolves 1–2 Secret Far Islands hidden ~370–445 blocks across the sea on Continent & Myst Island worlds,
	 * rewarding boat explorers with a contrasting micro-biome and hidden treasure shrine!
	 */
	public List<SecretFarIsland> resolveSecretFarIslands() {
		List<SecretFarIsland> list = new ArrayList<>();
		if (isLostAge() || primaryBiome == PrimaryBiome.RED_WASTELAND
			|| terrainRelief == TerrainRelief.FLOATING_ISLES || worldStyle != WorldStyle.OVERWORLD) {
			return list;
		}
		if (worldScope != WorldScope.MULTI_BIOME_CONTINENT && worldScope != WorldScope.SINGLE_ISLAND) {
			return list;
		}
		Random r = new Random(seed ^ 0xFA12151A4DL);
		int count = (worldScope == WorldScope.MULTI_BIOME_CONTINENT) ? 2 : 1;
		PrimaryBiome[] contrasts = {
			PrimaryBiome.LUMINOUS_GLADE, PrimaryBiome.ROSE_CHASM, PrimaryBiome.VIOLET_CANOPY,
			PrimaryBiome.KADISH_TITANWOOD, PrimaryBiome.GOLDEN_DESERT, PrimaryBiome.SPIRAL_FEN
		};
		double baseAng = r.nextDouble() * Math.PI * 2.0;
		for (int i = 0; i < count; i++) {
			double ang = baseAng + i * Math.PI + (r.nextDouble() - 0.5) * 0.7;
			int dist = (worldScope == WorldScope.MULTI_BIOME_CONTINENT) ? (390 + r.nextInt(55)) : (330 + r.nextInt(55));
			int fx = (int) Math.round(Math.cos(ang) * dist);
			int fz = (int) Math.round(Math.sin(ang) * dist);
			PrimaryBiome contrast = contrasts[r.nextInt(contrasts.length)];
			if (contrast == primaryBiome) contrast = PrimaryBiome.LUMINOUS_GLADE;
			list.add(new SecretFarIsland(fx, fz, 34 + r.nextInt(12), contrast));
		}
		return list;
	}

	/**
	 * Deterministically decides whether this Age's environment presents a rare Major Discovery
	 * (Forsaken Citadel, Sunken Ziggurat, Sea Bastion, Astral Keep, or Abandoned Scribe's Vault).
	 */
	public DiscoverySite resolveMajorDiscovery() {
		if (isLostAge() || civilizationEra == CivilizationEra.UNINHABITED) return null;

		Random r = new Random(seed ^ 0x5F3759DF1234ABCDL);
		float chance = switch (hostilityLevel) {
			case PERILOUS -> 0.65f;
			case WILD -> 0.54f;
			case NOCTURNAL -> 0.46f;
			case SANCTUARY -> 0.38f;
		};
		if (civilizationEra == CivilizationEra.POST_CIVILIZATION || storylineEnabled) chance += 0.22f;
		if (r.nextFloat() > chance) return null;

		MajorDiscoveryType type;
		if (hostilityLevel == HostilityLevel.SANCTUARY) {
			type = MajorDiscoveryType.SCRIBES_VAULT;
		} else if (worldStyle == WorldStyle.END || terrainRelief == TerrainRelief.FLOATING_ISLES || cosmosDrift >= 68) {
			type = MajorDiscoveryType.ASTRAL_KEEP;
		} else if (landWaterRatio <= 32 && worldStyle == WorldStyle.OVERWORLD) {
			type = MajorDiscoveryType.SEA_BASTION;
		} else if (primaryBiome == PrimaryBiome.RED_WASTELAND || primaryBiome == PrimaryBiome.GOLDEN_DESERT
			|| primaryBiome == PrimaryBiome.VOLCANIC_ASH || worldStyle == WorldStyle.NETHER) {
			type = MajorDiscoveryType.SUNKEN_ZIGGURAT;
		} else {
			type = MajorDiscoveryType.FORSAKEN_CITADEL;
		}

		List<TribeInfo> existingTribes = resolveTribes();
		double oppBase = existingTribes.isEmpty()
			? (r.nextDouble() * Math.PI * 2.0)
			: Math.atan2(-existingTribes.get(0).centerZ(), -existingTribes.get(0).centerX());
		double bestAngle = oppBase;
		int bestDist = (worldScope == WorldScope.SINGLE_ISLAND) ? (190 + r.nextInt(60)) : (240 + r.nextInt(100));
		for (int attempt = 0; attempt < 16; attempt++) {
			double spread = (attempt < 8) ? ((r.nextDouble() - 0.5) * 1.35) : (r.nextDouble() * Math.PI * 2.0);
			double cand = oppBase + spread;
			int candDist = (worldScope == WorldScope.SINGLE_ISLAND) ? (190 + r.nextInt(60)) : (240 + r.nextInt(100));
			int cx = (int) Math.round(Math.cos(cand) * candDist);
			int cz = (int) Math.round(Math.sin(cand) * candDist);
			boolean clear = true;
			for (TribeInfo t : existingTribes) {
				if (Math.hypot(cx - t.centerX(), cz - t.centerZ()) < 180.0) {
					clear = false;
					break;
				}
			}
			if (clear) {
				bestAngle = cand;
				bestDist = candDist;
				break;
			}
		}

		int dx = (int) Math.round(Math.cos(bestAngle) * bestDist);
		int dz = (int) Math.round(Math.sin(bestAngle) * bestDist);

		LostAgePreset reward = (type == MajorDiscoveryType.SCRIBES_VAULT && r.nextFloat() < 0.60f)
			? LostAgePreset.EVERBLOOM_SANCTUARY
			: LostAgePreset.DIAMOND_HOLLOWS;

		return new DiscoverySite(type, dx, dz, reward);
	}

	public static AgeConfig createLostAge(LostAgePreset preset, long seed) {
		if (preset != null && preset.isOreCavern()) {
			return new AgeConfig(
				preset.title, seed,
				WorldStyle.OVERWORLD, WorldScope.SINGLE_ISLAND, TerrainRelief.HOLLOW_CAVERNS,
				PrimaryBiome.LUMINOUS_GLADE, SubterraneanType.CRYSTAL_HOLLOWS,
				DayLength.ETERNAL_NIGHT, 1, 2,
				WeatherType.STARFALL, WeatherType.THICK_FOG, WeatherType.CLEAR,
				IndigenousType.NONE, DevelopmentTier.TRIBAL, VillageStyle.UNDERGROUND_CAVERN,
				HostilityLevel.SANCTUARY,
				100, 40, 45, 20, 100,
				"relto:lost_vault", 18000L, 0, 48, 0,
				preset, CivilizationEra.UNINHABITED, ResourceFocus.DIAMOND_RICH,
				FloraTheme.NONE, GeologyFeature.CRYSTAL_OUTCROPS, RuinCause.NONE, false
			);
		}
		return new AgeConfig(
			LostAgePreset.EVERBLOOM_SANCTUARY.title, seed,
			WorldStyle.OVERWORLD, WorldScope.SINGLE_ISLAND, TerrainRelief.ROLLING_VALLEYS,
			PrimaryBiome.LUSH_FOREST, SubterraneanType.LUSH_OASIS,
			DayLength.ETERNAL_DUSK, 2, 2,
			WeatherType.CLEAR, WeatherType.STARFALL, WeatherType.CLEAR,
			IndigenousType.NONE, DevelopmentTier.TRIBAL, VillageStyle.CLASSIC_VILLAGE,
			HostilityLevel.SANCTUARY,
			58, 30, 22, 15, 85,
			"relto:lost_vault", 12650L, 0, 72, 0,
			LostAgePreset.EVERBLOOM_SANCTUARY, CivilizationEra.UNINHABITED, ResourceFocus.TIMBER_HARVEST,
			FloraTheme.WILDFLOWER_MEADOW, GeologyFeature.ROLLING, RuinCause.NONE, false
		);
	}

	public TribeRelation resolvedTribeRelation() {
		if (!hasCivilizationStructures()) return TribeRelation.COOPERATIVE;
		Random r = new Random(seed ^ 0x51A7BEEFL);
		float warChance = 0.42f + resourceFocus.unrestBonus;
		if (developmentTier == DevelopmentTier.TRIBAL) warChance += 0.25f;
		if (indigenousType == IndigenousType.PIGLINS_HOGLINS) warChance += 0.22f;
		return r.nextFloat() < Math.min(0.95f, Math.max(0.10f, warChance)) ? TribeRelation.WARRING : TribeRelation.COOPERATIVE;
	}

	public List<TribeInfo> resolveTribes() {
		List<TribeInfo> result = new ArrayList<>();
		if (!hasCivilizationStructures()) return result;

		Random r = new Random(seed ^ 0x7A1B3C4DL);
		VillageStyle vStyle = resolvedVillageStyle();
		boolean underground = (vStyle == VillageStyle.UNDERGROUND_CAVERN) || (primaryBiome == PrimaryBiome.RED_WASTELAND);
		boolean treetop = !underground && (vStyle == VillageStyle.TREE_FORT);
		boolean floating = (terrainRelief == TerrainRelief.FLOATING_ISLES || worldStyle == WorldStyle.END);
		boolean singularSetPiece = (vStyle == VillageStyle.SEA_CITADEL || vStyle == VillageStyle.CANYON_SANCTUARY || vStyle == VillageStyle.CHANNELWOOD_BOG);

		int tribeCount = (worldScope == WorldScope.SINGLE_ISLAND || floating || singularSetPiece || underground) ? 1 : 2;
		TribeEmblem[] emblems = TribeEmblem.values();
		int e1 = r.nextInt(emblems.length);
		int e2 = (e1 + 1 + r.nextInt(emblems.length - 1)) % emblems.length;

		String[] tribePrefixes = {"Alder", "Kora", "Vela", "Tala", "Ochre", "Benth", "Cinder", "Brine", "Solis", "Vesper"};
		String[] tribeSuffixes = {"Clan", "Order", "Keepers", "Folk", "Seekers", "Guild"};

		int firstCardinal = -1;
		for (int i = 0; i < tribeCount; i++) {
			TribeEmblem emblem = emblems[i == 0 ? e1 : e2];
			float hostileOdds = (indigenousType == IndigenousType.PIGLINS_HOGLINS ? 0.68f : 0.25f) + resourceFocus.unrestBonus;
			TribeDisposition disp = (r.nextFloat() < Math.max(0.08f, Math.min(0.92f, hostileOdds)))
				? TribeDisposition.TERRITORIAL_HOSTILE : TribeDisposition.WARY_AFRAID;

			int cx, cz;
			if (vStyle == VillageStyle.SEA_CITADEL && i == 0) {
				cx = 0;
				cz = 48; // Monumental Sea-Track Citadel bridged directly South of basalt Dais island!
			} else if (vStyle == VillageStyle.CANYON_SANCTUARY && i == 0) {
				cx = 0;
				cz = 62; // Tomahna Canyon River Sanctuary straight South of Dais!
			} else if (vStyle == VillageStyle.CHANNELWOOD_BOG && i == 0) {
				cx = 0;
				cz = 56; // Channelwood Flooded Boardwalk Bog straight South of Dais!
			} else if (floating && i == 0) {
				cx = 0;
				cz = 72;
			} else if (underground && i == 0) {
				cx = 0;
				cz = 40;
			} else {
				// Place Tribe 0 on a clean cardinal axis and Tribe 1 strictly on the TRUE opposite side (265-305 blocks apart!)
				int cardinalPick;
				if (i == 0) {
					firstCardinal = r.nextInt(4);
					cardinalPick = firstCardinal;
				} else {
					cardinalPick = (firstCardinal >= 0) ? ((firstCardinal + 2) % 4) : r.nextInt(4);
				}
				int dist = (i == 0) ? 84 : 196;
				int jitter = (r.nextInt(3) - 1) * 14;
				switch (cardinalPick) {
					case 0 -> { cx = jitter; cz = -dist; }
					case 1 -> { cx = dist; cz = jitter; }
					case 2 -> { cx = jitter; cz = dist; }
					default -> { cx = -dist; cz = jitter; }
				}
			}
			String tName = emblem.displayName + " " + tribePrefixes[r.nextInt(tribePrefixes.length)] + " " + tribeSuffixes[r.nextInt(tribeSuffixes.length)];
			result.add(new TribeInfo(i, tName, emblem, disp, cx, cz, underground && i == 0, treetop));
		}
		return result;
	}

	public static String generateAutoName(long seed, PrimaryBiome biome) {
		String[] p1 = {"Vel", "Kor", "Sel", "Tal", "Riv", "Aet", "Ben", "Och", "Dar", "Lyr", "Mir", "Zel", "Kad", "Tel"};
		String[] p2 = {"ora", "en", "is", "ar", "eth", "um", "ia", "an", "os", "in", "ul", "ae", "ish", "ahn"};
		Random r = new Random(seed ^ 0x1337C0DEL);
		return p1[r.nextInt(p1.length)] + p2[r.nextInt(p2.length)] + " (" + biome.displayName + ")";
	}

	public static long computeContextSeed(String realm, long timeOfDay, int x, int y, int z, long salt) {
		long h = 0x9E3779B97F4A7C15L ^ salt;
		h = h * 31L + realm.hashCode();
		h = h * 31L + (timeOfDay / 200L);
		h = h * 31L + (x >> 4);
		h = h * 31L + (y >> 3);
		h = h * 31L + (z >> 4);
		return h ^ (h >>> 32);
	}
}
