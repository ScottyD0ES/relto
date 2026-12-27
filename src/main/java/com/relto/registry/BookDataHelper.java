package com.relto.registry;

import com.relto.Relto;
import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.Optional;

/**
 * Utility for reading/writing bound Age and Linking coordinates stored inside Book ItemStacks,
 * and assigning world-matched book cover models via DataComponents.ITEM_MODEL.
 */
public final class BookDataHelper {
	private BookDataHelper() {}

	public static final String KEY_AGE_ID = "relto_age_id";
	public static final String KEY_TITLE = "relto_title";
	public static final String KEY_DIM = "relto_dim";
	public static final String KEY_X = "relto_x";
	public static final String KEY_Y = "relto_y";
	public static final String KEY_Z = "relto_z";
	public static final String KEY_YAW = "relto_yaw";
	public static final String KEY_PITCH = "relto_pitch";
	public static final String KEY_HAS_POS = "relto_has_pos";
	public static final String KEY_COLLAPSED = "relto_collapsed";
	public static final String KEY_LOST_PRESET = "relto_lost_preset";
	public static final String KEY_RELTO_PAGE = "relto_page_type";

	public static CompoundTag getTag(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? new CompoundTag() : data.copyTag();
	}

	public static void setTag(ItemStack stack, CompoundTag tag) {
		CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
	}

	/**
	 * Resolves a distinct, art-directed book cover variant based on the world's makeup (or bespoke Lost Age cover)!
	 */
	public static Identifier resolveBookCoverModel(AgeConfig cfg) {
		if (cfg == null) return Relto.id("descriptive_book");
		if (cfg.isLostAge()) {
			return Relto.id(cfg.lostAgePreset().coverModel);
		}
		if (cfg.worldStyle() == WorldStyle.END && cfg.primaryBiome() != PrimaryBiome.VIOLET_CANOPY && cfg.primaryBiome() != PrimaryBiome.LUMINOUS_GLADE) {
			return Relto.id("descriptive_book_end");
		}
		if (cfg.worldStyle() == WorldStyle.NETHER && cfg.primaryBiome() != PrimaryBiome.RED_WASTELAND) {
			return Relto.id("descriptive_book_volcanic");
		}
		return switch (cfg.primaryBiome()) {
			case LUSH_FOREST -> cfg.landscapeDrift() >= 55 ? Relto.id("descriptive_book_cobalt") : Relto.id("descriptive_book_lush");
			case HIGHLAND_PEAKS -> Relto.id("descriptive_book_highland");
			case AMBER_CANOPY -> Relto.id("descriptive_book_amber");
			case CRIMSON_SAVANNA -> Relto.id("descriptive_book_crimson");
			case LUMINOUS_GLADE -> Relto.id("descriptive_book_luminous");
			case VIOLET_CANOPY -> Relto.id("descriptive_book_violet");
			case RED_WASTELAND -> Relto.id("descriptive_book_mars");
			case GLACIAL_TUNDRA -> Relto.id("descriptive_book_glacial");
			case VOLCANIC_ASH -> Relto.id("descriptive_book_volcanic");
			case OPEN_MEADOW -> Relto.id("descriptive_book_meadow");
			case GOLDEN_DESERT -> Relto.id("descriptive_book_desert");
			case STONY_BARRENS -> Relto.id("descriptive_book_barrens");
			case CRIMSON_SPIRES -> Relto.id("descriptive_book_crimson_spires");
			case SPIRAL_FEN -> Relto.id("descriptive_book_spiral_fen");
			case ROSE_CHASM -> Relto.id("descriptive_book_rose_chasm");
			case KADISH_TITANWOOD -> Relto.id("descriptive_book_kadish");
			case TELEDAHN_LAGOON -> Relto.id("descriptive_book_teledahn");
		};
	}

	public static Identifier resolveDimensionCoverModel(String dimId, AgeConfig cfgOrNull) {
		if (cfgOrNull != null) return resolveBookCoverModel(cfgOrNull);
		if (dimId.contains("relto:relto")) return Relto.id("relto_book");
		if (dimId.contains("the_nether")) return Relto.id("descriptive_book_volcanic");
		if (dimId.contains("the_end")) return Relto.id("descriptive_book_end");
		if (dimId.contains("overworld")) return Relto.id("overworld_book");
		return Relto.id("linking_book");
	}

