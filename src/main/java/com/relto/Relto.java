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

		// 4. Server Lifecycle, Ticks, Extraction Tracking, Library Interactions & Commands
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
		registerLibraryInteractionCallbacks();
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, env) -> ReltoCommands.register(dispatcher));

		LOGGER.info("Relto initialized — Myst & Riven Ages ready for Minecraft 26.4.1!");
	}

	/**
	 * Seamless Myst Library Interactions across ALL storage/display blocks:
	 * - Bookstand: Sneak + Use ALWAYS removes the book (even while holding another item!).
	 * - Vanilla Lectern: Place ANY Relto book onto an empty lectern, Use to open/link directly, Sneak + Use to pick up!
	 * - Chiseled Bookshelf: Use a slot holding a Relto book to open/link directly without removing; Sneak + Use to take!
	 * - Item Frame / Glow Item Frame: Use a framed Relto book to open/link directly without removing!
	 */
	private static void registerLibraryInteractionCallbacks() {
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			if (player.isSpectator() || hand != net.minecraft.world.InteractionHand.MAIN_HAND) {
				return net.minecraft.world.InteractionResult.PASS;
			}
			var pos = hitResult.getBlockPos();
			var state = world.getBlockState(pos);
			var be = world.getBlockEntity(pos);
			var held = player.getItemInHand(hand);

			// 1. Relto Bookstand: Sneak + Use ALWAYS pops the book back to the player (never blocked by held item!)
			if (be instanceof ReltoBlocks.BookstandBlockEntity stand && stand.hasBook() && player.isShiftKeyDown()) {
				ReltoBlocks.BookstandBlock.tryTakeBook(world, pos, state, player, stand);
				return net.minecraft.world.InteractionResult.SUCCESS;
			}

			// 2. Vanilla Lectern: place Relto book, open/link directly on Use, or pick up on Sneak + Use!
			if (state.getBlock() instanceof net.minecraft.world.level.block.LecternBlock
				&& be instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern) {
				boolean hasBook = state.getValue(net.minecraft.world.level.block.LecternBlock.HAS_BOOK);
				if (!hasBook && com.relto.registry.BookDataHelper.isLinkableBook(held)) {
					if (!world.isClientSide()) {
						net.minecraft.world.level.block.LecternBlock.tryPlaceBook(player, world, pos, state, held);
					}
					return net.minecraft.world.InteractionResult.SUCCESS;
				}
				if (hasBook && com.relto.registry.BookDataHelper.isLinkableBook(lectern.getBook())) {
					if (!world.isClientSide() && player instanceof net.minecraft.server.level.ServerPlayer sp) {
						if (player.isShiftKeyDown()) {
							var taken = lectern.getBook().copyWithCount(1);
							lectern.setBook(net.minecraft.world.item.ItemStack.EMPTY);
							net.minecraft.world.level.block.LecternBlock.resetBookState(player, world, pos, state, false);
							if (!player.getInventory().add(taken)) {
								net.minecraft.world.Containers.dropItemStack(world, player.getX(), player.getY() + 0.5, player.getZ(), taken);
							}
							world.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_PICKUP, net.minecraft.sounds.SoundSource.BLOCKS, 0.85f, 1.1f);
						} else {
							AgeManager.openBookFromStack(sp, lectern.getBook());
						}
					}
					return net.minecraft.world.InteractionResult.SUCCESS;
				}
			}

			// 3. Vanilla Chiseled Bookshelf: Use slot directly to open & link without removing; Sneak + Use to take!
			if (state.getBlock() instanceof net.minecraft.world.level.block.ChiseledBookShelfBlock
				&& be instanceof net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity shelf) {
				int slot = com.relto.registry.BookDataHelper.computeChiseledSlot(hitResult, state);
				if (slot >= 0 && slot < shelf.getContainerSize()) {
					var stored = shelf.getItem(slot);
					if (!stored.isEmpty() && com.relto.registry.BookDataHelper.isLinkableBook(stored)) {
						if (!world.isClientSide() && player instanceof net.minecraft.server.level.ServerPlayer sp) {
							if (player.isShiftKeyDown()) {
								var taken = shelf.removeItem(slot, 1);
								if (!taken.isEmpty()) {
									if (!player.getInventory().add(taken)) {
										net.minecraft.world.Containers.dropItemStack(world, player.getX(), player.getY() + 0.5, player.getZ(), taken);
									}
									world.playSound(null, pos, net.minecraft.sounds.SoundEvents.CHISELED_BOOKSHELF_PICKUP, net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.0f);
								}
							} else {
								AgeManager.openBookFromStack(sp, stored);
							}
						}
						return net.minecraft.world.InteractionResult.SUCCESS;
					}
				}
			}
			return net.minecraft.world.InteractionResult.PASS;
		});

		// 4. Item Frame & Glow Item Frame: Use directly to open & link without removing or rotating!
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (player.isSpectator() || hand != net.minecraft.world.InteractionHand.MAIN_HAND || player.isShiftKeyDown()) {
				return net.minecraft.world.InteractionResult.PASS;
			}
			if (entity instanceof net.minecraft.world.entity.decoration.ItemFrame frame) {
				var framed = frame.getItem();
				if (!framed.isEmpty() && com.relto.registry.BookDataHelper.isLinkableBook(framed)) {
					if (!world.isClientSide() && player instanceof net.minecraft.server.level.ServerPlayer sp) {
						AgeManager.openBookFromStack(sp, framed);
					}
					return net.minecraft.world.InteractionResult.SUCCESS;
				}
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
