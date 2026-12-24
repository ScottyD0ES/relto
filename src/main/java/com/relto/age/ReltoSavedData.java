package com.relto.age;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.relto.Relto;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * World-level persistent storage for all Ages, Relto sanctuary setup, and player's last Overworld location.
 */
public final class ReltoSavedData extends SavedData {
	public record ReturnPoint(double x, double y, double z, float yaw, float pitch) {
		public static final Codec<ReturnPoint> CODEC = RecordCodecBuilder.create(inst -> inst.group(
			Codec.DOUBLE.fieldOf("x").forGetter(ReturnPoint::x),
			Codec.DOUBLE.fieldOf("y").forGetter(ReturnPoint::y),
			Codec.DOUBLE.fieldOf("z").forGetter(ReturnPoint::z),
			Codec.FLOAT.fieldOf("yaw").forGetter(ReturnPoint::yaw),
			Codec.FLOAT.fieldOf("pitch").forGetter(ReturnPoint::pitch)
		).apply(inst, ReturnPoint::new));
	}

	public static final Codec<ReltoSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.INT.fieldOf("next_age_id").forGetter(d -> d.nextAgeId),
		AgeState.CODEC.listOf().fieldOf("ages").forGetter(d -> new ArrayList<>(d.ages.values())),
		Codec.BOOL.fieldOf("relto_initialized").forGetter(d -> d.reltoInitialized),
		Codec.BOOL.fieldOf("visited_relto").forGetter(d -> d.visitedRelto),
		Codec.unboundedMap(Codec.STRING, ReturnPoint.CODEC).fieldOf("overworld_returns").forGetter(d -> d.overworldReturns)
	).apply(instance, ReltoSavedData::new));

	public static final SavedDataType<ReltoSavedData> TYPE = new SavedDataType<>(
		Relto.id("ages_data"),
		ReltoSavedData::new,
		CODEC,
		null
	);

	private int nextAgeId = 1;
	private final Map<Integer, AgeState> ages = new HashMap<>();
	private boolean reltoInitialized = false;
	private boolean visitedRelto = false;
	private final Map<String, ReturnPoint> overworldReturns = new HashMap<>();

	public ReltoSavedData() {}

	private ReltoSavedData(
		int nextAgeId,
		List<AgeState> ageList,
		boolean reltoInitialized,
		boolean visitedRelto,
		Map<String, ReturnPoint> overworldReturns
	) {
		this.nextAgeId = Math.max(1, nextAgeId);
		for (AgeState s : ageList) {
			this.ages.put(s.getAgeId(), s);
		}
		this.reltoInitialized = reltoInitialized;
		this.visitedRelto = visitedRelto;
		this.overworldReturns.putAll(overworldReturns);
	}

	public static ReltoSavedData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	public AgeState createAge(AgeConfig config, long gameTime) {
		int id = nextAgeId++;
		AgeState state = new AgeState(id, config, gameTime);
		ages.put(id, state);
		setDirty();
		return state;
	}

	public Optional<AgeState> getAge(int ageId) {
		return Optional.ofNullable(ages.get(ageId));
	}

	public Collection<AgeState> getAllAges() {
		return ages.values();
	}

	public boolean isReltoInitialized() { return reltoInitialized; }
	public void setReltoInitialized(boolean v) { this.reltoInitialized = v; setDirty(); }

	public boolean hasVisitedRelto() { return visitedRelto; }
	public void setVisitedRelto(boolean v) { this.visitedRelto = v; setDirty(); }

	public void saveOverworldReturn(String playerUuid, double x, double y, double z, float yaw, float pitch) {
		overworldReturns.put(playerUuid, new ReturnPoint(x, y, z, yaw, pitch));
		setDirty();
	}

	public Optional<ReturnPoint> getOverworldReturn(String playerUuid) {
		return Optional.ofNullable(overworldReturns.get(playerUuid));
	}
}