	public static void applyWorldCover(ItemStack stack, AgeConfig cfg) {
		if (cfg != null && !isCollapsed(stack)) {
			stack.set(DataComponents.ITEM_MODEL, resolveBookCoverModel(cfg));
		}
	}

	/**
	 * Maps any Relto book stack to one of 16 colored Bookstand cover styles (0..15) so every placed book
	 * on a Bookstand displays its distinct world-matched cover!
	 */
	public static int resolveBookCoverIndex(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return 0;
		if (stack.is(ReltoItems.RELTO_BOOK)) return 1;
		if (stack.is(ReltoItems.OVERWORLD_BOOK)) return 2;
		if (isCollapsed(stack)) return 15;
		Identifier model = stack.get(DataComponents.ITEM_MODEL);
		String path = (model != null) ? model.getPath() : "";
		if (path.contains("lost_diamond") || path.contains("lost_sunken")) return 13;
		if (path.contains("lost_gold") || path.contains("lost_astral")) return 14;
		if (path.contains("lost_everbloom") || path.contains("luminous")) return 9;
		if (path.contains("relto_book")) return 1;
		if (path.contains("overworld") || path.contains("lush") || path.contains("meadow") || path.contains("kadish")) return 2;
		if (path.contains("violet") || path.contains("end") || path.contains("linking_book")) return 3;
		if (path.contains("cobalt") || path.contains("highland")) return 4;
		if (path.contains("amber") || path.contains("desert") || path.contains("teledahn")) return 5;
		if (path.contains("crimson") || path.contains("mars")) return 6;
		if (path.contains("volcanic")) return 7;
		if (path.contains("glacial")) return 8;
		if (path.contains("rose_chasm")) return 10;
		if (path.contains("spiral_fen")) return 11;
		if (path.contains("barrens")) return 12;
		if (path.contains("shattered")) return 15;
		if (stack.is(ReltoItems.LINKING_BOOK)) return 3;
		return 0;
	}

	/**
	 * Maps crosshair hit coordinates on the front face of a vanilla Chiseled Bookshelf to exact slot 0..5.
	 * Shared by both client HUD hover and server direct-link interaction.
	 */
	public static int computeChiseledSlot(net.minecraft.world.phys.BlockHitResult bhr, net.minecraft.world.level.block.state.BlockState state) {
		if (!state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) return -1;
		net.minecraft.core.Direction facing = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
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

	public static ItemStack createDescriptiveBook(int ageId, AgeConfig config) {
		ItemStack stack = new ItemStack(ReltoItems.DESCRIPTIVE_BOOK);
		CompoundTag tag = new CompoundTag();
		tag.putInt(KEY_AGE_ID, ageId);
		tag.putString(KEY_TITLE, config.name());
		tag.putString(KEY_DIM, "relto:age_" + ageId);
		tag.putBoolean(KEY_HAS_POS, false); // Descriptive books always link to Arrival Dais (0, Y, 0)
		tag.putBoolean(KEY_COLLAPSED, false);
		tag.putInt(KEY_LOST_PRESET, config.lostAgePreset().ordinal());
		setTag(stack, tag);
		Component titleComp = config.isLostAge()
			? Component.literal("✦ " + config.name()).withStyle(net.minecraft.ChatFormatting.AQUA)
			: Component.literal(config.name());
		stack.set(DataComponents.CUSTOM_NAME, titleComp);
		stack.set(DataComponents.ITEM_MODEL, resolveBookCoverModel(config));
		return stack;
	}

	public static ItemStack createLocationLinkingBook(
		String title,
		String dimensionId,
		int ageIdOrNeg,
		AgeConfig ageConfigOrNull,
		double x, double y, double z,
		float yaw, float pitch
	) {
		ItemStack stack = new ItemStack(ReltoItems.LINKING_BOOK);
		CompoundTag tag = new CompoundTag();
		tag.putInt(KEY_AGE_ID, ageIdOrNeg);
		tag.putString(KEY_TITLE, title);
		tag.putString(KEY_DIM, dimensionId);
		tag.putDouble(KEY_X, x);
		tag.putDouble(KEY_Y, y);
		tag.putDouble(KEY_Z, z);
		tag.putFloat(KEY_YAW, yaw);
		tag.putFloat(KEY_PITCH, pitch);
		tag.putBoolean(KEY_HAS_POS, true);
		tag.putBoolean(KEY_COLLAPSED, false);
		setTag(stack, tag);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(title));
		stack.set(DataComponents.ITEM_MODEL, resolveDimensionCoverModel(dimensionId, ageConfigOrNull));
		return stack;
	}

