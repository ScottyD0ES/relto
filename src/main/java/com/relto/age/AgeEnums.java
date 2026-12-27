package com.relto.age;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public final class AgeEnums {
	private AgeEnums() {}

	public enum WorldStyle {
		OVERWORLD("Overworld"),
		NETHER("Nether"),
		END("End");

		public final String displayName;
		WorldStyle(String displayName) { this.displayName = displayName; }
		public static WorldStyle byOrdinal(int idx) {
			WorldStyle[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum WorldScope {
		SINGLE_ISLAND("Myst Island"),
		SINGLE_BIOME_PLANET("Single-Biome Planet"),
		MULTI_BIOME_PLANET("Endless Multi-Biome"),
		MULTI_BIOME_CONTINENT("Continent + Far Isles");

		public final String displayName;
		WorldScope(String displayName) { this.displayName = displayName; }
		public static WorldScope byOrdinal(int idx) {
			WorldScope[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum TerrainRelief {
		ROLLING_VALLEYS("Rolling & Valleys"),
		MOUNTAIN_SPIRES("Mountain Spires"),
		FLOATING_ISLES("Floating Isles"),
		CANYONS_MESAS("Canyons & Mesas"),
		HOLLOW_CAVERNS("Hollow Caverns"),
		FLAT_EXPANSE("Flat Expanse");

		public final String displayName;
		TerrainRelief(String displayName) { this.displayName = displayName; }
		public static TerrainRelief byOrdinal(int idx) {
			TerrainRelief[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum ClimateFamily {
		TEMPERATE,
		ARID_HOT,
		FROZEN,
		VOLCANIC,
		EXOTIC_MIST
	}

	public enum PrimaryBiome {
		LUSH_FOREST("Lush Forest", ClimateFamily.TEMPERATE, false),
		HIGHLAND_PEAKS("Highland Peaks", ClimateFamily.TEMPERATE, false),
		AMBER_CANOPY("Amber Vine-Canopy", ClimateFamily.EXOTIC_MIST, false),
		CRIMSON_SAVANNA("Crimson Savanna", ClimateFamily.ARID_HOT, false),
		LUMINOUS_GLADE("Luminous Orb-Glade", ClimateFamily.EXOTIC_MIST, false),
		VIOLET_CANOPY("Violet Mega-Canopy", ClimateFamily.EXOTIC_MIST, false),
		RED_WASTELAND("Red Wasteland (Mars)", ClimateFamily.ARID_HOT, true),
		GLACIAL_TUNDRA("Glacial Tundra", ClimateFamily.FROZEN, true),
		VOLCANIC_ASH("Volcanic Ash", ClimateFamily.VOLCANIC, true),
		OPEN_MEADOW("Open Meadow (Grass, No Trees)", ClimateFamily.TEMPERATE, false),
		GOLDEN_DESERT("Golden Desert (Sand)", ClimateFamily.ARID_HOT, true),
		STONY_BARRENS("Stony Barrens (Rock)", ClimateFamily.TEMPERATE, true),
		CRIMSON_SPIRES("Crimson Spire Highlands", ClimateFamily.TEMPERATE, false),
		SPIRAL_FEN("Bioluminescent Spiral-Fen", ClimateFamily.EXOTIC_MIST, false),
		ROSE_CHASM("Rose-Mist Coral Chasm", ClimateFamily.EXOTIC_MIST, false),
		KADISH_TITANWOOD("Kadish Titanwood", ClimateFamily.EXOTIC_MIST, false),
		TELEDAHN_LAGOON("Teledahn Fungal Lagoon", ClimateFamily.EXOTIC_MIST, false);

		public final String displayName;
		public final ClimateFamily climate;
		public final boolean harshSurface;

		PrimaryBiome(String displayName, ClimateFamily climate, boolean harshSurface) {
			this.displayName = displayName;
			this.climate = climate;
			this.harshSurface = harshSurface;
		}

		public static PrimaryBiome byOrdinal(int idx) {
			PrimaryBiome[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum SubterraneanType {
		AUTO("Auto"),
		STANDARD_CAVES("Standard Caves"),
		LUSH_OASIS("Lush Oasis Caverns"),
		CRYSTAL_HOLLOWS("Crystal Hollows"),
		MAGMA_DEPTHS("Magma Depths");

		public final String displayName;
		SubterraneanType(String displayName) { this.displayName = displayName; }
		public static SubterraneanType byOrdinal(int idx) {
			SubterraneanType[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum DayLength {
		NORMAL("Normal", 1.0f, false, 6000),
		RAPID("Rapid", 3.0f, false, 6000),
		LONG("Long", 0.35f, false, 6000),
		ETERNAL_DAY("Eternal Day", 0.0f, true, 6000),
		ETERNAL_DUSK("Eternal Dusk", 0.0f, true, 12650),
		ETERNAL_NIGHT("Eternal Night", 0.0f, true, 18000);

		public final String displayName;
		public final float timeRate;
		public final boolean fixed;
		public final int fixedTime;

		DayLength(String displayName, float timeRate, boolean fixed, int fixedTime) {
			this.displayName = displayName;
			this.timeRate = timeRate;
			this.fixed = fixed;
			this.fixedTime = fixedTime;
		}

		public static DayLength byOrdinal(int idx) {
			DayLength[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum WeatherType {
		CLEAR("Clear"),
		RAIN("Rain"),
		THUNDERSTORM("Thunderstorm"),
		THICK_FOG("Thick Fog"),
		DUST_ASH("Dust / Ash Storm"),
		SNOWFALL("Snowfall"),
		STARFALL("Starfall");

		public final String displayName;
		WeatherType(String displayName) { this.displayName = displayName; }
		public static WeatherType byOrdinal(int idx) {
			WeatherType[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum IndigenousType {
		VILLAGERS("Villagers"),
		PIGLINS_HOGLINS("Piglins & Hoglins"),
		NONE("Uninhabited");

		public final String displayName;
		IndigenousType(String displayName) { this.displayName = displayName; }
		public static IndigenousType byOrdinal(int idx) {
			IndigenousType[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum DevelopmentTier {
		TRIBAL("Tribal Encampment"),
		TOWN("Settled Town"),
		INDUSTRIAL_CITY("Industrial City");

		public final String displayName;
		DevelopmentTier(String displayName) { this.displayName = displayName; }
		public static DevelopmentTier byOrdinal(int idx) {
			DevelopmentTier[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum VillageStyle {
		AUTO("Auto (Smart Pair)"),
		PRIMITIVE_SHANTY("Primitive Shanty"),
		CLASSIC_VILLAGE("Classic Node Town"),
		MEDIEVAL_STONE("Medieval Stone"),
		MOUNTAIN_CUT("Mountain-Cut Cliffs"),
		TREE_FORT("Tree-Fort Canopy"),
		UNDERGROUND_CAVERN("Underground Cavern"),
		DNI_MONOLITHIC("D'ni Monolithic"),
		WALLED_COMPOUND("Walled Compound"),
		SEA_CITADEL("Sea-Track Citadel"),
		CANYON_SANCTUARY("Canyon River Sanctuary"),
		CHANNELWOOD_BOG("Flooded Canopy Village");

		public final String displayName;
		VillageStyle(String displayName) { this.displayName = displayName; }
		public static VillageStyle byOrdinal(int idx) {
			VillageStyle[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum FloraTheme {
		AUTO("Auto (Native)"),
		NONE("Barren / None"),
		CLASSIC_FOREST("Classic Forest"),
		BIOLUMINESCENT_ARCADIA("Bioluminescent Arcadia"),
		KADISH_TITANWOOD("Kadish Titanwood"),
		GIANT_TOADSTOOLS("Giant Toadstools"),
		SWOOPING_SAVANNA("Swooping Savanna"),
		CRIMSON_SPIRES("Crimson Spire Trees"),
		SPIRAL_FERNS("Spiral Fiddlehead Ferns"),
		WILDFLOWER_MEADOW("Wildflower Meadow");

		public final String displayName;
		FloraTheme(String displayName) { this.displayName = displayName; }
		public static FloraTheme byOrdinal(int idx) {
			FloraTheme[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum GeologyFeature {
		AUTO("Auto (Native)"),
		ROLLING("Natural Rolling"),
		STONE_ARCHES("Sweeping Stone Arches"),
		HOODOO_SPIRES("Layered Hoodoo Spires"),
		CORAL_TENDRILS("Colossal Coral Tendrils"),
		CRYSTAL_OUTCROPS("Crystal Geode Spires"),
		ALPINE_BRIDGES("Natural Valley Bridges"),
		CANYON_MESAS("Stepped Canyon Mesas");

		public final String displayName;
		GeologyFeature(String displayName) { this.displayName = displayName; }
		public static GeologyFeature byOrdinal(int idx) {
			GeologyFeature[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum RuinCause {
		AUTO("Auto (World-Driven)"),
		NONE("Intact / Active"),
		OVER_MINING_COLLAPSE("Over-Mining Collapse (Riven)"),
		FACTION_WAR("Faction Civil War"),
		CLIMATE_CATACLYSM("Climate Cataclysm"),
		MYSTERIOUS_VANISHING("Mysterious Vanishing (Myst)");

		public final String displayName;
		RuinCause(String displayName) { this.displayName = displayName; }
		public static RuinCause byOrdinal(int idx) {
			RuinCause[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum HostilityLevel {
		SANCTUARY("Sanctuary (Peaceful)"),
		NOCTURNAL("Nocturnal"),
		WILD("Wild (Standard)"),
		PERILOUS("Perilous (Harsh)");

		public final String displayName;
		HostilityLevel(String displayName) { this.displayName = displayName; }
		public static HostilityLevel byOrdinal(int idx) {
			HostilityLevel[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum Season {
		SPRING("Spring"),
		SUMMER("Summer"),
		AUTUMN("Autumn"),
		WINTER("Winter");

		public final String displayName;
		Season(String displayName) { this.displayName = displayName; }
		public static Season byOrdinal(int idx) {
			Season[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum CollapseStage {
		STABLE("Stable"),
		STRAINED("Strained"),
		FRACTURING("Fracturing"),
		CRITICAL("Critical Collapse"),
		COLLAPSED("Collapsed");

		public final String displayName;
		CollapseStage(String displayName) { this.displayName = displayName; }

		public static CollapseStage fromStability(float stability) {
			if (stability <= 0.0f) return COLLAPSED;
			if (stability < 25.0f) return CRITICAL;
			if (stability < 50.0f) return FRACTURING;
			if (stability < 75.0f) return STRAINED;
			return STABLE;
		}
	}

	public enum DaisStyle {
		CANTILEVERED,
		ZIGGURAT,
		COLONNADE,
		CAVERN_SHRINE
	}

	public enum TribeRelation {
		COOPERATIVE("Cooperative"),
		WARRING("Warring Factions");

		public final String displayName;
		TribeRelation(String displayName) { this.displayName = displayName; }
		public static TribeRelation byOrdinal(int idx) {
			TribeRelation[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum TribeDisposition {
		WARY_AFRAID("Wary"),
		TERRITORIAL_HOSTILE("Territorial");

		public final String displayName;
		TribeDisposition(String displayName) { this.displayName = displayName; }
		public static TribeDisposition byOrdinal(int idx) {
			TribeDisposition[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum TribeEmblem {
		CRIMSON("Crimson", 0xB8292F, DyeColor.RED, false),
		COBALT("Cobalt", 0x2654C8, DyeColor.BLUE, false),
		AMBER("Amber", 0xD98B26, DyeColor.ORANGE, false),
		EMERALD("Emerald", 0x279A52, DyeColor.GREEN, false),
		VIOLET("Violet", 0x8636C4, DyeColor.PURPLE, false),
		GOLD("Gilded", 0xE6C33B, DyeColor.YELLOW, true),
		IRON("Ironbound", 0xC4CCD4, DyeColor.LIGHT_GRAY, true);

		public final String displayName;
		public final int rgb;
		public final DyeColor dyeColor;
		public final boolean metalMaterial;

		TribeEmblem(String displayName, int rgb, DyeColor dyeColor, boolean metalMaterial) {
			this.displayName = displayName;
			this.rgb = rgb;
			this.dyeColor = dyeColor;
			this.metalMaterial = metalMaterial;
		}

		public Item bannerItem() {
			return Items.BANNER.pick(dyeColor);
		}

		public static TribeEmblem byOrdinal(int idx) {
			TribeEmblem[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum LostAgePreset {
		NONE("Standard Age", "", ""),
		DIAMOND_HOLLOWS("The Glittering Hollows", "Bioluminescent crystal caverns densely packed with diamonds, emeralds, gold & debris", "descriptive_book_lost_diamond"),
		GILDED_REACH("The Glittering Hollows (Gilded)", "Bioluminescent crystal caverns overflowing with gold, diamonds & emeralds", "descriptive_book_lost_gold"),
		ASTRAL_FORGE("The Glittering Hollows (Astral)", "Bioluminescent crystal caverns veined with ancient debris, diamonds & gold", "descriptive_book_lost_astral"),
		SUNKEN_TREASURY("The Glittering Hollows (Prism)", "Bioluminescent crystal caverns glowing with emeralds, lapis & diamonds", "descriptive_book_lost_sunken"),
		EVERBLOOM_SANCTUARY("The Everbloom Sanctuary", "A tranquil, eternal golden-hour paradise of scholars", "descriptive_book_lost_everbloom");

		public final String title;
		public final String subtitle;
		public final String coverModel;

		LostAgePreset(String title, String subtitle, String coverModel) {
			this.title = title;
			this.subtitle = subtitle;
			this.coverModel = coverModel;
		}

		public boolean isOreCavern() {
			return this == DIAMOND_HOLLOWS || this == GILDED_REACH || this == ASTRAL_FORGE || this == SUNKEN_TREASURY;
		}

		public static LostAgePreset byOrdinal(int idx) {
			LostAgePreset[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}

		public static LostAgePreset randomLost(java.util.Random r) {
			return r.nextFloat() < 0.68f ? DIAMOND_HOLLOWS : EVERBLOOM_SANCTUARY;
		}
	}

	public enum MajorDiscoveryType {
		NONE("None"),
		FORSAKEN_CITADEL("Forsaken Citadel"),
		SUNKEN_ZIGGURAT("Sunken Ziggurat"),
		SEA_BASTION("Sea Bastion"),
		ASTRAL_KEEP("Astral Keep"),
		SCRIBES_VAULT("Abandoned Scribe's Vault");

		public final String displayName;
		MajorDiscoveryType(String displayName) { this.displayName = displayName; }

		public static MajorDiscoveryType byOrdinal(int idx) {
			MajorDiscoveryType[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	/**
	 * Uru-inspired Relto Pages found in ruins, castles, and tribe shrines that permanently upgrade your Relto sanctuary!
	 */
	public enum ReltoPageType {
		PAGE_OF_WATERS("Relto Page: Cascading Waters", "Adds a cliffside spring & waterfall spilling into the clouds"),
		PAGE_OF_AURORAS("Relto Page: Celestial Auroras", "Paints Relto's night sky with shimmering northern auroras"),
		PAGE_OF_GARDEN_ISLE("Relto Page: The Garden Isle", "Spawns a cherry-blossom sister isle linked by a lantern bridge"),
		PAGE_OF_ETERNAL_SUN("Relto Page: Golden Daylight", "Bathes Relto in warm, eternal golden afternoon sunlight");

		public final String title;
		public final String description;

		ReltoPageType(String title, String description) {
			this.title = title;
			this.description = description;
		}

		public int bit() { return 1 << ordinal(); }

		public static ReltoPageType byOrdinal(int idx) {
			ReltoPageType[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}

		public static ReltoPageType randomPage(java.util.Random r) {
			ReltoPageType[] v = values();
			return v[r.nextInt(v.length)];
		}
	}

	/**
	 * World history / state of civilization across the Age.
	 */
	public enum CivilizationEra {
		LIVING_SOCIETY("Living Society"),
		POST_CIVILIZATION("Post-Civ (Ruined)"),
		FRONTIER("Frontier (+Old Ruins)"),
		UNINHABITED("Uninhabited (Wild)");

		public final String displayName;
		CivilizationEra(String displayName) { this.displayName = displayName; }

		public static CivilizationEra byOrdinal(int idx) {
			CivilizationEra[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	/**
	 * Optional specialized resource richness — rare forced deposits boost real Minecraft veins
	 * AND drive Riven-style ecological instability & societal unrest!
	 */
	public enum ResourceFocus {
		AUTO("Auto (Natural)", 0.0f, 0.0f),
		TIMBER_HARVEST("Timber & Harvest", -8.0f, -0.15f),
		IRON_COAL("Iron & Coal", 10.0f, 0.08f),
		CRYSTAL_LAPIS("Crystal & Lapis", 15.0f, 0.14f),
		GOLD_EMERALD("Gold & Emerald", 25.0f, 0.30f),
		DIAMOND_RICH("Diamond-Rich", 36.0f, 0.48f),
		ANCIENT_DEBRIS("Ancient Debris", 42.0f, 0.55f);

		public final String displayName;
		public final float stabilityPenalty;
		public final float unrestBonus;

		ResourceFocus(String displayName, float stabilityPenalty, float unrestBonus) {
			this.displayName = displayName;
			this.stabilityPenalty = stabilityPenalty;
			this.unrestBonus = unrestBonus;
		}

		public static ResourceFocus byOrdinal(int idx) {
			ResourceFocus[] v = values();
			return v[Math.floorMod(idx, v.length)];
		}
	}

	public enum IndustryType {
		MINEHEAD,
		LUMBER_MILL,
		CRYSTAL_QUARRY,
		HARBOR_FISHERY,
		WINDMILL_GRANARY
	}
}
