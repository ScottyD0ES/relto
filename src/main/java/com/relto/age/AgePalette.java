package com.relto.age;

import com.relto.age.AgeEnums.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Curated, art-directed visual and block palettes modeled after cohesive planetary aesthetics.
 * Drift shifts colors along harmonious curves rather than random RGB soup.
 */
public final class AgePalette {
	public record VisualColors(
		int skyRgb,
		int horizonRgb,
		int fogRgb,
		int grassRgb,
		int foliageRgb,
		int waterRgb,
		float fogStartFactor,
		float fogEndFactor,
		int sunRgb,
		int moonRgb
	) {}

	public record BlockPalette(
		Block primaryStone,
		Block deepStone,
		Block surfaceTop,
		Block subsurface,
		Block fluidBlock,
		Block buildStone,
		Block buildPolished,
		Block buildSlab,
		Block buildStair,
		Block buildWall,
		Block buildPillar,
		Block accentBlock,
		Block logBlock,
		Block plankBlock,
		Block fenceBlock,
		Block doorBlock,
		Block woodStairBlock,
		Block leavesBlock,
		Block lightBlock,
		Block glassBlock
	) {
		public BlockState primaryStoneState() { return primaryStone.defaultBlockState(); }
		public BlockState deepStoneState() { return deepStone.defaultBlockState(); }
		public BlockState surfaceTopState() { return surfaceTop.defaultBlockState(); }
		public BlockState subsurfaceState() { return subsurface.defaultBlockState(); }
		public BlockState fluidState() { return fluidBlock.defaultBlockState(); }

		/** Compact sleek lantern for fence posts, railings, roads, stairs, catwalks & porches (never bulky cubes). */
		public Block lanternBlock() {
			if (lightBlock == Blocks.SOUL_LANTERN || lightBlock == Blocks.PEARLESCENT_FROGLIGHT
				|| lightBlock == Blocks.SEA_LANTERN
				|| glassBlock == Blocks.STAINED_GLASS.cyan() || glassBlock == Blocks.STAINED_GLASS.purple()) {
				return Blocks.SOUL_LANTERN;
			}
			return Blocks.LANTERN;
		}
	}

	private AgePalette() {}

