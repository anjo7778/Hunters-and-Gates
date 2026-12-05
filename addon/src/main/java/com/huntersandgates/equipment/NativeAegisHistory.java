package com.huntersandgates.equipment;

import com.huntersandgates.country.CountryServer;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.ModList;
import static com.huntersandgates.equipment.UniqueAegisHistory.*;

/** Optional observation after the existing unique item transaction. Never an item or money owner. */
public final class NativeAegisHistory {
    public interface Capture extends AutoCloseable {
        /** Observe a current-owner boundary without changing the native action's decision. */
        void observe();
        /** Only the reviewed original caller invokes this after its positive final predicate. */
        void committed();
        @Override void close();
    }
    private enum None implements Capture {
        INSTANCE;
        public void observe() {}
        public void committed() {}
        public void close() {}
    }
    public static Capture none() { return None.INSTANCE; }
    public record Edit(boolean ok, String message) {}
    private static final StackWalker CALLER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static boolean source(Class<?> type, String name) {
        return CALLER.walk(frames -> frames.skip(2).findFirst()
                .map(frame -> frame.getDeclaringClass() == type && frame.getMethodName().equals(name)).orElse(false));
    }
    private static boolean supported() { return ModList.get().isLoaded("hunter_society"); }

    // Keep all optional-provider descriptors and live owners in the nested adapter.
    // Ordinary unique item actions remain loadable without Hunter Society.
    static Capture playerRestore(ServerPlayer player, InteractionHand hand, UniqueAegisLedger ledger,
                                 UniqueAegisLedger.Discovery discovery, ItemStack frame, ItemStack core) {
        if (!supported() || !source(UniqueAegisService.class, "awaken")) return none();
        return Society.playerRestore(player, hand, ledger, discovery, frame, core);
    }
    static Capture handoff(ServerPlayer owner, ServerPlayer recipient, UniqueAegisLedger ledger,
                           UniqueAegisLedger.Claim before, ItemStack original) {
        if (!supported() || !source(UniqueAegisService.class, "accept")) return none();
        return Society.handoff(owner, recipient, ledger, before, original);
    }
    public static Edit configure(ServerPlayer owner, boolean enabled) {
        if (!supported() || !CountryServer.canEdit(owner)) return new Edit(false, "Only the local world owner may configure private artifact history.");
        return Society.configure(owner, enabled);
    }
    /** At most eight private rows; never creates a missing unique ledger, enrolls or changes state. */
    public static List<String> page(ServerPlayer owner, int page) {
        if (!supported() || !CountryServer.canEdit(owner)) return List.of("Private artifact history is available only to the local world owner.");
        return Society.page(owner, page);
    }
    public static List<String> status(ServerPlayer owner) {
        if (!supported() || !CountryServer.canEdit(owner)) return List.of("Private artifact history is available only to the local world owner.");
        return Society.status(owner);
    }

