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

	public static CompoundTag getTag(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? new CompoundTag() : data.copyTag();
	}

	public static void setTag(ItemStack stack, CompoundTag tag) {
		CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
	}

	/**
	 * Resolves a distinct, art-directed book cover variant based on the world's makeup!
	 */
	public static Identifier resolveBookCoverModel(AgeConfig cfg) {
		if (cfg == null) return Relto.id("descriptive_book");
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

	public static ItemStack createDescriptiveBook(int ageId, AgeConfig config) {
		ItemStack stack = new ItemStack(ReltoItems.DESCRIPTIVE_BOOK);
		CompoundTag tag = new CompoundTag();
		tag.putInt(KEY_AGE_ID, ageId);
		tag.putString(KEY_TITLE, config.name());
		tag.putString(KEY_DIM, "relto:age_" + ageId);
		tag.putBoolean(KEY_HAS_POS, false); // Descriptive books always link to Arrival Dais (0, Y, 0)
		tag.putBoolean(KEY_COLLAPSED, false);
		setTag(stack, tag);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(config.name()));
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