	public static BlockPalette resolveBlocks(AgeConfig cfg) {
		int drift = cfg.landscapeDrift();
		Block fluid = (cfg.primaryBiome() == PrimaryBiome.RED_WASTELAND) ? Blocks.AIR : switch (cfg.worldStyle()) {
			case NETHER -> Blocks.LAVA;
			case END -> Blocks.AIR;
			case OVERWORLD -> Blocks.WATER;
		};

		return switch (cfg.primaryBiome()) {
			case LUSH_FOREST -> drift >= 65
				? new BlockPalette(
					Blocks.STONE, Blocks.DEEPSLATE, Blocks.GRASS_BLOCK, Blocks.DIRT, fluid,
					Blocks.SMOOTH_QUARTZ, Blocks.QUARTZ_BRICKS, Blocks.SMOOTH_QUARTZ_SLAB, Blocks.SMOOTH_QUARTZ_STAIRS, Blocks.DIORITE_WALL,
					Blocks.QUARTZ_PILLAR, Blocks.LAPIS_BLOCK, Blocks.DARK_OAK_LOG, Blocks.BIRCH_PLANKS, Blocks.BIRCH_FENCE,
					Blocks.BIRCH_DOOR, Blocks.BIRCH_STAIRS,
					Blocks.OAK_LEAVES, Blocks.SEA_LANTERN, Blocks.STAINED_GLASS.lightBlue())
				: new BlockPalette(
					Blocks.STONE, Blocks.DEEPSLATE, Blocks.GRASS_BLOCK, Blocks.DIRT, fluid,
					Blocks.STONE_BRICKS, Blocks.CHISELED_STONE_BRICKS, Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_WALL,
					Blocks.POLISHED_ANDESITE, Blocks.MOSSY_STONE_BRICKS, Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.OAK_FENCE,
					Blocks.OAK_DOOR, Blocks.OAK_STAIRS,
					Blocks.OAK_LEAVES, Blocks.LANTERN, Blocks.GLASS);

			case HIGHLAND_PEAKS -> new BlockPalette(
				Blocks.STONE, Blocks.DEEPSLATE, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, fluid,
				Blocks.POLISHED_DIORITE, Blocks.CALCITE, Blocks.DIORITE_SLAB, Blocks.DIORITE_STAIRS, Blocks.DIORITE_WALL,
				Blocks.POLISHED_TUFF, Blocks.CHISELED_TUFF_BRICKS, Blocks.PALE_OAK_LOG, Blocks.PALE_OAK_PLANKS, Blocks.PALE_OAK_FENCE,
				Blocks.PALE_OAK_DOOR, Blocks.PALE_OAK_STAIRS,
				Blocks.OAK_LEAVES, Blocks.LANTERN, Blocks.STAINED_GLASS.lightGray());

			case AMBER_CANOPY -> new BlockPalette(
				Blocks.TUFF, Blocks.DEEPSLATE, Blocks.MUD, Blocks.BASALT, fluid,
				Blocks.TUFF_BRICKS, Blocks.POLISHED_TUFF, Blocks.TUFF_BRICK_SLAB, Blocks.TUFF_BRICK_STAIRS, Blocks.TUFF_BRICK_WALL,
				Blocks.BASALT, Blocks.RAW_COPPER_BLOCK, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_FENCE,
				Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_STAIRS,
				Blocks.MANGROVE_LEAVES, Blocks.OCHRE_FROGLIGHT, Blocks.STAINED_GLASS.orange());

			case CRIMSON_SAVANNA -> new BlockPalette(
				Blocks.TERRACOTTA, Blocks.DEEPSLATE, Blocks.GRASS_BLOCK, Blocks.DYED_TERRACOTTA.red(), fluid,
				Blocks.RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE, Blocks.RED_SANDSTONE_SLAB, Blocks.RED_SANDSTONE_STAIRS, Blocks.RED_SANDSTONE_WALL,
				Blocks.WARPED_STEM, Blocks.WARPED_HYPHAE, Blocks.WARPED_STEM, Blocks.WARPED_PLANKS, Blocks.WARPED_FENCE,
				Blocks.WARPED_DOOR, Blocks.WARPED_STAIRS,
				Blocks.ACACIA_LEAVES, Blocks.SHROOMLIGHT, Blocks.STAINED_GLASS.magenta());

			case LUMINOUS_GLADE -> new BlockPalette(
				Blocks.CALCITE, Blocks.DEEPSLATE, Blocks.GRASS_BLOCK, Blocks.PACKED_MUD, fluid,
				Blocks.POLISHED_DIORITE, Blocks.CALCITE, Blocks.DIORITE_SLAB, Blocks.DIORITE_STAIRS, Blocks.DIORITE_WALL,
				Blocks.POLISHED_DEEPSLATE, Blocks.SEA_LANTERN, Blocks.DARK_OAK_LOG, Blocks.PALE_OAK_PLANKS, Blocks.PALE_OAK_FENCE,
				Blocks.PALE_OAK_DOOR, Blocks.PALE_OAK_STAIRS,
				Blocks.JUNGLE_LEAVES, Blocks.PEARLESCENT_FROGLIGHT, Blocks.STAINED_GLASS.white());

			case VIOLET_CANOPY -> new BlockPalette(
				Blocks.DEEPSLATE, Blocks.BLACKSTONE, Blocks.MOSS_BLOCK, Blocks.TUFF, fluid,
				Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_BRICK_SLAB, Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_WALL,
				Blocks.PURPUR_PILLAR, Blocks.AMETHYST_BLOCK, Blocks.DARK_OAK_LOG, Blocks.CRIMSON_PLANKS, Blocks.CRIMSON_FENCE,
				Blocks.CRIMSON_DOOR, Blocks.CRIMSON_STAIRS,
				Blocks.DARK_OAK_LEAVES, Blocks.PEARLESCENT_FROGLIGHT, Blocks.STAINED_GLASS.purple());

			case RED_WASTELAND -> drift >= 65
				? new BlockPalette(
					Blocks.DYED_TERRACOTTA.brown(), Blocks.DYED_TERRACOTTA.red(), Blocks.RED_SAND, Blocks.TERRACOTTA, fluid,
					Blocks.SMOOTH_RED_SANDSTONE, Blocks.CHISELED_RED_SANDSTONE, Blocks.RED_SANDSTONE_SLAB, Blocks.RED_SANDSTONE_STAIRS, Blocks.RED_SANDSTONE_WALL,
					Blocks.CUT_RED_SANDSTONE, Blocks.RAW_COPPER_BLOCK, Blocks.ACACIA_LOG, Blocks.ACACIA_PLANKS, Blocks.ACACIA_FENCE,
					Blocks.ACACIA_DOOR, Blocks.ACACIA_STAIRS,
					Blocks.ACACIA_LEAVES, Blocks.OCHRE_FROGLIGHT, Blocks.STAINED_GLASS.red())
				: new BlockPalette(
					Blocks.RED_SANDSTONE, Blocks.TERRACOTTA, Blocks.RED_SAND, Blocks.RED_SANDSTONE, fluid,
					Blocks.SMOOTH_RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE, Blocks.RED_SANDSTONE_SLAB, Blocks.RED_SANDSTONE_STAIRS, Blocks.RED_SANDSTONE_WALL,
					Blocks.TERRACOTTA, Blocks.DYED_TERRACOTTA.orange(), Blocks.ACACIA_LOG, Blocks.ACACIA_PLANKS, Blocks.ACACIA_FENCE,
					Blocks.ACACIA_DOOR, Blocks.ACACIA_STAIRS,
					Blocks.ACACIA_LEAVES, Blocks.SHROOMLIGHT, Blocks.STAINED_GLASS.orange());

			case GLACIAL_TUNDRA -> new BlockPalette(
				Blocks.PACKED_ICE, Blocks.DEEPSLATE, Blocks.SNOW_BLOCK, Blocks.BLUE_ICE, fluid,
				Blocks.POLISHED_DEEPSLATE, Blocks.QUARTZ_BRICKS, Blocks.DEEPSLATE_TILE_SLAB, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_WALL,
				Blocks.QUARTZ_PILLAR, Blocks.BLUE_ICE, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_FENCE,
				Blocks.SPRUCE_DOOR, Blocks.SPRUCE_STAIRS,
				Blocks.MANGROVE_LEAVES, Blocks.SOUL_LANTERN, Blocks.STAINED_GLASS.cyan());

			case VOLCANIC_ASH -> new BlockPalette(
				Blocks.BASALT, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, fluid,
				Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.GILDED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_WALL,
				Blocks.POLISHED_BASALT, Blocks.MAGMA_BLOCK, Blocks.CRIMSON_STEM, Blocks.CRIMSON_PLANKS, Blocks.CRIMSON_FENCE,
				Blocks.CRIMSON_DOOR, Blocks.CRIMSON_STAIRS,
				Blocks.DARK_OAK_LEAVES, Blocks.SHROOMLIGHT, Blocks.STAINED_GLASS.orange());

			case OPEN_MEADOW -> new BlockPalette(
				Blocks.STONE, Blocks.DEEPSLATE, Blocks.GRASS_BLOCK, Blocks.DIRT, fluid,
				Blocks.STONE_BRICKS, Blocks.SMOOTH_STONE, Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_WALL,
				Blocks.POLISHED_ANDESITE, Blocks.MOSS_BLOCK, Blocks.OAK_LOG, Blocks.BIRCH_PLANKS, Blocks.OAK_FENCE,
				Blocks.OAK_DOOR, Blocks.OAK_STAIRS,
				Blocks.OAK_LEAVES, Blocks.LANTERN, Blocks.GLASS);

			case GOLDEN_DESERT -> new BlockPalette(
				Blocks.SANDSTONE, Blocks.DEEPSLATE, Blocks.SAND, Blocks.SANDSTONE, fluid,
				Blocks.SMOOTH_SANDSTONE, Blocks.CHISELED_SANDSTONE, Blocks.SANDSTONE_SLAB, Blocks.SANDSTONE_STAIRS, Blocks.SANDSTONE_WALL,
				Blocks.CUT_SANDSTONE, Blocks.GOLD_ORE, Blocks.ACACIA_LOG, Blocks.BIRCH_PLANKS, Blocks.BIRCH_FENCE,
				Blocks.BIRCH_DOOR, Blocks.BIRCH_STAIRS,
				Blocks.ACACIA_LEAVES, Blocks.LANTERN, Blocks.STAINED_GLASS.yellow());

			case STONY_BARRENS -> new BlockPalette(
				Blocks.BASALT, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, fluid,
				Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_WALL,
				Blocks.POLISHED_BASALT, Blocks.MAGMA_BLOCK, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_FENCE,
				Blocks.SPRUCE_DOOR, Blocks.SPRUCE_STAIRS,
				Blocks.DARK_OAK_LEAVES, Blocks.SOUL_LANTERN, Blocks.STAINED_GLASS.gray());

			case CRIMSON_SPIRES -> new BlockPalette(
				Blocks.DEEPSLATE, Blocks.BASALT, Blocks.CRIMSON_NYLIUM, Blocks.DEEPSLATE, fluid,
				Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_BRICK_SLAB, Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_WALL,
				Blocks.POLISHED_BASALT, Blocks.NETHER_WART_BLOCK, Blocks.PALE_OAK_LOG, Blocks.PALE_OAK_PLANKS, Blocks.PALE_OAK_FENCE,
				Blocks.PALE_OAK_DOOR, Blocks.PALE_OAK_STAIRS,
				Blocks.OAK_LEAVES, Blocks.SHROOMLIGHT, Blocks.STAINED_GLASS.red());

			case SPIRAL_FEN -> new BlockPalette(
				Blocks.PRISMARINE, Blocks.DEEPSLATE, Blocks.WARPED_NYLIUM, Blocks.DYED_TERRACOTTA.cyan(), fluid,
				Blocks.DARK_PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE_SLAB, Blocks.DARK_PRISMARINE_STAIRS, Blocks.PRISMARINE_WALL,
				Blocks.POLISHED_DEEPSLATE, Blocks.SEA_LANTERN, Blocks.WARPED_STEM, Blocks.WARPED_PLANKS, Blocks.WARPED_FENCE,
				Blocks.WARPED_DOOR, Blocks.WARPED_STAIRS,
				Blocks.JUNGLE_LEAVES, Blocks.SEA_LANTERN, Blocks.STAINED_GLASS.cyan());

			case ROSE_CHASM -> new BlockPalette(
				Blocks.DYED_TERRACOTTA.pink(), Blocks.RED_NETHER_BRICKS, Blocks.DYED_TERRACOTTA.magenta(), Blocks.TERRACOTTA, fluid,
				Blocks.RED_NETHER_BRICKS, Blocks.SMOOTH_RED_SANDSTONE, Blocks.RED_NETHER_BRICK_SLAB, Blocks.RED_NETHER_BRICK_STAIRS, Blocks.RED_NETHER_BRICK_WALL,
				Blocks.CRIMSON_STEM, Blocks.PEARLESCENT_FROGLIGHT, Blocks.CRIMSON_STEM, Blocks.CRIMSON_PLANKS, Blocks.CRIMSON_FENCE,
				Blocks.CRIMSON_DOOR, Blocks.CRIMSON_STAIRS,
				Blocks.OAK_LEAVES, Blocks.PEARLESCENT_FROGLIGHT, Blocks.STAINED_GLASS.pink());

			case KADISH_TITANWOOD -> new BlockPalette(
				Blocks.TUFF, Blocks.DEEPSLATE, Blocks.MOSS_BLOCK, Blocks.MOSSY_COBBLESTONE, fluid,
				Blocks.TUFF_BRICKS, Blocks.POLISHED_TUFF, Blocks.TUFF_BRICK_SLAB, Blocks.TUFF_BRICK_STAIRS, Blocks.TUFF_BRICK_WALL,
				Blocks.CHISELED_TUFF_BRICKS, Blocks.COPPER_BLOCK.waxed().unaffected(), Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_FENCE,
				Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_STAIRS,
				Blocks.DARK_OAK_LEAVES, Blocks.LANTERN, Blocks.STAINED_GLASS.purple());

			case TELEDAHN_LAGOON -> new BlockPalette(
				Blocks.TUFF, Blocks.DEEPSLATE, Blocks.MUD, Blocks.MOSS_BLOCK, fluid,
				Blocks.TUFF_BRICKS, Blocks.POLISHED_TUFF, Blocks.TUFF_BRICK_SLAB, Blocks.TUFF_BRICK_STAIRS, Blocks.TUFF_BRICK_WALL,
				Blocks.STRIPPED_OAK_LOG, Blocks.COPPER_BLOCK.waxed().weathered(), Blocks.OAK_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_FENCE,
				Blocks.SPRUCE_DOOR, Blocks.SPRUCE_STAIRS,
				Blocks.MANGROVE_LEAVES, Blocks.SOUL_LANTERN, Blocks.STAINED_GLASS.cyan());
		};
	}

