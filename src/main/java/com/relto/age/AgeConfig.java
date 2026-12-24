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
	int writingZ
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
		return t;
	}

	public static AgeConfig fromTag(CompoundTag t) {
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
			IndigenousType.byOrdinal(t.getIntOr("indigenous", 0)),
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
			t.getIntOr("wz", 0)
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
			buf.readInt()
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

	public VillageStyle resolvedVillageStyle() {
		if (villageStyle != VillageStyle.AUTO) return villageStyle;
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
		if (primaryBiome == PrimaryBiome.LUMINOUS_GLADE || primaryBiome == PrimaryBiome.VIOLET_CANOPY || terrainRelief == TerrainRelief.FLOATING_ISLES) {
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
		float driftAvg = (landscapeDrift + cosmosDrift + climateDrift) / 3.0f;
		float stab = 100.0f - (driftAvg * 0.24f + resourceAbundance * 0.34f);
		if (worldStyle == WorldStyle.NETHER) stab -= 5.0f;
		if (worldStyle == WorldStyle.END) stab -= 6.0f;
		if (developmentTier == DevelopmentTier.INDUSTRIAL_CITY && indigenousType != IndigenousType.NONE) stab -= 6.0f;
		return Math.max(30.0f, Math.min(100.0f, stab));
	}

	public TribeRelation resolvedTribeRelation() {
		if (indigenousType == IndigenousType.NONE) return TribeRelation.COOPERATIVE;
		Random r = new Random(seed ^ 0x51A7BEEFL);
		if (developmentTier == DevelopmentTier.TRIBAL && r.nextFloat() < 0.70f) return TribeRelation.WARRING;
		if (indigenousType == IndigenousType.PIGLINS_HOGLINS && r.nextFloat() < 0.65f) return TribeRelation.WARRING;
		return r.nextFloat() < 0.45f ? TribeRelation.WARRING : TribeRelation.COOPERATIVE;
	}

	/**
	 * Deterministically plans 1–2 distinct settlements/tribes around the arrival Dais.
	 */
	public List<TribeInfo> resolveTribes() {
		List<TribeInfo> result = new ArrayList<>();
		if (indigenousType == IndigenousType.NONE) return result;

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
			TribeDisposition disp;
			if (indigenousType == IndigenousType.PIGLINS_HOGLINS) {
				disp = (r.nextFloat() < 0.72f) ? TribeDisposition.TERRITORIAL_HOSTILE : TribeDisposition.WARY_AFRAID;
			} else {
				disp = (r.nextFloat() < 0.30f) ? TribeDisposition.TERRITORIAL_HOSTILE : TribeDisposition.WARY_AFRAID;
			}
			// Place primary settlement ~72 blocks from (0, 0) Dais, secondary ~145 blocks opposite
			double angle = (i == 0) ? (r.nextDouble() * Math.PI * 2.0) : (r.nextDouble() * Math.PI * 2.0);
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
		String[] p1 = {"Vel", "Kor", "Sel", "Tal", "Riv", "Aet", "Ben", "Och", "Dar", "Lyr", "Mir", "Zel"};
		String[] p2 = {"ora", "en", "is", "ar", "eth", "um", "ia", "an", "os", "in", "ul", "ae"};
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
