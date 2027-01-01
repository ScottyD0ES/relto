package com.relto.client;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgeState;
import com.relto.registry.ReltoNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Random;

/**
 * Steam Deck-friendly Categorized Modular World Builder & Live Book Revision Screen!
 * - 3 Clean Categories on the Left Page: 1.Land | 2.Sky | 3.Society
 * - Mix-and-match Ground Biome + Alien Flora + Geology + Scale + Settlement Style + Storyline Toggle
 * - Revision Mode: preserves the immutable 4-Glyph Seed Seal, previews Atrus/Gehn Stability delta live,
 *   and supports Apply Live, Same-Seed Rewrite (2-tap confirm), and Zero-Penalty Baseline Reset!
 */
public final class BookBuilderScreen extends Screen {
	private final ReltoNetworking.OpenBookBuilderPayload ctx;
	private final int editingAgeId;       // -1 = creating new book; >0 = revising existing Age
	private final AgeConfig originalCfg;  // non-null in Revision Mode
	private final int priorRevisions;
	private final float currentStability;
	private int confirmAction = 0;        // 0=none, 1=confirm rewrite, 2=confirm reset

	private int leftTab = 0; // 0 = Land & Features, 1 = Sky & Climate, 2 = Society & Era

	private WorldStyle worldStyle;
	private WorldScope worldScope = WorldScope.MULTI_BIOME_CONTINENT;
	private TerrainRelief terrainRelief = TerrainRelief.ROLLING_VALLEYS;
	private PrimaryBiome primaryBiome;
	private SubterraneanType subterranean = SubterraneanType.AUTO;
	private FloraTheme floraTheme = FloraTheme.AUTO;
	private GeologyFeature geologyFeature = GeologyFeature.AUTO;
	private DayLength dayLength;
	private int sunsChoice = 0;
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
	private RuinCause ruinCause = RuinCause.AUTO;
	private boolean storylineEnabled = false;

	private int landWater = 55;
	private int landscapeDrift = 25;
	private int cosmosDrift = 30;
	private int climateDrift = 20;
	private int resources = 45;
	private long seedSalt = System.currentTimeMillis();