	/**
	 * Computes art-directed atmospheric & tint colors for a given Age, Season, and Stability.
	 */
	public static VisualColors resolveColors(AgeConfig cfg, Season season, float stability) {
		// Curated base palettes matching the user's reference worlds
		int sky, horizon, fog, grass, foliage, water, sun, moon;
		float fogStart = 0.72f;
		float fogEnd = 1.0f;

		switch (cfg.primaryBiome()) {
			case LUSH_FOREST -> {
				if (cfg.landscapeDrift() >= 55) {
					// Cobalt Sanctuary (from user's Dais reference screenshots!)
					sky = 0x6E97F5; horizon = 0x9BBBF8; fog = 0x8EB0F2;
					grass = 0x1E45BD; foliage = 0x1A3CA8; water = 0x1D8DA8;
					sun = 0xFFF5D8; moon = 0xD8E8FF;
				} else {
					sky = 0x78A7FF; horizon = 0xB8D4FF; fog = 0xC0D8FF;
					grass = 0x5DB348; foliage = 0x4CA038; water = 0x2B72D6;
					sun = 0xFFF6D6; moon = 0xDCE6F5;
				}
			}
			case OPEN_MEADOW -> {
				sky = 0x7EB4FF; horizon = 0xCBE4FF; fog = 0xCBE4FF;
				grass = 0x6EC44E; foliage = 0x5AB042; water = 0x3282DE;
				sun = 0xFFF8DC; moon = 0xE6EEFA;
			}
			case GOLDEN_DESERT -> {
				sky = 0x88C0F8; horizon = 0xF5D89E; fog = 0xEBD2A0;
				grass = 0xB8A652; foliage = 0x9E9244; water = 0x3A9CB8;
				sun = 0xFFF6C2; moon = 0xF5ECD8;
				fogStart = 0.45f; fogEnd = 0.92f;
			}
			case STONY_BARRENS -> {
				// Stormy volcanic basalt highlands with dense low-visibility ash/storm fog!
				sky = 0x353D49; horizon = 0x56606E; fog = 0x434B57;
				grass = 0x5B645A; foliage = 0x4E574E; water = 0x30485C;
				sun = 0xD2D8E0; moon = 0xBAC4D0;
				fogStart = 0.06f; fogEnd = 0.38f;
			}
			case CRIMSON_SPIRES -> {
				// Stark crisp blue sky over dark charcoal alpine spires & blazing scarlet trees (photo-4!)
				sky = 0x78B8FF; horizon = 0xA8D4FF; fog = 0x9BCBFF;
				grass = 0x9E1928; foliage = 0xB81822; water = 0x2A669C;
				sun = 0xFFF8E6; moon = 0xE6EEFF;
				fogStart = 0.58f; fogEnd = 0.98f;
			}
			case SPIRAL_FEN -> {
				// Deep nocturnal bioluminescent teal fog & starry night (photo-5!)
				sky = 0x082334; horizon = 0x104E66; fog = 0x0C3F56;
				grass = 0x226878; foliage = 0x2C7A74; water = 0x0C5B78;
				sun = 0x9EEFFF; moon = 0xC4F4FF;
				fogStart = 0.06f; fogEnd = 0.40f;
			}
			case ROSE_CHASM -> {
				// Thick dreamy rose-pink chasm mist & magenta-coral spires (photo-6!)
				sky = 0xCF7CA6; horizon = 0xF2A6C8; fog = 0xE692BA;
				grass = 0x8F4062; foliage = 0xB8567E; water = 0xC46A94;
				sun = 0xFFE6F2; moon = 0xFAD8EC;
				fogStart = 0.05f; fogEnd = 0.38f;
			}
			case KADISH_TITANWOOD -> {
				// Uru's Kadish Tolesa: soft mystical lavender-violet haze between skyscraper-tall ancient trunks!
				sky = 0x5B4A86; horizon = 0xA28EC4; fog = 0x806EA8;
				grass = 0x5C7A4E; foliage = 0x4E6A44; water = 0x4D427E;
				sun = 0xFFE4B4; moon = 0xEADCF8;
				fogStart = 0.06f; fogEnd = 0.44f;
			}
			case TELEDAHN_LAGOON -> {
				// Uru's Teledahn: moody dusk blue-steel sky fading into golden-ochre mist over giant toadstool lagoon!
				sky = 0x5C759E; horizon = 0xB8A06C; fog = 0x9B8D62;
				grass = 0x7A783C; foliage = 0x6B6D38; water = 0x786A3C;
				sun = 0xFFE2A0; moon = 0xDCE6F8;
				fogStart = 0.09f; fogEnd = 0.50f;
			}
			case HIGHLAND_PEAKS -> {
				// Misty silver-lavender & alpine blossom highlands (distinct non-green heather palette!)
				sky = 0x6E8EE6; horizon = 0xD6C8EC; fog = 0xC2BAE0;
				grass = 0x7A8EC2; foliage = 0xC988A6; water = 0x2F74C4;
				sun = 0xFFF4DC; moon = 0xECE6FA;
				fogStart = 0.32f; fogEnd = 0.86f;
			}
			case AMBER_CANOPY -> {
				// Primeval Amber Mire / Vine-Reedlands (from user's amber reference!)
				sky = 0xC9955B; horizon = 0xDFB076; fog = 0xC69054;
				grass = 0x9C5D28; foliage = 0xA86024; water = 0x8F6D45;
				sun = 0xFFE2A8; moon = 0xF0C990;
				fogStart = 0.14f; fogEnd = 0.56f;
			}
			case CRIMSON_SAVANNA -> {
				// Binary-Sun Crimson Savanna (from user's savanna reference!)
				sky = 0x5B4B72; horizon = 0xD8876D; fog = 0xB46B64;
				grass = 0x8C333B; foliage = 0x6B1C2E; water = 0x6B4D7A;
				sun = 0xFFE6EE; moon = 0xDDE6FF;
				fogStart = 0.42f; fogEnd = 0.88f;
			}
			case LUMINOUS_GLADE -> {
				// Misty Silvery-Blue Orb-Tree Glade (from user's orb-forest reference!)
				sky = 0x6C8CA3; horizon = 0x9BB5C7; fog = 0x7E9CB2;
				grass = 0x4E8072; foliage = 0x3D6A6E; water = 0x4A8BA3;
				sun = 0xF2FAFF; moon = 0xE6F4FF;
				fogStart = 0.08f; fogEnd = 0.44f;
			}
			case VIOLET_CANOPY -> {
				// Violet Mega-Canopy Rainforest (from user's purple rainforest reference!)
				sky = 0x8A5C99; horizon = 0xB07CC0; fog = 0x9563A6;
				grass = 0x6A3A78; foliage = 0x7A246E; water = 0x724899;
				sun = 0xF7D9FF; moon = 0xE8D2FF;
				fogStart = 0.10f; fogEnd = 0.48f;
			}
			case RED_WASTELAND -> {
				if (cfg.cosmosDrift() >= 68) {
					// Benthusi Maroon-to-Coral Exoplanet
					sky = 0x5A1C20; horizon = 0xE86258; fog = 0xA83E38;
					grass = 0x8F4544; foliage = 0x7E383C; water = 0x9E504B;
					sun = 0xFFB8A6; moon = 0xF2D4DC;
					fogStart = 0.14f; fogEnd = 0.56f;
				} else {
					// Martian Red Sky & Heavy Red Dust-Storm Haze
					sky = 0xB83222; horizon = 0xE05B3A; fog = 0xC4462C;
					grass = 0xA84B2F; foliage = 0x993E28; water = 0xA65B3C;
					sun = 0xFFD9BA; moon = 0xF2D6CE;
					fogStart = 0.08f; fogEnd = 0.44f;
				}
			}
			case GLACIAL_TUNDRA -> {
				sky = 0x8BBCE6; horizon = 0xCBE6F7; fog = 0xB7DBF2;
				grass = 0x6BA8A4; foliage = 0x4E8A8C; water = 0x3882B8;
				sun = 0xF0FAFF; moon = 0xE6F5FF;
				fogStart = 0.35f; fogEnd = 0.82f;
			}
			case VOLCANIC_ASH -> {
				sky = 0x47231C; horizon = 0x9E3D22; fog = 0x5E2C20;
				grass = 0x5E3E30; foliage = 0x6B3022; water = 0xD95B16;
				sun = 0xFFA26B; moon = 0xD1A094;
				fogStart = 0.18f; fogEnd = 0.62f;
			}
			default -> {
				sky = 0x78A7FF; horizon = 0xC0D8FF; fog = 0xC0D8FF;
				grass = 0x5DB348; foliage = 0x4CA038; water = 0x2B72D6;
				sun = 0xFFF6D6; moon = 0xDCE6F5;
			}
		}

		// WorldStyle atmospheric steering
		if (cfg.worldStyle() == WorldStyle.NETHER) {
			sky = blendRgb(sky, 0x4A1812, 0.45f);
			fog = blendRgb(fog, 0x662218, 0.45f);
			fogEnd = Math.min(fogEnd, 0.68f);
		} else if (cfg.worldStyle() == WorldStyle.END) {
			sky = blendRgb(sky, 0x1A112B, 0.55f);
			horizon = blendRgb(horizon, 0x3F265E, 0.40f);
			fog = blendRgb(fog, 0x231638, 0.50f);
		}

		// Bespoke Art-Directed Atmospheres for Pre-Defined Mythic Lost Ages!
		switch (cfg.lostAgePreset()) {
			case DIAMOND_HOLLOWS -> {
				sky = 0x0C223B; horizon = 0x2688A8; fog = 0x185B78;
				grass = 0x2BB5B8; foliage = 0x32C4D4; water = 0x28D4E6;
				sun = 0xC4FAFF; moon = 0xA8F2FF;
				fogStart = 0.16f; fogEnd = 0.62f;
			}
			case GILDED_REACH -> {
				sky = 0xD99826; horizon = 0xFFE27A; fog = 0xE8B84A;
				grass = 0xC8962A; foliage = 0xD4A22E; water = 0xC89C3A;
				sun = 0xFFF5B8; moon = 0xFFE699;
				fogStart = 0.25f; fogEnd = 0.78f;
			}
			case ASTRAL_FORGE -> {
				sky = 0x1C112B; horizon = 0xC24C28; fog = 0x3D1E3B;
				grass = 0x6E3038; foliage = 0x993E28; water = 0xE65C1C;
				sun = 0xFFB066; moon = 0xE0C8FF;
				fogStart = 0.22f; fogEnd = 0.72f;
			}
			case SUNKEN_TREASURY -> {
				sky = 0x268C9E; horizon = 0x7CE6DE; fog = 0x4EC4BE;
				grass = 0x2FA88E; foliage = 0x36B89C; water = 0x1CC8BE;
				sun = 0xE8FFF8; moon = 0xC8FAF2;
				fogStart = 0.28f; fogEnd = 0.80f;
			}
			case EVERBLOOM_SANCTUARY -> {
				sky = 0xE89BB4; horizon = 0xFFD9A6; fog = 0xF5C2BE;
				grass = 0x64B86E; foliage = 0xF09BB8; water = 0x4EA6D8;
				sun = 0xFFF2C2; moon = 0xFFE8F0;
				fogStart = 0.34f; fogEnd = 0.88f;
			}
			case NONE -> {}
		}

		// Harmonious Drift shifts (hue rotation guided by seed, keeping saturation/value tasteful)
		float cDrift = cfg.cosmosDrift() / 100.0f;
		float lDrift = cfg.landscapeDrift() / 100.0f;
		float hueSeed = (((cfg.seed() & 0xFFFFL) / 65535.0f) - 0.5f);
		if (cDrift > 0.25f) {
			float shift = hueSeed * (cDrift - 0.25f) * 140.0f;
			sky = shiftHue(sky, shift);
			horizon = shiftHue(horizon, shift * 0.85f);
			fog = shiftHue(fog, shift * 0.9f);
			sun = shiftHue(sun, shift * 0.35f);
		}
		if (lDrift > 0.25f && !(cfg.primaryBiome() == PrimaryBiome.LUSH_FOREST && cfg.landscapeDrift() >= 55)) {
			float shift = hueSeed * (lDrift - 0.25f) * 120.0f;
			grass = shiftHue(grass, shift);
			foliage = shiftHue(foliage, shift * 1.1f);
			water = shiftHue(water, shift * 0.45f);
		}

		// Context time-of-day subtle warm/cool echo
		long wt = Math.floorMod(cfg.writingTimeOfDay(), 24000L);
		if (wt >= 11500 && wt <= 13800) {
			horizon = blendRgb(horizon, 0xE88A52, 0.25f);
		} else if (wt >= 14500 && wt <= 22000) {
			sky = blendRgb(sky, 0x1E2547, 0.22f);
		}

		// Planetary Season Shifts
		switch (season) {
			case SPRING -> {
				grass = brightenRgb(grass, 1.10f);
				foliage = brightenRgb(foliage, 1.12f);
			}
			case SUMMER -> {
				sky = brightenRgb(sky, 1.06f);
				horizon = blendRgb(horizon, 0xFFE3B8, 0.12f);
			}
			case AUTUMN -> {
				grass = blendRgb(grass, 0xB86A28, 0.42f);
				foliage = blendRgb(foliage, 0xC95A22, 0.52f);
				fog = blendRgb(fog, 0xC99E76, 0.20f);
			}
			case WINTER -> {
				sky = blendRgb(sky, 0xB8CEDE, 0.36f);
				fog = blendRgb(fog, 0xD2E1EC, 0.42f);
				grass = blendRgb(grass, 0xA8C2CC, 0.45f);
				foliage = blendRgb(foliage, 0x8CA6B5, 0.48f);
				water = blendRgb(water, 0x7BA7C2, 0.35f);
				fogEnd *= 0.85f;
			}
		}

		// Weather fog tightening
		if (cfg.primaryWeather() == WeatherType.THICK_FOG) {
			fogStart = Math.min(fogStart, 0.08f);
			fogEnd = Math.min(fogEnd, 0.42f);
		} else if (cfg.primaryWeather() == WeatherType.DUST_ASH) {
			fogStart = Math.min(fogStart, 0.14f);
			fogEnd = Math.min(fogEnd, 0.54f);
		}

		// Riven Collapse atmospheric degradation (sickly desaturation + tightening eerie haze)
		if (stability < 75.0f) {
			float decay = Math.min(1.0f, (75.0f - stability) / 75.0f);
			sky = blendRgb(sky, 0x2B2433, decay * 0.55f);
			fog = blendRgb(fog, 0x3A2E42, decay * 0.55f);
			horizon = blendRgb(horizon, 0x5C3C4A, decay * 0.45f);
			grass = blendRgb(grass, 0x544E4A, decay * 0.38f);
			fogEnd *= (1.0f - decay * 0.35f);
		}

		return new VisualColors(sky, horizon, fog, grass, foliage, water, fogStart, fogEnd, sun, moon);
	}

