package com.relto.client;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.age.AgePalette;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Real-time animated Myst-style Linking Panel renderer inside Book UIs!
 * Draws sky gradient, stars, 0-3 suns/moons, landform silhouette, trees/shrine, weather particles,
 * seasonal color tints, and Riven stability cracks / Star Fissure collapse state.
 */
public final class LinkingPanelRenderer {
	private LinkingPanelRenderer() {}

	public static void drawPanel(
		GuiGraphicsExtractor g,
		int x, int y, int w, int h,
		int linkKind, // 0=Relto, 1=Overworld, 2/3=Age
		AgeConfig cfg,
		Season season,
		float stability,
		boolean collapsed,
		long tick
	) {
		// Frame border
		int frameCol = collapsed ? 0xFF3A1C28 : (stability < 25 ? 0xFFD94A4A : (stability < 50 ? 0xFFD99A3B : 0xFF8C6E42));
		g.fill(x - 2, y - 2, x + w + 2, y + h + 2, frameCol);

		if (collapsed || stability <= 0.0f) {
			drawCollapsedStarFissure(g, x, y, w, h, tick);
			return;
		}

		if (linkKind == 0) {
			drawReltoPanel(g, x, y, w, h, tick);
			return;
		}
		if (linkKind == 1 || cfg == null) {
			drawOverworldPanel(g, x, y, w, h, tick);
			return;
		}

		AgePalette.VisualColors col = AgePalette.resolveColors(cfg, season, stability);
		int skyTop = 0xFF000000 | col.skyRgb();
		int skyBot = 0xFF000000 | col.horizonRgb();
		int groundCol = 0xFF000000 | col.grassRgb();
		int groundDark = 0xFF000000 | AgePalette.blendRgb(col.grassRgb(), 0x101018, 0.35f);
		int floraCol = 0xFF000000 | col.foliageRgb();
		int fluidCol = (cfg.worldStyle() == WorldStyle.NETHER) ? 0xFFEA580C
			: (cfg.worldStyle() == WorldStyle.END ? 0xFF100A1E : (0xFF000000 | col.waterRgb()));

		// 1. Sky gradient
		g.fillGradient(x, y, x + w, y + (int) (h * 0.72f), skyTop, skyBot);

		// 2. Stars for dark/End/high cosmos drift
		if (cfg.worldStyle() == WorldStyle.END || cfg.dayLength() == DayLength.ETERNAL_NIGHT || cfg.cosmosDrift() >= 55) {
			for (int i = 0; i < 24; i++) {
				int sx = x + ((i * 37 + 11) % Math.max(1, w - 2));
				int sy = y + ((i * 19 + 5) % Math.max(1, (int) (h * 0.55f)));
				int alpha = ((tick / 6 + i) % 3 == 0) ? 0xAA : 0xFF;
				g.fill(sx, sy, sx + 1, sy + 1, (alpha << 24) | 0xFFFFFF);
			}
		}

		// 3. Suns & Moons (0..3 each!)
		int suns = cfg.resolvedSuns();
		int moons = cfg.resolvedMoons();
		int sunC = 0xFF000000 | col.sunRgb();
		int moonC = 0xFF000000 | col.moonRgb();
		for (int i = 0; i < suns; i++) {
			int sx = x + (int) (w * (0.22 + i * 0.22));
			int sy = y + (int) (h * (0.20 + (i % 2) * 0.11));
			int r = Math.max(3, 6 + (cfg.cosmosDrift() / 25) - i);
			g.fill(sx - r, sy - r, sx + r, sy + r, sunC);
		}
		for (int i = 0; i < moons; i++) {
			int mx = x + (int) (w * (0.78 - i * 0.16));
			int my = y + (int) (h * (0.16 + i * 0.09));
			int r = Math.max(2, 4 + (cfg.cosmosDrift() / 40) - i);
			g.fill(mx - r, my - r, mx + r, my + r, moonC);
		}

		// 4. Sea / Lava / Void band
		int seaY = y + (int) (h * 0.68f);
		g.fill(x, seaY, x + w, y + h, fluidCol);

		// 5. Landform Silhouette
		if (cfg.terrainRelief() == TerrainRelief.FLOATING_ISLES) {
			int ix1 = x + w / 5, ix2 = x + (w * 4) / 5;
			int iy = y + (int) (h * 0.52f);
			g.fill(ix1, iy, ix2, iy + 8, groundCol);
			g.fill(ix1 + 10, iy + 8, ix2 - 10, iy + 18, groundDark);
			g.fill(ix1 + 24, iy + 18, ix2 - 24, iy + 26, groundDark);
		} else if (cfg.worldScope() == WorldScope.SINGLE_ISLAND) {
			int cx = x + w / 2;
			for (int dx = -w / 3; dx <= w / 3; dx += 2) {
				double norm = dx / (w / 3.0);
				int peak = (int) ((1.0 - norm * norm) * (h * 0.28f));
				g.fill(cx + dx, seaY - peak, cx + dx + 2, seaY + 3, groundDark);
				g.fill(cx + dx, seaY - peak, cx + dx + 2, seaY - peak + 3, groundCol);
			}
		} else if (cfg.terrainRelief() == TerrainRelief.MOUNTAIN_SPIRES) {
			for (int dx = 0; dx < w; dx += 3) {
				double peak = Math.abs(Math.sin(dx * 0.055 + cfg.seed())) * (h * 0.40f);
				int py = seaY - (int) peak;
				g.fill(x + dx, py, x + dx + 3, y + h, groundDark);
				g.fill(x + dx, py, x + dx + 3, py + 4, groundCol);
			}
		} else {
			// Continents / Valleys / Canyons
			int landOffset = (int) (((50 - cfg.landWaterRatio()) / 50.0f) * 14);
			for (int dx = 0; dx < w; dx += 3) {
				double wave = Math.sin(dx * 0.04 + (cfg.seed() & 31)) * 10.0;
				int py = Math.min(y + h - 4, seaY - 8 + landOffset + (int) wave);
				if (py < seaY + 2) {
					g.fill(x + dx, py, x + dx + 3, y + h, groundDark);
					g.fill(x + dx, py, x + dx + 3, py + 4, groundCol);
				}
			}
		}

		// 6. Arrival Dais miniature silhouette at center!
		int daisX = x + w / 2;
		int daisY = (cfg.terrainRelief() == TerrainRelief.FLOATING_ISLES) ? y + (int) (h * 0.52f) : seaY - 12;
		g.fill(daisX - 10, daisY - 9, daisX + 10, daisY - 7, 0xFFEAE2D0); // Cantilevered overhang!
		g.fill(daisX - 6, daisY - 7, daisX - 4, daisY, 0xFFD4CBB8);
		g.fill(daisX + 4, daisY - 7, daisX + 6, daisY, 0xFFD4CBB8);

		// 7. Flora silhouettes
		if (cfg.primaryBiome() != PrimaryBiome.RED_WASTELAND && cfg.primaryBiome() != PrimaryBiome.VOLCANIC_ASH) {
			for (int i = -2; i <= 2; i++) {
				if (i == 0) continue;
				int tx = daisX + i * 24;
				if (tx < x + 6 || tx > x + w - 6) continue;
				g.fill(tx - 1, daisY - 8, tx + 1, daisY + 2, 0xFF4B3526);
				g.fill(tx - 5, daisY - 15, tx + 5, daisY - 7, floraCol);
			}
		}

		// 8. Animated Weather Particles
		WeatherType effW = (season == Season.WINTER && cfg.primaryWeather() == WeatherType.RAIN) ? WeatherType.SNOWFALL : cfg.primaryWeather();
		if (effW != WeatherType.CLEAR) {
			int pCol = switch (effW) {
				case RAIN, THUNDERSTORM -> 0x88B8DDFF;
				case SNOWFALL -> 0xDDFFFFFF;
				case DUST_ASH -> 0xAAFFB57A;
				case STARFALL -> 0xDDE0ECFF;
				default -> 0x44DCE6F2;
			};
			for (int i = 0; i < 16; i++) {
				int px = x + (int) ((i * 29 + tick * (effW == WeatherType.DUST_ASH ? 2 : 1)) % Math.max(1, w - 2));
				int py = y + (int) ((i * 17 + tick * (effW == WeatherType.RAIN ? 3 : 1)) % Math.max(1, h - 4));
				g.fill(px, py, px + 2, py + (effW == WeatherType.RAIN ? 4 : 2), pCol);
			}
		}

		// 9. Riven Degradation Cracks & Static Flicker!
		if (stability < 50.0f) {
			int crackCol = stability < 25.0f ? 0xEEB8DCFF : 0xCC121622;
			int steps = stability < 25.0f ? 14 : 7;
			for (int i = 0; i < steps; i++) {
				int cx = x + (int) (w * 0.22 + i * (w * 0.042));
				int cy = y + h - 4 - i * (h / 16);
				g.fill(cx, cy, cx + 3, cy + 2, crackCol);
			}
			if (stability < 25.0f && (tick / 4) % 5 == 0) {
				int bandY = y + (int) ((tick * 13) % Math.max(1, h - 5));
				g.fill(x, bandY, x + w, bandY + 3, 0x38FFFFFF);
			}
		}
	}

