package com.relto.registry;

import com.relto.Relto;
import com.relto.age.AgeEnums;
import com.relto.age.AgeState;
import com.relto.age.ReltoSavedData;
import com.relto.world.AgeManager;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

public final class ReltoItems {
	public static final Item RELTO_BOOK = registerItem("relto_book",
		props -> new LinkBookItem(props.stacksTo(1), LinkKind.RELTO));

	public static final Item OVERWORLD_BOOK = registerItem("overworld_book",
		props -> new LinkBookItem(props.stacksTo(1), LinkKind.OVERWORLD));

	public static final Item BLANK_DESCRIPTIVE_BOOK = registerItem("blank_descriptive_book",
		props -> new BlankDescriptiveBookItem(props.stacksTo(16)));

	public static final Item DESCRIPTIVE_BOOK = registerItem("descriptive_book",
		props -> new LinkBookItem(props.stacksTo(1), LinkKind.DESCRIPTIVE));

	public static final Item BLANK_LINKING_BOOK = registerItem("blank_linking_book",
		props -> new BlankLinkingBookItem(props.stacksTo(16)));

	public static final Item LINKING_BOOK = registerItem("linking_book",
		props -> new LinkBookItem(props.stacksTo(1), LinkKind.LOCATION));

	public static final Item SEISMOGRAPH_RESONATOR = registerItem("seismograph_resonator",
		props -> new SeismographResonatorItem(props.stacksTo(1)));

	public static final Item STABILIZER_CRYSTAL = registerItem("stabilizer_crystal",
		props -> new StabilizerCrystalItem(props.stacksTo(16)));

	public static final Item RELTO_PAGE = registerItem("relto_page",
		props -> new ReltoPageItem(props.stacksTo(1)));

	public static final Item BOOKSTAND_ITEM = registerItem("bookstand",
		props -> new BlockItem(ReltoBlocks.BOOKSTAND, props));

	public static final Item OFFERING_SHRINE_ITEM = registerItem("offering_shrine",
		props -> new BlockItem(ReltoBlocks.OFFERING_SHRINE, props));

	public static final CreativeModeTab RELTO_TAB = Registry.register(
		BuiltInRegistries.CREATIVE_MODE_TAB,
		Relto.id("relto_tab"),
		FabricCreativeModeTab.builder()
			.icon(() -> new ItemStack(RELTO_BOOK))
			.title(Component.literal("Relto"))
			.displayItems((params, output) -> {
				output.accept(RELTO_BOOK);
				output.accept(OVERWORLD_BOOK);
				output.accept(BLANK_DESCRIPTIVE_BOOK);
				output.accept(BLANK_LINKING_BOOK);
				output.accept(BOOKSTAND_ITEM);
				output.accept(SEISMOGRAPH_RESONATOR);
				output.accept(STABILIZER_CRYSTAL);
				output.accept(OFFERING_SHRINE_ITEM);
				for (AgeEnums.ReltoPageType page : AgeEnums.ReltoPageType.values()) {
					output.accept(BookDataHelper.createReltoPage(page));
				}
			})
			.build()
	);

	private ReltoItems() {}

	public static void initialize() {}

