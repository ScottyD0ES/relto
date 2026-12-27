package com.relto.client;

import com.relto.registry.ReltoNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class ReltoClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(ReltoNetworking.AgeSyncPayload.TYPE, (payload, ctx) -> {
			ctx.client().execute(() -> ClientAgeTracker.applySync(payload));
		});

		ClientPlayNetworking.registerGlobalReceiver(ReltoNetworking.OpenBookBuilderPayload.TYPE, (payload, ctx) -> {
			ctx.client().execute(() -> ctx.client().gui.setScreen(new BookBuilderScreen(payload)));
		});

		ClientPlayNetworking.registerGlobalReceiver(ReltoNetworking.OpenLinkingBookPayload.TYPE, (payload, ctx) -> {
			ctx.client().execute(() -> ctx.client().gui.setScreen(new LinkingBookScreen(payload)));
		});

		ClientPlayNetworking.registerGlobalReceiver(ReltoNetworking.OpenBindLocationPayload.TYPE, (payload, ctx) -> {
			ctx.client().execute(() -> ctx.client().gui.setScreen(new BindLocationScreen(payload)));
		});

		ClientPlayNetworking.registerGlobalReceiver(ReltoNetworking.BannerPayload.TYPE, (payload, ctx) -> {
			ctx.client().execute(() -> ClientAgeTracker.triggerBanner(payload));
		});

		ClientPlayNetworking.registerGlobalReceiver(ReltoNetworking.ShelfBookInfoPayload.TYPE, (payload, ctx) -> {
			ctx.client().execute(() -> ClientAgeTracker.applyShelfBookInfo(payload));
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> ClientAgeTracker.tickClient());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientAgeTracker.reset());
	}
}