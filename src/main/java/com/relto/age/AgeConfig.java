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
	ResourceFocus resourceFocus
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
			WorldScope.byOrdinal(t.getIntOr("world_scope", 2)),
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
			ResourceFocus.byOrdinal(t.getIntOr("resource_focus", 0))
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
			ResourceFocus.byOrdinal(buf.readVarInt())
		);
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
		return hasLivingInhabitants() || isRuinedCivilization();
	}

	public boolean shouldGenerateWildRuins() {
		if (isLostAge()) return false;
		return civilizationEra == CivilizationEra.POST_CIVILIZATION || civilizationEra == CivilizationEra.FRONTIER;
	}

	public boolean isSeafaringWorld() {
		return worldStyle == WorldStyle.OVERWORLD
			&& terrainRelief != TerrainRelief.FLOATING_ISLES
			&& (landWaterRatio <= 42 || primaryBiome == PrimaryBiome.TELEDAHN_LAGOON || worldScope == WorldScope.SINGLE_ISLAND);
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
		// Auto (match the planet!)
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
		if (villageStyle != VillageStyle.AUTO) return villageStyle;
		if (primaryBiome == PrimaryBiome.KADISH_TITANWOOD || primaryBiome == PrimaryBiome.ROSE_CHASM
			|| primaryBiome == PrimaryBiome.LUMINOUS_GLADE || primaryBiome == PrimaryBiome.SPIRAL_FEN) {
			return VillageStyle.DNI_MONOLITHIC;
		}
		if (resolvedSubterranean() == SubterraneanType.LUSH_OASIS && primaryBiome.harshSurface) {
			return VillageStyle.UNDERGROUND_CAVERN;
		}
		if (primaryBiome == PrimaryBiome.AMBER_CANOPY || primaryBiome == PrimaryBiome.VIOLET_CANOPY
			|| (primaryBiome == PrimaryBiome.LUSH_FOREST && landWaterRatio <= 35)) {
			return VillageStyle.TREE_FORT;
		}
		if (terrainRelief == TerrainRelief.MOUNTAIN_SPIRES || terrainRelief == TerrainRelief.CANYONS_MESAS) {
			return VillageStyle.MOUNTAIN_CUT;
		}
		if (developmentTier == DevelopmentTier.TRIBAL) return VillageStyle.PRIMITIVE_SHANTY;
		if (developmentTier == DevelopmentTier.INDUSTRIAL_CITY) return VillageStyle.MEDIEVAL_STONE;
		return VillageStyle.CLASSIC_VILLAGE;
	}

	public DaisStyle resolvedDaisStyle() {
		if (resolvedVillageStyle() == VillageStyle.UNDERGROUND_CAVERN) return DaisStyle.CAVERN_SHRINE;
		if (primaryBiome == PrimaryBiome.RED_WASTELAND || primaryBiome == PrimaryBiome.VOLCANIC_ASH) return DaisStyle.ZIGGURAT;
		if (primaryBiome == PrimaryBiome.LUMINOUS_GLADE || primaryBiome == PrimaryBiome.VIOLET_CANOPY
			|| primaryBiome == PrimaryBiome.KADISH_TITANWOOD || primaryBiome == PrimaryBiome.TELEDAHN_LAGOON
			|| terrainRelief == TerrainRelief.FLOATING_ISLES) {
			return DaisStyle.COLONNADE;
		}
		return DaisStyle.CANTILEVERED;
	}

	public boolean daisHasPools() {
		if (worldStyle == WorldStyle.END || terrainRelief == TerrainRelief.FLOATING_ISLES) return false;
		if (landWaterRatio >= 85 && worldStyle == WorldStyle.OVERWORLD) return false;
		return resolvedDaisStyle() == DaisStyle.CANTILEVERED && (seed & 3L) != 0L;
	}

	public boolean compassSpins() {
		return worldStyle != WorldStyle.OVERWORLD || cosmosDrift >= 70;
	}

	public float resolvedGravity() {
		if (worldStyle == WorldStyle.END || terrainRelief == TerrainRelief.FLOATING_ISLES) {
			return 0.048f; // Low floaty gravity
		}
		if (primaryBiome == PrimaryBiome.RED_WASTELAND && climateDrift >= 40) {
			return 0.052f; // Martian low gravity
		}
		if (climateDrift >= 78) {
			return ((seed & 1L) == 0L) ? 0.050f : 0.095f;
		}
		return 0.08f; // Vanilla standard gravity
	}

	public float initialStability() {
		if (lostAgePreset == LostAgePreset.DIAMOND_HOLLOWS) return 82.0f; // Rich pocket vault — tense Riven mining without instant alarm!
		if (lostAgePreset == LostAgePreset.EVERBLOOM_SANCTUARY) return 100.0f;
		if (lostAgePreset == LostAgePreset.ASTRAL_FORGE) return 86.0f;
		if (lostAgePreset == LostAgePreset.GILDED_REACH || lostAgePreset == LostAgePreset.SUNKEN_TREASURY) return 90.0f;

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
	 * Deterministically decides whether this Age's environment presents a rare Major Discovery
	 * (Forsaken Citadel, Sunken Ziggurat, Sea Bastion, Astral Keep, or Abandoned Scribe's Vault).
	 * Returns null on pure Uninhabited worlds or when the roll doesn't trigger.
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
		if (civilizationEra == CivilizationEra.POST_CIVILIZATION) chance += 0.18f;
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

		// Pick an expedition site 170..235 blocks from Dais, angled away from existing settlements
		List<TribeInfo> existingTribes = resolveTribes();
		double bestAngle = r.nextDouble() * Math.PI * 2.0;
		for (int attempt = 0; attempt < 8; attempt++) {
			double cand = r.nextDouble() * Math.PI * 2.0;
			int dist = (worldScope == WorldScope.SINGLE_ISLAND) ? (135 + r.nextInt(35)) : (175 + r.nextInt(55));
			int cx = (int) Math.round(Math.cos(cand) * dist);
			int cz = (int) Math.round(Math.sin(cand) * dist);
			boolean clear = true;
			for (TribeInfo t : existingTribes) {
				if (Math.hypot(cx - t.centerX(), cz - t.centerZ()) < 85.0) {
					clear = false;
					break;
				}
			}
			if (clear) {
				bestAngle = cand;
				break;
			}
		}

		int dist = (worldScope == WorldScope.SINGLE_ISLAND) ? (135 + r.nextInt(35)) : (175 + r.nextInt(55));
		int dx = (int) Math.round(Math.cos(bestAngle) * dist);
		int dz = (int) Math.round(Math.sin(bestAngle) * dist);

		LostAgePreset reward = switch (type) {
			case SCRIBES_VAULT -> r.nextFloat() < 0.55f ? LostAgePreset.EVERBLOOM_SANCTUARY : LostAgePreset.DIAMOND_HOLLOWS;
			case SEA_BASTION -> r.nextFloat() < 0.65f ? LostAgePreset.SUNKEN_TREASURY : LostAgePreset.randomLost(r);
			case SUNKEN_ZIGGURAT -> r.nextFloat() < 0.65f ? LostAgePreset.GILDED_REACH : LostAgePreset.DIAMOND_HOLLOWS;
			case ASTRAL_KEEP -> r.nextFloat() < 0.65f ? LostAgePreset.ASTRAL_FORGE : LostAgePreset.DIAMOND_HOLLOWS;
			case FORSAKEN_CITADEL -> {
				int pick = r.nextInt(4);
				yield switch (pick) {
					case 0 -> LostAgePreset.DIAMOND_HOLLOWS;
					case 1 -> LostAgePreset.GILDED_REACH;
					case 2 -> LostAgePreset.ASTRAL_FORGE;
					default -> LostAgePreset.EVERBLOOM_SANCTUARY;
				};
			}
			case NONE -> LostAgePreset.DIAMOND_HOLLOWS;
		};

		return new DiscoverySite(type, dx, dz, reward);
	}

	/**
	 * Constructs one of the 5 hand-authored Pre-Defined "Pocket Vault" Lost Ages discovered inside ancient vaults!
	 * Always UNINHABITED and compact SINGLE_ISLAND scale — literal ore/treasure deposits by design!
	 */
	public static AgeConfig createLostAge(LostAgePreset preset, long seed) {
		return switch (preset) {
			case DIAMOND_HOLLOWS -> new AgeConfig(
				preset.title, seed,
				WorldStyle.OVERWORLD, WorldScope.SINGLE_ISLAND, TerrainRelief.HOLLOW_CAVERNS,
				PrimaryBiome.LUMINOUS_GLADE, SubterraneanType.CRYSTAL_HOLLOWS,
				DayLength.ETERNAL_NIGHT, 1, 3,
				WeatherType.STARFALL, WeatherType.THICK_FOG, WeatherType.CLEAR,
				IndigenousType.NONE, DevelopmentTier.TRIBAL, VillageStyle.UNDERGROUND_CAVERN,
				HostilityLevel.WILD,
				65, 45, 50, 25, 100,
				"relto:lost_vault", 18000L, 0, 40, 0,
				LostAgePreset.DIAMOND_HOLLOWS, CivilizationEra.UNINHABITED, ResourceFocus.DIAMOND_RICH
			);
			case GILDED_REACH -> new AgeConfig(
				preset.title, seed,
				WorldStyle.OVERWORLD, WorldScope.SINGLE_ISLAND, TerrainRelief.CANYONS_MESAS,
				PrimaryBiome.AMBER_CANOPY, SubterraneanType.STANDARD_CAVES,
				DayLength.ETERNAL_DAY, 3, 2,
				WeatherType.CLEAR, WeatherType.DUST_ASH, WeatherType.CLEAR,
				IndigenousType.NONE, DevelopmentTier.TRIBAL, VillageStyle.MEDIEVAL_STONE,
				HostilityLevel.WILD,
				62, 35, 30, 20, 100,
				"relto:lost_vault", 6000L, 0, 80, 0,
				LostAgePreset.GILDED_REACH, CivilizationEra.UNINHABITED, ResourceFocus.GOLD_EMERALD
			);
			case ASTRAL_FORGE -> new AgeConfig(
				preset.title, seed,
				WorldStyle.END, WorldScope.SINGLE_ISLAND, TerrainRelief.FLOATING_ISLES,
				PrimaryBiome.VOLCANIC_ASH, SubterraneanType.MAGMA_DEPTHS,
				DayLength.ETERNAL_DUSK, 2, 4,
				WeatherType.STARFALL, WeatherType.DUST_ASH, WeatherType.CLEAR,
				IndigenousType.NONE, DevelopmentTier.TRIBAL, VillageStyle.MEDIEVAL_STONE,
				HostilityLevel.PERILOUS,
				55, 60, 72, 40, 100,
				"relto:lost_vault", 12650L, 0, 100, 0,
				LostAgePreset.ASTRAL_FORGE, CivilizationEra.UNINHABITED, ResourceFocus.ANCIENT_DEBRIS
			);
			case SUNKEN_TREASURY -> new AgeConfig(
				preset.title, seed,
				WorldStyle.OVERWORLD, WorldScope.SINGLE_ISLAND, TerrainRelief.ROLLING_VALLEYS,
				PrimaryBiome.LUMINOUS_GLADE, SubterraneanType.CRYSTAL_HOLLOWS,
				DayLength.LONG, 2, 3,
				WeatherType.CLEAR, WeatherType.RAIN, WeatherType.THICK_FOG,
				IndigenousType.NONE, DevelopmentTier.TRIBAL, VillageStyle.CLASSIC_VILLAGE,
				HostilityLevel.WILD,
				22, 35, 35, 20, 100,
				"relto:lost_vault", 4000L, 0, 64, 0,
				LostAgePreset.SUNKEN_TREASURY, CivilizationEra.UNINHABITED, ResourceFocus.CRYSTAL_LAPIS
			);
			case EVERBLOOM_SANCTUARY, NONE -> new AgeConfig(
				LostAgePreset.EVERBLOOM_SANCTUARY.title, seed,
				WorldStyle.OVERWORLD, WorldScope.SINGLE_ISLAND, TerrainRelief.ROLLING_VALLEYS,
				PrimaryBiome.LUSH_FOREST, SubterraneanType.LUSH_OASIS,
				DayLength.ETERNAL_DUSK, 2, 2,
				WeatherType.CLEAR, WeatherType.STARFALL, WeatherType.CLEAR,
				IndigenousType.NONE, DevelopmentTier.TRIBAL, VillageStyle.CLASSIC_VILLAGE,
				HostilityLevel.SANCTUARY,
				58, 30, 22, 15, 85,
				"relto:lost_vault", 12650L, 0, 72, 0,
				LostAgePreset.EVERBLOOM_SANCTUARY, CivilizationEra.UNINHABITED, ResourceFocus.TIMBER_HARVEST
			);
		};
	}

	public TribeRelation resolvedTribeRelation() {
		if (!hasCivilizationStructures()) return TribeRelation.COOPERATIVE;
		Random r = new Random(seed ^ 0x51A7BEEFL);
		float warChance = 0.42f + resourceFocus.unrestBonus;
		if (developmentTier == DevelopmentTier.TRIBAL) warChance += 0.25f;
		if (indigenousType == IndigenousType.PIGLINS_HOGLINS) warChance += 0.22f;
		return r.nextFloat() < Math.min(0.95f, Math.max(0.10f, warChance)) ? TribeRelation.WARRING : TribeRelation.COOPERATIVE;
	}

	/**
	 * Deterministically plans 1–2 distinct settlements (Living OR Post-Civilization Ruined) around the arrival Dais.
	 */
	public List<TribeInfo> resolveTribes() {
		List<TribeInfo> result = new ArrayList<>();
		if (!hasCivilizationStructures()) return result;

		Random r = new Random(seed ^ 0x7A1B3C4DL);
		VillageStyle vStyle = resolvedVillageStyle();
		boolean underground = (vStyle == VillageStyle.UNDERGROUND_CAVERN);
		boolean treetop = (vStyle == VillageStyle.TREE_FORT);

		int tribeCount = (worldScope == WorldScope.SINGLE_ISLAND) ? 1 : 2;
		TribeEmblem[] emblems = TribeEmblem.values();
		int e1 = r.nextInt(emblems.length);
		int e2 = (e1 + 1 + r.nextInt(emblems.length - 1)) % emblems.length;

		String[] tribePrefixes = {"D'ni", "Moiety", "Kora", "Vela", "Selen", "Tala", "Riven", "Ochre", "Aether", "Benth"};
		String[] tribeSuffixes = {"Clan", "Order", "Keepers", "Folk", "Seekers", "Guild"};

		for (int i = 0; i < tribeCount; i++) {
			TribeEmblem emblem = emblems[i == 0 ? e1 : e2];
			float hostileOdds = (indigenousType == IndigenousType.PIGLINS_HOGLINS ? 0.68f : 0.25f) + resourceFocus.unrestBonus;
			TribeDisposition disp = (r.nextFloat() < Math.max(0.08f, Math.min(0.92f, hostileOdds)))
				? TribeDisposition.TERRITORIAL_HOSTILE : TribeDisposition.WARY_AFRAID;
			double angle = r.nextDouble() * Math.PI * 2.0;
			if (i == 1 && !result.isEmpty()) {
				angle = Math.atan2(result.get(0).centerZ(), result.get(0).centerX()) + Math.PI * (0.85 + r.nextDouble() * 0.3);
			}
			int dist = (i == 0) ? (underground ? 38 : 74) : 148;
			int cx = (int) Math.round(Math.cos(angle) * dist);
			int cz = (int) Math.round(Math.sin(angle) * dist);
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
