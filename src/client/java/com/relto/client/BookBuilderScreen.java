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
			LostAgePreset.NONE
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
			Component.literal(leftTab == 1 ? "§e▶ Sky & Tribes" : "Sky & Tribes"),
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

			addRenderableWidget(Button.builder(Component.literal("People: " + indigenous.displayName), b -> {
				indigenous = IndigenousType.byOrdinal(indigenous.ordinal() + 1); init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Tier: " + devTier.displayName), b -> {
				devTier = DevelopmentTier.byOrdinal(devTier.ordinal() + 1); init();
			}).bounds(lx, rowY, lw, 20).build());
			rowY += rowStep;

			addRenderableWidget(Button.builder(Component.literal("Town Style: " + villageStyle.displayName), b -> {
				villageStyle = VillageStyle.byOrdinal(villageStyle.ordinal() + 1); init();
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

		// Bottom Action Row: Surprise Me + Write Descriptive Book!
		int btnY = top + bookH - 28;
		addRenderableWidget(Button.builder(Component.literal("Surprise Me"), b -> randomize())
			.bounds(lx, btnY, lw, 20).build());

		addRenderableWidget(Button.builder(Component.literal("§6Write Descriptive Book"), b -> {
			ClientPlayNetworking.send(new ReltoNetworking.CreateAgePayload(ctx.mainHand(), buildCurrentConfig()));
			onClose();
		}).bounds(rx, btnY, rw, 20).build());
	}

	private void randomize() {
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
		devTier = DevelopmentTier.byOrdinal(r.nextInt(DevelopmentTier.values().length));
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