	private static void drawReltoPanel(GuiGraphicsExtractor g, int x, int y, int w, int h, long tick) {
		g.fillGradient(x, y, x + w, y + h, 0xFF4B7AD6, 0xFFD9E9FF);
		// Drifting soft cloud sea at bottom
		int cloudShift = (int) ((tick / 3) % 24);
		g.fill(x, y + (int) (h * 0.72f), x + w, y + h, 0xEEF0F6FF);
		g.fill(x + cloudShift, y + (int) (h * 0.66f), x + w - 12, y + (int) (h * 0.75f), 0xCCFFFFFF);
		// Floating Relto Island + Sanctuary Gazebo!
		int cx = x + w / 2, cy = y + (int) (h * 0.56f);
		g.fill(cx - 34, cy, cx + 34, cy + 5, 0xFF4F9E46);
		g.fill(cx - 26, cy + 5, cx + 26, cy + 14, 0xFF6B707C);
		g.fill(cx - 14, cy + 14, cx + 14, cy + 22, 0xFF4E525C);
		// Gazebo roof & glowing lantern
		g.fill(cx - 16, cy - 12, cx + 16, cy - 9, 0xFFF4EFE4);
		g.fill(cx - 10, cy - 9, cx - 8, cy, 0xFFE3DAC9);
		g.fill(cx + 8, cy - 9, cx + 10, cy, 0xFFE3DAC9);
		g.fill(cx - 2, cy - 8, cx + 2, cy - 5, 0xFFFFE588);
	}

