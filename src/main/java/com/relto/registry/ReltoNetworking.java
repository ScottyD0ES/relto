package com.relto.registry;

import com.relto.Relto;
import com.relto.age.AgeConfig;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C and C2S networking payloads for Book Builder, Multi-Page Linking Book, Live Book Revision,
 * Chiseled Bookshelf Slot Hover Sync, Location Binding, and live Age atmospheric sync.
 */
public final class ReltoNetworking {
	private ReltoNetworking() {}

	public static void registerPayloadTypes() {
		// S2C
		PayloadTypeRegistry.clientboundPlay().register(AgeSyncPayload.TYPE, AgeSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenBookBuilderPayload.TYPE, OpenBookBuilderPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenLinkingBookPayload.TYPE, OpenLinkingBookPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenBindLocationPayload.TYPE, OpenBindLocationPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BannerPayload.TYPE, BannerPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ShelfBookInfoPayload.TYPE, ShelfBookInfoPayload.CODEC);
		// C2S
		PayloadTypeRegistry.serverboundPlay().register(CreateAgePayload.TYPE, CreateAgePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ReviseAgePayload.TYPE, ReviseAgePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(LinkRequestPayload.TYPE, LinkRequestPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BindLocationPayload.TYPE, BindLocationPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ToggleReltoPagePayload.TYPE, ToggleReltoPagePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(QueryShelfBookPayload.TYPE, QueryShelfBookPayload.CODEC);
	}

	public record AgeSyncPayload(
		int ageId,
		boolean isRelto,
		boolean hasConfig,
		AgeConfig config,
		float stability,
		int seasonOrdinal,
		long effectiveSkyTime,
		int weatherOrdinal,
		float tremorIntensity,
		int reltoUnlockedMask,
		int reltoEnabledMask
	) implements CustomPacketPayload {
		public static final Type<AgeSyncPayload> TYPE = new Type<>(Relto.id("age_sync"));
		public static final StreamCodec<FriendlyByteBuf, AgeSyncPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeVarInt(p.ageId);
				buf.writeBoolean(p.isRelto);
				buf.writeBoolean(p.hasConfig);
				if (p.hasConfig && p.config != null) AgeConfig.writeBuf(buf, p.config);
				buf.writeFloat(p.stability);
				buf.writeVarInt(p.seasonOrdinal);
				buf.writeLong(p.effectiveSkyTime);
				buf.writeVarInt(p.weatherOrdinal);
				buf.writeFloat(p.tremorIntensity);
				buf.writeVarInt(p.reltoUnlockedMask);
				buf.writeVarInt(p.reltoEnabledMask);
			},
			buf -> {
				int ageId = buf.readVarInt();
				boolean isRelto = buf.readBoolean();
				boolean hasConfig = buf.readBoolean();
				AgeConfig cfg = hasConfig ? AgeConfig.readBuf(buf) : null;
				return new AgeSyncPayload(
					ageId, isRelto, hasConfig, cfg,
					buf.readFloat(), buf.readVarInt(), buf.readLong(), buf.readVarInt(), buf.readFloat(),
					buf.readVarInt(), buf.readVarInt()
				);
			}
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record BannerPayload(
		String title,
		String subtitle,
		int accentRgb,
		boolean linkingFlash
	) implements CustomPacketPayload {
		public static final Type<BannerPayload> TYPE = new Type<>(Relto.id("banner"));
		public static final StreamCodec<FriendlyByteBuf, BannerPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeUtf(p.title, 96);
				buf.writeUtf(p.subtitle, 128);
				buf.writeInt(p.accentRgb);
				buf.writeBoolean(p.linkingFlash);
			},
			buf -> new BannerPayload(buf.readUtf(96), buf.readUtf(128), buf.readInt(), buf.readBoolean())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record ToggleReltoPagePayload(int pageOrdinal) implements CustomPacketPayload {
		public static final Type<ToggleReltoPagePayload> TYPE = new Type<>(Relto.id("toggle_relto_page"));
		public static final StreamCodec<FriendlyByteBuf, ToggleReltoPagePayload> CODEC = StreamCodec.of(
			(buf, p) -> buf.writeVarInt(p.pageOrdinal),
			buf -> new ToggleReltoPagePayload(buf.readVarInt())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record OpenBookBuilderPayload(
		boolean mainHand,
		String writingRealm,
		long writingTimeOfDay,
		int writingX,
		int writingY,
		int writingZ
	) implements CustomPacketPayload {
		public static final Type<OpenBookBuilderPayload> TYPE = new Type<>(Relto.id("open_book_builder"));
		public static final StreamCodec<FriendlyByteBuf, OpenBookBuilderPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeBoolean(p.mainHand);
				buf.writeUtf(p.writingRealm, 64);
				buf.writeLong(p.writingTimeOfDay);
				buf.writeInt(p.writingX);
				buf.writeInt(p.writingY);
				buf.writeInt(p.writingZ);
			},
			buf -> new OpenBookBuilderPayload(
				buf.readBoolean(), buf.readUtf(64), buf.readLong(), buf.readInt(), buf.readInt(), buf.readInt()
			)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * Opens the Multi-Page Interactive Linking / Descriptive Book Screen with live Stability %,
	 * Days-to-Collapse Countdown, 5 depleting Resource Percentages, Geological/Societal dossiers,
	 * and Live Revision eligibility!
	 */
	public record OpenLinkingBookPayload(
		int linkKindOrdinal, // 0=Relto, 1=Overworld, 2=Descriptive, 3=Location
		int ageId,
		String title,
		String dimId,
		boolean hasExplicitPos,
		double x, double y, double z,
		float yaw, float pitch,
		boolean collapsed,
		float stability,
		int seasonOrdinal,
		boolean hasConfig,
		AgeConfig config,
		float daysToCollapse,
		int revisionCount,
		boolean canRevise,
		int resCoalIron,
		int resCopperRedstone,
		int resGoldLapis,
		int resDiamondEmerald,
		int resTimber,
		int totalMined,
		String tribeSummary
	) implements CustomPacketPayload {
		public static final Type<OpenLinkingBookPayload> TYPE = new Type<>(Relto.id("open_linking_book"));
		public static final StreamCodec<FriendlyByteBuf, OpenLinkingBookPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeVarInt(p.linkKindOrdinal);
				buf.writeVarInt(p.ageId);
				buf.writeUtf(p.title, 64);
				buf.writeUtf(p.dimId, 64);
				buf.writeBoolean(p.hasExplicitPos);
				buf.writeDouble(p.x);
				buf.writeDouble(p.y);
				buf.writeDouble(p.z);
				buf.writeFloat(p.yaw);
				buf.writeFloat(p.pitch);
				buf.writeBoolean(p.collapsed);
				buf.writeFloat(p.stability);
				buf.writeVarInt(p.seasonOrdinal);
				buf.writeBoolean(p.hasConfig);
				if (p.hasConfig && p.config != null) AgeConfig.writeBuf(buf, p.config);
				buf.writeFloat(p.daysToCollapse);
				buf.writeVarInt(p.revisionCount);
				buf.writeBoolean(p.canRevise);
				buf.writeVarInt(p.resCoalIron);
				buf.writeVarInt(p.resCopperRedstone);
				buf.writeVarInt(p.resGoldLapis);
				buf.writeVarInt(p.resDiamondEmerald);
				buf.writeVarInt(p.resTimber);
				buf.writeVarInt(p.totalMined);
				buf.writeUtf(p.tribeSummary, 256);
			},
			buf -> {
				int kind = buf.readVarInt();
				int ageId = buf.readVarInt();
				String title = buf.readUtf(64);
				String dimId = buf.readUtf(64);
				boolean hasPos = buf.readBoolean();
				double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
				float yaw = buf.readFloat(), pitch = buf.readFloat();
				boolean collapsed = buf.readBoolean();
				float stability = buf.readFloat();
				int season = buf.readVarInt();
				boolean hasCfg = buf.readBoolean();
				AgeConfig cfg = hasCfg ? AgeConfig.readBuf(buf) : null;
				return new OpenLinkingBookPayload(
					kind, ageId, title, dimId, hasPos, x, y, z, yaw, pitch, collapsed, stability, season, hasCfg, cfg,
					buf.readFloat(), buf.readVarInt(), buf.readBoolean(),
					buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
					buf.readVarInt(), buf.readUtf(256)
				);
			}
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record OpenBindLocationPayload(
		boolean mainHand,
		String realmDisplay,
		String defaultLabel,
		int x, int y, int z
	) implements CustomPacketPayload {
		public static final Type<OpenBindLocationPayload> TYPE = new Type<>(Relto.id("open_bind_location"));
		public static final StreamCodec<FriendlyByteBuf, OpenBindLocationPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeBoolean(p.mainHand);
				buf.writeUtf(p.realmDisplay, 64);
				buf.writeUtf(p.defaultLabel, 64);
				buf.writeInt(p.x);
				buf.writeInt(p.y);
				buf.writeInt(p.z);
			},
			buf -> new OpenBindLocationPayload(buf.readBoolean(), buf.readUtf(64), buf.readUtf(64), buf.readInt(), buf.readInt(), buf.readInt())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record CreateAgePayload(boolean mainHand, AgeConfig config) implements CustomPacketPayload {
		public static final Type<CreateAgePayload> TYPE = new Type<>(Relto.id("create_age"));
		public static final StreamCodec<FriendlyByteBuf, CreateAgePayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeBoolean(p.mainHand);
				AgeConfig.writeBuf(buf, p.config);
			},
			buf -> new CreateAgePayload(buf.readBoolean(), AgeConfig.readBuf(buf))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * C2S: Player revised an existing Age's Descriptive Book (mode: 0=Soft Live Edit, 1=Same-Seed Rewrite, 2=Zero-Penalty Reset).
	 */
	public record ReviseAgePayload(int ageId, int mode, AgeConfig config) implements CustomPacketPayload {
		public static final Type<ReviseAgePayload> TYPE = new Type<>(Relto.id("revise_age"));
		public static final StreamCodec<FriendlyByteBuf, ReviseAgePayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeVarInt(p.ageId);
				buf.writeVarInt(p.mode);
				AgeConfig.writeBuf(buf, p.config);
			},
			buf -> new ReviseAgePayload(buf.readVarInt(), buf.readVarInt(), AgeConfig.readBuf(buf))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record LinkRequestPayload(
		int linkKindOrdinal,
		int ageId,
		String dimId,
		boolean hasExplicitPos,
		double x, double y, double z,
		float yaw, float pitch
	) implements CustomPacketPayload {
		public static final Type<LinkRequestPayload> TYPE = new Type<>(Relto.id("link_request"));
		public static final StreamCodec<FriendlyByteBuf, LinkRequestPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeVarInt(p.linkKindOrdinal);
				buf.writeVarInt(p.ageId);
				buf.writeUtf(p.dimId, 64);
				buf.writeBoolean(p.hasExplicitPos);
				buf.writeDouble(p.x);
				buf.writeDouble(p.y);
				buf.writeDouble(p.z);
				buf.writeFloat(p.yaw);
				buf.writeFloat(p.pitch);
			},
			buf -> new LinkRequestPayload(
				buf.readVarInt(), buf.readVarInt(), buf.readUtf(64), buf.readBoolean(),
				buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat()
			)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record BindLocationPayload(boolean mainHand, String label) implements CustomPacketPayload {
		public static final Type<BindLocationPayload> TYPE = new Type<>(Relto.id("bind_location"));
		public static final StreamCodec<FriendlyByteBuf, BindLocationPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeBoolean(p.mainHand);
				buf.writeUtf(p.label, 64);
			},
			buf -> new BindLocationPayload(buf.readBoolean(), buf.readUtf(64))
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * C2S: Client asks server what Relto book sits inside a Chiseled Bookshelf slot or Vanilla Lectern under crosshair!
	 */
	public record QueryShelfBookPayload(BlockPos pos, int slot) implements CustomPacketPayload {
		public static final Type<QueryShelfBookPayload> TYPE = new Type<>(Relto.id("query_shelf_book"));
		public static final StreamCodec<FriendlyByteBuf, QueryShelfBookPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeBlockPos(p.pos);
				buf.writeVarInt(p.slot);
			},
			buf -> new QueryShelfBookPayload(buf.readBlockPos(), buf.readVarInt())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * S2C: Live hover nameplate info for a Chiseled Bookshelf slot or Vanilla Lectern!
	 */
	public record ShelfBookInfoPayload(
		BlockPos pos,
		int slot,
		boolean hasBook,
		String title,
		String subtitle,
		String hint,
		int titleRgb
	) implements CustomPacketPayload {
		public static final Type<ShelfBookInfoPayload> TYPE = new Type<>(Relto.id("shelf_book_info"));
		public static final StreamCodec<FriendlyByteBuf, ShelfBookInfoPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeBlockPos(p.pos);
				buf.writeVarInt(p.slot);
				buf.writeBoolean(p.hasBook);
				buf.writeUtf(p.title, 96);
				buf.writeUtf(p.subtitle, 128);
				buf.writeUtf(p.hint, 96);
				buf.writeInt(p.titleRgb);
			},
			buf -> new ShelfBookInfoPayload(
				buf.readBlockPos(), buf.readVarInt(), buf.readBoolean(),
				buf.readUtf(96), buf.readUtf(128), buf.readUtf(96), buf.readInt()
			)
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}
}