	/**
	 * Creates a Torn Explorer's Note pointing toward a rare Major Discovery hidden in this Age!
	 */
	public static ItemStack createExplorerNote(AgeConfig.DiscoverySite site) {
		ItemStack note = new ItemStack(net.minecraft.world.item.Items.PAPER);
		String dir = compassBearing(site.x(), site.z());
		int dist = (int) Math.round(Math.hypot(site.x(), site.z()));
		note.set(DataComponents.CUSTOM_NAME, Component.literal("Torn Explorer's Note: " + site.type().displayName)
			.withStyle(net.minecraft.ChatFormatting.GOLD));
		note.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(java.util.List.of(
			Component.literal("§7\"We sighted the §e" + site.type().displayName + " §7~" + dist + "m " + dir + " of the Dais...\""),
			Component.literal("§bApprox. Coordinates: X " + site.x() + ", Z " + site.z()),
			Component.literal("§dRumored Vault Relic: §fA Forgotten Lost Age Book")
		)));
		return note;
	}

	private static String compassBearing(int x, int z) {
		double deg = Math.toDegrees(Math.atan2(z, x));
		if (deg < 0) deg += 360.0;
		// Minecraft: +X = East (0°), +Z = South (90°), -X = West (180°), -Z = North (270°)
		String[] dirs = {"East", "Southeast", "South", "Southwest", "West", "Northwest", "North", "Northeast"};
		return dirs[(int) Math.round(deg / 45.0) % 8];
	}

	public static int getAgeId(ItemStack stack) {
		return getTag(stack).getIntOr(KEY_AGE_ID, -1);
	}

	public static String getTitle(ItemStack stack) {
		return getTag(stack).getStringOr(KEY_TITLE, "Unknown Age");
	}

	public static String getDimensionId(ItemStack stack) {
		return getTag(stack).getStringOr(KEY_DIM, "");
	}

	public static boolean hasExplicitPos(ItemStack stack) {
		return getTag(stack).getBooleanOr(KEY_HAS_POS, false);
	}

	public static boolean isCollapsed(ItemStack stack) {
		return getTag(stack).getBooleanOr(KEY_COLLAPSED, false);
	}

	public static LostAgePreset getLostAgePreset(ItemStack stack) {
		return LostAgePreset.byOrdinal(getTag(stack).getIntOr(KEY_LOST_PRESET, 0));
	}

	public static ItemStack createReltoPage(ReltoPageType page) {
		ItemStack stack = new ItemStack(ReltoItems.RELTO_PAGE);
		CompoundTag tag = new CompoundTag();
		tag.putInt(KEY_RELTO_PAGE, page.ordinal());
		setTag(stack, tag);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal("✦ " + page.title).withStyle(net.minecraft.ChatFormatting.GOLD));
		return stack;
	}

	public static ReltoPageType getReltoPageType(ItemStack stack) {
		return ReltoPageType.byOrdinal(getTag(stack).getIntOr(KEY_RELTO_PAGE, 0));
	}

	public static void markCollapsed(ItemStack stack) {
		CompoundTag tag = getTag(stack);
		tag.putBoolean(KEY_COLLAPSED, true);
		setTag(stack, tag);
		String title = tag.getStringOr(KEY_TITLE, "Age");
		stack.set(DataComponents.CUSTOM_NAME, Component.literal("Shattered Book: " + title));
		stack.set(DataComponents.ITEM_MODEL, Relto.id("descriptive_book_shattered"));
	}

	public static boolean isLinkableBook(ItemStack stack) {
		return stack.is(ReltoItems.RELTO_BOOK)
			|| stack.is(ReltoItems.OVERWORLD_BOOK)
			|| stack.is(ReltoItems.DESCRIPTIVE_BOOK)
			|| stack.is(ReltoItems.LINKING_BOOK);
	}

	public static Optional<double[]> getExplicitPos(ItemStack stack) {
		CompoundTag tag = getTag(stack);
		if (!tag.getBooleanOr(KEY_HAS_POS, false)) return Optional.empty();
		return Optional.of(new double[]{
			tag.getDoubleOr(KEY_X, 0.0),
			tag.getDoubleOr(KEY_Y, 80.0),
			tag.getDoubleOr(KEY_Z, 0.0),
			tag.getFloatOr(KEY_YAW, 0.0f),
			tag.getFloatOr(KEY_PITCH, 0.0f)
		});
	}
}
