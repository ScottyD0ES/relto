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
 * Myst-style Bound Book screen for Relto Book, Overworld Book, Descriptive Books, and Location Linking Books.
 * Displays Age chronicle/stability on the left page and an interactive animated Linking Panel on the right page!
 */
public final class LinkingBookScreen extends Screen {
	private final ReltoNetworking.OpenLinkingBookPayload data;

	public LinkingBookScreen(ReltoNetworking.OpenLinkingBookPayload data) {
		super(Component.literal(data.title()));
		this.data = data;
	}

	@Override
	protected void init() {
		clearWidgets();
		int bookW = Math.min(width - 20, 380);
		int bookH = Math.min(height - 20, 210);
		int left = (width - bookW) / 2;
		int top = (height - bookH) / 2;
		int halfW = bookW / 2;

		int rx = left + halfW + 14;
		int rw = halfW - 28;

		// Big, controller-friendly Link button right below the animated Linking Panel!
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
		).bounds(rx, top + bookH - 54, rw, 22).build();
		linkBtn.active = !data.collapsed();
		addRenderableWidget(linkBtn);

		addRenderableWidget(Button.builder(Component.literal("Close Book"), b -> onClose())
			.bounds(rx, top + bookH - 28, rw, 20).build());

		// Uru-style Relto Page toggles directly inside your Relto Book!
		if (data.linkKindOrdinal() == 0) {
			int lx = left + 12;
			int lw = halfW - 24;
			int py = top + 92;
			for (ReltoPageType page : ReltoPageType.values()) {
				if (ClientAgeTracker.isReltoPageUnlocked(page)) {
					boolean on = ClientAgeTracker.isReltoPageEnabled(page);
					String shortName = page.title.replace("Relto Page: ", "");
					String label = (on ? "§a✓ " : "§7○ ") + shortName;
					addRenderableWidget(Button.builder(Component.literal(label), b -> {
						ClientPlayNetworking.send(new ReltoNetworking.ToggleReltoPagePayload(page.ordinal()));
						onClose();
					}).bounds(lx, py, lw, 18).build());
					py += 20;
				}
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int bookW = Math.min(width - 20, 380);
		int bookH = Math.min(height - 20, 210);
		int left = (width - bookW) / 2;
		int top = (height - bookH) / 2;
		int halfW = bookW / 2;

		// Leather cover + warm parchment spread
		int coverCol = data.collapsed() ? 0xFF21161C : (data.linkKindOrdinal() == 0 ? 0xFF1C355E : 0xFF3E2918);
		g.fill(left - 5, top - 5, left + bookW + 5, top + bookH + 5, coverCol);
		g.fill(left - 2, top - 2, left + bookW + 2, top + bookH + 2, 0xFF8C6B3F);
		g.fill(left, top, left + halfW - 1, top + bookH, 0xFFF3E7CC);
		g.fill(left + halfW + 1, top, left + bookW, top + bookH, 0xFFEDE0C0);
		g.fill(left + halfW - 1, top, left + halfW + 1, top + bookH, 0xFF6B4C2A);

		// Left Page: Chronicle & Live World Info
		int lx = left + 14;
		int ly = top + 16;
		g.text(font, data.title(), lx, ly, 0xFF2B1C10, false);
		g.fill(lx, ly + 12, left + halfW - 14, ly + 13, 0xFFB8A27A);

		int lineY = ly + 22;
		if (data.linkKindOrdinal() == 0) {
			g.text(font, "Your permanent floating", lx, lineY, 0xFF4A3725, false);
			g.text(font, "sanctuary above the clouds.", lx, lineY + 12, 0xFF4A3725, false);
			g.text(font, "Safe from collapse & mobs.", lx, lineY + 28, 0xFF2B6F52, false);
			if (ClientAgeTracker.getReltoUnlockedMask() != 0) {
				g.text(font, "Bound Relto Pages:", lx, lineY + 42, 0xFF6B4C2A, false);
			} else {
				g.text(font, "Find Relto Pages in ruins", lx, lineY + 52, 0xFF7A6852, false);
				g.text(font, "to unlock island upgrades!", lx, lineY + 64, 0xFF7A6852, false);
			}
		} else if (data.linkKindOrdinal() == 1) {
			g.text(font, "Returns you to your last", lx, lineY, 0xFF4A3725, false);
			g.text(font, "location in the Overworld.", lx, lineY + 12, 0xFF4A3725, false);
		} else if (data.collapsed()) {
			g.text(font, "This Age has collapsed into", lx, lineY, 0xFF8F1E28, false);
			g.text(font, "the Star Fissure forever.", lx, lineY + 12, 0xFF8F1E28, false);
		} else {
			AgeConfig cfg = data.config();
			Season season = Season.byOrdinal(data.seasonOrdinal());
			CollapseStage stage = CollapseStage.fromStability(data.stability());
			if (cfg != null) {
				g.text(font, "Style: " + cfg.worldStyle().displayName, lx, lineY, 0xFF4A3725, false);
				g.text(font, "Biome: " + cfg.primaryBiome().displayName, lx, lineY + 14, 0xFF4A3725, false);
				g.text(font, "Season: " + season.displayName, lx, lineY + 28, 0xFF3E4B78, false);
				g.text(font, "Suns/Moons: " + cfg.resolvedSuns() + " / " + cfg.resolvedMoons(), lx, lineY + 42, 0xFF4A3725, false);
				g.text(font, "People: " + cfg.indigenousType().displayName, lx, lineY + 56, 0xFF4A3725, false);
			}
			int sCol = data.stability() >= 75 ? 0xFF247A3E : (data.stability() >= 50 ? 0xFFA66F1A : 0xFFB82424);
			g.text(font, "Stability: " + Math.round(data.stability()) + "% (" + stage.displayName + ")", lx, lineY + 76, sCol, false);
			if (data.hasExplicitPos()) {
				g.text(font, String.format("Spot: (%d, %d, %d)", (int) data.x(), (int) data.y(), (int) data.z()), lx, lineY + 92, 0xFF66503A, false);
			} else {
				g.text(font, "Arrival: Dais (0, Y, 0)", lx, lineY + 92, 0xFF66503A, false);
			}
		}

		// Right Page: Live Animated Linking Panel!
		int px = left + halfW + 16;
		int py = top + 18;
		int pw = halfW - 32;
		int ph = bookH - 84;
		LinkingPanelRenderer.drawPanel(
			g, px, py, pw, ph,
			data.linkKindOrdinal(), data.config(), Season.byOrdinal(data.seasonOrdinal()),
			data.stability(), data.collapsed(), ClientAgeTracker.getAnimTicks()
		);

		super.extractRenderState(g);
	}

	@Override
	public boolean isPauseScreen() { return false; }
}
