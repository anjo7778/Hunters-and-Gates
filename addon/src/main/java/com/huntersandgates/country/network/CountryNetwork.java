package com.huntersandgates.country.network;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel.BorderPolicy;
import com.huntersandgates.country.CountryModel.Relation;
import com.huntersandgates.country.CountryModel.RoadPolicy;
import com.huntersandgates.country.CountryModel.SupplyRegion;
import com.huntersandgates.country.CountryModel.TrafficSide;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryServer.*;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Authenticated country administration and public views; no client supplies a player identity. */
public final class CountryNetwork {
    /** Snapshot layout includes explicit road policy; older peers must renegotiate. */
    public static final String VERSION = "2";
    private static volatile Consumer<Reply> clientReceiver = ignored -> {};
    private static final Map<ServerPlayer, RequestBudget> BUDGETS = new WeakHashMap<>();

    private CountryNetwork() {}

    public static void setClientReceiver(Consumer<Reply> receiver) {
        clientReceiver = receiver == null ? ignored -> {} : receiver;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(VERSION);
        registrar.playToServer(Read.TYPE, Read.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player && allowed(player)) {
                context.reply(new Reply(payload.requestId(), "loaded", "Countries loaded.", CountryServer.snapshot(player)));
            }
        });
        registrar.playToServer(Apply.TYPE, Apply.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player && allowed(player)) {
                var result = CountryServer.apply(player, payload.expectedRevision(), payload.edit());
                context.reply(reply(payload.requestId(), result));
            }
        });
        registrar.playToServer(RoadApply.TYPE, RoadApply.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player && allowed(player)) {
                var result = CountryServer.applyRoad(player, payload.expectedRevision(), payload.edit());
                context.reply(reply(payload.requestId(), result));
            }
        });
        registrar.playToServer(Diplomacy.TYPE, Diplomacy.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player && allowed(player)) {
                var result = CountryServer.diplomacy(player, payload.expectedRevision(), payload.first(), payload.second(), payload.relation());
                context.reply(reply(payload.requestId(), result));
            }
        });
        registrar.playToServer(Migrate.TYPE, Migrate.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player && allowed(player)) {
                var result = CountryServer.migrate(player, payload.expectedRevision(), payload.countryId(), payload.cityId());
                context.reply(reply(payload.requestId(), result));
            }
        });
        registrar.playToClient(Reply.TYPE, Reply.CODEC, (payload, context) -> clientReceiver.accept(payload));
    }

    private static Reply reply(long request, Result result) {
        return new Reply(request, result.status(), result.message(), result.snapshot());
    }

    private static boolean allowed(ServerPlayer player) {
        return BUDGETS.computeIfAbsent(player, ignored -> new RequestBudget()).take(System.nanoTime());
    }

    private static final class RequestBudget {
        private double tokens = 8;
        private long updated = System.nanoTime();
        boolean take(long now) {
            tokens = Math.min(8, tokens + Math.max(0L, now - updated) / 250_000_000.0);
            updated = now;
            if (tokens < 1) return false;
            tokens--;
            return true;
        }
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, name));
    }

    public record Read(long requestId) implements CustomPacketPayload {
        public static final Type<Read> TYPE = CountryNetwork.type("country_read");
        public static final StreamCodec<RegistryFriendlyByteBuf, Read> CODEC = new StreamCodec<>() {
            public Read decode(RegistryFriendlyByteBuf buffer) { return new Read(nonnegative(buffer.readVarLong(), "request")); }
            public void encode(RegistryFriendlyByteBuf buffer, Read payload) { buffer.writeVarLong(payload.requestId()); }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Apply(long requestId, long expectedRevision, Edit edit) implements CustomPacketPayload {
        public static final Type<Apply> TYPE = CountryNetwork.type("country_apply");
        public static final StreamCodec<RegistryFriendlyByteBuf, Apply> CODEC = new StreamCodec<>() {
            public Apply decode(RegistryFriendlyByteBuf buffer) {
                long request = nonnegative(buffer.readVarLong(), "request"), revision = nonnegative(buffer.readVarLong(), "revision");
                return new Apply(request, revision, new Edit(countryId(buffer), buffer.readUtf(48), buffer.readUtf(48),
                        enumValue(buffer, BorderPolicy.values()), buffer.readBoolean(), buffer.readBoolean()));
            }
            public void encode(RegistryFriendlyByteBuf buffer, Apply payload) {
                buffer.writeVarLong(payload.requestId()); buffer.writeVarLong(payload.expectedRevision());
                var edit = payload.edit();
                buffer.writeVarInt(edit.countryId()); buffer.writeUtf(edit.name(), 48); buffer.writeUtf(edit.capitalName(), 48);
                buffer.writeByte(edit.border().ordinal()); buffer.writeBoolean(edit.migrationAllowed()); buffer.writeBoolean(edit.internationalAid());
            }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record RoadApply(long requestId, long expectedRevision, RoadEdit edit) implements CustomPacketPayload {
        public static final Type<RoadApply> TYPE = CountryNetwork.type("country_road_apply");
        public static final StreamCodec<RegistryFriendlyByteBuf, RoadApply> CODEC = new StreamCodec<>() {
            public RoadApply decode(RegistryFriendlyByteBuf buffer) {
                long request = nonnegative(buffer.readVarLong(), "request"), revision = nonnegative(buffer.readVarLong(), "revision");
                return new RoadApply(request, revision, new RoadEdit(countryId(buffer), readRoadPolicy(buffer)));
            }
            public void encode(RegistryFriendlyByteBuf buffer, RoadApply payload) {
                buffer.writeVarLong(payload.requestId()); buffer.writeVarLong(payload.expectedRevision());
                buffer.writeVarInt(payload.edit().countryId()); writeRoadPolicy(buffer, payload.edit().road());
            }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Diplomacy(long requestId, long expectedRevision, int first, int second, Relation relation) implements CustomPacketPayload {
        public static final Type<Diplomacy> TYPE = CountryNetwork.type("country_relation");
        public static final StreamCodec<RegistryFriendlyByteBuf, Diplomacy> CODEC = new StreamCodec<>() {
            public Diplomacy decode(RegistryFriendlyByteBuf buffer) {
                return new Diplomacy(nonnegative(buffer.readVarLong(), "request"), nonnegative(buffer.readVarLong(), "revision"),
                        countryId(buffer), countryId(buffer), enumValue(buffer, Relation.values()));
            }
            public void encode(RegistryFriendlyByteBuf buffer, Diplomacy payload) {
                buffer.writeVarLong(payload.requestId()); buffer.writeVarLong(payload.expectedRevision());
                buffer.writeVarInt(payload.first()); buffer.writeVarInt(payload.second()); buffer.writeByte(payload.relation().ordinal());
            }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Migrate(long requestId, long expectedRevision, int countryId, int cityId) implements CustomPacketPayload {
        public static final Type<Migrate> TYPE = CountryNetwork.type("country_migrate");
        public static final StreamCodec<RegistryFriendlyByteBuf, Migrate> CODEC = new StreamCodec<>() {
            public Migrate decode(RegistryFriendlyByteBuf buffer) {
                return new Migrate(nonnegative(buffer.readVarLong(), "request"), nonnegative(buffer.readVarLong(), "revision"),
                        CountryNetwork.countryId(buffer), bounded(buffer.readVarInt(), 0, 8, "city id"));
            }
            public void encode(RegistryFriendlyByteBuf buffer, Migrate payload) {
                buffer.writeVarLong(payload.requestId()); buffer.writeVarLong(payload.expectedRevision());
                buffer.writeVarInt(payload.countryId()); buffer.writeVarInt(payload.cityId());
            }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Reply(long requestId, String status, String message, Snapshot snapshot) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = CountryNetwork.type("country_state");
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = new StreamCodec<>() {
            public Reply decode(RegistryFriendlyByteBuf buffer) {
                return new Reply(nonnegative(buffer.readVarLong(), "request"), buffer.readUtf(32), buffer.readUtf(1024), readSnapshot(buffer));
            }
            public void encode(RegistryFriendlyByteBuf buffer, Reply payload) {
                buffer.writeVarLong(payload.requestId()); buffer.writeUtf(payload.status(), 32); buffer.writeUtf(payload.message(), 1024);
                writeSnapshot(buffer, payload.snapshot());
            }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void writeSnapshot(RegistryFriendlyByteBuf buffer, Snapshot state) {
        buffer.writeVarLong(state.revision()); buffer.writeBoolean(state.healthy()); buffer.writeBoolean(state.canEdit());
        var config = state.config();
        buffer.writeVarInt(config.countryCount()); buffer.writeVarInt(config.countrySize()); buffer.writeVarInt(config.regionalCities());
        writeCount(buffer, state.countries().size(), 32);
        for (var country : state.countries()) {
            buffer.writeVarInt(country.id()); buffer.writeUtf(country.name(), 48);
            buffer.writeUtf(country.government(), 128); buffer.writeUtf(country.association(), 128);
            buffer.writeInt(country.minX()); buffer.writeInt(country.minZ()); buffer.writeInt(country.maxX()); buffer.writeInt(country.maxZ());
            buffer.writeByte(country.border().ordinal()); buffer.writeBoolean(country.migrationAllowed()); buffer.writeBoolean(country.internationalAid());
            writeRoadPolicy(buffer, country.road());
            writeCount(buffer, country.cities().size(), 9);
            for (var city : country.cities()) {
                buffer.writeVarInt(city.id()); buffer.writeUtf(city.name(), 48);
                buffer.writeInt(city.x()); buffer.writeInt(city.z()); buffer.writeVarInt(city.radius()); buffer.writeBoolean(city.capital());
            }
            buffer.writeVarInt(country.citizens()); buffer.writeVarInt(country.residents()); buffer.writeVarInt(country.guilds());
            buffer.writeVarInt(country.emergencies()); buffer.writeVarLong(country.aidSent()); buffer.writeVarLong(country.aidReceived());
            writeCount(buffer, country.rankings().size(), 10);
            for (var rank : country.rankings()) {
                buffer.writeUtf(rank.name(), 256); buffer.writeUtf(rank.rank(), 16); buffer.writeVarInt(rank.level()); buffer.writeUtf(rank.guild(), 128);
            }
        }
        writeCount(buffer, state.relations().size(), 496);
        for (var relation : state.relations()) {
            buffer.writeVarInt(relation.first()); buffer.writeVarInt(relation.second()); buffer.writeByte(relation.relation().ordinal());
        }
        buffer.writeBoolean(state.player() != null);
        if (state.player() != null) {
            var player = state.player();
            buffer.writeVarInt(player.nationality()); buffer.writeVarInt(player.residence()); buffer.writeVarInt(player.city());
            buffer.writeVarLong(player.lastMigrationCycle());
        }
        buffer.writeVarLong(state.completedCycle()); buffer.writeVarInt(state.pending()); buffer.writeUtf(state.notice(), 2048);
    }

    public static Snapshot readSnapshot(RegistryFriendlyByteBuf buffer) {
        long revision = nonnegative(buffer.readVarLong(), "revision");
        boolean healthy = buffer.readBoolean(), editable = buffer.readBoolean();
        CountryConfig config;
        try { config = new CountryConfig(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()); }
        catch (IllegalArgumentException invalid) { throw new DecoderException("Invalid country configuration", invalid); }
        int count = count(buffer, 32);
        var ids = new HashSet<Integer>();
        List<CountryView> countries = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            int id = countryId(buffer);
            if (!ids.add(id)) throw new DecoderException("Duplicate country id");
            String name = buffer.readUtf(48), government = buffer.readUtf(128), association = buffer.readUtf(128);
            int minX = buffer.readInt(), minZ = buffer.readInt(), maxX = buffer.readInt(), maxZ = buffer.readInt();
            if (minX >= maxX || minZ >= maxZ) throw new DecoderException("Invalid country bounds");
            var border = enumValue(buffer, BorderPolicy.values());
            boolean migration = buffer.readBoolean(), aid = buffer.readBoolean();
            RoadPolicy road = readRoadPolicy(buffer);
            int cityCount = count(buffer, 9);
            var cityIds = new HashSet<Integer>();
            List<CityView> cities = new ArrayList<>(cityCount);
            for (int c = 0; c < cityCount; c++) {
                int cityId = bounded(buffer.readVarInt(), 0, 8, "city id");
                if (!cityIds.add(cityId)) throw new DecoderException("Duplicate city id");
                cities.add(new CityView(cityId, buffer.readUtf(48), buffer.readInt(), buffer.readInt(),
                        bounded(buffer.readVarInt(), 1, 65536, "city radius"), buffer.readBoolean()));
            }
            int citizens = nonnegative(buffer.readVarInt(), "citizens"), residents = nonnegative(buffer.readVarInt(), "residents");
            int guilds = nonnegative(buffer.readVarInt(), "guilds"), emergencies = nonnegative(buffer.readVarInt(), "emergencies");
            long sent = nonnegative(buffer.readVarLong(), "aid sent"), received = nonnegative(buffer.readVarLong(), "aid received");
            int rankCount = count(buffer, 10);
            List<RankView> rankings = new ArrayList<>(rankCount);
            for (int r = 0; r < rankCount; r++) rankings.add(new RankView(buffer.readUtf(256), buffer.readUtf(16),
                    bounded(buffer.readVarInt(), 1, 100, "hunter level"), buffer.readUtf(128)));
            countries.add(new CountryView(id, name, government, association, minX, minZ, maxX, maxZ, border,
                    migration, aid, road, List.copyOf(cities), citizens, residents, guilds, emergencies, sent, received, List.copyOf(rankings)));
        }
        int relationCount = count(buffer, 496);
        List<RelationView> relations = new ArrayList<>(relationCount);
        var pairs = new HashSet<Long>();
        for (int r = 0; r < relationCount; r++) {
            int first = countryId(buffer), second = countryId(buffer);
            long pair = ((long) Math.min(first, second) << 32) | Math.max(first, second);
            if (first == second || !pairs.add(pair)) throw new DecoderException("Invalid or repeated country relation");
            relations.add(new RelationView(first, second, enumValue(buffer, Relation.values())));
        }
        CitizenView player = null;
        if (buffer.readBoolean()) player = new CitizenView(countryId(buffer), countryId(buffer),
                bounded(buffer.readVarInt(), 0, 8, "city id"), checkpoint(buffer.readVarLong(), "migration cycle"));
        if (healthy && player == null) throw new DecoderException("Healthy country snapshot is missing its player record");
        long completed = checkpoint(buffer.readVarLong(), "completed cycle");
        int pending = nonnegative(buffer.readVarInt(), "pending work");
        return new Snapshot(revision, healthy, editable, config, List.copyOf(countries), List.copyOf(relations), player,
                completed, pending, buffer.readUtf(2048));
    }

    private static void writeRoadPolicy(RegistryFriendlyByteBuf buffer, RoadPolicy road) {
        buffer.writeByte(road.trafficSide().ordinal()); buffer.writeByte(road.supplyRegion().ordinal());
        buffer.writeBoolean(road.importsAllowed());
    }
    private static RoadPolicy readRoadPolicy(RegistryFriendlyByteBuf buffer) {
        return new RoadPolicy(enumValue(buffer, TrafficSide.values()), enumValue(buffer, SupplyRegion.values()), buffer.readBoolean());
    }
    private static <T> T enumValue(RegistryFriendlyByteBuf buffer, T[] values) {
        int ordinal = buffer.readUnsignedByte();
        if (ordinal >= values.length) throw new DecoderException("Unknown country enum value");
        return values[ordinal];
    }
    private static int countryId(RegistryFriendlyByteBuf buffer) { return bounded(buffer.readVarInt(), 0, 31, "country id"); }
    private static int count(RegistryFriendlyByteBuf buffer, int max) { return bounded(buffer.readVarInt(), 0, max, "record count"); }
    private static int bounded(int value, int min, int max, String field) {
        if (value < min || value > max) throw new DecoderException("Invalid " + field);
        return value;
    }
    private static int nonnegative(int value, String field) { return bounded(value, 0, Integer.MAX_VALUE, field); }
    private static long nonnegative(long value, String field) {
        if (value < 0) throw new DecoderException("Invalid " + field);
        return value;
    }
    private static long checkpoint(long value, String field) {
        if (value < -1) throw new DecoderException("Invalid " + field);
        return value;
    }
    private static void writeCount(RegistryFriendlyByteBuf buffer, int count, int max) {
        if (count < 0 || count > max) throw new IllegalArgumentException("Oversized country snapshot");
        buffer.writeVarInt(count);
    }
}
