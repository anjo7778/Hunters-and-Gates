package com.huntersandgates.phone;

import com.huntersandgates.HuntersGates;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-to-client only: held-item use receives the authenticated owner's bounded projection. */
public final class PhoneNetwork {
    private static volatile Consumer<Open> receiver = ignored -> {};
    private PhoneNetwork() {}
    public static void setClientReceiver(Consumer<Open> value) { receiver = value == null ? ignored -> {} : value; }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Open.TYPE, Open.CODEC, (payload, context) -> receiver.accept(payload));
    }
    public static boolean connected(ServerPlayer player) {
        return player.connection != null && player.connection.getConnection().channel() != null
                && player.connection.hasChannel(Open.TYPE);
    }
    public static void open(ServerPlayer player, Open view) {
        if (connected(player)) PacketDistributor.sendToPlayer(player, view);
    }
    private static int count(RegistryFriendlyByteBuf b, int limit, boolean available) {
        int n = b.readVarInt();
        if (n < 0 || n > limit || (!available && n != 0)) throw new DecoderException("Invalid phone record count");
        return n;
    }
    private static long cycle(RegistryFriendlyByteBuf b) {
        long n = b.readVarLong();
        if (n < 0) throw new DecoderException("Invalid phone cycle");
        return n;
    }
    public record Open(PhoneFeed.Snapshot feed, PhoneInbox.View inbox, PhonePublic.Snapshot publicView) implements CustomPacketPayload {
        public Open(PhoneFeed.Snapshot feed, PhoneInbox.View inbox) { this(feed, inbox, PhonePublic.unavailable()); }
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "phone_open_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = new StreamCodec<>() {
            @Override public Open decode(RegistryFriendlyByteBuf b) {
                boolean available = b.readBoolean();
                int n = count(b, PhoneFeed.MAX_REPORTS, available);
                var reports = new ArrayList<PhoneFeed.Report>(n);
                for (int i = 0; i < n; i++) {
                    String title = b.readUtf(PhoneFeed.MAX_TITLE), detail = b.readUtf(PhoneFeed.MAX_DETAIL);
                    int country = b.readVarInt();
                    if (country < 0 || country > 31) throw new DecoderException("Invalid phone report country");
                    reports.add(new PhoneFeed.Report(title, detail, country, cycle(b), b.readBoolean()));
                }
                boolean communications = b.readBoolean(), alerts = b.readBoolean();
                n = count(b, PhoneInbox.MAX_CONTACTS, communications);
                var contacts = new ArrayList<PhoneInbox.Contact>(n);
                for (int i = 0; i < n; i++) contacts.add(new PhoneInbox.Contact(
                        b.readUtf(PhoneInbox.MAX_NAME), b.readUtf(PhoneInbox.MAX_NAME)));
                n = count(b, PhoneInbox.MAX_VISIBLE, communications);
                var messages = new ArrayList<PhoneInbox.Message>(n);
                for (int i = 0; i < n; i++) messages.add(new PhoneInbox.Message(b.readUtf(PhoneInbox.MAX_NAME),
                        b.readUtf(PhoneInbox.MAX_TEXT), b.readUtf(PhoneInbox.MAX_NAME), cycle(b)));
                boolean standingsAvailable = b.readBoolean();
                n = count(b, PhonePublic.MAX_RANKS, standingsAvailable);
                var ranks = new ArrayList<PhonePublic.Rank>(n);
                for (int i = 0; i < n; i++) {
                    String scope = b.readUtf(PhonePublic.MAX_LABEL), category = b.readUtf(PhonePublic.MAX_LABEL);
                    int place = b.readVarInt(); String name = b.readUtf(PhonePublic.MAX_LABEL); long score = b.readVarLong();
                    if (place < 1 || place > 3 || score < 1) throw new DecoderException("Invalid public standing");
                    ranks.add(new PhonePublic.Rank(scope, category, place, name, score,
                            b.readUtf(PhonePublic.MAX_LABEL), b.readUtf(PhonePublic.MAX_DETAIL)));
                }
                boolean crisesAvailable = b.readBoolean();
                n = count(b, PhonePublic.MAX_CRISISES, crisesAvailable);
                var crises = new ArrayList<PhonePublic.Crisis>(n);
                for (int i = 0; i < n; i++) crises.add(new PhonePublic.Crisis(b.readUtf(PhonePublic.MAX_LABEL),
                        b.readUtf(PhonePublic.MAX_LABEL), b.readUtf(PhonePublic.MAX_LABEL), cycle(b), b.readUtf(PhonePublic.MAX_DETAIL)));
                return new Open(new PhoneFeed.Snapshot(available, reports),
                        new PhoneInbox.View(communications, alerts, contacts, messages),
                        new PhonePublic.Snapshot(standingsAvailable, crisesAvailable, ranks, crises));
            }
            @Override public void encode(RegistryFriendlyByteBuf b, Open payload) {
                b.writeBoolean(payload.feed().available()); b.writeVarInt(payload.feed().reports().size());
                for (var r : payload.feed().reports()) {
                    b.writeUtf(r.title(), PhoneFeed.MAX_TITLE); b.writeUtf(r.detail(), PhoneFeed.MAX_DETAIL);
                    b.writeVarInt(r.country()); b.writeVarLong(r.cycle()); b.writeBoolean(r.verified());
                }
                b.writeBoolean(payload.inbox().available()); b.writeBoolean(payload.inbox().alerts());
                b.writeVarInt(payload.inbox().contacts().size());
                for (var c : payload.inbox().contacts()) {
                    b.writeUtf(c.name(), PhoneInbox.MAX_NAME); b.writeUtf(c.service(), PhoneInbox.MAX_NAME);
                }
                b.writeVarInt(payload.inbox().messages().size());
                for (var m : payload.inbox().messages()) {
                    b.writeUtf(m.sender(), PhoneInbox.MAX_NAME); b.writeUtf(m.title(), PhoneInbox.MAX_TEXT);
                    b.writeUtf(m.status(), PhoneInbox.MAX_NAME); b.writeVarLong(m.cycle());
                }
                var publicView = payload.publicView();
                b.writeBoolean(publicView.ranksAvailable()); b.writeVarInt(publicView.ranks().size());
                for (var rank : publicView.ranks()) {
                    b.writeUtf(rank.scope(), PhonePublic.MAX_LABEL); b.writeUtf(rank.category(), PhonePublic.MAX_LABEL);
                    b.writeVarInt(rank.place()); b.writeUtf(rank.name(), PhonePublic.MAX_LABEL); b.writeVarLong(rank.score());
                    b.writeUtf(rank.title(), PhonePublic.MAX_LABEL); b.writeUtf(rank.evidence(), PhonePublic.MAX_DETAIL);
                }
                b.writeBoolean(publicView.crisesAvailable()); b.writeVarInt(publicView.crises().size());
                for (var crisis : publicView.crises()) {
                    b.writeUtf(crisis.name(), PhonePublic.MAX_LABEL); b.writeUtf(crisis.phase(), PhonePublic.MAX_LABEL);
                    b.writeUtf(crisis.region(), PhonePublic.MAX_LABEL); b.writeVarLong(crisis.day());
                    b.writeUtf(crisis.advisory(), PhonePublic.MAX_DETAIL);
                }
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