	private static void drawOverworldPanel(GuiGraphicsExtractor g, int x, int y, int w, int h, long tick) {
		g.fillGradient(x, y, x + w, y + (int) (h * 0.68f), 0xFF649CE8, 0xFFC5DEFF);
		g.fill(x + 24, y + 14, x + 36, y + 26, 0xFFFFF2B0);
		g.fill(x, y + (int) (h * 0.65f), x + w, y + h, 0xFF4C9B3F);
		g.fill(x, y + (int) (h * 0.78f), x + w, y + h, 0xFF2B6FD4);
	}

	private static void drawCollapsedStarFissure(GuiGraphicsExtractor g, int x, int y, int w, int h, long tick) {
		g.fill(x, y, x + w, y + h, 0xFF07080F);
		for (int i = 0; i < 42; i++) {
			int sx = x + ((i * 53 + 7) % Math.max(1, w - 2));
			int sy = y + ((i * 31 + 11) % Math.max(1, h - 2));
			int bright = ((tick / 5 + i) % 3 == 0) ? 0xFFFFFFFF : 0x99B4CCFF;
			g.fill(sx, sy, sx + 1, sy + 1, bright);
		}
		// Glowing Star Fissure rift diagonal
		for (int i = 0; i < 20; i++) {
			int rx = x + (int) (w * 0.14 + i * (w * 0.036));
			int ry = y + (int) (h * 0.84 - i * (h * 0.034));
			g.fill(rx, ry, rx + 4, ry + 2, 0xDDAAC8FF);
		}
	}
}