    /** Loaded only after the optional provider is present, or by its actual commerce sources. */
    public static final class Society {
        private static final String TOKEN = "huntersgates:eternal_aegis";
        private Society() {}
        private static com.huntersandgates.society.SocietyServicesCarrier services(
                com.nexshey.huntersociety.data.HunterSocietySavedData data) {
            return (com.huntersandgates.society.SocietyServicesCarrier) (Object) data;
        }
        private static com.huntersandgates.history.ChronicleStorage.Snapshot archive(
                com.nexshey.huntersociety.data.HunterSocietySavedData data) {
            return ((com.huntersandgates.history.ChronicleCarrier) (Object) data).hg$getChronicleSnapshot();
        }
        private static Baseline baseline(UniqueAegisLedger ledger) {
            return Baseline.of(ledger.discovery().orElse(null), ledger.current().orElse(null));
        }
        private static final class Context {
            final MinecraftServer server;
            final UniqueAegisLedger ledger;
            final State history;
            final long revision, cycle, tick;
            final UniqueAegisLedger.Claim before;
            final UniqueAegisLedger.Discovery discovery;
            final com.nexshey.huntersociety.data.HunterSocietySavedData data;
            final com.huntersandgates.society.SocietyServicesState services;
            final com.huntersandgates.country.CountrySavedData countries;
            final com.huntersandgates.country.CountryState geography;
            final com.huntersandgates.history.WorldChronicle chronicle;
            Context(MinecraftServer server, UniqueAegisLedger ledger) {
                this.server = server; this.ledger = ledger; history = ledger.history().state(); revision = history.revision();
                data = com.huntersandgates.society.SocietyServices.nativeData(server);
                var carrier = services(data);
                services = carrier.hg$getServices();
                countries = CountryServer.data(server); geography = countries.healthy() ? countries.state() : null;
                var saved = archive(data); chronicle = saved.chronicle();
                cycle = data.getSimulationCycle(); tick = server.overworld().getGameTime();
                before = ledger.current().orElse(null); discovery = ledger.discovery().orElse(null);
                require(carrier.hg$getQuarantinedServices() == null && services != null && geography != null
                        && saved.status() == com.huntersandgates.history.ChronicleStorage.Status.CONFIGURED
                        && chronicle.seed() == history.seed() && geography.seed() == history.seed()
                        && chronicle.startCycle() == history.historyStart()
                        && cycle >= history.policyCycle() && tick >= history.policyTick()
                        && history.consistentWith(baseline(ledger)));
            }
            boolean current() {
                if (!server.isSameThread() || UniqueAegisLedger.existing(server).orElse(null) != ledger || !ledger.healthy()
                        || ledger.history().state() != history || !history.enabled() || history.revision() != revision
                        || !Objects.equals(ledger.discovery().orElse(null), discovery)
                        || com.huntersandgates.society.SocietyServices.nativeData(server) != data
                        || services(data).hg$getServices() != services || services(data).hg$getQuarantinedServices() != null
                        || CountryServer.data(server) != countries || !countries.healthy() || countries.state() != geography
                        || archive(data).chronicle() != chronicle || cycle != data.getSimulationCycle()
                        || tick != server.overworld().getGameTime()) return false;
                return true;
            }
            void gap(GapKind kind) {
                // Never alter a replacement or unknown raw owner while reporting an observation failure.
                if (server.isSameThread() && UniqueAegisLedger.existing(server).orElse(null) == ledger
                        && ledger.healthy() && ledger.history().state() == history
                        && history.noteGap(kind, Math.max(0, data.getSimulationCycle()), Math.max(0, server.overworld().getGameTime())))
                    ledger.historyChanged();
            }
            Observation row(Kind kind, Actor from, Actor to, List<UUID> originals, long paid) {
                var after = ledger.current().orElse(null);
                UUID identity = after != null ? after.identity() : Objects.requireNonNull(discovery).identity();
                var citizen = geography.citizen(to.id());
                require(citizen != null && citizen.residence() < geography.config().countryCount());
                return new Observation(kind, identity, from, to, Mark.of(before), Mark.of(after), originals, paid,
                        discovery == null ? null : discovery.instance(), cycle, tick, citizen.residence());
            }
        }
        private static Context context(MinecraftServer server) {
            if (server == null || !server.isSameThread()) return null;
            UniqueAegisLedger ledger;
            try { ledger = UniqueAegisLedger.existing(server).orElse(null); }
            catch (RuntimeException unavailable) { return null; }
            if (ledger == null || !ledger.healthy() || ledger.history().status() != Status.RECORDING) return null;
            try { return new Context(server, ledger); }
            catch (RuntimeException unavailable) {
                var state = ledger.history().state();
                if (state != null && state.noteGap(GapKind.SOURCE_UNAVAILABLE, state.policyCycle(), state.policyTick())) ledger.historyChanged();
                return null;
            }
        }
        private static final class ActorWitness {
            final Context context;
            final Actor actor;
            final Object nativeProfile, connection;
            final ServerPlayer session;
            final com.huntersandgates.country.CountryState.Citizen citizen;
            ActorWitness(Context context, Actor actor) {
                this.context = context; this.actor = actor;
                citizen = context.geography.citizen(actor.id());
                session = context.server.getPlayerList().getPlayer(actor.id());
                connection = session == null ? null : session.connection;
                nativeProfile = actor.kind() == ActorKind.PLAYER ? context.data.getPlayerProfile(actor.id()) : context.data.getHunterProfile(actor.id());
                require(citizen != null && citizen.player() == (actor.kind() == ActorKind.PLAYER)
                        && citizen.residence() >= 0 && citizen.residence() < context.geography.config().countryCount()
                        && context.chronicle.containsRegion(com.huntersandgates.history.CivicChronicleSource.countryRegion(context.history.seed(), citizen.residence()))
                        && nativeProfile != null && current());
            }
            boolean current() {
                if (context.geography.citizen(actor.id()) != citizen) return false;
                if (actor.kind() == ActorKind.HUNTER)
                    return context.data.getHunterProfile(actor.id()) == nativeProfile
                            && context.data.getPlayerProfile(actor.id()) == null && context.server.getPlayerList().getPlayer(actor.id()) == null;
                return context.data.getPlayerProfile(actor.id()) == nativeProfile && context.data.getHunterProfile(actor.id()) == null
                        && context.server.getPlayerList().getPlayer(actor.id()) == session
                        && (session == null || session.connection == connection && !session.hasDisconnected());
            }
        }
        private static final class Scope implements Capture {
            final Context context;
            final BooleanSupplier originalOwners;
            final Supplier<Observation> completion;
            private boolean invalid, consumed, closed;
            Scope(Context context, BooleanSupplier originalOwners, Supplier<Observation> completion) {
                this.context = context; this.originalOwners = originalOwners; this.completion = completion;
                observe();
            }
            public void observe() {
                if (invalid || consumed || closed) return;
                try { if (!context.current() || !originalOwners.getAsBoolean()) invalidate(); }
                catch (RuntimeException unavailable) { invalidate(); }
            }
            private void invalidate() {
                invalid = true;
                try { context.gap(GapKind.CURRENT_OWNER_CHANGED); } catch (RuntimeException ignored) { /* Observation cannot block native custody. */ }
            }
            public void committed() {
                if (consumed || closed) return;
                observe(); if (invalid) return;
                try {
                    var row = completion.get();
                    // A readback callback can itself expose a replaced owner. Recheck after the final read.
                    observe(); if (invalid) return;
                    consumed = true;
                    var appended = context.history.append(row);
                    if (appended == Append.ADDED) context.ledger.historyChanged();
                    else if (appended == Append.FULL) context.gap(GapKind.CAPACITY);
                    else if (appended == Append.CONFLICT) context.gap(GapKind.UNCONFIRMED_NATIVE_CHANGE);
                } catch (RuntimeException unavailable) {
                    invalid = true;
                    try { context.gap(GapKind.UNCONFIRMED_NATIVE_CHANGE); } catch (RuntimeException ignored) { }
                }
            }
            public void close() {
                if (closed) return;
                closed = true;
                if (!consumed) try {
                    if (!Objects.equals(context.before, context.ledger.current().orElse(null))) context.gap(GapKind.UNCONFIRMED_NATIVE_CHANGE);
                } catch (RuntimeException ignored) { }
            }
        }
        private static Capture capture(Context context, Supplier<Capture> factory) {
            if (context == null) return none();
            try { return factory.get(); }
            catch (RuntimeException unavailable) {
                try { context.gap(GapKind.SOURCE_UNAVAILABLE); } catch (RuntimeException ignored) { }
                return none();
            }
        }
        private static Actor player(UUID id) { return new Actor(ActorKind.PLAYER, id); }
        private static Actor hunter(UUID id) { return new Actor(ActorKind.HUNTER, id); }
        private static Actor actor(com.huntersandgates.society.commerce.CommerceState.Owner owner) {
            return switch (owner.kind()) { case PLAYER -> player(owner.id()); case HUNTER -> hunter(owner.id());
                default -> throw new IllegalArgumentException("Unsupported unique artifact owner"); };
        }
        private static void require(boolean value) { if (!value) throw new IllegalArgumentException("Native artifact history witness unavailable"); }
        private static boolean connected(Context context, ServerPlayer player, ActorWitness witness) {
            return witness.current() && witness.session == player && player.server == context.server && UniqueAegisService.survival(player);
        }
        private static ItemStack read(Context context, com.huntersandgates.society.commerce.CommerceState.Lot lot) {
            return lot.stack.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(context.server.registryAccess(), lot.stack);
        }
        private static boolean sole(Context context, com.huntersandgates.society.commerce.CommerceState.Lot lot) {
            return context.services.commerce().lot(lot.id) == lot && lot.uniqueAegis
                    && context.services.commerce().lots().stream().filter(row -> row.uniqueAegis
                        && row.status != com.huntersandgates.society.commerce.CommerceState.LotStatus.CLAIMED).count() == 1;
        }
        private static ItemStack untokened(ItemStack stack) {
            var copy = stack.copy(); var data = copy.get(DataComponents.CUSTOM_DATA);
            if (data != null) {
                var tag = data.copyTag(); tag.remove(TOKEN);
                if (tag.isEmpty()) copy.remove(DataComponents.CUSTOM_DATA); else copy.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            }
            return copy;
        }
        private static boolean sameOriginal(ItemStack before, ItemStack after) {
            return ItemStack.matches(untokened(before), untokened(after));
        }
        private static boolean finalRelic(Context context, UUID owner, ItemStack stack) {
            return UniqueAegisService.authorized(context.ledger.current().orElse(null), owner, stack);
        }
        private static boolean body(Context context, net.solocraft.entity.HunterEntity body,
                                    com.nexshey.huntersociety.data.SocietyHunterProfile profile, boolean canonical) {
            return body != null && body.level() instanceof net.minecraft.server.level.ServerLevel level && level.getServer() == context.server
                    && level.getEntity(body.getUUID()) == body && body.isAlive() && !body.isRemoved()
                    && com.nexshey.huntersociety.presence.HunterPresenceManager.profileFor(context.data, body) == profile
                    && (!canonical || body.getUUID().equals(profile.presenceEntityId) && !body.isNoAi()
                    && profile.status == com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE && !profile.retirementRequested);
        }

