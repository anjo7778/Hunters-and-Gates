package com.huntersandgates.policy.network;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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

/** Server-authoritative world editing. Common registration never loads a client screen. */
public final class PowerPolicyNetwork {
    public record FamilyInfo(String id, String name, String category, boolean implemented,
                             boolean playerUse, boolean npcUse, boolean restricted, List<String> progressionWarnings) {
        public FamilyInfo(String id,String name,String category,boolean implemented,boolean playerUse,boolean npcUse,boolean restricted){
            this(id,name,category,implemented,playerUse,npcUse,restricted,List.of());
        }
        public FamilyInfo {
            progressionWarnings=List.copyOf(progressionWarnings);
            if(progressionWarnings.size()>16||progressionWarnings.stream().anyMatch(s->s.isBlank()||s.length()>512))
                throw new IllegalArgumentException("Invalid progression notices");
        }
    }
    private static volatile Consumer<Reply> clientReceiver = ignored -> {};
    // Main-thread handlers only. Weak keys release disconnected players without a session registry.
    private static final Map<ServerPlayer, RequestBudget> BUDGETS = new WeakHashMap<>();

    private PowerPolicyNetwork() {}

    public static void setClientReceiver(Consumer<Reply> receiver) {
        clientReceiver = receiver == null ? ignored -> {} : receiver;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("3");
        registrar.playToServer(Read.TYPE, Read.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player && allowed(player)) {
                context.reply(reply(player,payload.requestId(), "loaded", "World settings loaded.", PowerPolicyServer.snapshot(player)));
            }
        });
        registrar.playToServer(Apply.TYPE, Apply.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player && allowed(player)) {
                var result = PowerPolicyServer.apply(player, payload.expectedRevision(), payload.policy());
                context.reply(reply(player,payload.requestId(), result.status(), result.message(), result.snapshot()));
            }
        });
        registrar.playToClient(Reply.TYPE, Reply.CODEC, (payload, context) -> clientReceiver.accept(payload));
    }

    private static Reply reply(ServerPlayer viewer,long requestId, String status, String message, PowerPolicyServer.Snapshot snapshot) {
        return new Reply(requestId, status, message, snapshot.revision(), snapshot.policy(), snapshot.canEdit(),
                snapshot.legacyUniqueBlocked(), snapshot.holders(), snapshot.notice(), catalog(viewer));
    }

    public static List<FamilyInfo> catalog() {
        return catalog(null);
    }
    public static List<FamilyInfo> catalog(ServerPlayer viewer) {
        return PowerCatalog.get().families().values().stream().map(family -> new FamilyInfo(family.id(), family.name(),
                family.category(), family.enabled(), family.playerUse(), family.npcUse(), family.restricted(),
                family.id().equals("sans")?com.huntersandgates.families.sans.SansQualification.configurationWarnings(viewer):List.of()))
                .toList();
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
        public static final Type<Read> TYPE = PowerPolicyNetwork.type("policy_read");
        public static final StreamCodec<RegistryFriendlyByteBuf, Read> CODEC = new StreamCodec<>() {
            @Override public Read decode(RegistryFriendlyByteBuf buffer) { return new Read(buffer.readVarLong()); }
            @Override public void encode(RegistryFriendlyByteBuf buffer, Read payload) { buffer.writeVarLong(payload.requestId()); }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Apply(long requestId, long expectedRevision, PowerPolicy policy) implements CustomPacketPayload {
        public static final Type<Apply> TYPE = PowerPolicyNetwork.type("policy_apply");
        public static final StreamCodec<RegistryFriendlyByteBuf, Apply> CODEC = new StreamCodec<>() {
            @Override public Apply decode(RegistryFriendlyByteBuf buffer) {
                long request = buffer.readVarLong(), revision = buffer.readVarLong();
                if (revision < 0) throw new DecoderException("Negative policy revision");
                return new Apply(request, revision, PowerPolicyWire.read(buffer));
            }
            @Override public void encode(RegistryFriendlyByteBuf buffer, Apply payload) {
                buffer.writeVarLong(payload.requestId());
                buffer.writeVarLong(payload.expectedRevision());
                PowerPolicyWire.write(buffer, payload.policy());
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Reply(long requestId, String status, String message, long revision, PowerPolicy policy,
                        boolean canEdit, boolean legacyUniqueBlocked, Map<String, Integer> holders,
                        String notice, List<FamilyInfo> catalog) implements CustomPacketPayload {
        public Reply { holders = Map.copyOf(holders); catalog = List.copyOf(catalog); }
        public static final Type<Reply> TYPE = PowerPolicyNetwork.type("policy_state");
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = new StreamCodec<>() {
            @Override public Reply decode(RegistryFriendlyByteBuf buffer) {
                long request = buffer.readVarLong();
                String status = buffer.readUtf(32), message = buffer.readUtf(1024);
                long revision = buffer.readVarLong();
                if (revision < 0) throw new DecoderException("Negative policy revision");
                PowerPolicy policy = PowerPolicyWire.read(buffer);
                boolean canEdit = buffer.readBoolean(), blocked = buffer.readBoolean();
                int holderCount = PowerPolicyWire.boundedCount(buffer);
                Map<String, Integer> holders = new LinkedHashMap<>();
                for (int i = 0; i < holderCount; i++) {
                    String id = buffer.readUtf(80);
                    int count = buffer.readVarInt();
                    if (count < 0 || holders.put(id, count) != null) throw new DecoderException("Invalid holder counts");
                }
                String notice = buffer.readUtf(2048);
                int familyCount = PowerPolicyWire.boundedCount(buffer);
                List<FamilyInfo> catalog = new ArrayList<>();
                for (int i = 0; i < familyCount; i++) {
                    String id=buffer.readUtf(80),name=buffer.readUtf(100),category=buffer.readUtf(80);
                    boolean implemented=buffer.readBoolean(),playerUse=buffer.readBoolean(),npcUse=buffer.readBoolean(),restricted=buffer.readBoolean();
                    int count=buffer.readVarInt();if(count<0||count>16)throw new DecoderException("Invalid progression notice count");
                    var warnings=new ArrayList<String>();for(int j=0;j<count;j++)warnings.add(buffer.readUtf(512));
                    catalog.add(new FamilyInfo(id,name,category,implemented,playerUse,npcUse,restricted,warnings));
                }
                return new Reply(request, status, message, revision, policy, canEdit, blocked, holders, notice, catalog);
            }
            @Override public void encode(RegistryFriendlyByteBuf buffer, Reply payload) {
                buffer.writeVarLong(payload.requestId());
                buffer.writeUtf(payload.status(), 32);
                buffer.writeUtf(payload.message(), 1024);
                buffer.writeVarLong(payload.revision());
                PowerPolicyWire.write(buffer, payload.policy());
                buffer.writeBoolean(payload.canEdit());
                buffer.writeBoolean(payload.legacyUniqueBlocked());
                if (payload.holders().size() > 256 || payload.catalog().size() > 256) throw new IllegalArgumentException("Oversized policy snapshot");
                buffer.writeVarInt(payload.holders().size());
                payload.holders().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
                    buffer.writeUtf(entry.getKey(), 80);
                    buffer.writeVarInt(entry.getValue());
                });
                buffer.writeUtf(payload.notice(), 2048);
                buffer.writeVarInt(payload.catalog().size());
                for (FamilyInfo family : payload.catalog()) {
                    buffer.writeUtf(family.id(), 80); buffer.writeUtf(family.name(), 100); buffer.writeUtf(family.category(), 80);
                    buffer.writeBoolean(family.implemented()); buffer.writeBoolean(family.playerUse());
                    buffer.writeBoolean(family.npcUse()); buffer.writeBoolean(family.restricted());
                    buffer.writeVarInt(family.progressionWarnings().size());
                    for(String warning:family.progressionWarnings())buffer.writeUtf(warning,512);
                }
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
