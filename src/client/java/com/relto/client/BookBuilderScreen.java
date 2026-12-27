package com.relto.client;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.registry.ReltoNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Random;

/**
 * Steam Deck-friendly two-page Parchment Book World Builder UI!
 * Zero typing required: big cyclic buttons + 5 sliders + live animated Linking Panel + Stability gauge.
 */
public final class BookBuilderScreen extends Screen {
	private final ReltoNetworking.OpenBookBuilderPayload ctx;

	// Left Page Tab: 0 = World & Terrain, 1 = Sky, Weather & Tribes
	private int leftTab = 0;

	// World choices (pre-seeded gently by writing context!)
	private WorldStyle worldStyle;
	private WorldScope worldScope = WorldScope.MULTI_BIOME_PLANET;
	private TerrainRelief terrainRelief = TerrainRelief.ROLLING_VALLEYS;
	private PrimaryBiome primaryBiome;
	private SubterraneanType subterranean = SubterraneanType.AUTO;
	private DayLength dayLength;
	private int sunsChoice = 0;  // 0=Auto, 1..4 => 0..3
	private int moonsChoice = 0;
	private WeatherType w1 = WeatherType.CLEAR;
	private WeatherType w2 = WeatherType.RAIN;
	private WeatherType w3 = WeatherType.THICK_FOG;
	private IndigenousType indigenous = IndigenousType.VILLAGERS;
	private DevelopmentTier devTier = DevelopmentTier.TOWN;
	private VillageStyle villageStyle = VillageStyle.AUTO;
	private HostilityLevel hostility = HostilityLevel.NOCTURNAL;
	private CivilizationEra civilizationEra = CivilizationEra.FRONTIER;
	private ResourceFocus resourceFocus = ResourceFocus.AUTO;

	// 5 Right-Page Sliders (0..100)
	private int landWater = 55;
	private int landscapeDrift = 25;
	private int cosmosDrift = 30;
	private int climateDrift = 20;
	private int resources = 45;
	private long seedSalt = System.currentTimeMillis();

	public BookBuilderScreen(ReltoNetworking.OpenBookBuilderPayload ctx) {
		super(Component.literal("Descriptive Book — Write an Age"));
		this.ctx = ctx;

		// Pre-seed sensible defaults organically from where & when you're writing!
		if (ctx.writingRealm().contains("nether")) {
			worldStyle = WorldStyle.NETHER;
			primaryBiome = PrimaryBiome.VOLCANIC_ASH;
			w1 = WeatherType.DUST_ASH;
		} else if (ctx.writingRealm().contains("the_end")) {
			worldStyle = WorldStyle.END;
			terrainRelief = TerrainRelief.FLOATING_ISLES;
			primaryBiome = PrimaryBiome.LUMINOUS_GLADE;
			w1 = WeatherType.STARFALL;
		} else {
			worldStyle = WorldStyle.OVERWORLD;
			primaryBiome = ctx.writingY() > 110 ? PrimaryBiome.HIGHLAND_PEAKS : PrimaryBiome.LUSH_FOREST;
		}
		long t = Math.floorMod(ctx.writingTimeOfDay(), 24000L);
		if (t >= 11800 && t <= 13500) dayLength = DayLength.ETERNAL_DUSK;
		else if (t >= 14500 && t <= 22000) dayLength = DayLength.LONG;
		else dayLength = DayLength.NORMAL;
	}

	private AgeConfig buildCurrentConfig() {
		long seed = AgeConfig.computeContextSeed(
			ctx.writingRealm(), ctx.writingTimeOfDay(), ctx.writingX(), ctx.writingY(), ctx.writingZ(), seedSalt
		);
		String autoName = AgeConfig.generateAutoName(seed, primaryBiome);
		return new AgeConfig(
			autoName, seed, worldStyle, worldScope, terrainRelief, primaryBiome, subterranean,
			dayLength, sunsChoice, moonsChoice, w1, w2, w3,
			indigenous, devTier, villageStyle, hostility,
			landWater, landscapeDrift, cosmosDrift, climateDrift, resources,
			ctx.writingRealm(), ctx.writingTimeOfDay(), ctx.writingX(), ctx.writingY(), ctx.writingZ(),
			LostAgePreset.NONE, civilizationEra, resourceFocus
		);
	}