        private static Capture playerRestore(ServerPlayer player, InteractionHand hand, UniqueAegisLedger ledger,
                                             UniqueAegisLedger.Discovery discovery, ItemStack frame, ItemStack core) {
            var context = context(player.server);
            return capture(context, () -> {
                require(context.ledger == ledger && context.discovery == discovery && context.before == null
                        && frame.is(ArtifactContent.AEGIS_FRAME.get()) && frame.getCount() == 1
                        && NativeAegisDiscovery.authentic(discovery, player.getUUID(), core));
                var actor = player(player.getUUID()); var witness = new ActorWitness(context, actor);
                var other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                require(ItemStack.matches(player.getItemInHand(hand), frame) && ItemStack.matches(player.getItemInHand(other), core));
                return new Scope(context, () -> connected(context, player, witness), () -> {
                    var output = player.getItemInHand(hand);
                    require(player.getItemInHand(other).isEmpty() && finalRelic(context, actor.id(), output)
                            && ItemStack.matches(untokened(output), new ItemStack(ArtifactContent.ETERNAL_AEGIS.get())));
                    return context.row(Kind.RESTORED, actor, actor, List.of(), 0);
                });
            });
        }
        private static Capture handoff(ServerPlayer owner, ServerPlayer recipient, UniqueAegisLedger ledger,
                                       UniqueAegisLedger.Claim before, ItemStack original) {
            var context = context(owner.server);
            return capture(context, () -> {
                require(context.ledger == ledger && context.before == before && finalRelic(context, owner.getUUID(), original)
                        && ItemStack.matches(owner.getMainHandItem(), original) && recipient.getMainHandItem().isEmpty());
                var from = player(owner.getUUID()); var to = player(recipient.getUUID());
                var a = new ActorWitness(context, from); var b = new ActorWitness(context, to);
                return new Scope(context, () -> connected(context, owner, a) && connected(context, recipient, b)
                        && owner.level() == recipient.level() && owner.distanceToSqr(recipient) <= 64, () -> {
                    require(owner.getMainHandItem().isEmpty() && finalRelic(context, to.id(), recipient.getMainHandItem())
                            && sameOriginal(original, recipient.getMainHandItem()));
                    return context.row(Kind.PLAYER_HANDOFF, from, to, List.of(), 0);
                });
            });
        }
        public static Capture coreRecovery(net.solocraft.entity.HunterEntity body,
                com.nexshey.huntersociety.data.HunterSocietySavedData data,
                com.huntersandgates.society.commerce.CommerceState state,
                net.minecraft.world.entity.item.ItemEntity drop,
                com.huntersandgates.society.commerce.CommerceState.Lot lot) {
            if (!source(com.huntersandgates.society.commerce.NpcAegisEscrow.class, "collectCore")) return none();
            var context = context(body.getServer());
            return capture(context, () -> {
                require(context.data == data && context.services.commerce() == state && context.discovery != null && context.before == null
                        && state.lot(lot.id) == null && lot.id.equals(drop.getUUID()) && !drop.isRemoved()
                        && context.discovery.finder().equals(NativeAegisDiscovery.npcCoreOwner(body, drop))
                        && !drop.hasPickUpDelay() && body.distanceToSqr(drop) <= 4 && body.hasLineOfSight(drop));
                var original = drop.getItem().copy(); var actor = hunter(context.discovery.finder());
                var witness = new ActorWitness(context, actor); var profile = data.getHunterProfile(actor.id());
                var party = NativeAegisDiscovery.npcParty(body, context.discovery.instance()); require(party != null);
                return new Scope(context, () -> witness.current() && body(context, body, profile, false)
                        && party.equals(NativeAegisDiscovery.npcParty(body, context.discovery.instance())), () -> {
                    require(context.ledger.current().isEmpty() && drop.isRemoved() && drop.getItem().isEmpty()
                            && state.lot(lot.id) == lot && lot.owner.id().equals(actor.id())
                            && lot.status == com.huntersandgates.society.commerce.CommerceState.LotStatus.STORED
                            && ItemStack.matches(read(context, lot), original)
                            && NativeAegisDiscovery.authentic(context.discovery, actor.id(), read(context, lot)));
                    return context.row(Kind.CORE_RECOVERED, actor, actor, List.of(drop.getUUID()), 0);
                });
            });
        }
        public static Capture npcRestore(net.solocraft.entity.HunterEntity body,
                com.nexshey.huntersociety.data.HunterSocietySavedData data,
                com.huntersandgates.society.commerce.CommerceState state,
                com.nexshey.huntersociety.data.SocietyHunterProfile profile,
                com.huntersandgates.society.commerce.CommerceState.Lot core,
                com.huntersandgates.society.commerce.CommerceState.Lot frame) {
            if (!source(com.huntersandgates.society.commerce.NpcAegisEscrow.class, "awaken")) return none();
            var context = context(body.getServer());
            return capture(context, () -> {
                require(context.data == data && context.services.commerce() == state && context.before == null
                        && state.lot(core.id) == core && state.lot(frame.id) == frame && core != frame);
                var actor = hunter(profile.hunterId); var witness = new ActorWitness(context, actor);
                require(core.owner.id().equals(actor.id()) && frame.owner.equals(core.owner)
                        && NativeAegisDiscovery.authentic(context.discovery, actor.id(), read(context, core))
                        && read(context, frame).is(ArtifactContent.AEGIS_FRAME.get()) && read(context, frame).getCount() == 1);
                return new Scope(context, () -> witness.current() && body(context, body, profile, true)
                        && state.lot(core.id) == core && state.lot(frame.id) == frame, () -> {
                    require(core.stack.isEmpty() && core.status == com.huntersandgates.society.commerce.CommerceState.LotStatus.CLAIMED
                            && frame.status == com.huntersandgates.society.commerce.CommerceState.LotStatus.STORED
                            && core.owner.id().equals(actor.id()) && frame.owner.equals(core.owner) && sole(context, frame)
                            && finalRelic(context, actor.id(), read(context, frame))
                            && ItemStack.matches(untokened(read(context, frame)), new ItemStack(ArtifactContent.ETERNAL_AEGIS.get())));
                    return context.row(Kind.RESTORED, actor, actor, List.of(core.id, frame.id), 0);
                });
            });
        }
        public static Capture deposit(ServerPlayer player, com.nexshey.huntersociety.data.HunterSocietySavedData data,
                com.huntersandgates.society.commerce.CommerceState state,
                com.huntersandgates.society.commerce.CommerceState.Lot lot, ItemStack original) {
            if (!source(com.huntersandgates.society.commerce.CommerceService.class, "openAegisAuction")) return none();
            var context = context(player.server);
            return capture(context, () -> {
                require(context.data == data && context.services.commerce() == state && state.lot(lot.id) == null
                        && lot.uniqueAegis && finalRelic(context, player.getUUID(), original)
                        && ItemStack.matches(player.getMainHandItem(), original));
                var actor = player(player.getUUID()); var witness = new ActorWitness(context, actor);
                return new Scope(context, () -> connected(context, player, witness), () -> {
                    require(player.getMainHandItem().isEmpty() && sole(context, lot) && lot.owner.id().equals(actor.id())
                            && lot.status == com.huntersandgates.society.commerce.CommerceState.LotStatus.AUCTION
                            && lot.bidder == null && lot.bid == 0 && finalRelic(context, actor.id(), read(context, lot))
                            && sameOriginal(original, read(context, lot)));
                    return context.row(Kind.ESCROW_DEPOSITED, actor, actor, List.of(lot.id), 0);
                });
            });
        }
        public static Capture withdraw(ServerPlayer player, com.nexshey.huntersociety.data.HunterSocietySavedData data,
                com.huntersandgates.society.commerce.CommerceState state,
                com.huntersandgates.society.commerce.CommerceState.Lot lot, int slot, ItemStack original) {
            if (!source(com.huntersandgates.society.commerce.CommerceService.class, "claimLot") || !lot.uniqueAegis) return none();
            var context = context(player.server);
            return capture(context, () -> {
                require(context.data == data && context.services.commerce() == state && sole(context, lot)
                        && lot.status == com.huntersandgates.society.commerce.CommerceState.LotStatus.STORED
                        && player.getInventory().getItem(slot).isEmpty() && finalRelic(context, player.getUUID(), original)
                        && ItemStack.matches(read(context, lot), original));
                var actor = player(player.getUUID()); var witness = new ActorWitness(context, actor);
                return new Scope(context, () -> connected(context, player, witness) && state.lot(lot.id) == lot, () -> {
                    var output = player.getInventory().getItem(slot);
                    require(lot.owner.id().equals(actor.id()) && lot.stack.isEmpty()
                            && lot.status == com.huntersandgates.society.commerce.CommerceState.LotStatus.CLAIMED
                            && finalRelic(context, actor.id(), output) && sameOriginal(original, output));
                    return context.row(Kind.ESCROW_WITHDRAWN, actor, actor, List.of(lot.id), 0);
                });
            });
        }
        public static final class Auction implements Capture {
            private final Capture scope;
            private final com.huntersandgates.society.commerce.CommerceState.Payment[] payment;
            private Auction(Capture scope, com.huntersandgates.society.commerce.CommerceState.Payment[] payment) { this.scope = scope; this.payment = payment; }
            public void payment(com.huntersandgates.society.commerce.CommerceState.Payment original) {
                if (!source(com.huntersandgates.society.commerce.CommerceService.class, "settle")) return;
                scope.observe();
                if (payment != null && payment[0] == null) payment[0] = original;
            }
            public void observe() { scope.observe(); }
            public void committed() { scope.committed(); }
            public void close() { scope.close(); }
        }
        public static Auction auction(MinecraftServer server, com.nexshey.huntersociety.data.HunterSocietySavedData data,
                com.huntersandgates.society.commerce.CommerceState state,
                com.huntersandgates.society.commerce.CommerceState.Lot lot, long serviceCycle) {
            if (!source(com.huntersandgates.society.commerce.CommerceService.class, "settle") || !lot.uniqueAegis || lot.bidder == null)
                return new Auction(none(), null);
            var context = context(server); var paid = new com.huntersandgates.society.commerce.CommerceState.Payment[1];
            var scope = capture(context, () -> {
                require(context.data == data && context.services.commerce() == state && sole(context, lot)
                        && lot.status == com.huntersandgates.society.commerce.CommerceState.LotStatus.AUCTION
                        && lot.bid > 0 && lot.bid <= com.huntersandgates.society.commerce.CommerceState.MAX_PRICE
                        && serviceCycle >= 0 && serviceCycle <= context.cycle);
                var from = actor(lot.owner); var to = actor(lot.bidder); var a = new ActorWitness(context, from); var b = new ActorWitness(context, to);
                var original = read(context, lot); long amount = lot.bid;
                var previous = state.payments();
                require(finalRelic(context, from.id(), original));
                return new Scope(context, () -> a.current() && b.current() && state.lot(lot.id) == lot, () -> {
                    var payment = paid[0];
                    require(payment != null && previous.stream().noneMatch(p -> p.id.equals(payment.id))
                            && state.payments().stream().anyMatch(p -> p == payment)
                            && actor(payment.owner).equals(from) && payment.amount == amount
                            && lot.owner.id().equals(to.id()) && lot.uniqueLastPaid == amount && lot.bidder == null && lot.bid == 0
                            && lot.ownedSinceCycle >= serviceCycle && settled(lot) && sole(context, lot)
                            && finalRelic(context, to.id(), read(context, lot)) && sameOriginal(original, read(context, lot)));
                    return context.row(Kind.AUCTION_SETTLED, from, to, List.of(lot.id, payment.id), amount);
                });
            });
            return new Auction(scope, paid);
        }
        private static boolean settled(com.huntersandgates.society.commerce.CommerceState.Lot lot) {
            return lot.status == com.huntersandgates.society.commerce.CommerceState.LotStatus.STORED
                    || lot.status == com.huntersandgates.society.commerce.CommerceState.LotStatus.IN_TRANSIT;
        }
        public static Capture estate(MinecraftServer server, com.nexshey.huntersociety.data.HunterSocietySavedData data,
                com.huntersandgates.society.commerce.CommerceState state,
                com.huntersandgates.society.commerce.CommerceState.Lot lot,
                com.nexshey.huntersociety.data.SocietyHunterProfile deceased,
                com.huntersandgates.society.life.FamilyState.Dependent child,
                com.nexshey.huntersociety.data.SocietyHunterProfile heir,
                com.nexshey.huntersociety.data.SocietyHunterProfile coParent, long serviceCycle) {
            if (!source(com.huntersandgates.society.commerce.CommerceService.class, "inheritStoredLot") || !lot.uniqueAegis) return none();
            var context = context(server);
            return capture(context, () -> {
                require(context.data == data && context.services.commerce() == state && sole(context, lot)
                        && lot.status == com.huntersandgates.society.commerce.CommerceState.LotStatus.STORED
                        && lot.bidder == null && serviceCycle >= 0 && serviceCycle <= context.cycle);
                var from = hunter(deceased.hunterId); var to = hunter(heir.hunterId);
                var a = new ActorWitness(context, from); var b = new ActorWitness(context, to);
                var c = new ActorWitness(context, hunter(coParent.hunterId));
                var life = context.services.life(); var beforePerson = life.person(from.id()); var afterPerson = life.person(to.id());
                require(beforePerson != null && afterPerson != null && child.id().equals(to.id()));
                var oldMemory = afterPerson.memories().isEmpty() ? null : afterPerson.memories().getLast();
                var original = read(context, lot); require(finalRelic(context, from.id(), original));
                return new Scope(context, () -> a.current() && b.current() && c.current() && state.lot(lot.id) == lot
                        && life.person(from.id()) == beforePerson && life.person(to.id()) == afterPerson
                        && deceased.status == com.nexshey.huntersociety.data.HunterLifeStatus.DEAD
                        && coParent.status == com.nexshey.huntersociety.data.HunterLifeStatus.DEAD
                        && heir.status == com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE && beforePerson.partner() == null
                        && life.families().children(from.id()).size() == 1 && life.families().children(from.id()).getFirst() == child
                        && child.hunterRegistered() && child.age(serviceCycle) >= 18
                        && (child.firstParent().equals(from.id()) && child.secondParent().equals(coParent.hunterId)
                            || child.secondParent().equals(from.id()) && child.firstParent().equals(coParent.hunterId)), () -> {
                    var memories = afterPerson.memories();
                    require(!memories.isEmpty()); var memory = memories.getLast();
                    require(memory != oldMemory && memory.cycle() == serviceCycle && memory.kind().equals("INHERITANCE")
                            && from.id().equals(memory.other()) && !memory.publicRecord()
                            && lot.owner.id().equals(to.id()) && lot.ownedSinceCycle >= serviceCycle && lot.lastActionCycle == serviceCycle
                            && settled(lot) && sole(context, lot) && finalRelic(context, to.id(), read(context, lot))
                            && sameOriginal(original, read(context, lot)));
                    return context.row(Kind.ESTATE_SETTLED, from, to, List.of(lot.id, coParent.hunterId), 0);
                });
            });
        }

