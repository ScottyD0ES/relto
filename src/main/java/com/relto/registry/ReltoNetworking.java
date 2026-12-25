package com.relto.registry;

import com.relto.Relto;
import com.relto.age.AgeConfig;
import com.relto.age.AgeEnums;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C and C2S networking payloads for Book Builder, Linking Panel, Location Binding, and live Age atmospheric sync.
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
		// C2S
		PayloadTypeRegistry.serverboundPlay().register(CreateAgePayload.TYPE, CreateAgePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(LinkRequestPayload.TYPE, LinkRequestPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BindLocationPayload.TYPE, BindLocationPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ToggleReltoPagePayload.TYPE, ToggleReltoPagePayload.CODEC);
	}

	/**
	 * Syncs an Age's visual config, live stability, season, sky time, weather, tremor intensity,
	 * and Relto Page unlocked/enabled bitmasks to the client.
	 */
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

	/**
	 * S2C: Displays an atmospheric Myst arrival / discovery title banner and optional Linking Flash!
	 */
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

	/**
	 * C2S: Player toggled one of their unlocked Relto Pages ON/OFF inside their Relto Book!
	 */
	public record ToggleReltoPagePayload(int pageOrdinal) implements CustomPacketPayload {
		public static final Type<ToggleReltoPagePayload> TYPE = new Type<>(Relto.id("toggle_relto_page"));
		public static final StreamCodec<FriendlyByteBuf, ToggleReltoPagePayload> CODEC = StreamCodec.of(
			(buf, p) -> buf.writeVarInt(p.pageOrdinal),
			buf -> new ToggleReltoPagePayload(buf.readVarInt())
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * Opens the two-page World Builder Screen with auto-captured environmental writing context.
	 */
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
	 * Opens the Bound Linking Book Screen (Relto, Overworld, Descriptive Book, or Location Linking Book).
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
		AgeConfig config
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
				return new OpenLinkingBookPayload(kind, ageId, title, dimId, hasPos, x, y, z, yaw, pitch, collapsed, stability, season, hasCfg, cfg);
			}
		);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * Opens the 1-tap Bind Current Location screen for a Blank Linking Book.
	 */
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

	/**
	 * C2S: Player clicked "Write Descriptive Book" in the Book Builder UI.
	 */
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
	 * C2S: Player touched the Linking Panel in a Bound Book screen.
	 */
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

	/**
	 * C2S: Player clicked "Bind to Current Location" on a Blank Linking Book.
	 */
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
}