	@Override
	protected void init() {
		clearWidgets();
		int bookW = Math.min(width - 16, 444);
		int bookH = Math.min(height - 16, 246);
		int left = (width - bookW) / 2;
		int top = (height - bookH) / 2;
		int halfW = bookW / 2;

		int lx = left + 12;
		int lw = halfW - 22;
		int rx = left + halfW + 10;
		int rw = halfW - 22;

		// Left Page Tab Switchers (big, clean Steam Deck touch/D-pad buttons!)
		addRenderableWidget(Button.builder(
			Component.literal(leftTab == 0 ? "§e▶ Land & World" : "Land & World"),
			b -> { leftTab = 0; init(); }
		).bounds(lx, top + 24, (lw / 2) - 2, 18).build());

		addRenderableWidget(Button.builder(
			Component.literal(leftTab == 1 ? "§e▶ Sky & Society" : "Sky & Society"),
			b -> { leftTab = 1; init(); }
		).bounds(lx + (lw / 2) + 2, top + 24, (lw / 2) - 2, 18).build());

		int rowY = top + 47;
		int rowStep = 23;

		if (leftTab == 0) {
			addRenderableWidget(Button.builder(Component.literal("Style: " + worldStyle.displayName), b -> {
				worldStyle = WorldStyle.byOrdinal(worldStyle.ordinal() + 1); init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Scope: " + worldScope.displayName), b -> {
				worldScope = WorldScope.byOrdinal(worldScope.ordinal() + 1); init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Relief: " + terrainRelief.displayName), b -> {
				terrainRelief = TerrainRelief.byOrdinal(terrainRelief.ordinal() + 1); init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Biome: " + primaryBiome.displayName), b -> {
				primaryBiome = PrimaryBiome.byOrdinal(primaryBiome.ordinal() + 1); init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Caverns: " + subterranean.displayName), b -> {
				subterranean = SubterraneanType.byOrdinal(subterranean.ordinal() + 1); init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Hostility: " + hostility.displayName), b -> {
				hostility = HostilityLevel.byOrdinal(hostility.ordinal() + 1); init();
			}).bounds(lx, rowY, lw, 20).build());
		} else {
			addRenderableWidget(Button.builder(Component.literal("Day Cycle: " + dayLength.displayName), b -> {
				dayLength = DayLength.byOrdinal(dayLength.ordinal() + 1); init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			AgeConfig snap = buildCurrentConfig();
			String sunStr = sunsChoice == 0 ? "Auto(" + snap.resolvedSuns() + ")" : String.valueOf(sunsChoice - 1);
			String moonStr = moonsChoice == 0 ? "Auto(" + snap.resolvedMoons() + ")" : String.valueOf(moonsChoice - 1);
			addRenderableWidget(Button.builder(Component.literal("Suns: " + sunStr), b -> {
				sunsChoice = (sunsChoice + 1) % 5; init();
			}).bounds(lx, rowY, (lw / 2) - 2, 20).build());
			addRenderableWidget(Button.builder(Component.literal("Moons: " + moonStr), b -> {
				moonsChoice = (moonsChoice + 1) % 5; init();
			}).bounds(lx + (lw / 2) + 2, rowY, (lw / 2) - 2, 20).build());
			rowY += rowStep;

			int wThird = (lw - 4) / 3;
			addRenderableWidget(Button.builder(Component.literal("1:" + shortWeather(w1)), b -> {
				w1 = WeatherType.byOrdinal(w1.ordinal() + 1); init();
			}).bounds(lx, rowY, wThird, 20).build());
			addRenderableWidget(Button.builder(Component.literal("2:" + shortWeather(w2)), b -> {
				w2 = WeatherType.byOrdinal(w2.ordinal() + 1); init();
			}).bounds(lx + wThird + 2, rowY, wThird, 20).build());
			addRenderableWidget(Button.builder(Component.literal("3:" + shortWeather(w3)), b -> {
				w3 = WeatherType.byOrdinal(w3.ordinal() + 1); init();
			}).bounds(lx + (wThird + 2) * 2, rowY, lw - (wThird + 2) * 2, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Era: " + shortEra(civilizationEra)), b -> {
				civilizationEra = CivilizationEra.byOrdinal(civilizationEra.ordinal() + 1); init();
			}).bounds(lx, rowY, (lw / 2) - 2, 20).build());
			addRenderableWidget(Button.builder(Component.literal("Folk: " + shortFolk(indigenous)), b -> {
				indigenous = IndigenousType.byOrdinal(indigenous.ordinal() + 1); init();
			}).bounds(lx + (lw / 2) + 2, rowY, (lw / 2) - 2, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Tier: " + shortTier(devTier)), b -> {
				devTier = DevelopmentTier.byOrdinal(devTier.ordinal() + 1); init();
			}).bounds(lx, rowY, (lw / 2) - 2, 20).build());
			addRenderableWidget(Button.builder(Component.literal("Arch: " + shortStyle(villageStyle)), b -> {
				villageStyle = VillageStyle.byOrdinal(villageStyle.ordinal() + 1); init();
			}).bounds(lx + (lw / 2) + 2, rowY, (lw / 2) - 2, 20).build());
			rowY += rowStep;

			String focusColor = (resourceFocus.stabilityPenalty >= 25.0f) ? "§c" : (resourceFocus == ResourceFocus.TIMBER_HARVEST ? "§a" : "§f");
			addRenderableWidget(Button.builder(Component.literal("Focus: " + focusColor + resourceFocus.displayName), b -> {
				resourceFocus = ResourceFocus.byOrdinal(resourceFocus.ordinal() + 1); init();
			}).bounds(lx, rowY, lw, 20).build());
		}

		// Right Page: 5 Sliders below the live Linking Panel (top + 96 .. top + 196)
		int sy = top + 96;
		int sStep = 20;
		String fluidWord = worldStyle == WorldStyle.NETHER ? "Lava" : (worldStyle == WorldStyle.END ? "Void" : "Water");
		addRenderableWidget(new PercentSlider(rx, sy, rw, 18, "Land vs " + fluidWord, landWater, v -> landWater = v));
		addRenderableWidget(new PercentSlider(rx, sy + sStep, rw, 18, "Landscape Drift", landscapeDrift, v -> landscapeDrift = v));
		addRenderableWidget(new PercentSlider(rx, sy + sStep * 2, rw, 18, "Sky & Cosmos Drift", cosmosDrift, v -> cosmosDrift = v));
		addRenderableWidget(new PercentSlider(rx, sy + sStep * 3, rw, 18, "Climate Drift", climateDrift, v -> climateDrift = v));
		addRenderableWidget(new PercentSlider(rx, sy + sStep * 4, rw, 18, "Resources", resources, v -> resources = v));

		// Bottom Action Row: Quick Preset + Surprise Me + Write Descriptive Book!
		int btnY = top + bookH - 28;
		addRenderableWidget(Button.builder(Component.literal("§bPreset: " + PRESET_NAMES[presetIdx]), b -> applyNextPreset())
			.bounds(lx, btnY, (lw / 2) + 12, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Random"), b -> randomize())
			.bounds(lx + (lw / 2) + 14, btnY, lw - ((lw / 2) + 14), 20).build());

		addRenderableWidget(Button.builder(Component.literal("§6Write Descriptive Book"), b -> {
			ClientPlayNetworking.send(new ReltoNetworking.CreateAgePayload(ctx.mainHand(), buildCurrentConfig()));
			onClose();
		}).bounds(rx, btnY, rw, 20).build());
	}

	private static String shortEra(CivilizationEra e) {
		return switch (e) {
			case LIVING_SOCIETY -> "Living";
			case POST_CIVILIZATION -> "Ruined";
			case FRONTIER -> "Frontier";
			case UNINHABITED -> "Wild";
		};
	}

	private static String shortFolk(IndigenousType t) {
		return switch (t) {
			case VILLAGERS -> "Villagers";
			case PIGLINS_HOGLINS -> "Piglins";
			case NONE -> "None";
		};
	}

	private static String shortTier(DevelopmentTier d) {
		return switch (d) {
			case TRIBAL -> "Tribal";
			case TOWN -> "Town";
			case INDUSTRIAL_CITY -> "City";
		};
	}

	private static String shortStyle(VillageStyle s) {
		return switch (s) {
			case AUTO -> "Auto";
			case PRIMITIVE_SHANTY -> "Shanty";
			case CLASSIC_VILLAGE -> "Classic";
			case MEDIEVAL_STONE -> "Medieval";
			case MOUNTAIN_CUT -> "Cliff";
			case TREE_FORT -> "Tree-Fort";
			case UNDERGROUND_CAVERN -> "Cavern";
			case DNI_MONOLITHIC -> "D'ni";
		};
	}

	private static final String[] PRESET_NAMES = {
		"Custom", "Kadish Titan", "Teledahn", "D'ni Monolith", "Ruined Mine", "Island Harbor",
		"Crimson Spires", "Spiral-Fen", "Rose Chasm", "Violet Forest", "Red Badlands", "Flat Meadow", "Sky Isles"
	};
	private int presetIdx = 0;

	private void applyNextPreset() {
		presetIdx = (presetIdx + 1) % PRESET_NAMES.length;
		seedSalt = new Random().nextLong();
		switch (presetIdx) {
			case 1 -> { // URU Kadish Titanwood (Gigantic Trees + D'ni Monoliths!)
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.ROLLING_VALLEYS; primaryBiome = PrimaryBiome.KADISH_TITANWOOD;
				subterranean = SubterraneanType.CRYSTAL_HOLLOWS; dayLength = DayLength.ETERNAL_DUSK;
				hostility = HostilityLevel.NOCTURNAL; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.FRONTIER; resourceFocus = ResourceFocus.CRYSTAL_LAPIS;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.DNI_MONOLITHIC;
				landWater = 78; landscapeDrift = 55; cosmosDrift = 60; climateDrift = 40; resources = 65;
				w1 = WeatherType.THICK_FOG; w2 = WeatherType.CLEAR; w3 = WeatherType.STARFALL;
			}
			case 2 -> { // URU Teledahn Fungal Lagoon (Colossal Speckled Toadstools + Cyan Catwalks!)
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.ROLLING_VALLEYS; primaryBiome = PrimaryBiome.TELEDAHN_LAGOON;
				subterranean = SubterraneanType.STANDARD_CAVES; dayLength = DayLength.ETERNAL_DUSK;
				hostility = HostilityLevel.WILD; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.POST_CIVILIZATION; resourceFocus = ResourceFocus.AUTO;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.DNI_MONOLITHIC;
				landWater = 32; landscapeDrift = 60; cosmosDrift = 50; climateDrift = 45; resources = 65;
				w1 = WeatherType.THICK_FOG; w2 = WeatherType.RAIN; w3 = WeatherType.CLEAR;
			}
			case 3 -> { // D'ni Monolithic Society (Brutalist Slit-Towers + Courtyards!)
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.MOUNTAIN_SPIRES; primaryBiome = PrimaryBiome.HIGHLAND_PEAKS;
				subterranean = SubterraneanType.CRYSTAL_HOLLOWS; dayLength = DayLength.LONG;
				hostility = HostilityLevel.NOCTURNAL; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.LIVING_SOCIETY; resourceFocus = ResourceFocus.CRYSTAL_LAPIS;
				devTier = DevelopmentTier.INDUSTRIAL_CITY; villageStyle = VillageStyle.DNI_MONOLITHIC;
				landWater = 68; landscapeDrift = 40; cosmosDrift = 45; climateDrift = 25; resources = 72;
				w1 = WeatherType.CLEAR; w2 = WeatherType.THICK_FOG; w3 = WeatherType.RAIN;
			}
			case 4 -> { // Post-Civ Ruined Diamond Colony (Riven Over-Mined Collapse Story!)
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.CANYONS_MESAS; primaryBiome = PrimaryBiome.STONY_BARRENS;
				subterranean = SubterraneanType.STANDARD_CAVES; dayLength = DayLength.ETERNAL_DUSK;
				hostility = HostilityLevel.WILD; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.POST_CIVILIZATION; resourceFocus = ResourceFocus.DIAMOND_RICH;
				devTier = DevelopmentTier.INDUSTRIAL_CITY; villageStyle = VillageStyle.MEDIEVAL_STONE;
				landWater = 76; landscapeDrift = 50; cosmosDrift = 55; climateDrift = 40; resources = 82;
				w1 = WeatherType.THICK_FOG; w2 = WeatherType.DUST_ASH; w3 = WeatherType.THUNDERSTORM;
			}
			case 5 -> { // Seafaring Island Harbor (Arched Bridges, Boathouses, Boats & Lighthouse!)
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.ROLLING_VALLEYS; primaryBiome = PrimaryBiome.LUSH_FOREST;
				subterranean = SubterraneanType.STANDARD_CAVES; dayLength = DayLength.NORMAL;
				hostility = HostilityLevel.NOCTURNAL; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.LIVING_SOCIETY; resourceFocus = ResourceFocus.AUTO;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.CLASSIC_VILLAGE;
				landWater = 26; landscapeDrift = 25; cosmosDrift = 20; climateDrift = 20; resources = 65;
				w1 = WeatherType.CLEAR; w2 = WeatherType.RAIN; w3 = WeatherType.THUNDERSTORM;
			}
			case 6 -> { // Crimson Spire Highlands
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.MOUNTAIN_SPIRES; primaryBiome = PrimaryBiome.CRIMSON_SPIRES;
				subterranean = SubterraneanType.STANDARD_CAVES; dayLength = DayLength.ETERNAL_DAY;
				hostility = HostilityLevel.WILD; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.FRONTIER; resourceFocus = ResourceFocus.IRON_COAL;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.MEDIEVAL_STONE;
				landWater = 76; landscapeDrift = 55; cosmosDrift = 30; climateDrift = 25; resources = 60;
				w1 = WeatherType.CLEAR; w2 = WeatherType.RAIN; w3 = WeatherType.THICK_FOG;
			}
			case 7 -> { // Bioluminescent Spiral-Fen
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.ROLLING_VALLEYS; primaryBiome = PrimaryBiome.SPIRAL_FEN;
				subterranean = SubterraneanType.CRYSTAL_HOLLOWS; dayLength = DayLength.ETERNAL_NIGHT;
				hostility = HostilityLevel.SANCTUARY; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.FRONTIER; resourceFocus = ResourceFocus.CRYSTAL_LAPIS;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.DNI_MONOLITHIC;
				landWater = 62; landscapeDrift = 70; cosmosDrift = 80; climateDrift = 65; resources = 65;
				w1 = WeatherType.THICK_FOG; w2 = WeatherType.STARFALL; w3 = WeatherType.RAIN;
			}
			case 8 -> { // Rose-Mist Coral Chasm
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.CANYONS_MESAS; primaryBiome = PrimaryBiome.ROSE_CHASM;
				subterranean = SubterraneanType.CRYSTAL_HOLLOWS; dayLength = DayLength.ETERNAL_DUSK;
				hostility = HostilityLevel.WILD; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.FRONTIER; resourceFocus = ResourceFocus.CRYSTAL_LAPIS;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.DNI_MONOLITHIC;
				landWater = 84; landscapeDrift = 75; cosmosDrift = 70; climateDrift = 60; resources = 55;
				w1 = WeatherType.THICK_FOG; w2 = WeatherType.CLEAR; w3 = WeatherType.STARFALL;
			}
			case 9 -> { // Violet Mega-Canopy Rainforest
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.ROLLING_VALLEYS; primaryBiome = PrimaryBiome.VIOLET_CANOPY;
				subterranean = SubterraneanType.LUSH_OASIS; dayLength = DayLength.LONG;
				hostility = HostilityLevel.NOCTURNAL; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.LIVING_SOCIETY; resourceFocus = ResourceFocus.TIMBER_HARVEST;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.TREE_FORT;
				landWater = 70; landscapeDrift = 60; cosmosDrift = 55; climateDrift = 55; resources = 65;
				w1 = WeatherType.THICK_FOG; w2 = WeatherType.RAIN; w3 = WeatherType.CLEAR;
			}
			case 10 -> { // Mars Red Plains & Underground Shelters
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.FLAT_EXPANSE; primaryBiome = PrimaryBiome.RED_WASTELAND;
				subterranean = SubterraneanType.LUSH_OASIS; dayLength = DayLength.LONG;
				hostility = HostilityLevel.WILD; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.FRONTIER; resourceFocus = ResourceFocus.IRON_COAL;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.UNDERGROUND_CAVERN;
				landWater = 100; landscapeDrift = 40; cosmosDrift = 38; climateDrift = 55; resources = 60;
				w1 = WeatherType.DUST_ASH; w2 = WeatherType.THUNDERSTORM; w3 = WeatherType.DUST_ASH;
			}
			case 11 -> { // Flat Meadow Builder
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.FLAT_EXPANSE; primaryBiome = PrimaryBiome.OPEN_MEADOW;
				subterranean = SubterraneanType.STANDARD_CAVES; dayLength = DayLength.ETERNAL_DAY;
				hostility = HostilityLevel.SANCTUARY; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.LIVING_SOCIETY; resourceFocus = ResourceFocus.TIMBER_HARVEST;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.CLASSIC_VILLAGE;
				landWater = 78; landscapeDrift = 15; cosmosDrift = 15; climateDrift = 10; resources = 60;
				w1 = WeatherType.CLEAR; w2 = WeatherType.RAIN; w3 = WeatherType.CLEAR;
			}
			case 12 -> { // Floating Sky-Isles
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.FLOATING_ISLES; primaryBiome = PrimaryBiome.LUMINOUS_GLADE;
				subterranean = SubterraneanType.CRYSTAL_HOLLOWS; dayLength = DayLength.ETERNAL_DUSK;
				hostility = HostilityLevel.WILD; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.FRONTIER; resourceFocus = ResourceFocus.CRYSTAL_LAPIS;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.DNI_MONOLITHIC;
				landWater = 58; landscapeDrift = 50; cosmosDrift = 70; climateDrift = 35; resources = 65;
				w1 = WeatherType.STARFALL; w2 = WeatherType.CLEAR; w3 = WeatherType.THICK_FOG;
			}
			default -> {}
		}
		init();
	}

	private void randomize() {
		presetIdx = 0;
		Random r = new Random();
		seedSalt = r.nextLong();
		worldStyle = WorldStyle.byOrdinal(r.nextInt(WorldStyle.values().length));
		worldScope = WorldScope.byOrdinal(r.nextInt(WorldScope.values().length));
		terrainRelief = TerrainRelief.byOrdinal(r.nextInt(TerrainRelief.values().length));
		primaryBiome = PrimaryBiome.byOrdinal(r.nextInt(PrimaryBiome.values().length));
		dayLength = DayLength.byOrdinal(r.nextInt(DayLength.values().length));
		w1 = WeatherType.byOrdinal(r.nextInt(WeatherType.values().length));
		w2 = WeatherType.byOrdinal(r.nextInt(WeatherType.values().length));
		indigenous = IndigenousType.byOrdinal(r.nextInt(IndigenousType.values().length));
		civilizationEra = CivilizationEra.byOrdinal(r.nextInt(CivilizationEra.values().length));
		resourceFocus = ResourceFocus.byOrdinal(r.nextInt(ResourceFocus.values().length));
		devTier = DevelopmentTier.byOrdinal(r.nextInt(DevelopmentTier.values().length));
		villageStyle = VillageStyle.AUTO;
		landWater = 15 + r.nextInt(80);
		landscapeDrift = r.nextInt(101);
		cosmosDrift = r.nextInt(101);
		climateDrift = r.nextInt(101);
		resources = 15 + r.nextInt(80);
		init();
	}

	private static String shortWeather(WeatherType w) {
		return switch (w) {
			case CLEAR -> "Clear";
			case RAIN -> "Rain";
			case THUNDERSTORM -> "Storm";
			case THICK_FOG -> "Fog";
			case DUST_ASH -> "Dust";
			case SNOWFALL -> "Snow";
			case STARFALL -> "Stars";
		};
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int bookW = Math.min(width - 16, 444);
		int bookH = Math.min(height - 16, 246);
		int left = (width - bookW) / 2;
		int top = (height - bookH) / 2;
		int halfW = bookW / 2;

		// Warm Myst Leather Cover + Two-Page Parchment Spread
		g.fill(left - 5, top - 5, left + bookW + 5, top + bookH + 5, 0xFF3E2918);
		g.fill(left - 2, top - 2, left + bookW + 2, top + bookH + 2, 0xFF7D5A36);
		g.fill(left, top, left + halfW - 1, top + bookH, 0xFFF2E6CA);
		g.fill(left + halfW + 1, top, left + bookW, top + bookH, 0xFFEDE0C0);
		g.fill(left + halfW - 1, top, left + halfW + 1, top + bookH, 0xFF6B4C2A); // Book spine

		// Context Header on Left Page
		String shortRealm = ctx.writingRealm().replace("minecraft:", "").replace("relto:", "");
		g.text(font, "Writing in " + shortRealm + " (" + ctx.writingX() + "," + ctx.writingZ() + ")", left + 12, top + 9, 0xFF4A3520, false);

		// Live Animated Linking Panel Preview on Right Page
		AgeConfig cfg = buildCurrentConfig();
		int px = left + halfW + 12;
		int pw = halfW - 26;
		int py = top + 12;
		int ph = 74;
		LinkingPanelRenderer.drawPanel(g, px, py, pw, ph, 2, cfg, Season.SUMMER, cfg.initialStability(), false, ClientAgeTracker.getAnimTicks());

		// Predicted Stability Bar cleanly between sliders and Write button
		float stab = cfg.initialStability();
		int barY = top + bookH - 42;
		int barFill = (int) ((stab / 100.0f) * pw);
		int stabCol = stab >= 75 ? 0xFF2D8F4E : (stab >= 50 ? 0xFFB88628 : 0xFFC23B3B);
		g.fill(px, barY, px + pw, barY + 8, 0xFF3B2E22);
		g.fill(px + 1, barY + 1, px + Math.max(2, barFill) - 1, barY + 7, stabCol);
		g.text(font, "Initial Stability: " + Math.round(stab) + "%", px, barY - 10, 0xFF3B2818, false);

		super.extractRenderState(g);
	}

	@Override
	public boolean isPauseScreen() { return false; }

	private static final class PercentSlider extends AbstractSliderButton {
		private final String label;
		private final java.util.function.IntConsumer onChange;

		PercentSlider(int x, int y, int w, int h, String label, int initialPct, java.util.function.IntConsumer onChange) {
			super(x, y, w, h, Component.literal(label + ": " + initialPct + "%"), initialPct / 100.0);
			this.label = label;
			this.onChange = onChange;
		}

		@Override
		protected void updateMessage() {
			int pct = (int) Math.round(this.value * 100.0);
			setMessage(Component.literal(label + ": " + pct + "%"));
		}

		@Override
		protected void applyValue() {
			onChange.accept((int) Math.round(this.value * 100.0));
		}
	}
}
