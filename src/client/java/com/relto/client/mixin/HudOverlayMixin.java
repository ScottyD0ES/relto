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

		// 1. Living Library Nameplate (Bookstands, Chiseled Bookshelf Slots, Vanilla Lecterns, and Item Frames!)
		if (mc.gui.screen() == null) {
			if (mc.hitResult instanceof BlockHitResult bhr) {
				var pos = bhr.getBlockPos();
				var state = mc.level.getBlockState(pos);
				var be = mc.level.getBlockEntity(pos);
				if (be instanceof ReltoBlocks.BookstandBlockEntity stand && stand.hasBook()) {
					renderBookCard(g, font, sw, sh, stand.getBook(), "[Use] Open   •   [Sneak + Use] Pick Up");
				} else if (state.getBlock() instanceof net.minecraft.world.level.block.ChiseledBookShelfBlock shelfBlock) {
					int slot = computeChiseledSlot(bhr, state);
					if (slot >= 0) {
						var info = ClientAgeTracker.getOrQueryShelfBook(pos, slot);
						if (info != null && info.hasBook()) {
							renderRawCard(g, font, sw, sh, info.title(), info.subtitle(), info.hint(), info.titleRgb());
						}
					}
				} else if (be instanceof net.minecraft.world.level.block.entity.LecternBlockEntity) {
					var info = ClientAgeTracker.getOrQueryShelfBook(pos, 0);
					if (info != null && info.hasBook()) {
						renderRawCard(g, font, sw, sh, info.title(), info.subtitle(), info.hint(), info.titleRgb());
					}
				}
			} else if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult ehr
				&& ehr.getEntity() instanceof net.minecraft.world.entity.decoration.ItemFrame frame) {
				ItemStack framed = frame.getItem();
				if (!framed.isEmpty() && BookDataHelper.isLinkableBook(framed)) {
					renderBookCard(g, font, sw, sh, framed, "Item Frame Display");
				}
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

	private static void renderBookCard(GuiGraphicsExtractor g, Font font, int sw, int sh, ItemStack book, String hint) {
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
		renderRawCard(g, font, sw, sh, title, tag, hint, titleCol);
	}

	private static void renderRawCard(GuiGraphicsExtractor g, Font font, int sw, int sh, String title, String tag, String hint, int titleCol) {
		int boxW = Math.max(font.width(title), Math.max(font.width(tag), font.width(hint))) + 18;
		int bx = (sw - boxW) / 2;
		int by = sh / 2 + 16;

		g.fill(bx - 1, by - 1, bx + boxW + 1, by + 38, 0xCC9C7C46);
		g.fill(bx, by, bx + boxW, by + 37, 0xCC16121A);
		g.text(font, title, (sw - font.width(title)) / 2, by + 4, titleCol, true);
		g.text(font, tag, (sw - font.width(tag)) / 2, by + 15, 0xFFD8D0C0, false);
		g.text(font, hint, (sw - font.width(hint)) / 2, by + 26, 0xFF9EA6B2, false);
	}

	/**
	 * Maps crosshair hit coordinates on the front face of a vanilla Chiseled Bookshelf to exact slot 0..5.
	 */
	private static int computeChiseledSlot(BlockHitResult bhr, net.minecraft.world.level.block.state.BlockState state) {
		net.minecraft.core.Direction facing = state.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
		if (bhr.getDirection() != facing) return -1;
		var pos = bhr.getBlockPos();
		double lx = bhr.getLocation().x - pos.getX();
		double ly = bhr.getLocation().y - pos.getY();
		double lz = bhr.getLocation().z - pos.getZ();
		double u = switch (facing) {
			case NORTH -> 1.0 - lx;
			case SOUTH -> lx;
			case WEST -> lz;
			case EAST -> 1.0 - lz;
			default -> 0.5;
		};
		int row = (ly >= 0.5) ? 0 : 1;
		int col = Math.max(0, Math.min(2, (int) Math.floor(u * 3.0)));
		return row * 3 + col;
	}
}
