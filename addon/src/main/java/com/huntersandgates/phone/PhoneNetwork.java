package com.huntersandgates.phone;

import com.huntersandgates.HuntersGates;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.UUID;
import net.neoforged.fml.ModList;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Bounded phone projections and owner-scoped, single-use native service requests. */
public final class PhoneNetwork {
    private static volatile Consumer<Open> receiver = ignored -> {};
    private static volatile Consumer<BankReply> bankReceiver = ignored -> {};
    private static volatile Consumer<MarketReply> marketReceiver = ignored -> {};
    private static volatile Consumer<EstateReply> estateReceiver = ignored -> {};
    private static volatile Consumer<CredentialReply> credentialReceiver=ignored->{};
    private static volatile Consumer<SafetyReply> safetyReceiver=ignored->{};
    private static volatile Consumer<TravelReply> travelReceiver=ignored->{};
    private static volatile Consumer<FinanceReply> financeReceiver=ignored->{};
    private static volatile Consumer<ChatReply> chatReceiver=ignored->{};
    private static volatile Consumer<WatchUpdate> watchReceiver=ignored->{};
    private static volatile Consumer<PreferencesReply> preferencesReceiver=ignored->{};
    private PhoneNetwork() {}
    public static void setClientReceiver(Consumer<Open> value) { receiver = value == null ? ignored -> {} : value; }
    public static void setBankReceiver(Consumer<BankReply> value) { bankReceiver = value == null ? ignored -> {} : value; }
    public static void setMarketReceiver(Consumer<MarketReply> value) { marketReceiver = value == null ? ignored -> {} : value; }
    public static void setEstateReceiver(Consumer<EstateReply> value){estateReceiver=value==null?ignored->{}:value;}
    public static void setCredentialReceiver(Consumer<CredentialReply> value){credentialReceiver=value==null?ignored->{}:value;}
    public static void setSafetyReceiver(Consumer<SafetyReply> value){safetyReceiver=value==null?ignored->{}:value;}
    public static void setTravelReceiver(Consumer<TravelReply> value){travelReceiver=value==null?ignored->{}:value;}
    public static void setFinanceReceiver(Consumer<FinanceReply> value){financeReceiver=value==null?ignored->{}:value;}
    public static void setChatReceiver(Consumer<ChatReply> value){chatReceiver=value==null?ignored->{}:value;}
    public static void setWatchReceiver(Consumer<WatchUpdate> value){watchReceiver=value==null?ignored->{}:value;}
    public static void setPreferencesReceiver(Consumer<PreferencesReply> value){preferencesReceiver=value==null?ignored->{}:value;}
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Open.TYPE, Open.CODEC, (payload, context) -> receiver.accept(payload));
        registrar.playToClient(WatchUpdate.TYPE,WatchUpdate.CODEC,(payload,context)->watchReceiver.accept(payload));
        registrar.playToClient(BankReply.TYPE, BankReply.CODEC, (payload, context) -> bankReceiver.accept(payload));
        registrar.playToServer(Collect.TYPE, Collect.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player) || !connected(player)) return;
            var bank = ModList.get().isLoaded("hunter_society")
                    ? PhoneBankService.collect(player, payload.token())
                    : PhoneBank.unavailable("Native economy is unavailable.");
            context.reply(new BankReply(payload.token(), bank));
        });
        registrar.playToClient(MarketReply.TYPE, MarketReply.CODEC, (payload, context) -> marketReceiver.accept(payload));
        registrar.playToServer(MarketRequest.TYPE, MarketRequest.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player) || !connected(player)
                    || !ModList.get().isLoaded("hunter_society")) return;
            var reply = PhoneMarketService.act(player, payload);
            if (reply != null) context.reply(reply);
        });
        registrar.playToClient(EstateReply.TYPE,EstateReply.CODEC,(payload,context)->estateReceiver.accept(payload));
        registrar.playToServer(EstateRequest.TYPE,EstateRequest.CODEC,(payload,context)->{
            if(!(context.player() instanceof ServerPlayer player)||!connected(player)||!ModList.get().isLoaded("hunter_society"))return;
            var reply=PhoneEstateService.act(player,payload);if(reply!=null)context.reply(reply);
        });
        registrar.playToClient(CredentialReply.TYPE,CredentialReply.CODEC,(payload,context)->credentialReceiver.accept(payload));
        registrar.playToServer(CredentialRequest.TYPE,CredentialRequest.CODEC,(payload,context)->{
            if(!(context.player() instanceof ServerPlayer player)||!connected(player)||!ModList.get().isLoaded("hunter_society"))return;
            var reply=PhoneCredentialService.issue(player,payload);if(reply!=null)context.reply(reply);
        });
        registrar.playToClient(SafetyReply.TYPE,SafetyReply.CODEC,(payload,context)->safetyReceiver.accept(payload));
        registrar.playToServer(SafetyRequest.TYPE,SafetyRequest.CODEC,(payload,context)->{
            if(!(context.player() instanceof ServerPlayer player)||!connected(player)||!ModList.get().isLoaded("hunter_society"))return;
            var reply=PhoneSafetyService.act(player,payload);if(reply!=null)context.reply(reply);
        });
        registrar.playToClient(TravelReply.TYPE,TravelReply.CODEC,(payload,context)->travelReceiver.accept(payload));
        registrar.playToServer(TravelRequest.TYPE,TravelRequest.CODEC,(payload,context)->{
            if(!(context.player() instanceof ServerPlayer player)||!connected(player)||!ModList.get().isLoaded("hunter_society"))return;
            context.reply(PhoneTravelService.act(player,payload));
        });
        registrar.playToClient(FinanceReply.TYPE,FinanceReply.CODEC,(payload,context)->financeReceiver.accept(payload));
        registrar.playToServer(FinanceRequest.TYPE,FinanceRequest.CODEC,(payload,context)->{
            if(!(context.player() instanceof ServerPlayer player)||!connected(player)||!ModList.get().isLoaded("hunter_society"))return;
            context.reply(PhoneFinanceService.act(player,payload));
        });
        registrar.playToClient(ChatReply.TYPE,ChatReply.CODEC,(payload,context)->chatReceiver.accept(payload));
        registrar.playToServer(ChatRequest.TYPE,ChatRequest.CODEC,(payload,context)->{
            if(!(context.player() instanceof ServerPlayer player)||!connected(player)||!ModList.get().isLoaded("hunter_society"))return;
            context.reply(PhoneChatService.send(player,payload));
        });
        registrar.playToClient(PreferencesReply.TYPE,PreferencesReply.CODEC,(payload,context)->preferencesReceiver.accept(payload));
        registrar.playToServer(PreferencesRequest.TYPE,PreferencesRequest.CODEC,(payload,context)->{
            if(!(context.player() instanceof ServerPlayer player)||!connected(player))return;
            context.reply(PhonePreferencesService.apply(player,payload));
        });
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
    public record Open(PhoneFeed.Snapshot feed, PhoneInbox.View inbox, PhonePublic.Snapshot publicView,
                       PhoneBank.View bank, PhoneMarket.View market, PhoneMap.View map, PhoneEstate.View estate, PhoneCredentials.View credentials, PhoneSafety.View safety, PhoneTravel.View travel, PhoneFinance.View finance,PhoneChat.View chat,PhonePreferences.View preferences) implements CustomPacketPayload {
        public Open(PhoneFeed.Snapshot feed, PhoneInbox.View inbox) {
            this(feed, inbox, PhonePublic.unavailable(), PhoneBank.unavailable("Native economy is unavailable."),
                    PhoneMarket.unavailable("Native marketplace is unavailable."), PhoneMap.unavailable(), PhoneEstate.unavailable("Modern property registry unavailable."), PhoneCredentials.unavailable("Native credential records unavailable."), PhoneSafety.unavailable("Modern safety records unavailable."),PhoneTravel.unavailable("Modern transport registry unavailable."),PhoneFinance.unavailable("Native banking records unavailable."),PhoneChat.unavailable("Native message records unavailable."),PhonePreferences.unavailable("Open an owned smartphone to edit preferences."));
        }
        public Open(PhoneFeed.Snapshot feed, PhoneInbox.View inbox, PhonePublic.Snapshot publicView,
                    PhoneBank.View bank, PhoneMarket.View market) {
            this(feed, inbox, publicView, bank, market, PhoneMap.unavailable(), PhoneEstate.unavailable("Modern property registry unavailable."), PhoneCredentials.unavailable("Native credential records unavailable."), PhoneSafety.unavailable("Modern safety records unavailable."),PhoneTravel.unavailable("Modern transport registry unavailable."),PhoneFinance.unavailable("Native banking records unavailable."),PhoneChat.unavailable("Native message records unavailable."),PhonePreferences.unavailable("Open an owned smartphone to edit preferences."));
        }
        Open withMap(PhoneMap.View map) { return new Open(feed, inbox, publicView, bank, market, map, estate, credentials, safety, travel, finance, chat, preferences); }
        Open withEstate(PhoneEstate.View estate){return new Open(feed,inbox,publicView,bank,market,map,estate,credentials,safety,travel,finance,chat,preferences);}
        Open withCredentials(PhoneCredentials.View credentials){return new Open(feed,inbox,publicView,bank,market,map,estate,credentials,safety,travel,finance,chat,preferences);}
        Open withSafety(PhoneSafety.View safety){return new Open(feed,inbox,publicView,bank,market,map,estate,credentials,safety,travel,finance,chat,preferences);}
        public Open(PhoneFeed.Snapshot feed,PhoneInbox.View inbox,PhonePublic.Snapshot publicView,
                PhoneBank.View bank,PhoneMarket.View market,PhoneMap.View map,PhoneEstate.View estate,
                PhoneCredentials.View credentials,PhoneSafety.View safety){
            this(feed,inbox,publicView,bank,market,map,estate,credentials,safety,PhoneTravel.unavailable("Modern transport registry unavailable."),PhoneFinance.unavailable("Native banking records unavailable."),PhoneChat.unavailable("Native message records unavailable."),PhonePreferences.unavailable("Open an owned smartphone to edit preferences."));
        }
        Open withTravel(PhoneTravel.View travel){return new Open(feed,inbox,publicView,bank,market,map,estate,credentials,safety,travel,finance,chat,preferences);}
        public Open(PhoneFeed.Snapshot feed,PhoneInbox.View inbox,PhonePublic.Snapshot publicView,
                PhoneBank.View bank,PhoneMarket.View market,PhoneMap.View map,PhoneEstate.View estate,
                PhoneCredentials.View credentials,PhoneSafety.View safety,PhoneTravel.View travel){
            this(feed,inbox,publicView,bank,market,map,estate,credentials,safety,travel,PhoneFinance.unavailable("Native banking records unavailable."),PhoneChat.unavailable("Native message records unavailable."),PhonePreferences.unavailable("Open an owned smartphone to edit preferences."));
        }
        Open withFinance(PhoneFinance.View finance){return new Open(feed,inbox,publicView,bank,market,map,estate,credentials,safety,travel,finance,chat,preferences);}
        public Open(PhoneFeed.Snapshot feed,PhoneInbox.View inbox,PhonePublic.Snapshot publicView,
                PhoneBank.View bank,PhoneMarket.View market,PhoneMap.View map,PhoneEstate.View estate,
                PhoneCredentials.View credentials,PhoneSafety.View safety,PhoneTravel.View travel,PhoneFinance.View finance){
            this(feed,inbox,publicView,bank,market,map,estate,credentials,safety,travel,finance,PhoneChat.unavailable("Native message records unavailable."),PhonePreferences.unavailable("Open an owned smartphone to edit preferences."));
        }
        Open withChat(PhoneChat.View chat){return new Open(feed,inbox,publicView,bank,market,map,estate,credentials,safety,travel,finance,chat,preferences);}
        public Open(PhoneFeed.Snapshot feed,PhoneInbox.View inbox,PhonePublic.Snapshot publicView,
                PhoneBank.View bank,PhoneMarket.View market,PhoneMap.View map,PhoneEstate.View estate,
                PhoneCredentials.View credentials,PhoneSafety.View safety,PhoneTravel.View travel,PhoneFinance.View finance,PhoneChat.View chat){
            this(feed,inbox,publicView,bank,market,map,estate,credentials,safety,travel,finance,chat,
                    PhonePreferences.unavailable("Open an owned smartphone to edit preferences."));
        }
        Open withPreferences(PhonePreferences.View preferences){return new Open(feed,inbox,publicView,bank,market,map,estate,credentials,safety,travel,finance,chat,preferences);}
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "phone_open_v18"));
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
                        new PhonePublic.Snapshot(standingsAvailable, crisesAvailable, ranks, crises), readBank(b), readMarket(b), readMap(b), readEstate(b), readCredentials(b), readSafety(b), readTravel(b), readFinance(b),readChat(b),readPreferences(b));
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
                writeBank(b, payload.bank());
                writeMarket(b, payload.market());
                writeMap(b, payload.map());
                writeEstate(b,payload.estate());
                writeCredentials(b,payload.credentials());
                writeSafety(b,payload.safety());
                writeTravel(b,payload.travel());
                writeFinance(b,payload.finance());
                writeChat(b,payload.chat());
                writePreferences(b,payload.preferences());
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static PhoneMap.View readMap(RegistryFriendlyByteBuf b) {
        boolean available = b.readBoolean();
        int n = count(b, PhoneMap.MAX_SITES, available);
        var sites = new ArrayList<PhoneMap.Site>(n);
        for (int i = 0; i < n; i++) sites.add(new PhoneMap.Site(b.readUnsignedByte(), b.readUnsignedByte(),
                b.readUtf(PhoneMap.MAX_LABEL), b.readUtf(PhoneMap.MAX_LABEL), b.readInt(), b.readInt(), b.readBoolean()));
        return new PhoneMap.View(available, sites);
    }
    private static void writeMap(RegistryFriendlyByteBuf b, PhoneMap.View view) {
        b.writeBoolean(view.available()); b.writeVarInt(view.sites().size());
        for (var site : view.sites()) {
            b.writeByte(site.country()); b.writeByte(site.city());
            b.writeUtf(site.countryName(), PhoneMap.MAX_LABEL); b.writeUtf(site.name(), PhoneMap.MAX_LABEL);
            b.writeInt(site.x()); b.writeInt(site.z()); b.writeBoolean(site.capital());
        }
    }
    private static PhoneBank.View readBank(RegistryFriendlyByteBuf b) {
        boolean available = b.readBoolean();
        long wallet = b.readVarLong(), pending = b.readVarLong();
        int total = count(b, PhoneBank.MAX_PAYMENTS, available);
        int n = count(b, PhoneBank.MAX_VISIBLE, available);
        var payments = new ArrayList<PhoneBank.Payment>(n);
        for (int i = 0; i < n; i++) payments.add(new PhoneBank.Payment(b.readVarLong(), b.readUtf(PhoneBank.MAX_REASON)));
        UUID token = b.readBoolean() ? b.readUUID() : null;
        return new PhoneBank.View(available, wallet, pending, total, payments, token, b.readUtf(PhoneBank.MAX_MESSAGE));
    }
    private static void writeBank(RegistryFriendlyByteBuf b, PhoneBank.View view) {
        b.writeBoolean(view.available()); b.writeVarLong(view.wallet()); b.writeVarLong(view.pending());
        b.writeVarInt(view.count()); b.writeVarInt(view.payments().size());
        for (var p : view.payments()) { b.writeVarLong(p.amount()); b.writeUtf(p.reason(), PhoneBank.MAX_REASON); }
        b.writeBoolean(view.token() != null);
        if (view.token() != null) b.writeUUID(view.token());
        b.writeUtf(view.message(), PhoneBank.MAX_MESSAGE);
    }
    public record Collect(UUID token) implements CustomPacketPayload {
        public static final Type<Collect> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "phone_collect"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Collect> CODEC = new StreamCodec<>() {
            public Collect decode(RegistryFriendlyByteBuf b) { return new Collect(b.readUUID()); }
            public void encode(RegistryFriendlyByteBuf b, Collect p) { b.writeUUID(p.token()); }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    public record BankReply(UUID token, PhoneBank.View bank) implements CustomPacketPayload {
        public static final Type<BankReply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "phone_bank_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BankReply> CODEC = new StreamCodec<>() {
            public BankReply decode(RegistryFriendlyByteBuf b) { return new BankReply(b.readUUID(), readBank(b)); }
            public void encode(RegistryFriendlyByteBuf b, BankReply p) { b.writeUUID(p.token()); writeBank(b, p.bank()); }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static PhoneMarket.Action marketAction(RegistryFriendlyByteBuf b) {
        int action = b.readUnsignedByte();
        if (action >= PhoneMarket.Action.values().length) throw new DecoderException("Invalid market action");
        return PhoneMarket.Action.values()[action];
    }
    private static PhoneMarket.View readMarket(RegistryFriendlyByteBuf b) {
        boolean available = b.readBoolean();
        int total = count(b, PhoneMarket.MAX_TOTAL, available), n = count(b, PhoneMarket.MAX_ROWS, available);
        var rows = new ArrayList<PhoneMarket.Row>(n);
        for (int i = 0; i < n; i++){
            String title=b.readUtf(PhoneMarket.MAX_TITLE),item=b.readUtf(PhoneMarket.MAX_ITEM);
            int quantity=b.readVarInt(),damage=b.readVarInt(),maxDamage=b.readVarInt();String status=b.readUtf(40);
            long reserve=b.readVarLong(),bid=b.readVarLong(),next=b.readVarLong(),debit=b.readVarLong(),ends=cycle(b);
            boolean owned=b.readBoolean(),leading=b.readBoolean();var action=marketAction(b);
            var shop=b.readBoolean()?new PhoneMarket.Shop(b.readUtf(PhoneMarket.MAX_TITLE),b.readVarLong(),b.readVarInt()):null;
            int detailsCount=count(b,PhoneMarket.Row.MAX_DETAILS,true);
            var details=new ArrayList<String>(detailsCount);
            for(int k=0;k<detailsCount;k++)details.add(b.readUtf(PhoneMarket.Row.MAX_DETAIL));
            int rarity=b.readUnsignedByte();
            if(rarity>=PhoneMarket.NativeRarity.values().length)throw new DecoderException("Invalid native item rarity");
            boolean partial=b.readBoolean();
            int enchantCount=count(b,PhoneMarket.MAX_ENCHANTMENTS,true);
            var enchantments=new ArrayList<PhoneMarket.EnchantmentLine>(enchantCount);
            for(int e=0;e<enchantCount;e++)enchantments.add(new PhoneMarket.EnchantmentLine(
                    b.readUtf(PhoneMarket.MAX_ENCHANTMENT_ID),b.readVarInt(),b.readBoolean()));
            var preview=new PhoneMarket.Preview(PhoneMarket.NativeRarity.values()[rarity],enchantments,partial);
            rows.add(new PhoneMarket.Row(title,item,quantity,damage,maxDamage,status,reserve,bid,next,debit,ends,owned,leading,action,shop,details,preview));
        }
        UUID token = b.readBoolean() ? b.readUUID() : null;
        return new PhoneMarket.View(available, total, rows, token, b.readUtf(PhoneMarket.MAX_MESSAGE));
    }
    private static void writeMarket(RegistryFriendlyByteBuf b, PhoneMarket.View view) {
        b.writeBoolean(view.available()); b.writeVarInt(view.total()); b.writeVarInt(view.rows().size());
        for (var r : view.rows()) {
            b.writeUtf(r.title(), PhoneMarket.MAX_TITLE); b.writeUtf(r.item(), PhoneMarket.MAX_ITEM);
            b.writeVarInt(r.quantity()); b.writeVarInt(r.damage()); b.writeVarInt(r.maxDamage()); b.writeUtf(r.status(), 40);
            b.writeVarLong(r.reserve()); b.writeVarLong(r.bid()); b.writeVarLong(r.nextBid()); b.writeVarLong(r.debit());
            b.writeVarLong(r.endsCycle()); b.writeBoolean(r.owned()); b.writeBoolean(r.leading()); b.writeByte(r.action().ordinal());
            b.writeBoolean(r.shop()!=null);
            if(r.shop()!=null){b.writeUtf(r.shop().address(),PhoneMarket.MAX_TITLE);b.writeVarLong(r.shop().unitPrice());b.writeVarInt(r.shop().maximum());}
            b.writeVarInt(r.details().size());for(String detail:r.details())b.writeUtf(detail,PhoneMarket.Row.MAX_DETAIL);
            b.writeByte(r.preview().rarity().ordinal());b.writeBoolean(r.preview().partial());
            b.writeVarInt(r.preview().enchantments().size());
            for(var e:r.preview().enchantments()){
                b.writeUtf(e.id(),PhoneMarket.MAX_ENCHANTMENT_ID);b.writeVarInt(e.level());b.writeBoolean(e.stored());
            }
        }
        b.writeBoolean(view.token() != null); if (view.token() != null) b.writeUUID(view.token());
        b.writeUtf(view.message(), PhoneMarket.MAX_MESSAGE);
    }
    public record MarketRequest(UUID token, int index, PhoneMarket.Action action,long amount,int days) implements CustomPacketPayload {
        public MarketRequest(UUID token,int index,PhoneMarket.Action action){this(token,index,action,0,0);}
        public static final Type<MarketRequest> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "phone_market_action_v4"));
        public static final StreamCodec<RegistryFriendlyByteBuf, MarketRequest> CODEC = new StreamCodec<>() {
            public MarketRequest decode(RegistryFriendlyByteBuf b) {
                UUID token = b.readUUID(); int index = b.readVarInt(); var action = marketAction(b);
                long amount=b.readVarLong();int days=b.readVarInt();
                if(index<0||index>=PhoneMarket.MAX_ROWS||!PhoneMarket.validRequest(action,amount,days))
                    throw new DecoderException("Invalid market request");
                return new MarketRequest(token,index,action,amount,days);
            }
            public void encode(RegistryFriendlyByteBuf b, MarketRequest p) {
                b.writeUUID(p.token()); b.writeVarInt(p.index()); b.writeByte(p.action().ordinal());b.writeVarLong(p.amount());b.writeVarInt(p.days());
            }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    public record MarketReply(UUID token, PhoneMarket.View market, PhoneBank.View bank) implements CustomPacketPayload {
        public static final Type<MarketReply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "phone_market_reply_v5"));
        public static final StreamCodec<RegistryFriendlyByteBuf, MarketReply> CODEC = new StreamCodec<>() {
            public MarketReply decode(RegistryFriendlyByteBuf b) { return new MarketReply(b.readUUID(), readMarket(b), readBank(b)); }
            public void encode(RegistryFriendlyByteBuf b, MarketReply p) {
                b.writeUUID(p.token()); writeMarket(b, p.market()); writeBank(b, p.bank());
            }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static PhoneEstate.Action estateAction(RegistryFriendlyByteBuf b){
        int i=b.readUnsignedByte();if(i>=PhoneEstate.Action.values().length)throw new DecoderException("Invalid property action");
        return PhoneEstate.Action.values()[i];
    }
    private static PhoneEstate.View readEstate(RegistryFriendlyByteBuf b){
        boolean available=b.readBoolean();int total=count(b,PhoneEstate.MAX_TOTAL,available),n=count(b,PhoneEstate.MAX_ROWS,available);
        var rows=new ArrayList<PhoneEstate.Row>(n);
        for(int i=0;i<n;i++)rows.add(new PhoneEstate.Row(b.readUtf(80),b.readUtf(PhoneEstate.MAX_TEXT),b.readUtf(PhoneEstate.MAX_TEXT),
                b.readInt(),b.readInt(),b.readVarLong(),b.readVarLong(),b.readBoolean(),b.readBoolean(),b.readLong(),b.readBoolean(),b.readBoolean(),b.readVarLong()));
        UUID token=b.readBoolean()?b.readUUID():null;
        return new PhoneEstate.View(available,total,rows,token,b.readUtf(PhoneEstate.MAX_MESSAGE));
    }
    private static void writeEstate(RegistryFriendlyByteBuf b,PhoneEstate.View view){
        b.writeBoolean(view.available());b.writeVarInt(view.total());b.writeVarInt(view.rows().size());
        for(var r:view.rows()){
            b.writeUtf(r.kind(),80);b.writeUtf(r.address(),PhoneEstate.MAX_TEXT);b.writeUtf(r.region(),PhoneEstate.MAX_TEXT);
            b.writeInt(r.x());b.writeInt(r.z());b.writeVarLong(r.purchase());b.writeVarLong(r.nightly());
            b.writeBoolean(r.owned());b.writeBoolean(r.rented());b.writeLong(r.until());b.writeBoolean(r.buy());b.writeBoolean(r.rent());b.writeVarLong(r.resale());
        }
        b.writeBoolean(view.token()!=null);if(view.token()!=null)b.writeUUID(view.token());b.writeUtf(view.message(),PhoneEstate.MAX_MESSAGE);
    }
    public record EstateRequest(UUID token,int index,PhoneEstate.Action action,int days) implements CustomPacketPayload{
        public EstateRequest(UUID token,int index,PhoneEstate.Action action){this(token,index,action,action==PhoneEstate.Action.RENT_WEEK?PhoneEstate.RENT_DAYS:0);}
        public static final Type<EstateRequest> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_estate_action_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf,EstateRequest> CODEC=new StreamCodec<>(){
            public EstateRequest decode(RegistryFriendlyByteBuf b){
                UUID token=b.readUUID();int index=b.readVarInt();var action=estateAction(b);int days=b.readVarInt();
                if(index<0||index>=PhoneEstate.MAX_ROWS||!PhoneEstate.validDuration(action,days))throw new DecoderException("Invalid listing request");
                return new EstateRequest(token,index,action,days);
            }
            public void encode(RegistryFriendlyByteBuf b,EstateRequest p){b.writeUUID(p.token());b.writeVarInt(p.index());b.writeByte(p.action().ordinal());b.writeVarInt(p.days());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record EstateReply(UUID token,PhoneEstate.View estate,PhoneBank.View bank) implements CustomPacketPayload{
        public static final Type<EstateReply> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_estate_reply_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf,EstateReply> CODEC=new StreamCodec<>(){
            public EstateReply decode(RegistryFriendlyByteBuf b){return new EstateReply(b.readUUID(),readEstate(b),readBank(b));}
            public void encode(RegistryFriendlyByteBuf b,EstateReply p){b.writeUUID(p.token());writeEstate(b,p.estate());writeBank(b,p.bank());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }

    private static PhoneCredentials.View readCredentials(RegistryFriendlyByteBuf b){
        boolean available=b.readBoolean();int total=count(b,PhoneCredentials.MAX_TOTAL,available),n=count(b,PhoneCredentials.MAX_ROWS,available);
        var rows=new ArrayList<PhoneCredentials.Row>(n);
        for(int i=0;i<n;i++){
            int kind=b.readUnsignedByte();if(kind>=PhoneCredentials.Kind.values().length)throw new DecoderException("Invalid credential kind");
            rows.add(new PhoneCredentials.Row(PhoneCredentials.Kind.values()[kind],b.readUtf(PhoneCredentials.MAX_LABEL),
                    b.readUtf(PhoneCredentials.MAX_DETAIL),b.readBoolean()));
        }
        UUID token=b.readBoolean()?b.readUUID():null;
        return new PhoneCredentials.View(available,total,rows,token,b.readUtf(PhoneCredentials.MAX_DETAIL));
    }
    private static void writeCredentials(RegistryFriendlyByteBuf b,PhoneCredentials.View view){
        b.writeBoolean(view.available());b.writeVarInt(view.total());b.writeVarInt(view.rows().size());
        for(var r:view.rows()){b.writeByte(r.kind().ordinal());b.writeUtf(r.title(),PhoneCredentials.MAX_LABEL);
            b.writeUtf(r.detail(),PhoneCredentials.MAX_DETAIL);b.writeBoolean(r.issueable());}
        b.writeBoolean(view.token()!=null);if(view.token()!=null)b.writeUUID(view.token());b.writeUtf(view.message(),PhoneCredentials.MAX_DETAIL);
    }
    public record CredentialRequest(UUID token,int index) implements CustomPacketPayload{
        public static final Type<CredentialRequest> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_credential_issue"));
        public static final StreamCodec<RegistryFriendlyByteBuf,CredentialRequest> CODEC=new StreamCodec<>(){
            public CredentialRequest decode(RegistryFriendlyByteBuf b){UUID token=b.readUUID();int index=b.readVarInt();
                if(index<0||index>=PhoneCredentials.MAX_ROWS)throw new DecoderException("Invalid credential index");
                return new CredentialRequest(token,index);}
            public void encode(RegistryFriendlyByteBuf b,CredentialRequest p){b.writeUUID(p.token());b.writeVarInt(p.index());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record CredentialReply(UUID token,PhoneCredentials.View credentials) implements CustomPacketPayload{
        public static final Type<CredentialReply> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_credential_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf,CredentialReply> CODEC=new StreamCodec<>(){
            public CredentialReply decode(RegistryFriendlyByteBuf b){return new CredentialReply(b.readUUID(),readCredentials(b));}
            public void encode(RegistryFriendlyByteBuf b,CredentialReply p){b.writeUUID(p.token());writeCredentials(b,p.credentials());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }

    private static PhoneSafety.Action safetyAction(RegistryFriendlyByteBuf b){
        int action=b.readUnsignedByte();if(action>=PhoneSafety.Action.values().length)throw new DecoderException("Invalid safety action");
        return PhoneSafety.Action.values()[action];
    }
    private static PhoneSafety.View readSafety(RegistryFriendlyByteBuf b){
        boolean available=b.readBoolean();int total=count(b,PhoneSafety.MAX_ROWS,available);
        var rows=new ArrayList<PhoneSafety.Row>(total);
        for(int i=0;i<total;i++){
            int kind=b.readUnsignedByte();if(kind>=PhoneSafety.Kind.values().length)throw new DecoderException("Invalid safety kind");
            rows.add(new PhoneSafety.Row(PhoneSafety.Kind.values()[kind],b.readUtf(PhoneSafety.MAX_TITLE),b.readUtf(PhoneSafety.MAX_DETAIL),safetyAction(b)));
        }
        UUID token=b.readBoolean()?b.readUUID():null;
        return new PhoneSafety.View(available,rows,token,b.readUtf(PhoneSafety.MAX_DETAIL));
    }
    private static void writeSafety(RegistryFriendlyByteBuf b,PhoneSafety.View view){
        b.writeBoolean(view.available());b.writeVarInt(view.rows().size());
        for(var row:view.rows()){b.writeByte(row.kind().ordinal());b.writeUtf(row.title(),PhoneSafety.MAX_TITLE);
            b.writeUtf(row.detail(),PhoneSafety.MAX_DETAIL);b.writeByte(row.action().ordinal());}
        b.writeBoolean(view.token()!=null);if(view.token()!=null)b.writeUUID(view.token());b.writeUtf(view.message(),PhoneSafety.MAX_DETAIL);
    }
    public record SafetyRequest(UUID token,int index,PhoneSafety.Action action) implements CustomPacketPayload{
        public static final Type<SafetyRequest> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_safety_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf,SafetyRequest> CODEC=new StreamCodec<>(){
            public SafetyRequest decode(RegistryFriendlyByteBuf b){
                UUID token=b.readUUID();int index=b.readVarInt();var action=safetyAction(b);
                if(index<0||index>=PhoneSafety.MAX_ROWS||action==PhoneSafety.Action.NONE)throw new DecoderException("Invalid safety request");
                return new SafetyRequest(token,index,action);
            }
            public void encode(RegistryFriendlyByteBuf b,SafetyRequest p){b.writeUUID(p.token());b.writeVarInt(p.index());b.writeByte(p.action().ordinal());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record SafetyReply(UUID token,PhoneSafety.View safety,PhoneBank.View bank) implements CustomPacketPayload{
        public SafetyReply(UUID token,PhoneSafety.View safety){this(token,safety,PhoneBank.unavailable("No wallet update."));}
        public static final Type<SafetyReply> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_safety_reply_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf,SafetyReply> CODEC=new StreamCodec<>(){
            public SafetyReply decode(RegistryFriendlyByteBuf b){return new SafetyReply(b.readUUID(),readSafety(b),readBank(b));}
            public void encode(RegistryFriendlyByteBuf b,SafetyReply p){b.writeUUID(p.token());writeSafety(b,p.safety());writeBank(b,p.bank());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }

    private static PhoneTravel.Action travelAction(RegistryFriendlyByteBuf b){
        int i=b.readUnsignedByte();if(i>=PhoneTravel.Action.values().length)throw new DecoderException("Invalid travel action");
        return PhoneTravel.Action.values()[i];
    }
    private static PhoneTravel.View readTravel(RegistryFriendlyByteBuf b){
        boolean available=b.readBoolean();int total=count(b,PhoneTravel.MAX_ROWS,available);
        var rows=new ArrayList<PhoneTravel.Row>(total);
        for(int i=0;i<total;i++)rows.add(new PhoneTravel.Row(b.readUtf(PhoneTravel.MAX_TITLE),b.readUtf(PhoneTravel.MAX_DETAIL),
                b.readVarLong(),b.readLong(),b.readLong(),travelAction(b)));
        UUID token=b.readBoolean()?b.readUUID():null;
        return new PhoneTravel.View(available,rows,token,b.readUtf(PhoneTravel.MAX_DETAIL));
    }
    private static void writeTravel(RegistryFriendlyByteBuf b,PhoneTravel.View view){
        b.writeBoolean(view.available());b.writeVarInt(view.rows().size());
        for(var row:view.rows()){b.writeUtf(row.title(),PhoneTravel.MAX_TITLE);b.writeUtf(row.detail(),PhoneTravel.MAX_DETAIL);
            b.writeVarLong(row.fare());b.writeLong(row.departure());b.writeLong(row.arrival());b.writeByte(row.action().ordinal());}
        b.writeBoolean(view.token()!=null);if(view.token()!=null)b.writeUUID(view.token());b.writeUtf(view.message(),PhoneTravel.MAX_DETAIL);
    }
    public record TravelRequest(UUID token,int index,PhoneTravel.Action action) implements CustomPacketPayload{
        public static final Type<TravelRequest> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_travel_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf,TravelRequest> CODEC=new StreamCodec<>(){
            public TravelRequest decode(RegistryFriendlyByteBuf b){
                UUID token=b.readUUID();int index=b.readVarInt();var action=travelAction(b);
                if(index<0||index>=PhoneTravel.MAX_ROWS||action==PhoneTravel.Action.NONE)throw new DecoderException("Invalid travel request");
                return new TravelRequest(token,index,action);
            }
            public void encode(RegistryFriendlyByteBuf b,TravelRequest p){b.writeUUID(p.token());b.writeVarInt(p.index());b.writeByte(p.action().ordinal());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record TravelReply(UUID token,PhoneTravel.View travel,PhoneBank.View bank) implements CustomPacketPayload{
        public static final Type<TravelReply> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_travel_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf,TravelReply> CODEC=new StreamCodec<>(){
            public TravelReply decode(RegistryFriendlyByteBuf b){return new TravelReply(b.readUUID(),readTravel(b),readBank(b));}
            public void encode(RegistryFriendlyByteBuf b,TravelReply p){b.writeUUID(p.token());writeTravel(b,p.travel());writeBank(b,p.bank());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }

    private static PhoneFinance.Action financeAction(RegistryFriendlyByteBuf b){
        int i=b.readUnsignedByte();if(i>=PhoneFinance.Action.values().length)throw new DecoderException("Invalid finance action");
        return PhoneFinance.Action.values()[i];
    }
    private static PhoneFinance.View readFinance(RegistryFriendlyByteBuf b){
        boolean available=b.readBoolean(),savingsAvailable=b.readBoolean();
        long wallet=b.readVarLong(),saved=b.readVarLong();
        int total=count(b,PhoneFinance.MAX_ROWS,available);var rows=new ArrayList<PhoneFinance.Row>(total);
        for(int i=0;i<total;i++)rows.add(new PhoneFinance.Row(financeAction(b),b.readUtf(PhoneFinance.MAX_TITLE),
                b.readUtf(PhoneFinance.MAX_DETAIL),b.readVarLong(),b.readVarLong()));
        UUID token=b.readBoolean()?b.readUUID():null;
        String message=b.readUtf(PhoneFinance.MAX_DETAIL);
        int status=b.readUnsignedByte();
        if(status>=PhoneCurrency.Status.values().length)throw new DecoderException("Invalid external currency status");
        var kind=PhoneCurrency.Status.values()[status];boolean partial=b.readBoolean();
        int holdings=b.readVarInt();
        if(holdings<0||holdings>PhoneCurrency.MAX_HOLDINGS)throw new DecoderException("Invalid external currency count");
        var values=new ArrayList<PhoneCurrency.Holding>(holdings);
        for(int i=0;i<holdings;i++)values.add(new PhoneCurrency.Holding(b.readUtf(PhoneCurrency.MAX_TYPE),b.readVarLong()));
        return new PhoneFinance.View(available,savingsAvailable,wallet,saved,rows,token,message,new PhoneCurrency.View(kind,values,partial));
    }
    private static void writeFinance(RegistryFriendlyByteBuf b,PhoneFinance.View view){
        b.writeBoolean(view.available());b.writeBoolean(view.savingsAvailable());b.writeVarLong(view.wallet());b.writeVarLong(view.savings());
        b.writeVarInt(view.rows().size());
        for(var row:view.rows()){b.writeByte(row.action().ordinal());b.writeUtf(row.title(),PhoneFinance.MAX_TITLE);
            b.writeUtf(row.detail(),PhoneFinance.MAX_DETAIL);b.writeVarLong(row.unitPrice());b.writeVarLong(row.maximum());}
        b.writeBoolean(view.token()!=null);if(view.token()!=null)b.writeUUID(view.token());b.writeUtf(view.message(),PhoneFinance.MAX_DETAIL);
        var external=view.external();b.writeByte(external.status().ordinal());b.writeBoolean(external.partial());
        b.writeVarInt(external.holdings().size());
        for(var holding:external.holdings()){b.writeUtf(holding.type(),PhoneCurrency.MAX_TYPE);b.writeVarLong(holding.units());}
    }
    public record FinanceRequest(UUID token,int index,PhoneFinance.Action action,long quantity) implements CustomPacketPayload{
        public static final Type<FinanceRequest> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_finance_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf,FinanceRequest> CODEC=new StreamCodec<>(){
            public FinanceRequest decode(RegistryFriendlyByteBuf b){
                UUID token=b.readUUID();int index=b.readVarInt();var action=financeAction(b);long quantity=b.readVarLong();
                if(index<0||index>=PhoneFinance.MAX_ROWS||!PhoneFinance.validRequest(quantity)
                        ||action==PhoneFinance.Action.BUY_GOODS&&quantity>16||action==PhoneFinance.Action.TRANSFER&&quantity>PhoneFinance.MAX_TRANSFER)
                    throw new DecoderException("Invalid finance request");
                return new FinanceRequest(token,index,action,quantity);
            }
            public void encode(RegistryFriendlyByteBuf b,FinanceRequest p){b.writeUUID(p.token());b.writeVarInt(p.index());b.writeByte(p.action().ordinal());b.writeVarLong(p.quantity());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record FinanceReply(UUID token,PhoneFinance.View finance,PhoneBank.View bank) implements CustomPacketPayload{
        public static final Type<FinanceReply> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_finance_reply_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf,FinanceReply> CODEC=new StreamCodec<>(){
            public FinanceReply decode(RegistryFriendlyByteBuf b){return new FinanceReply(b.readUUID(),readFinance(b),readBank(b));}
            public void encode(RegistryFriendlyByteBuf b,FinanceReply p){b.writeUUID(p.token());writeFinance(b,p.finance());writeBank(b,p.bank());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }

    private static PhoneChat.Topic chatTopic(RegistryFriendlyByteBuf b){
        int i=b.readUnsignedByte();if(i>=PhoneChat.Topic.values().length)throw new DecoderException("Invalid chat topic");
        return PhoneChat.Topic.values()[i];
    }
    private static PhoneChat.View readChat(RegistryFriendlyByteBuf b){
        boolean available=b.readBoolean();int n=count(b,PhoneChat.MAX_CONTACTS,available);
        var contacts=new ArrayList<PhoneChat.Contact>(n);
        for(int i=0;i<n;i++)contacts.add(new PhoneChat.Contact(b.readUtf(PhoneChat.MAX_NAME),b.readUtf(PhoneChat.MAX_NAME)));
        n=count(b,PhoneChat.MAX_VISIBLE,available);var messages=new ArrayList<PhoneChat.Message>(n);
        for(int i=0;i<n;i++){
            String name=b.readUtf(PhoneChat.MAX_NAME);var topic=chatTopic(b);int status=b.readUnsignedByte();
            if(status>=PhoneChat.Status.values().length)throw new DecoderException("Invalid message status");
            messages.add(new PhoneChat.Message(name,topic,PhoneChat.Status.values()[status],b.readUtf(PhoneChat.MAX_TEXT),cycle(b)));
        }
        UUID token=b.readBoolean()?b.readUUID():null;
        return new PhoneChat.View(available,contacts,messages,token,b.readUtf(PhoneChat.MAX_TEXT));
    }
    private static void writeChat(RegistryFriendlyByteBuf b,PhoneChat.View view){
        b.writeBoolean(view.available());b.writeVarInt(view.contacts().size());
        for(var contact:view.contacts()){b.writeUtf(contact.name(),PhoneChat.MAX_NAME);b.writeUtf(contact.connection(),PhoneChat.MAX_NAME);}
        b.writeVarInt(view.messages().size());
        for(var message:view.messages()){b.writeUtf(message.name(),PhoneChat.MAX_NAME);b.writeByte(message.topic().ordinal());b.writeByte(message.status().ordinal());
            b.writeUtf(message.reply(),PhoneChat.MAX_TEXT);b.writeVarLong(message.sentTick());}
        b.writeBoolean(view.token()!=null);if(view.token()!=null)b.writeUUID(view.token());b.writeUtf(view.notice(),PhoneChat.MAX_TEXT);
    }
    public record ChatRequest(UUID token,int index,PhoneChat.Topic topic) implements CustomPacketPayload{
        public static final Type<ChatRequest> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_chat_send"));
        public static final StreamCodec<RegistryFriendlyByteBuf,ChatRequest> CODEC=new StreamCodec<>(){
            public ChatRequest decode(RegistryFriendlyByteBuf b){
                UUID token=b.readUUID();int index=b.readVarInt();var topic=chatTopic(b);
                if(index<0||index>=PhoneChat.MAX_CONTACTS||!topic.outgoing())throw new DecoderException("Invalid chat contact or outgoing topic");
                return new ChatRequest(token,index,topic);
            }
            public void encode(RegistryFriendlyByteBuf b,ChatRequest p){b.writeUUID(p.token());b.writeVarInt(p.index());b.writeByte(p.topic().ordinal());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record ChatReply(UUID token,PhoneChat.View chat) implements CustomPacketPayload{
        public static final Type<ChatReply> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_chat_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf,ChatReply> CODEC=new StreamCodec<>(){
            public ChatReply decode(RegistryFriendlyByteBuf b){return new ChatReply(b.readUUID(),readChat(b));}
            public void encode(RegistryFriendlyByteBuf b,ChatReply p){b.writeUUID(p.token());writeChat(b,p.chat());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }

    public record WatchUpdate(WatchVitals vitals) implements CustomPacketPayload{
        public static final Type<WatchUpdate> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"watch_vitals"));
        public static final StreamCodec<RegistryFriendlyByteBuf,WatchUpdate> CODEC=new StreamCodec<>(){
            public WatchUpdate decode(RegistryFriendlyByteBuf b){
                boolean enabled=b.readBoolean();
                int health=b.readUnsignedByte(),food=b.readUnsignedByte(),mana=b.readByte();
                try{return new WatchUpdate(new WatchVitals(enabled,health,food,mana));}
                catch(IllegalArgumentException invalid){throw new DecoderException("Invalid watch reading",invalid);}
            }
            public void encode(RegistryFriendlyByteBuf b,WatchUpdate p){
                b.writeBoolean(p.vitals().enabled());b.writeByte(p.vitals().health());b.writeByte(p.vitals().food());b.writeByte(p.vitals().mana());
            }
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }

    private static int preferenceMask(RegistryFriendlyByteBuf b){
        int mask=b.readUnsignedByte();if(!PhonePreferences.valid(mask))throw new DecoderException("Invalid preference mask");return mask;
    }
    private static PhonePreferences.View readPreferences(RegistryFriendlyByteBuf b){
        boolean available=b.readBoolean(),master=b.readBoolean();int mask=preferenceMask(b);
        UUID token=b.readBoolean()?b.readUUID():null;
        try{return new PhonePreferences.View(available,new PhonePreferences.Settings(master,mask),token,b.readUtf(PhonePreferences.MAX_MESSAGE));}
        catch(IllegalArgumentException invalid){throw new DecoderException("Invalid preferences view",invalid);}
    }
    private static void writePreferences(RegistryFriendlyByteBuf b,PhonePreferences.View view){
        b.writeBoolean(view.available());b.writeBoolean(view.settings().master());b.writeByte(view.settings().mask());
        b.writeBoolean(view.token()!=null);if(view.token()!=null)b.writeUUID(view.token());b.writeUtf(view.message(),PhonePreferences.MAX_MESSAGE);
    }
    public record PreferencesRequest(UUID token,boolean master,int mask) implements CustomPacketPayload{
        public static final Type<PreferencesRequest> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_preferences_apply"));
        public static final StreamCodec<RegistryFriendlyByteBuf,PreferencesRequest> CODEC=new StreamCodec<>(){
            public PreferencesRequest decode(RegistryFriendlyByteBuf b){return new PreferencesRequest(b.readUUID(),b.readBoolean(),preferenceMask(b));}
            public void encode(RegistryFriendlyByteBuf b,PreferencesRequest p){b.writeUUID(p.token());b.writeBoolean(p.master());b.writeByte(p.mask());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record PreferencesReply(UUID token,PhonePreferences.View preferences) implements CustomPacketPayload{
        public static final Type<PreferencesReply> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"phone_preferences_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf,PreferencesReply> CODEC=new StreamCodec<>(){
            public PreferencesReply decode(RegistryFriendlyByteBuf b){return new PreferencesReply(b.readUUID(),readPreferences(b));}
            public void encode(RegistryFriendlyByteBuf b,PreferencesReply p){b.writeUUID(p.token());writePreferences(b,p.preferences());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
}