	private static <T extends Item> T registerItem(String name, Function<Item.Properties, T> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Relto.id(name));
		T item = factory.apply(new Item.Properties().setId(key));
		return Registry.register(BuiltInRegistries.ITEM, key, item);
	}

	public enum LinkKind { RELTO, OVERWORLD, DESCRIPTIVE, LOCATION }

	public static final class LinkBookItem extends Item {
		public final LinkKind kind;

		public LinkBookItem(Properties props, LinkKind kind) {
			super(props);
			this.kind = kind;
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				AgeManager.openBookFromStack(sp, stack);
			}
			return InteractionResult.SUCCESS;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tips, TooltipFlag flag) {
			switch (kind) {
				case RELTO -> tips.accept(Component.literal("Links to your permanent floating Relto sanctuary").withStyle(ChatFormatting.AQUA));
				case OVERWORLD -> tips.accept(Component.literal("Returns you to your last location in the Overworld").withStyle(ChatFormatting.GREEN));
				case DESCRIPTIVE -> {
					if (BookDataHelper.isCollapsed(stack)) {
						tips.accept(Component.literal("Collapsed into the Star Fissure").withStyle(ChatFormatting.DARK_RED));
					} else {
						AgeEnums.LostAgePreset lost = BookDataHelper.getLostAgePreset(stack);
						if (lost != AgeEnums.LostAgePreset.NONE) {
							tips.accept(Component.literal("✦ Mythic Lost Age — Discovered in an Ancient Vault").withStyle(ChatFormatting.AQUA));
							tips.accept(Component.literal(lost.subtitle).withStyle(ChatFormatting.GOLD));
						} else {
							tips.accept(Component.literal("Descriptive Book — Links to Arrival Dais (0, Y, 0)").withStyle(ChatFormatting.GOLD));
						}
					}
				}
				case LOCATION -> {
					if (BookDataHelper.isCollapsed(stack)) {
						tips.accept(Component.literal("Collapsed — Link Severed").withStyle(ChatFormatting.DARK_RED));
					} else {
						tips.accept(Component.literal("Location Linking Book — " + BookDataHelper.getDimensionId(stack)).withStyle(ChatFormatting.LIGHT_PURPLE));
					}
				}
			}
		}
	}

	public static final class BlankDescriptiveBookItem extends Item {
		public BlankDescriptiveBookItem(Properties props) { super(props); }

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				AgeManager.openBookBuilder(sp, hand == InteractionHand.MAIN_HAND);
			}
			return InteractionResult.SUCCESS;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tips, TooltipFlag flag) {
			tips.accept(Component.literal("Open to write a brand-new Age shaped by your surroundings").withStyle(ChatFormatting.GRAY));
		}
	}

	public static final class BlankLinkingBookItem extends Item {
		public BlankLinkingBookItem(Properties props) { super(props); }

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				AgeManager.openBindLocation(sp, hand == InteractionHand.MAIN_HAND);
			}
			return InteractionResult.SUCCESS;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tips, TooltipFlag flag) {
			tips.accept(Component.literal("Use to bookmark your exact current spot for quick return").withStyle(ChatFormatting.GRAY));
		}
	}

	public static final class StabilizerCrystalItem extends Item {
		public StabilizerCrystalItem(Properties props) { super(props); }

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				Optional<AgeState> opt = AgeManager.getAgeForLevel(sl);
				if (opt.isEmpty()) {
					sp.sendSystemMessage(Component.literal("§7[Stabilizer] §fUse this crystal inside a written Age to mend its failing Stability."));
					return InteractionResult.FAIL;
				}
				AgeState age = opt.get();
				if (age.getStability() >= 99.5f) {
					sp.sendSystemMessage(Component.literal("§a[Stabilizer] §f" + age.getConfig().name() + " is already at full Stability (100%)."));
					return InteractionResult.FAIL;
				}
				float before = age.getStability();
				age.setStability(Math.min(100.0f, before + 35.0f));
				ReltoSavedData.get(sl.getServer()).setDirty();
				if (!sp.getAbilities().instabuild) {
					stack.shrink(1);
				}
				sl.playSound(null, sp.blockPosition(), net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS, 0.9f, 1.3f);
				sl.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1.2, sp.getZ(), 28, 0.8, 0.8, 0.8, 0.06);
				AgeManager.syncAgeToPlayer(sp, sl, 0.0f);
				sp.sendSystemMessage(Component.literal(
					"§b✦ [Stabilizer] §fResonant crystal mended §e" + age.getConfig().name()
					+ "§f! Stability: §a" + String.format("%.1f%%", before) + " → " + String.format("%.1f%%", age.getStability())
				));
			}
			return InteractionResult.SUCCESS;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tips, TooltipFlag flag) {
			tips.accept(Component.literal("Rare vault relic — Restores +35% Stability to a decaying Age").withStyle(ChatFormatting.AQUA));
		}
	}

	public static final class ReltoPageItem extends Item {
		public ReltoPageItem(Properties props) { super(props); }

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				AgeEnums.ReltoPageType page = BookDataHelper.getReltoPageType(stack);
				AgeManager.unlockReltoPage(sp, page);
				if (!sp.getAbilities().instabuild) {
					stack.shrink(1);
				}
			}
			return InteractionResult.SUCCESS;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tips, TooltipFlag flag) {
			AgeEnums.ReltoPageType page = BookDataHelper.getReltoPageType(stack);
			tips.accept(Component.literal("✦ Uru Relto Page — Right-click to bind into your Relto Book").withStyle(ChatFormatting.GOLD));
			tips.accept(Component.literal(page.description).withStyle(ChatFormatting.AQUA));
		}
	}

	public static final class SeismographResonatorItem extends Item {
		public SeismographResonatorItem(Properties props) { super(props); }

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				Optional<AgeState> opt = AgeManager.getAgeForLevel(sl);
				if (opt.isEmpty()) {
					if (AgeManager.isRelto(sl)) {
						sp.sendSystemMessage(Component.literal("§b[Resonator] §fRelto Sanctuary — §aImmortal & Unchanging §7(Compass: Nowhere)"));
					} else {
						sp.sendSystemMessage(Component.literal("§7[Resonator] §fStable primordial realm (" + sl.dimension().identifier() + ")"));
					}
				} else {
					AgeState state = opt.get();
					AgeEnums.CollapseStage stage = state.getCollapseStage();
					String color = switch (stage) {
						case STABLE -> "§a";
						case STRAINED -> "§e";
						case FRACTURING -> "§6";
						case CRITICAL, COLLAPSED -> "§c";
					};
					sp.sendSystemMessage(Component.literal(
						"§b[Resonator] §f" + state.getConfig().name()
						+ " | Stability: " + color + String.format("%.1f%% (%s)", state.getStability(), stage.displayName)
						+ " §f| Season: §d" + state.getCurrentSeason().displayName
						+ " §f| Weather: §7" + state.getActiveWeather().displayName
					));
					var tribes = state.getConfig().resolveTribes();
					for (var t : tribes) {
						int stand = state.getTribeStanding(t.tribeId());
						String label = stand >= 60 ? "§aRevered" : (stand >= 20 ? "§eFriendly" : (stand < -10 ? "§cHostile" : "§7Wary"));
						sp.sendSystemMessage(Component.literal(
							"  §7• " + t.name() + " §f(" + t.emblem().displayName + ") — Standing: " + label + " §8(" + stand + ")"
						));
					}
					if (state.getConfig().resolveMajorDiscovery() != null) {
						sp.sendSystemMessage(Component.literal("  §d✦ Faint ancient resonance detected somewhere in this Age... (Search ruins or shrines for clues!)"));
					}
				}
			}
			return InteractionResult.SUCCESS;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tips, TooltipFlag flag) {
			tips.accept(Component.literal("Reads an Age's Stability, Season, Weather, and Tribe Standing").withStyle(ChatFormatting.GRAY));
		}
	}
}
