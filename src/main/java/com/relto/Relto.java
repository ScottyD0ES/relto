package com.relto;

import com.relto.gameplay.CollapseEngine;
import com.relto.registry.ReltoBlocks;
import com.relto.registry.ReltoCommands;
import com.relto.registry.ReltoItems;
import com.relto.registry.ReltoNetworking;
import com.relto.world.AgeChunkGenerator;
import com.relto.world.AgeManager;
import com.relto.world.ReltoChunkGenerator;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Relto implements ModInitializer {
	public static final String MOD_ID = "relto";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// 1. Register custom ChunkGenerators
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("relto_island"), ReltoChunkGenerator.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("age_generator"), AgeChunkGenerator.CODEC);

		// 2. Register Blocks, BlockEntities, Items, Creative Tab & Network Payloads
		ReltoBlocks.initialize();
		ReltoItems.initialize();
		ReltoNetworking.registerPayloadTypes();

		// 3. C2S Packet Receivers
		ServerPlayNetworking.registerGlobalReceiver(ReltoNetworking.CreateAgePayload.TYPE, (payload, ctx) -> {
			ctx.server().execute(() -> AgeManager.handleCreateAge(ctx.player(), payload));
		});
		ServerPlayNetworking.registerGlobalReceiver(ReltoNetworking.ReviseAgePayload.TYPE, (payload, ctx) -> {
			ctx.server().execute(() -> AgeManager.handleReviseAge(ctx.player(), payload));
		});
		ServerPlayNetworking.registerGlobalReceiver(ReltoNetworking.LinkRequestPayload.TYPE, (payload, ctx) -> {
			ctx.server().execute(() -> AgeManager.handleLinkRequest(ctx.player(), payload));
		});
		ServerPlayNetworking.registerGlobalReceiver(ReltoNetworking.BindLocationPayload.TYPE, (payload, ctx) -> {
			ctx.server().execute(() -> AgeManager.handleBindLocation(ctx.player(), payload));
		});
		ServerPlayNetworking.registerGlobalReceiver(ReltoNetworking.ToggleReltoPagePayload.TYPE, (payload, ctx) -> {
			ctx.server().execute(() -> AgeManager.handleToggleReltoPage(ctx.player(), payload.pageOrdinal()));
		});
		ServerPlayNetworking.registerGlobalReceiver(ReltoNetworking.QueryShelfBookPayload.TYPE, (payload, ctx) -> {
			ctx.server().execute(() -> AgeManager.handleQueryShelfBook(ctx.player(), payload));
		});

		// 4. Server Lifecycle, Ticks, Extraction Tracking & Commands
		ServerLifecycleEvents.SERVER_STARTED.register(AgeManager::onServerStarted);
		ServerTickEvents.END_SERVER_TICK.register(CollapseEngine::onServerTick);
		PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, be) -> {
			if (world instanceof ServerLevel sl && player instanceof net.minecraft.server.level.ServerPlayer sp) {
				CollapseEngine.onBlockBroken(sl, sp, pos, state);
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			var sp = handler.getPlayer();
			if (sp.level() instanceof ServerLevel sl) {
				AgeManager.syncAgeToPlayer(sp, sl, 0.0f);
			}
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, env) -> ReltoCommands.register(dispatcher));

		LOGGER.info("Relto initialized — Myst & Riven Ages ready for Minecraft 26.4.1!");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