        private static Edit configure(ServerPlayer owner, boolean enabled) {
            var server = owner.server; CountryServer.requireThread(server);
            var data = com.huntersandgates.society.SocietyServices.nativeData(server);
            if (!com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(server) || !data.isWorldAgeInitialized())
                return new Edit(false, "Wait for the original Society initialization before adopting artifact history.");
            var existing = UniqueAegisLedger.existing(server).orElse(null);
            if (existing != null && (!existing.healthy() || existing.history().status() == Status.QUARANTINED))
                return new Edit(false, "The original artifact or optional history is quarantined; it cannot be reset.");
            if (!enabled && (existing == null || existing.history().status() == Status.ABSENT))
                return new Edit(false, "Artifact history has not been adopted. Original item custody is unchanged.");
            var country = CountryServer.data(server); var archive = archive(data); var carrier = services(data);
            if (!country.healthy() || carrier.hg$getQuarantinedServices() != null || carrier.hg$getServices() == null
                    || archive.status() != com.huntersandgates.history.ChronicleStorage.Status.CONFIGURED
                    || archive.chronicle().seed() != country.state().seed())
                return new Edit(false, "Healthy original countries, Society services and configured world history are required.");
            var ledger = existing == null ? UniqueAegisLedger.get(server) : existing;
            if (!ledger.healthy()) return new Edit(false, "The original artifact ledger is unavailable; no adoption was written.");
            long cycle = data.getSimulationCycle(), tick = server.overworld().getGameTime();
            try {
                if (ledger.history().status() == Status.ABSENT) {
                    if (!ledger.adoptHistory(State.adopt(UUID.randomUUID(), archive.chronicle().seed(), archive.chronicle().startCycle(), cycle, tick, baseline(ledger))))
                        return new Edit(false, "Artifact history could not be adopted from the current original owner.");
                    return new Edit(true, "Private artifact history enabled prospectively at native Society cycle " + cycle + ". Earlier custody is a baseline, not reconstructed history.");
                }
                var history = ledger.history().state();
                if (history.seed() != archive.chronicle().seed() || history.historyStart() != archive.chronicle().startCycle())
                    return new Edit(false, "The bound original history owner differs; the saved artifact history is preserved.");
                if (history.configure(enabled, cycle, tick, baseline(ledger))) ledger.historyChanged();
                return new Edit(true, enabled ? "Artifact recording enabled from the current owner. Paused actions remain excluded."
                        : "Artifact recording paused. Native custody continues; paused actions will not be backfilled.");
            } catch (RuntimeException invalid) {
                return new Edit(false, "The original clock or custody checkpoint is inconsistent; saved artifact history was preserved.");
            }
        }
        private static List<String> status(ServerPlayer owner) {
            var ledger = UniqueAegisLedger.existing(owner.server).orElse(null);
            if (ledger == null) return List.of("Artifact history is not adopted; no unique ledger was created by this read.");
            if (!ledger.healthy()) return List.of("Original artifact custody is quarantined; private history is unavailable.");
            var snapshot = ledger.history();
            if (snapshot.status() == Status.ABSENT) return List.of("Artifact history is not adopted. Use /hunterhistory artifact enable to record future confirmed actions.");
            if (snapshot.status() == Status.QUARANTINED) return List.of("Optional artifact history is quarantined and preserved. Valid original item custody remains authoritative.");
            var history = snapshot.state(); var lines = new java.util.ArrayList<String>();
            lines.add("Private Eternal Aegis history | " + snapshot.status() + " | adopted at native Society cycle " + history.adoptedCycle());
            lines.add("Confirmed receipts " + history.receipts().size() + "/" + MAX_RECEIPTS + " | baseline " + history.adoptionBaseline().stage());
            lines.add("Only supported final custody changes are recorded. Native ward use and earlier or paused actions are not reconstructed.");
            for (var gap : history.gaps()) lines.add("Observation gap " + gap.kind() + " | first noted at native cycle " + gap.cycle());
            return List.copyOf(lines);
        }
        private static List<String> page(ServerPlayer owner, int page) {
            if (page < 1 || page > (MAX_RECEIPTS + 7) / 8) return List.of("Select a private history page from 1 to " + ((MAX_RECEIPTS + 7) / 8) + '.');
            var ledger = UniqueAegisLedger.existing(owner.server).orElse(null);
            if (ledger == null || !ledger.healthy() || ledger.history().state() == null) return status(owner);
            var history = ledger.history().state();
            var data = com.huntersandgates.society.SocietyServices.nativeData(owner.server); var archive = archive(data);
            var rows = history.receipts(); var lines = new java.util.ArrayList<String>();
            lines.add("Private confirmed artifact observations | page " + page + " | native Society cycles, not calendar days");
            for (int i = (page - 1) * 8; i < Math.min(page * 8, rows.size()); i++) {
                var receipt = rows.get(i); var observed = receipt.observation(); String retained = "source retained; archive unavailable";
                if (archive.status() == com.huntersandgates.history.ChronicleStorage.Status.CONFIGURED
                        && archive.chronicle().seed() == history.seed() && archive.chronicle().startCycle() == history.historyStart()) {
                    var event = com.huntersandgates.history.ArtifactChronicleSource.project(history, receipt);
                    retained = archive.chronicle().archivedEvent(receipt.event()).filter(event::equals).isPresent() ? "archived"
                            : archive.chronicle().retainedEvent(receipt.event()).filter(event::equals).isPresent() ? "pending" : "source retained";
                }
                lines.add("#" + (i + 1) + " | cycle " + observed.cycle() + " | " + observed.kind() + " | registered region " + observed.country()
                        + " | " + retained + (observed.paid() > 0 ? " | original seller payable " + observed.paid() : ""));
            }
            if (lines.size() == 1) lines.add("No confirmed observations on this page.");
            return List.copyOf(lines);
        }
    }
    private NativeAegisHistory() {}
}
