package com.relto.client.mixin;

import com.relto.age.AgeEnums;
import com.relto.client.ClientAgeTracker;
import com.relto.registry.BookDataHelper;
import com.relto.registry.ReltoBlocks;
import com.relto.registry.ReltoItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders three subtle, controller-friendly Myst HUD layers:
 * 1. Shimmering Linking Flash when stepping through a Linking Panel
 * 2. Cinematic Arrival & First-Discovery Title Banners
 * 3. Living Bookstand Nameplate tooltip when browsing books in your Relto library!
 */
@Mixin(Hud.class)
public abstract class HudOverlayMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void relto$renderMystHudOverlays(GuiGraphicsExtractor g, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		Font font = mc.font;
		int sw = mc.getWindow().getGuiScaledWidth();
		int sh = mc.getWindow().getGuiScaledHeight();

		// 1. Living Bookstand Library Nameplate (when looking at an occupied Bookstand with no open GUI!)
		if (mc.gui.screen() == null && mc.hitResult instanceof BlockHitResult bhr) {
			if (mc.level.getBlockEntity(bhr.getBlockPos()) instanceof ReltoBlocks.BookstandBlockEntity be && be.hasBook()) {
				ItemStack book = be.getBook();
				String title;
				String tag;
				int titleCol;
				if (book.is(ReltoItems.RELTO_BOOK)) {
					title = "Relto Sanctuary";
					tag = "Permanent Floating Island";
					titleCol = 0xFF7CE8FF;
				} else if (book.is(ReltoItems.OVERWORLD_BOOK)) {
					title = "The Overworld";
					tag = "Returns to Last Footsteps";
					titleCol = 0xFF88EE88;
				} else if (BookDataHelper.isCollapsed(book)) {
					title = BookDataHelper.getTitle(book);
					tag = "Shattered — Collapsed into Star Fissure";
					titleCol = 0xFFFF6666;
				} else {
					title = BookDataHelper.getTitle(book);
					AgeEnums.LostAgePreset lost = BookDataHelper.getLostAgePreset(book);
					if (lost != AgeEnums.LostAgePreset.NONE) {
						tag = "✦ Mythic Lost Age • " + lost.subtitle;
						titleCol = 0xFF66F0FF;
					} else if (book.is(ReltoItems.LINKING_BOOK)) {
						tag = "Location Linking Book";
						titleCol = 0xFFE0A8FF;
					} else {
						tag = "Descriptive Book • Arrival Dais";
						titleCol = 0xFFFFD878;
					}
				}
				String hint = "[Use] Open   •   [Sneak + Use] Pick Up";
				int boxW = Math.max(font.width(title), Math.max(font.width(tag), font.width(hint))) + 18;
				int bx = (sw - boxW) / 2;
				int by = sh / 2 + 16;

				g.fill(bx - 1, by - 1, bx + boxW + 1, by + 38, 0xCC9C7C46);
				g.fill(bx, by, bx + boxW, by + 37, 0xCC16121A);
				g.text(font, title, (sw - font.width(title)) / 2, by + 4, titleCol, true);
				g.text(font, tag, (sw - font.width(tag)) / 2, by + 15, 0xFFD8D0C0, false);
				g.text(font, hint, (sw - font.width(hint)) / 2, by + 26, 0xFF9EA6B2, false);
			}
		}

		// 2. Cinematic Arrival & First-Discovery Title Banner
		if (ClientAgeTracker.hasActiveBanner()) {
			float alpha = ClientAgeTracker.getBannerAlpha();
			int a = Math.max(8, Math.min(255, (int) (alpha * 255.0f)));
			String title = ClientAgeTracker.getBannerTitle();
			String sub = ClientAgeTracker.getBannerSubtitle();
			int accent = (a << 24) | (ClientAgeTracker.getBannerAccentRgb() & 0xFFFFFF);
			int subCol = (a << 24) | 0xE6DFD2;
			int bgCol = ((int) (alpha * 155.0f) << 24) | 0x100E16;

			int bw = Math.max(font.width(title), font.width(sub)) + 38;
			int bx = (sw - bw) / 2;
			int by = Math.max(18, sh / 8);

			g.fill(bx, by, bx + bw, by + 34, bgCol);
			g.fill(bx, by, bx + bw, by + 1, accent);
			g.fill(bx, by + 33, bx + bw, by + 34, accent);
			g.text(font, title, (sw - font.width(title)) / 2, by + 7, accent, true);
			g.text(font, sub, (sw - font.width(sub)) / 2, by + 20, subCol, false);
		}

		// 3. Shimmering Myst Linking Flash!
		float flash = ClientAgeTracker.getLinkingFlashAlpha();
		if (flash > 0.01f) {
			int fa = Math.max(0, Math.min(230, (int) (flash * 255.0f)));
			g.fill(0, 0, sw, sh, (fa << 24) | 0xF4F8FF);
		}
	}
}
