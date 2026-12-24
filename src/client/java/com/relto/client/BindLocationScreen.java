package com.relto.client;

import com.relto.registry.ReltoNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Clean 1-tap confirmation screen for binding a Blank Linking Book to the player's current coordinates.
 * Auto-populates a sensible label so Steam Deck players never need to open the virtual keyboard!
 */
public final class BindLocationScreen extends Screen {
	private final ReltoNetworking.OpenBindLocationPayload data;
	private EditBox labelBox;

	public BindLocationScreen(ReltoNetworking.OpenBindLocationPayload data) {
		super(Component.literal("Bind Linking Book"));
		this.data = data;
	}

	@Override
	protected void init() {
		clearWidgets();
		int w = 260, h = 148;
		int left = (width - w) / 2;
		int top = (height - h) / 2;

		labelBox = new EditBox(font, left + 18, top + 64, w - 36, 20, Component.literal("Link Label"));
		labelBox.setValue(data.defaultLabel());
		addRenderableWidget(labelBox);

		addRenderableWidget(Button.builder(Component.literal("§b✦ Bind to Current Location"), b -> {
			ClientPlayNetworking.send(new ReltoNetworking.BindLocationPayload(data.mainHand(), labelBox.getValue()));
			onClose();
		}).bounds(left + 18, top + 94, w - 36, 22).build());

		addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
			.bounds(left + 18, top + 120, w - 36, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int w = 260, h = 148;
		int left = (width - w) / 2;
		int top = (height - h) / 2;

		g.fill(left - 4, top - 4, left + w + 4, top + h + 4, 0xFF3E2918);
		g.fill(left, top, left + w, top + h, 0xFFF2E6CA);

		g.text(font, "Bind Linking Book", left + 18, top + 14, 0xFF2B1C10, false);
		g.text(font, "Realm: " + data.realmDisplay(), left + 18, top + 30, 0xFF4A3725, false);
		g.text(font, "Coords: (" + data.x() + ", " + data.y() + ", " + data.z() + ")", left + 18, top + 44, 0xFF66503A, false);

		super.extractRenderState(g);
	}

	@Override
	public boolean isPauseScreen() { return false; }
}