	public static int blendRgb(int a, int b, float t) {
		t = Math.max(0.0f, Math.min(1.0f, t));
		int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
		int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
		int r = Math.round(ar + (br - ar) * t);
		int g = Math.round(ag + (bg - ag) * t);
		int bl = Math.round(ab + (bb - ab) * t);
		return (r << 16) | (g << 8) | bl;
	}

	public static int brightenRgb(int rgb, float factor) {
		int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * factor));
		int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * factor));
		int b = Math.min(255, Math.round((rgb & 0xFF) * factor));
		return (r << 16) | (g << 8) | b;
	}

	public static int shiftHue(int rgb, float degrees) {
		float r = ((rgb >> 16) & 0xFF) / 255.0f;
		float g = ((rgb >> 8) & 0xFF) / 255.0f;
		float b = (rgb & 0xFF) / 255.0f;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float d = max - min;
		float h = 0.0f;
		if (d > 1e-4f) {
			if (max == r) h = ((g - b) / d) % 6.0f;
			else if (max == g) h = (b - r) / d + 2.0f;
			else h = (r - g) / d + 4.0f;
			h *= 60.0f;
			if (h < 0) h += 360.0f;
		}
		float s = max == 0 ? 0 : d / max;
		float v = max;
		h = (h + degrees) % 360.0f;
		if (h < 0) h += 360.0f;

		float c = v * s;
		float x = c * (1.0f - Math.abs((h / 60.0f) % 2.0f - 1.0f));
		float m = v - c;
		float nr, ng, nb;
		if (h < 60) { nr = c; ng = x; nb = 0; }
		else if (h < 120) { nr = x; ng = c; nb = 0; }
		else if (h < 180) { nr = 0; ng = c; nb = x; }
		else if (h < 240) { nr = 0; ng = x; nb = c; }
		else if (h < 300) { nr = x; ng = 0; nb = c; }
		else { nr = c; ng = 0; nb = x; }

		int ir = Math.max(0, Math.min(255, Math.round((nr + m) * 255)));
		int ig = Math.max(0, Math.min(255, Math.round((ng + m) * 255)));
		int ib = Math.max(0, Math.min(255, Math.round((nb + m) * 255)));
		return (ir << 16) | (ig << 8) | ib;
	}
}