	public BookBuilderScreen(ReltoNetworking.OpenBookBuilderPayload ctx) {
		super(Component.literal("Descriptive Book — Write an Age"));
		this.ctx = ctx;
		this.editingAgeId = -1;
		this.originalCfg = null;
		this.priorRevisions = 0;
		this.currentStability = 100.0f;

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

	/**
	 * Revision Mode Constructor: opens the Builder pre-filled with an existing Age's exact settings & Seed Seal!
	 */
	public BookBuilderScreen(int ageId, AgeConfig existing, int revisionCount, float currentStability) {
		super(Component.literal("Revise Age — " + existing.name()));
		this.ctx = new ReltoNetworking.OpenBookBuilderPayload(
			true, existing.writingRealm(), existing.writingTimeOfDay(), existing.writingX(), existing.writingY(), existing.writingZ()
		);
		this.editingAgeId = ageId;
		this.originalCfg = existing;
		this.priorRevisions = revisionCount;
		this.currentStability = currentStability;

		this.worldStyle = existing.worldStyle();
		this.worldScope = existing.worldScope();
		this.terrainRelief = existing.terrainRelief();
		this.primaryBiome = existing.primaryBiome();
		this.subterranean = existing.subterraneanType();
		this.floraTheme = existing.floraTheme();
		this.geologyFeature = existing.geologyFeature();
		this.dayLength = existing.dayLength();
		this.sunsChoice = existing.sunsChoice();
		this.moonsChoice = existing.moonsChoice();
		this.w1 = existing.primaryWeather();
		this.w2 = existing.secondaryWeather();
		this.w3 = existing.tertiaryWeather();
		this.indigenous = existing.indigenousType();
		this.devTier = existing.developmentTier();
		this.villageStyle = existing.villageStyle();
		this.hostility = existing.hostilityLevel();
		this.civilizationEra = existing.civilizationEra();
		this.resourceFocus = existing.resourceFocus();
		this.ruinCause = existing.ruinCause();
		this.storylineEnabled = existing.storylineEnabled();
		this.landWater = existing.landWaterRatio();
		this.landscapeDrift = existing.landscapeDrift();
		this.cosmosDrift = existing.cosmosDrift();
		this.climateDrift = existing.climateDrift();
		this.resources = existing.resourceAbundance();
	}

	private boolean isRevisionMode() {
		return editingAgeId > 0 && originalCfg != null;
	}

	private AgeConfig buildCurrentConfig() {
		long seed = isRevisionMode()
			? originalCfg.seed()
			: AgeConfig.computeContextSeed(ctx.writingRealm(), ctx.writingTimeOfDay(), ctx.writingX(), ctx.writingY(), ctx.writingZ(), seedSalt);
		String ageName = isRevisionMode() ? originalCfg.name() : AgeConfig.generateAutoName(seed, primaryBiome);
		return new AgeConfig(
			ageName, seed, worldStyle, worldScope, terrainRelief, primaryBiome, subterranean,
			dayLength, sunsChoice, moonsChoice, w1, w2, w3,
			indigenous, devTier, villageStyle, hostility,
			landWater, landscapeDrift, cosmosDrift, climateDrift, resources,
			ctx.writingRealm(), ctx.writingTimeOfDay(), ctx.writingX(), ctx.writingY(), ctx.writingZ(),
			isRevisionMode() ? originalCfg.lostAgePreset() : LostAgePreset.NONE,
			civilizationEra, resourceFocus, floraTheme, geologyFeature, ruinCause, storylineEnabled
		);
	}

	@Override
	protected void init() {
		clearWidgets();
		int bookW = Math.min(width - 14, 456);
		int bookH = Math.min(height - 14, 248);
		int left = (width - bookW) / 2;
		int top = (height - bookH) / 2;
		int halfW = bookW / 2;

		int lx = left + 10;
		int lw = halfW - 20;
		int rx = left + halfW + 10;
		int rw = halfW - 20;

		int tabW = (lw - 4) / 3;
		addRenderableWidget(Button.builder(Component.literal(leftTab == 0 ? "§e1.Land" : "1.Land"), b -> { leftTab = 0; confirmAction = 0; init(); })
			.bounds(lx, top + 22, tabW, 18).build());
		addRenderableWidget(Button.builder(Component.literal(leftTab == 1 ? "§e2.Sky" : "2.Sky"), b -> { leftTab = 1; confirmAction = 0; init(); })
			.bounds(lx + tabW + 2, top + 22, tabW, 18).build());
		addRenderableWidget(Button.builder(Component.literal(leftTab == 2 ? "§e3.Society" : "3.Society"), b -> { leftTab = 2; confirmAction = 0; init(); })
			.bounds(lx + (tabW + 2) * 2, top + 22, lw - (tabW + 2) * 2, 18).build());

		int rowY = top + 45;
		int rowStep = 23;

		if (leftTab == 0) {
			addRenderableWidget(Button.builder(Component.literal("Scale: " + worldScope.displayName), b -> {
				worldScope = WorldScope.byOrdinal(worldScope.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Ground: " + primaryBiome.displayName), b -> {
				primaryBiome = PrimaryBiome.byOrdinal(primaryBiome.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Flora: " + floraTheme.displayName), b -> {
				floraTheme = FloraTheme.byOrdinal(floraTheme.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Geology: " + geologyFeature.displayName), b -> {
				geologyFeature = GeologyFeature.byOrdinal(geologyFeature.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Relief: " + shortRelief(terrainRelief)), b -> {
				terrainRelief = TerrainRelief.byOrdinal(terrainRelief.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, (lw / 2) - 1, 20).build());
			addRenderableWidget(Button.builder(Component.literal("Style: " + worldStyle.displayName), b -> {
				worldStyle = WorldStyle.byOrdinal(worldStyle.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx + (lw / 2) + 1, rowY, lw - (lw / 2) - 1, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Caverns: " + subterranean.displayName), b -> {
				subterranean = SubterraneanType.byOrdinal(subterranean.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
		} else if (leftTab == 1) {
			addRenderableWidget(Button.builder(Component.literal("Day Cycle: " + dayLength.displayName), b -> {
				dayLength = DayLength.byOrdinal(dayLength.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			AgeConfig snap = buildCurrentConfig();
			String sunStr = sunsChoice == 0 ? "Auto(" + snap.resolvedSuns() + ")" : String.valueOf(sunsChoice - 1);
			String moonStr = moonsChoice == 0 ? "Auto(" + snap.resolvedMoons() + ")" : String.valueOf(moonsChoice - 1);
			addRenderableWidget(Button.builder(Component.literal("Suns: " + sunStr), b -> {
				sunsChoice = (sunsChoice + 1) % 5; confirmAction = 0; init();
			}).bounds(lx, rowY, (lw / 2) - 1, 20).build());
			addRenderableWidget(Button.builder(Component.literal("Moons: " + moonStr), b -> {
				moonsChoice = (moonsChoice + 1) % 5; confirmAction = 0; init();
			}).bounds(lx + (lw / 2) + 1, rowY, lw - (lw / 2) - 1, 20).build());
			rowY += rowStep;

			int wThird = (lw - 4) / 3;
			addRenderableWidget(Button.builder(Component.literal("1:" + shortWeather(w1)), b -> {
				w1 = WeatherType.byOrdinal(w1.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, wThird, 20).build());
			addRenderableWidget(Button.builder(Component.literal("2:" + shortWeather(w2)), b -> {
				w2 = WeatherType.byOrdinal(w2.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx + wThird + 2, rowY, wThird, 20).build());
			addRenderableWidget(Button.builder(Component.literal("3:" + shortWeather(w3)), b -> {
				w3 = WeatherType.byOrdinal(w3.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx + (wThird + 2) * 2, rowY, lw - (wThird + 2) * 2, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Hostility: " + hostility.displayName), b -> {
				hostility = HostilityLevel.byOrdinal(hostility.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			String focusColor = (resourceFocus.stabilityPenalty >= 25.0f) ? "§c" : (resourceFocus == ResourceFocus.TIMBER_HARVEST ? "§a" : "§f");
			addRenderableWidget(Button.builder(Component.literal("Ore Focus: " + focusColor + resourceFocus.displayName), b -> {
				resourceFocus = ResourceFocus.byOrdinal(resourceFocus.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Storyline Mode: " + (storylineEnabled ? "§6ON (Compact)" : "§7OFF (Sandbox)")), b -> {
				storylineEnabled = !storylineEnabled;
				if (storylineEnabled && worldScope == WorldScope.MULTI_BIOME_PLANET) {
					worldScope = WorldScope.SINGLE_ISLAND;
				}
				confirmAction = 0;
				init();
			}).bounds(lx, rowY, lw, 20).build());
		} else {
			addRenderableWidget(Button.builder(Component.literal("Era: " + civilizationEra.displayName), b -> {
				civilizationEra = CivilizationEra.byOrdinal(civilizationEra.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("People: " + indigenous.displayName), b -> {
				indigenous = IndigenousType.byOrdinal(indigenous.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Tier: " + devTier.displayName), b -> {
				devTier = DevelopmentTier.byOrdinal(devTier.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Layout: " + villageStyle.displayName), b -> {
				villageStyle = VillageStyle.byOrdinal(villageStyle.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Ruin History: " + shortRuin(ruinCause)), b -> {
				ruinCause = RuinCause.byOrdinal(ruinCause.ordinal() + 1); confirmAction = 0; init();
			}).bounds(lx, rowY, lw, 20).build());
		}

		// Right Page: 5 Sliders below the live Linking Panel
		int sy = top + 96;
		int sStep = 20;
		String fluidWord = worldStyle == WorldStyle.NETHER ? "Lava" : (worldStyle == WorldStyle.END ? "Void" : "Water");
		addRenderableWidget(new PercentSlider(rx, sy, rw, 18, "Land vs " + fluidWord, landWater, v -> landWater = v));
		addRenderableWidget(new PercentSlider(rx, sy + sStep, rw, 18, "Landscape Drift", landscapeDrift, v -> landscapeDrift = v));
		addRenderableWidget(new PercentSlider(rx, sy + sStep * 2, rw, 18, "Sky & Cosmos Drift", cosmosDrift, v -> cosmosDrift = v));
		addRenderableWidget(new PercentSlider(rx, sy + sStep * 3, rw, 18, "Climate Drift", climateDrift, v -> climateDrift = v));
		addRenderableWidget(new PercentSlider(rx, sy + sStep * 4, rw, 18, "Resources", resources, v -> resources = v));

		int btnY = top + bookH - 28;
		if (isRevisionMode()) {
			addRenderableWidget(Button.builder(Component.literal("§aApply Live"), b -> {
				ClientPlayNetworking.send(new ReltoNetworking.ReviseAgePayload(editingAgeId, 0, buildCurrentConfig()));
				onClose();
			}).bounds(lx, btnY, (lw / 2) - 1, 20).build());

			String resetLabel = (confirmAction == 2) ? "§aConfirm Reset?" : "§bReset (0% Pen)";
			addRenderableWidget(Button.builder(Component.literal(resetLabel), b -> {
				if (confirmAction == 2) {
					ClientPlayNetworking.send(new ReltoNetworking.ReviseAgePayload(editingAgeId, 2, buildCurrentConfig()));
					onClose();
				} else {
					confirmAction = 2;
					init();
				}
			}).bounds(lx + (lw / 2) + 1, btnY, lw - (lw / 2) - 1, 20).build());

			String rewriteLabel = (confirmAction == 1) ? "§cConfirm Rewrite?" : "§6Rewrite (Same Seed)";
			addRenderableWidget(Button.builder(Component.literal(rewriteLabel), b -> {
				if (confirmAction == 1) {
					ClientPlayNetworking.send(new ReltoNetworking.ReviseAgePayload(editingAgeId, 1, buildCurrentConfig()));
					onClose();
				} else {
					confirmAction = 1;
					init();
				}
			}).bounds(rx, btnY, rw, 20).build());
		} else {
			addRenderableWidget(Button.builder(Component.literal("§bTheme: " + PRESET_NAMES[presetIdx]), b -> applyNextPreset())
				.bounds(lx, btnY, (lw / 2) + 16, 20).build());
			addRenderableWidget(Button.builder(Component.literal("Shuffle"), b -> randomize())
				.bounds(lx + (lw / 2) + 18, btnY, lw - ((lw / 2) + 18), 20).build());

			addRenderableWidget(Button.builder(Component.literal("§6Write Descriptive Book"), b -> {
				ClientPlayNetworking.send(new ReltoNetworking.CreateAgePayload(ctx.mainHand(), buildCurrentConfig()));
				onClose();
			}).bounds(rx, btnY, rw, 20).build());
		}
	}

	private static String shortRelief(TerrainRelief r) {
		return switch (r) {
			case ROLLING_VALLEYS -> "Rolling";
			case MOUNTAIN_SPIRES -> "Spires";
			case FLOATING_ISLES -> "Floating";
			case CANYONS_MESAS -> "Canyons";
			case HOLLOW_CAVERNS -> "Caverns";
			case FLAT_EXPANSE -> "Flat";
		};
	}

	private static String shortRuin(RuinCause c) {
		return switch (c) {
			case AUTO -> "Auto";
			case NONE -> "Active";
			case OVER_MINING_COLLAPSE -> "Over-Mining";
			case FACTION_WAR -> "Faction War";
			case CLIMATE_CATACLYSM -> "Cataclysm";
			case MYSTERIOUS_VANISHING -> "Vanishing";
		};
	}

	private static final String[] PRESET_NAMES = {
		"Custom", "Walled Town", "Ocean Keep", "Canyon Gorge", "Flooded Canopy", "Oasis Desert",
		"Giant Forest", "Monolith City", "Ruined Mine", "Crimson Spires", "Red Wasteland", "Sky Isles"
	};
	private int presetIdx = 0;

	private void applyNextPreset() {
		presetIdx = (presetIdx + 1) % PRESET_NAMES.length;
		seedSalt = new Random().nextLong();
		floraTheme = FloraTheme.AUTO;
		geologyFeature = GeologyFeature.AUTO;
		ruinCause = RuinCause.AUTO;
		switch (presetIdx) {
			case 1 -> { // IMG_4478 Walled Fortified Village on Continent + Secret Far Isles!
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_CONTINENT;
				terrainRelief = TerrainRelief.ROLLING_VALLEYS; primaryBiome = PrimaryBiome.LUSH_FOREST;
				subterranean = SubterraneanType.STANDARD_CAVES; dayLength = DayLength.NORMAL;
				hostility = HostilityLevel.NOCTURNAL; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.LIVING_SOCIETY; resourceFocus = ResourceFocus.AUTO;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.WALLED_COMPOUND;
				landWater = 62; landscapeDrift = 22; cosmosDrift = 20; climateDrift = 18; resources = 55;
				w1 = WeatherType.CLEAR; w2 = WeatherType.RAIN; w3 = WeatherType.THICK_FOG;
			}
			case 2 -> { // Mechanical Age — Singular Sea-Track Citadel!
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.SINGLE_ISLAND;
				terrainRelief = TerrainRelief.ROLLING_VALLEYS; primaryBiome = PrimaryBiome.STONY_BARRENS;
				subterranean = SubterraneanType.STANDARD_CAVES; dayLength = DayLength.NORMAL;
				hostility = HostilityLevel.SANCTUARY; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.FRONTIER; resourceFocus = ResourceFocus.IRON_COAL;
				devTier = DevelopmentTier.INDUSTRIAL_CITY; villageStyle = VillageStyle.SEA_CITADEL;
				landWater = 16; landscapeDrift = 30; cosmosDrift = 25; climateDrift = 20; resources = 60;
				w1 = WeatherType.CLEAR; w2 = WeatherType.RAIN; w3 = WeatherType.THUNDERSTORM;
			}
			case 3 -> { // Tomahna — Multi-Level Canyon River Sanctuary!
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_CONTINENT;
				terrainRelief = TerrainRelief.CANYONS_MESAS; primaryBiome = PrimaryBiome.CRIMSON_SAVANNA;
				subterranean = SubterraneanType.LUSH_OASIS; dayLength = DayLength.ETERNAL_DUSK;
				hostility = HostilityLevel.NOCTURNAL; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.LIVING_SOCIETY; resourceFocus = ResourceFocus.AUTO;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.CANYON_SANCTUARY;
				landWater = 74; landscapeDrift = 35; cosmosDrift = 30; climateDrift = 20; resources = 58;
				w1 = WeatherType.CLEAR; w2 = WeatherType.THICK_FOG; w3 = WeatherType.CLEAR;
			}
			case 4 -> { // Channelwood — Flooded Boardwalk & Windmill Bog (Normal Forest Beyond Horizon!)
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_CONTINENT;
				terrainRelief = TerrainRelief.ROLLING_VALLEYS; primaryBiome = PrimaryBiome.AMBER_CANOPY;
				subterranean = SubterraneanType.STANDARD_CAVES; dayLength = DayLength.LONG;
				hostility = HostilityLevel.NOCTURNAL; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.LIVING_SOCIETY; resourceFocus = ResourceFocus.TIMBER_HARVEST;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.CHANNELWOOD_BOG;
				landWater = 40; landscapeDrift = 35; cosmosDrift = 25; climateDrift = 35; resources = 60;
				w1 = WeatherType.THICK_FOG; w2 = WeatherType.RAIN; w3 = WeatherType.CLEAR;
			}
			case 5 -> { // Endless Desert with Bioluminescent Arcadia Trees & Stone Arches!
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.ROLLING_VALLEYS; primaryBiome = PrimaryBiome.GOLDEN_DESERT;
				floraTheme = FloraTheme.BIOLUMINESCENT_ARCADIA; geologyFeature = GeologyFeature.STONE_ARCHES;
				subterranean = SubterraneanType.LUSH_OASIS; dayLength = DayLength.ETERNAL_DUSK;
				hostility = HostilityLevel.NOCTURNAL; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.LIVING_SOCIETY; resourceFocus = ResourceFocus.CRYSTAL_LAPIS;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.WALLED_COMPOUND;
				landWater = 92; landscapeDrift = 55; cosmosDrift = 55; climateDrift = 30; resources = 55;
				w1 = WeatherType.CLEAR; w2 = WeatherType.STARFALL; w3 = WeatherType.DUST_ASH;
			}
			case 6 -> { // Giant Timber Forest (Tree-Fort Dwellers inside dense ancient forest!)
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_CONTINENT;
				terrainRelief = TerrainRelief.ROLLING_VALLEYS; primaryBiome = PrimaryBiome.KADISH_TITANWOOD;
				subterranean = SubterraneanType.CRYSTAL_HOLLOWS; dayLength = DayLength.ETERNAL_DUSK;
				hostility = HostilityLevel.NOCTURNAL; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.FRONTIER; resourceFocus = ResourceFocus.TIMBER_HARVEST;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.TREE_FORT;
				landWater = 78; landscapeDrift = 55; cosmosDrift = 60; climateDrift = 40; resources = 65;
				w1 = WeatherType.THICK_FOG; w2 = WeatherType.CLEAR; w3 = WeatherType.STARFALL;
			}
			case 7 -> { // Highland Peaks (Misty lavender-rose alpine ridges!)
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_CONTINENT;
				terrainRelief = TerrainRelief.MOUNTAIN_SPIRES; primaryBiome = PrimaryBiome.HIGHLAND_PEAKS;
				subterranean = SubterraneanType.CRYSTAL_HOLLOWS; dayLength = DayLength.LONG;
				hostility = HostilityLevel.NOCTURNAL; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.LIVING_SOCIETY; resourceFocus = ResourceFocus.CRYSTAL_LAPIS;
				devTier = DevelopmentTier.INDUSTRIAL_CITY; villageStyle = VillageStyle.DNI_MONOLITHIC;
				landWater = 68; landscapeDrift = 40; cosmosDrift = 45; climateDrift = 25; resources = 72;
				w1 = WeatherType.CLEAR; w2 = WeatherType.THICK_FOG; w3 = WeatherType.RAIN;
			}
			case 8 -> { // Stony Barrens (Stormy Basalt Delta Highlands & Ruined Mine!)
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.SINGLE_ISLAND;
				terrainRelief = TerrainRelief.MOUNTAIN_SPIRES; primaryBiome = PrimaryBiome.STONY_BARRENS;
				ruinCause = RuinCause.OVER_MINING_COLLAPSE;
				subterranean = SubterraneanType.STANDARD_CAVES; dayLength = DayLength.ETERNAL_DUSK;
				hostility = HostilityLevel.WILD; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.POST_CIVILIZATION; resourceFocus = ResourceFocus.DIAMOND_RICH;
				devTier = DevelopmentTier.INDUSTRIAL_CITY; villageStyle = VillageStyle.WALLED_COMPOUND;
				landWater = 74; landscapeDrift = 50; cosmosDrift = 55; climateDrift = 40; resources = 82;
				w1 = WeatherType.THUNDERSTORM; w2 = WeatherType.THUNDERSTORM; w3 = WeatherType.THICK_FOG;
			}
			case 9 -> { // Crimson Spire Highlands
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_CONTINENT;
				terrainRelief = TerrainRelief.MOUNTAIN_SPIRES; primaryBiome = PrimaryBiome.CRIMSON_SPIRES;
				subterranean = SubterraneanType.STANDARD_CAVES; dayLength = DayLength.ETERNAL_DAY;
				hostility = HostilityLevel.WILD; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.FRONTIER; resourceFocus = ResourceFocus.IRON_COAL;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.WALLED_COMPOUND;
				landWater = 76; landscapeDrift = 55; cosmosDrift = 30; climateDrift = 25; resources = 60;
				w1 = WeatherType.CLEAR; w2 = WeatherType.RAIN; w3 = WeatherType.THICK_FOG;
			}
			case 10 -> { // Mars Red Plains & Underground Colony
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.MULTI_BIOME_PLANET;
				terrainRelief = TerrainRelief.FLAT_EXPANSE; primaryBiome = PrimaryBiome.RED_WASTELAND;
				subterranean = SubterraneanType.LUSH_OASIS; dayLength = DayLength.LONG;
				hostility = HostilityLevel.WILD; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.FRONTIER; resourceFocus = ResourceFocus.IRON_COAL;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.UNDERGROUND_CAVERN;
				landWater = 100; landscapeDrift = 40; cosmosDrift = 38; climateDrift = 55; resources = 60;
				w1 = WeatherType.DUST_ASH; w2 = WeatherType.THUNDERSTORM; w3 = WeatherType.DUST_ASH;
			}
			case 11 -> { // Floating Sky-Isles
				worldStyle = WorldStyle.OVERWORLD; worldScope = WorldScope.SINGLE_ISLAND;
				terrainRelief = TerrainRelief.FLOATING_ISLES; primaryBiome = PrimaryBiome.LUMINOUS_GLADE;
				subterranean = SubterraneanType.CRYSTAL_HOLLOWS; dayLength = DayLength.ETERNAL_DUSK;
				hostility = HostilityLevel.WILD; indigenous = IndigenousType.VILLAGERS;
				civilizationEra = CivilizationEra.FRONTIER; resourceFocus = ResourceFocus.CRYSTAL_LAPIS;
				devTier = DevelopmentTier.TOWN; villageStyle = VillageStyle.WALLED_COMPOUND;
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
		worldStyle = r.nextFloat() < 0.78f ? WorldStyle.OVERWORLD : WorldStyle.byOrdinal(r.nextInt(WorldStyle.values().length));
		worldScope = WorldScope.byOrdinal(r.nextInt(WorldScope.values().length));
		terrainRelief = TerrainRelief.byOrdinal(r.nextInt(TerrainRelief.values().length));
		primaryBiome = PrimaryBiome.byOrdinal(r.nextInt(PrimaryBiome.values().length));
		floraTheme = r.nextFloat() < 0.45f ? FloraTheme.AUTO : FloraTheme.byOrdinal(r.nextInt(FloraTheme.values().length));
		geologyFeature = r.nextFloat() < 0.45f ? GeologyFeature.AUTO : GeologyFeature.byOrdinal(r.nextInt(GeologyFeature.values().length));
		dayLength = DayLength.byOrdinal(r.nextInt(DayLength.values().length));
		w1 = WeatherType.byOrdinal(r.nextInt(WeatherType.values().length));
		w2 = WeatherType.byOrdinal(r.nextInt(WeatherType.values().length));
		indigenous = IndigenousType.byOrdinal(r.nextInt(IndigenousType.values().length));
		civilizationEra = CivilizationEra.byOrdinal(r.nextInt(CivilizationEra.values().length));
		resourceFocus = ResourceFocus.byOrdinal(r.nextInt(ResourceFocus.values().length));
		devTier = DevelopmentTier.byOrdinal(r.nextInt(DevelopmentTier.values().length));
		villageStyle = VillageStyle.AUTO;
		ruinCause = RuinCause.AUTO;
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
		int bookW = Math.min(width - 14, 456);
		int bookH = Math.min(height - 14, 248);
		int left = (width - bookW) / 2;
		int top = (height - bookH) / 2;
		int halfW = bookW / 2;

		int coverCol = isRevisionMode() ? 0xFF282038 : 0xFF3E2918;
		int trimCol = storylineEnabled ? 0xFFD9AE48 : 0xFF7D5A36;
		g.fill(left - 5, top - 5, left + bookW + 5, top + bookH + 5, coverCol);
		g.fill(left - 2, top - 2, left + bookW + 2, top + bookH + 2, trimCol);
		g.fill(left, top, left + halfW - 1, top + bookH, 0xFFF2E6CA);
		g.fill(left + halfW + 1, top, left + bookW, top + bookH, 0xFFEDE0C0);
		g.fill(left + halfW - 1, top, left + halfW + 1, top + bookH, 0xFF6B4C2A);

		AgeConfig preview = buildCurrentConfig();

		if (isRevisionMode()) {
			g.text(font, "Revising Seal: " + preview.seedSeal(), left + 10, top + 9, 0xFF5A2A78, false);
		} else {
			String shortRealm = ctx.writingRealm().replace("minecraft:", "").replace("relto:", "");
			g.text(font, "Seal " + preview.seedSeal() + " • " + shortRealm, left + 10, top + 9, 0xFF4A3520, false);
		}

		int px = left + halfW + 10;
		int py = top + 12;
		int pw = halfW - 20;
		int ph = 64;
		float previewStab = isRevisionMode()
			? Math.max(8.0f, Math.min(100.0f, currentStability + AgeState.computeRevisionStabilityDelta(originalCfg, preview, priorRevisions, false)))
			: preview.initialStability();
		LinkingPanelRenderer.drawPanel(g, px, py, pw, ph, 2, preview, Season.SUMMER, previewStab, false, ClientAgeTracker.getAnimTicks());

		if (isRevisionMode()) {
			float softDelta = AgeState.computeRevisionStabilityDelta(originalCfg, preview, priorRevisions, false);
			float rwDelta = AgeState.computeRevisionStabilityDelta(originalCfg, preview, priorRevisions, true);
			int col = softDelta >= 0 ? 0xFF247A3E : 0xFFB82424;
			String txt = String.format("Live %+.0f%%  •  Rewrite %+.0f%%", softDelta, rwDelta);
			g.text(font, txt, px, py + ph + 5, col, false);
		} else {
			int stabPct = Math.round(preview.initialStability());
			int stabCol = stabPct >= 75 ? 0xFF247A3E : (stabPct >= 50 ? 0xFFA66F1A : 0xFFB82424);
			g.text(font, "Est. Stability: " + stabPct + "%", px, py + ph + 5, stabCol, false);
		}

		super.extractRenderState(g);
	}

	@Override
	public boolean isPauseScreen() { return false; }

	private static final class PercentSlider extends AbstractSliderButton {
		private final String label;
		private final java.util.function.IntConsumer onUpdate;

		PercentSlider(int x, int y, int w, int h, String label, int initialPercent, java.util.function.IntConsumer onUpdate) {
			super(x, y, w, h, Component.literal(label + ": " + initialPercent + "%"), initialPercent / 100.0);
			this.label = label;
			this.onUpdate = onUpdate;
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.literal(label + ": " + Math.round(value * 100.0) + "%"));
		}

		@Override
		protected void applyValue() {
			onUpdate.accept((int) Math.round(value * 100.0));
		}
	}
}
