package com.relto.client;

import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import com.relto.registry.ReltoNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Multi-Page Myst Interactive Descriptive & Linking Book Screen!
 * - Page 1: Linking Spread, 4-Glyph Seed Seal, Live Stability % Bar, Days-to-Collapse Countdown & Revise Book!
 * - Page 2: Geological Survey & Live Depleting Resource Makeup Percentages (fall as blocks are mined!)
 * - Page 3: Societal & Historical Dossier (Era, Post-Civ Causal Fall History, Tribe Standing & Landmarks)
 */
public final class LinkingBookScreen extends Screen {
	private final ReltoNetworking.OpenLinkingBookPayload data;
	private int page = 0; // 0 = Linking Spread, 1 = Geology & Resources, 2 = Society & History

	public LinkingBookScreen(ReltoNetworking.OpenLinkingBookPayload data) {
		super(Component.literal(data.title()));
		this.data = data;
	}

	private boolean hasMultiPages() {
		return data.linkKindOrdinal() >= 2 && data.config() != null && !data.collapsed();
	}

	@Override
	protected void init() {
		clearWidgets();
		int bookW = Math.min(width - 18, 416);
		int bookH = Math.min(height - 18, 232);
		int left = (width - bookW) / 2;
		int top = (height - bookH) / 2;
		int halfW = bookW / 2;

		int lx = left + 12;
		int lw = halfW - 24;
		int rx = left + halfW + 12;
		int rw = halfW - 24;

		// Multi-page flip controls at bottom of Left Page!
		if (hasMultiPages()) {
			int navY = top + bookH - 28;
			Button prevBtn = Button.builder(Component.literal("◀ Prev"), b -> {
				page = Math.max(0, page - 1);
				init();
			}).bounds(lx, navY, 58, 20).build();
			prevBtn.active = page > 0;
			addRenderableWidget(prevBtn);

			Button nextBtn = Button.builder(Component.literal("Next ▶"), b -> {
				page = Math.min(2, page + 1);
				init();
			}).bounds(lx + lw - 58, navY, 58, 20).build();
			nextBtn.active = page < 2;
			addRenderableWidget(nextBtn);

			if (page == 0 && data.canRevise()) {
				addRenderableWidget(Button.builder(Component.literal("§6✎ Revise Age Book"), b -> {
					if (minecraft != null) {
						minecraft.gui.setScreen(new BookBuilderScreen(
							data.ageId(), data.config(), data.revisionCount(), data.stability()
						));
					}
				}).bounds(lx, navY - 24, lw, 20).build());
			}
		}

		// Right Page: Link button (always accessible on Page 1; Close button always accessible)
		if (page == 0) {
			Button linkBtn = Button.builder(
				Component.literal(data.collapsed() ? "§cAge Collapsed (Shattered)" : "§b✦ Touch Panel to Link"),
				b -> {
					if (!data.collapsed()) {
						ClientPlayNetworking.send(new ReltoNetworking.LinkRequestPayload(
							data.linkKindOrdinal(), data.ageId(), data.dimId(),
							data.hasExplicitPos(), data.x(), data.y(), data.z(), data.yaw(), data.pitch()
						));
						onClose();
					}
				}
			).bounds(rx, top + bookH - 52, rw, 22).build();
			linkBtn.active = !data.collapsed();
			addRenderableWidget(linkBtn);
		}

		addRenderableWidget(Button.builder(Component.literal("Close Book"), b -> onClose())
			.bounds(rx, top + bookH - 28, rw, 20).build());

		// Uru-style Relto Page toggles directly inside your Relto Book!
		if (data.linkKindOrdinal() == 0) {
			int py = top + 96;
			for (ReltoPageType rp : ReltoPageType.values()) {
				if (ClientAgeTracker.isReltoPageUnlocked(rp)) {
					boolean on = ClientAgeTracker.isReltoPageEnabled(rp);
					String shortName = rp.title.replace("Relto Page: ", "");
					String label = (on ? "§a✓ " : "§7○ ") + shortName;
					addRenderableWidget(Button.builder(Component.literal(label), b -> {
						ClientPlayNetworking.send(new ReltoNetworking.ToggleReltoPagePayload(rp.ordinal()));
						onClose();
					}).bounds(lx, py, lw, 18).build());
					py += 20;
				}
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int bookW = Math.min(width - 18, 416);
		int bookH = Math.min(height - 18, 232);
		int left = (width - bookW) / 2;
		int top = (height - bookH) / 2;
		int halfW = bookW / 2;

		// Leather cover + warm gilded parchment spread
		boolean chronicle = data.config() != null && data.config().storylineEnabled();
		int coverCol = data.collapsed() ? 0xFF21161C : (data.linkKindOrdinal() == 0 ? 0xFF1C355E : (chronicle ? 0xFF4A2E14 : 0xFF3E2918));
		int trimCol = chronicle ? 0xFFD9AE48 : 0xFF8C6B3F;
		g.fill(left - 5, top - 5, left + bookW + 5, top + bookH + 5, coverCol);
		g.fill(left - 2, top - 2, left + bookW + 2, top + bookH + 2, trimCol);
		g.fill(left, top, left + halfW - 1, top + bookH, 0xFFF3E7CC);
		g.fill(left + halfW + 1, top, left + bookW, top + bookH, 0xFFEDE0C0);
		g.fill(left + halfW - 1, top, left + halfW + 1, top + bookH, 0xFF6B4C2A);

		int lx = left + 13;
		int ly = top + 14;
		int rx = left + halfW + 13;
		int colW = halfW - 26;

		if (page == 0) {
			renderPageOne(g, lx, ly, rx, colW, top, bookH);
		} else if (page == 1) {
			renderPageTwoGeology(g, lx, ly, rx, colW);
		} else {
			renderPageThreeSociety(g, lx, ly, rx, colW);
		}

		// Crisp centered page indicator between Prev/Next buttons
		if (hasMultiPages()) {
			String pg = "Page " + (page + 1) + " / 3";
			g.text(font, pg, left + (halfW - font.width(pg)) / 2, top + bookH - 22, 0xFF6B5338, false);
		}

		super.extractRenderState(g);
	}

	private void renderPageOne(GuiGraphicsExtractor g, int lx, int ly, int rx, int colW, int top, int bookH) {
		g.text(font, trimText(data.title(), colW), lx, ly, 0xFF2B1C10, false);
		g.fill(lx, ly + 11, lx + colW, ly + 12, 0xFFB8A27A);

		int y = ly + 18;
		if (data.linkKindOrdinal() == 0) {
			g.text(font, "Your permanent floating", lx, y, 0xFF4A3725, false);
			g.text(font, "sanctuary above the clouds.", lx, y + 12, 0xFF4A3725, false);
			g.text(font, "Safe from collapse & mobs.", lx, y + 26, 0xFF2B6F52, false);
			if (ClientAgeTracker.getReltoUnlockedMask() != 0) {
				g.text(font, "Bound Relto Pages:", lx, y + 44, 0xFF6B4C2A, false);
			} else {
				g.text(font, "Find Relto Pages in ruins", lx, y + 52, 0xFF7A6852, false);
				g.text(font, "to unlock island upgrades!", lx, y + 64, 0xFF7A6852, false);
			}
		} else if (data.linkKindOrdinal() == 1) {
			g.text(font, "Returns you to your last", lx, y, 0xFF4A3725, false);
			g.text(font, "location in the Overworld.", lx, y + 12, 0xFF4A3725, false);
		} else if (data.collapsed()) {
			g.text(font, "This Age has collapsed into", lx, y, 0xFF8F1E28, false);
			g.text(font, "the Star Fissure forever.", lx, y + 12, 0xFF8F1E28, false);
		} else {
			AgeConfig cfg = data.config();
			Season season = Season.byOrdinal(data.seasonOrdinal());
			CollapseStage stage = CollapseStage.fromStability(data.stability());

			if (cfg != null) {
				g.text(font, "Seed Seal: " + cfg.seedSeal(), lx, y, 0xFF5A3B1E, false);
				y += 13;
				g.text(font, trimText(cfg.worldScope().displayName + " • " + season.displayName, colW), lx, y, 0xFF3E4B78, false);
				y += 12;
				g.text(font, trimText("Ground: " + cfg.primaryBiome().displayName, colW), lx, y, 0xFF4A3725, false);
				y += 12;
				if (data.revisionCount() > 0) {
					g.text(font, "Revisions Written: " + data.revisionCount(), lx, y, 0xFF7A5220, false);
					y += 12;
				}
			}

			// Live Stability Gauge Bar directly inside the Book!
			y += 4;
			int stabPct = Math.round(data.stability());
			int sCol = stabPct >= 75 ? 0xFF247A3E : (stabPct >= 50 ? 0xFFA66F1A : 0xFFB82424);
			g.text(font, "Stability: " + stabPct + "% (" + stage.displayName + ")", lx, y, sCol, false);
			y += 11;
			drawBar(g, lx, y, colW, 7, stabPct, sCol);
			y += 11;

			// Days-to-Collapse Countdown Timer when actively degrading!
			if (data.daysToCollapse() > 0.0f) {
				String timer = String.format("⚠ Collapse Est: %.1f Days", data.daysToCollapse());
				g.text(font, timer, lx, y, 0xFFB81E28, false);
				y += 12;
			} else {
				g.text(font, "Integrity: Harmonious", lx, y, 0xFF2B6F52, false);
				y += 12;
			}

			int avgRes = Math.round((data.resCoalIron() + data.resCopperRedstone() + data.resGoldLapis() + data.resDiamondEmerald() + data.resTimber()) / 5.0f);
			g.text(font, "Reserves Remaining: " + avgRes + "%", lx, y, 0xFF4A3725, false);
			y += 12;

			if (data.hasExplicitPos()) {
				g.text(font, String.format("Bound: (%d, %d, %d)", (int) data.x(), (int) data.y(), (int) data.z()), lx, y, 0xFF66503A, false);
			} else {
				g.text(font, "Arrival: Dais (0, Y, 0)", lx, y, 0xFF66503A, false);
			}
		}

		// Right Page: Live Animated Linking Panel!
		int px = rx + 2;
		int py = top + 16;
		int pw = colW - 4;
		int ph = bookH - 78;
		LinkingPanelRenderer.drawPanel(
			g, px, py, pw, ph,
			data.linkKindOrdinal(), data.config(), Season.byOrdinal(data.seasonOrdinal()),
			data.stability(), data.collapsed(), ClientAgeTracker.getAnimTicks()
		);
	}

	private void renderPageTwoGeology(GuiGraphicsExtractor g, int lx, int ly, int rx, int colW) {
		AgeConfig cfg = data.config();
		g.text(font, "Geological Survey", lx, ly, 0xFF2B1C10, false);
		g.fill(lx, ly + 11, lx + colW, ly + 12, 0xFFB8A27A);

		int y = ly + 18;
		if (cfg != null) {
			g.text(font, trimText("Scale: " + cfg.worldScope().displayName, colW), lx, y, 0xFF4A3725, false); y += 13;
			g.text(font, trimText("Relief: " + cfg.terrainRelief().displayName, colW), lx, y, 0xFF4A3725, false); y += 13;
			g.text(font, trimText("Ground: " + cfg.primaryBiome().displayName, colW), lx, y, 0xFF4A3725, false); y += 13;
			g.text(font, trimText("Flora: " + cfg.resolvedFloraTheme().displayName, colW), lx, y, 0xFF2B6F52, false); y += 13;
			g.text(font, trimText("Geology: " + cfg.resolvedGeologyFeature().displayName, colW), lx, y, 0xFF4A3725, false); y += 13;
			g.text(font, trimText("Caverns: " + cfg.resolvedSubterranean().displayName, colW), lx, y, 0xFF3E4B78, false); y += 13;
			g.text(font, trimText("Sky: " + cfg.dayLength().displayName + " (" + cfg.resolvedSuns() + "S/" + cfg.resolvedMoons() + "M)", colW), lx, y, 0xFF4A3725, false); y += 13;
			g.text(font, trimText("Weather: " + cfg.primaryWeather().displayName + " / " + cfg.secondaryWeather().displayName, colW), lx, y, 0xFF4A3725, false); y += 13;
			g.text(font, trimText("Land/Sea: " + cfg.landWaterRatio() + "% Land  •  Gravity " + String.format("%.2fg", cfg.resolvedGravity() / 0.08f), colW), lx, y, 0xFF66503A, false);
		}

		// Right Page: Live Depleting Resource Makeup Bars!
		g.text(font, "Live Resource Reserves", rx, ly, 0xFF2B1C10, false);
		g.fill(rx, ly + 11, rx + colW, ly + 12, 0xFFB8A27A);

		int ry = ly + 19;
		drawResourceRow(g, rx, ry, colW, "Coal & Iron", data.resCoalIron(), 0xFF5A626E); ry += 24;
		drawResourceRow(g, rx, ry, colW, "Copper & Redstone", data.resCopperRedstone(), 0xFFC26438); ry += 24;
		drawResourceRow(g, rx, ry, colW, "Gold & Lapis", data.resGoldLapis(), 0xFFC99B26); ry += 24;
		drawResourceRow(g, rx, ry, colW, "Diamond & Rare", data.resDiamondEmerald(), 0xFF2AA6B8); ry += 24;
		drawResourceRow(g, rx, ry, colW, "Timber & Flora", data.resTimber(), 0xFF2E8540); ry += 26;

		g.text(font, "Extracted So Far: " + data.totalMined() + " blocks", rx, ry, 0xFF5A432C, false);
		if (cfg != null) {
			g.text(font, trimText("Focus: " + cfg.resourceFocus().displayName, colW), rx, ry + 12, 0xFF7A5220, false);
		}
	}

	private void renderPageThreeSociety(GuiGraphicsExtractor g, int lx, int ly, int rx, int colW) {
		AgeConfig cfg = data.config();
		g.text(font, "Societal Dossier", lx, ly, 0xFF2B1C10, false);
		g.fill(lx, ly + 11, lx + colW, ly + 12, 0xFFB8A27A);

		int y = ly + 18;
		if (cfg != null) {
			g.text(font, trimText("Era: " + cfg.civilizationEra().displayName, colW), lx, y, 0xFF4A3725, false); y += 14;
			g.text(font, trimText("People: " + cfg.indigenousType().displayName, colW), lx, y, 0xFF4A3725, false); y += 14;
			g.text(font, trimText("Tier: " + cfg.developmentTier().displayName, colW), lx, y, 0xFF4A3725, false); y += 14;
			g.text(font, trimText("Layout: " + cfg.resolvedVillageStyle().displayName, colW), lx, y, 0xFF3E4B78, false); y += 14;
			g.text(font, trimText("Hostility: " + cfg.hostilityLevel().displayName, colW), lx, y, 0xFF4A3725, false); y += 14;
			RuinCause cause = cfg.resolvedRuinCause();
			if (cause != RuinCause.NONE) {
				g.text(font, "Historical Cause:", lx, y, 0xFF7A3520, false); y += 12;
				g.text(font, trimText("• " + cause.displayName, colW), lx, y, 0xFF8C2A2A, false); y += 14;
			}
			g.text(font, trimText("Industry: " + cfg.resolvedIndustry().name().replace('_', ' '), colW), lx, y, 0xFF5A432C, false);
		}

		// Right Page: Indigenous Tribes, Standing & Horizon Secrets!
		g.text(font, "Tribes & Horizon", rx, ly, 0xFF2B1C10, false);
		g.fill(rx, ly + 11, rx + colW, ly + 12, 0xFFB8A27A);

		int ry = ly + 19;
		if (data.tribeSummary().isEmpty()) {
			g.text(font, "No active tribes recorded.", rx, ry, 0xFF66503A, false);
			ry += 16;
		} else {
			if (cfg != null && cfg.resolveTribes().size() >= 2) {
				g.text(font, "Diplomacy: " + cfg.resolvedTribeRelation().displayName, rx, ry, 0xFF7A3520, false);
				ry += 14;
			}
			for (String line : data.tribeSummary().split("\\|")) {
				g.text(font, trimText("• " + line, colW), rx, ry, 0xFF2B1C10, false);
				ry += 14;
			}
		}

		if (cfg != null) {
			ry += 8;
			var farIsles = cfg.resolveSecretFarIslands();
			if (!farIsles.isEmpty()) {
				g.text(font, "Horizon Chart:", rx, ry, 0xFF2B6F52, false); ry += 12;
				g.text(font, farIsles.size() + " distant landmass(es) rumored", rx, ry, 0xFF4A3725, false); ry += 11;
				g.text(font, "far beyond the main shore...", rx, ry, 0xFF66503A, false); ry += 14;
			}
			if (cfg.storylineEnabled()) {
				g.text(font, "✦ Chronicle Mode Active", rx, ry, 0xFF9E6B10, false);
			}
		}
	}

	private void drawResourceRow(GuiGraphicsExtractor g, int x, int y, int w, String label, int pct, int barCol) {
		g.text(font, label, x, y, 0xFF3E2D1D, false);
		String val = pct + "%";
		g.text(font, val, x + w - font.width(val), y, 0xFF3E2D1D, false);
		drawBar(g, x, y + 10, w, 6, pct, barCol);
	}

	private static void drawBar(GuiGraphicsExtractor g, int x, int y, int w, int h, int pct, int col) {
		g.fill(x, y, x + w, y + h, 0xFFCCB996);
		int fillW = Math.max(0, Math.min(w, (w * pct) / 100));
		if (fillW > 0) g.fill(x, y, x + fillW, y + h, col);
	}

	private String trimText(String text, int maxW) {
		if (font.width(text) <= maxW) return text;
		String s = text;
		while (s.length() > 4 && font.width(s + "…") > maxW) {
			s = s.substring(0, s.length() - 1);
		}
		return s + "…";
	}

	@Override
	public boolean isPauseScreen() { return false; }
}
