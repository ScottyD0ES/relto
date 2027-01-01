package com.relto.registry;

import com.mojang.brigadier.CommandDispatcher;
import com.relto.age.AgeEnums;
import com.relto.age.AgeState;
import com.relto.age.ReltoSavedData;
import com.relto.gameplay.CollapseEngine;
import com.relto.world.AgeManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.FloatArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

public final class ReltoCommands {
	private ReltoCommands() {}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("relto")
			.then(Commands.literal("go").executes(ctx -> {
				ServerPlayer player = ctx.getSource().getPlayerOrException();
				AgeManager.linkToRelto(player);
				return 1;
			}))
			.then(Commands.literal("rebuild_relto").executes(ctx -> {
				ServerLevel relto = ctx.getSource().getServer().getLevel(AgeManager.RELTO_DIM);
				if (relto == null) {
					ctx.getSource().sendFailure(Component.literal("Relto Sanctuary dimension is not loaded."));
					return 0;
				}
				com.relto.world.ReltoSanctuaryBuilder.buildSanctuaryResidence(relto);
				ReltoSavedData data = ReltoSavedData.get(ctx.getSource().getServer());
				if (data.isReltoPageEnabled(AgeEnums.ReltoPageType.PAGE_OF_GARDEN_ISLE)) {
					com.relto.world.AgeStructureGenerator.buildGardenIsleWithTaperedPass(relto);
				}
				ctx.getSource().sendSuccess(() -> Component.literal("§b✦ Rebuilt the Relto Sanctuary Residence, 4 Gazebos & Courtyard Gardens!"), false);
				return 1;
			}))
			.then(Commands.literal("age")
				.then(Commands.literal("list").executes(ctx -> {
					ReltoSavedData data = ReltoSavedData.get(ctx.getSource().getServer());
					if (data.getAllAges().isEmpty()) {
						ctx.getSource().sendSuccess(() -> Component.literal("§7No Ages have been written yet."), false);
						return 1;
					}
					for (AgeState age : data.getAllAges()) {
						String st = age.isCollapsed() ? "§cCOLLAPSED" : String.format("§a%.1f%% (%s)", age.getStability(), age.getCurrentSeason().displayName);
						ctx.getSource().sendSuccess(() -> Component.literal("§6#" + age.getAgeId() + " §f" + age.getConfig().name() + " §7— " + st), false);
					}
					return 1;
				}))
				.then(Commands.literal("info").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					Optional<AgeState> opt = AgeManager.getAgeForLevel((ServerLevel) p.level());
					if (opt.isEmpty()) {
						ctx.getSource().sendSuccess(() -> Component.literal("§7You are not currently inside a written Age."), false);
						return 0;
					}
					AgeState st = opt.get();
					ctx.getSource().sendSuccess(() -> Component.literal(
						"§6Age #" + st.getAgeId() + " — " + st.getConfig().name()
						+ "\n§7Style: §f" + st.getConfig().worldStyle().displayName
						+ " | §7Scope: §f" + st.getConfig().worldScope().displayName
						+ " | §7Biome: §f" + st.getConfig().primaryBiome().displayName
						+ "\n§7Stability: §e" + String.format("%.1f%% (%s)", st.getStability(), st.getCollapseStage().displayName)
						+ " | §7Season: §d" + st.getCurrentSeason().displayName
						+ " | §7Weather: §b" + st.getActiveWeather().displayName
						+ " | §7Suns/Moons: §f" + st.getConfig().resolvedSuns() + "/" + st.getConfig().resolvedMoons()
					), false);
					return 1;
				}))
				.then(Commands.literal("stability")
					.then(Commands.argument("percent", FloatArgument.floatArg(0.0f, 100.0f)).executes(ctx -> {
						ServerPlayer p = ctx.getSource().getPlayerOrException();
						ServerLevel sl = (ServerLevel) p.level();
						Optional<AgeState> opt = AgeManager.getAgeForLevel(sl);
						if (opt.isEmpty()) return 0;
						float val = FloatArgument.getFloat(ctx, "percent");
						AgeState st = opt.get();
						st.setStability(val);
						ReltoSavedData.get(sl.getServer()).setDirty();
						AgeManager.syncAgeToPlayer(p, sl, val < 50.0f ? 0.6f : 0.0f);
						ctx.getSource().sendSuccess(() -> Component.literal("§eSet Age stability to " + val + "% (" + st.getCollapseStage().displayName + ")"), false);
						if (st.isCollapsed()) {
							AgeManager.collapseAndPurgeAge(sl.getServer(), st);
						}
						return 1;
					})))
				.then(Commands.literal("season")
					.then(Commands.argument("season", StringArgument.word()).executes(ctx -> {
						ServerPlayer p = ctx.getSource().getPlayerOrException();
						ServerLevel sl = (ServerLevel) p.level();
						Optional<AgeState> opt = AgeManager.getAgeForLevel(sl);
						if (opt.isEmpty()) return 0;
						String s = StringArgument.getString(ctx, "season").toUpperCase();
						AgeEnums.Season season = AgeEnums.Season.valueOf(s);
						opt.get().setSeason(season);
						ReltoSavedData.get(sl.getServer()).setDirty();
						AgeManager.syncAgeToPlayer(p, sl, 0.0f);
						ctx.getSource().sendSuccess(() -> Component.literal("§dSeason shifted to " + season.displayName), false);
						return 1;
					})))
				.then(Commands.literal("fissure").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					ServerLevel sl = (ServerLevel) p.level();
					CollapseEngine.spawnFissureInFrontOf(sl, p, 14);
					ctx.getSource().sendSuccess(() -> Component.literal("§b✦ A Star Fissure tears open ahead of you!"), false);
					return 1;
				}))
				.then(Commands.literal("purge")
					.then(Commands.argument("ageId", IntegerArgument.integer(1)).executes(ctx -> {
						int id = IntegerArgument.getInteger(ctx, "ageId");
						ReltoSavedData data = ReltoSavedData.get(ctx.getSource().getServer());
						Optional<AgeState> opt = data.getAge(id);
						if (opt.isEmpty()) {
							ctx.getSource().sendFailure(Component.literal("No Age with ID #" + id));
							return 0;
						}
						AgeManager.collapseAndPurgeAge(ctx.getSource().getServer(), opt.get());
						ctx.getSource().sendSuccess(() -> Component.literal("§cPurged Age #" + id + " from memory and disk."), false);
						return 1;
					})))
			)
		);
	}
}
