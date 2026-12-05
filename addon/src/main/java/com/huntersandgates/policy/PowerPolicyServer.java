package com.huntersandgates.policy;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Server authority for settings and every new family acquisition. No client-provided owner identity. */
public final class PowerPolicyServer {
    public record Snapshot(long revision, PowerPolicy policy, boolean canEdit,
                           boolean legacyUniqueBlocked, Map<String, Integer> holders, String notice) {}
    public record Result(String status, String message, Snapshot snapshot) {}
    /**
     * Read-only, session-only observation of settings and one current holder. Global transaction
     * revisions still belong to their actual receipts; unrelated holders do not invalidate this scope.
     */
    public static final class Scope {
        private final PowerPolicySavedData owner;
        private final PowerHolder holder;
        private final Object settings, holding;
        Scope(PowerPolicySavedData owner, PowerHolder holder) {
            this.owner = java.util.Objects.requireNonNull(owner);
            this.holder = java.util.Objects.requireNonNull(holder);
            settings = owner.settingsIdentity(); holding = owner.ownership().identity(holder);
            if (!owner.healthy() || holding == null) throw new IllegalArgumentException("Missing healthy original power holder");
        }
        boolean current(PowerPolicySavedData value) {
            return value == owner && value.healthy() && value.settingsIdentity() == settings
                    && value.ownership().identity(holder) == holding;
        }
    }
    private static final Map<MinecraftServer, PowerPolicySavedData> ACTIVE = new WeakHashMap<>();
    private static final PowerPolicy.PlayerStart RANDOM = new PowerPolicy.PlayerStart(
            PowerPolicy.StartMode.RANDOM, PowerPolicy.Rarity.COMMON, "");

    private PowerPolicyServer() {}

    public static boolean canEdit(ServerPlayer player) {
        if (player == null || player.getServer() == null || player.getServer().isDedicatedServer()) return false;
        var owner = player.getServer().getSingleplayerProfile();
        return owner != null && owner.getId() != null && owner.getId().equals(player.getUUID());
    }

    public static PowerPolicy policy(MinecraftServer server) { return data(server).policy(); }
    public static long revision(MinecraftServer server) { return data(server).revision(); }
    public static Scope captureScope(MinecraftServer server, PowerHolder holder) {
        requireThread(server); var saved = data(server);
        return holder == null || !saved.healthy() || saved.ownership().identity(holder) == null
                ? null : new Scope(saved, holder);
    }
    public static boolean currentScope(MinecraftServer server, Scope expected) {
        requireThread(server); return expected != null && expected.current(data(server));
    }
    public static boolean healthy(MinecraftServer server) {
        return server != null && server.isSameThread() && server.overworld() != null && data(server).healthy();
    }

    /** Pure creation/editor validation; a zero-weight pool intentionally leaves new actors unassigned. */
    public static PowerPolicy validate(PowerPolicy proposed) {
        if (proposed == null) throw new IllegalArgumentException("Missing world power settings");
        var result = proposed.withCatalogDefaults(PowerCatalog.get());
        if (result.playerStart().mode() == PowerPolicy.StartMode.FAMILY) {
            var selected = PowerCatalog.get().families().get(result.playerStart().familyId());
            if (selected == null || !selected.enabled() || !selected.playerUse()) {
                throw new IllegalArgumentException("Starting family must have an implemented player kit");
            }
        }
        return result;
    }

    public static Snapshot snapshot(ServerPlayer viewer) {
        if (viewer == null || viewer.getServer() == null) throw new IllegalArgumentException("Missing server player");
        return snapshot(viewer.getServer(), viewer);
    }

    private static Snapshot snapshot(MinecraftServer server, ServerPlayer viewer) {
        var data = data(server);
        var counts = new LinkedHashMap<String, Integer>();
        data.policy().families().keySet().stream().sorted().forEach(id -> counts.put(id, data.ownership().holderCount(id)));
        String notice = !data.healthy()
                ? "Saved power settings could not be read. Acquisitions, NPC custom powers and settings changes are paused; the original data is preserved."
                : data.legacyUniqueBlocked()
                    ? "This upgraded world's old holders are not fully indexed. Existing powers are preserved; new Worldwide Unique claims are blocked."
                    : "Availability and odds affect future acquisition. NPC mastery caps also affect existing NPC abilities.";
        return new Snapshot(data.revision(), data.policy(), canEdit(viewer) && data.healthy()
                && data.revision() < Long.MAX_VALUE, data.legacyUniqueBlocked(), Map.copyOf(counts), notice);
    }

    public static Result apply(ServerPlayer actor, long expectedRevision, PowerPolicy proposed) {
        if (actor == null || actor.getServer() == null) throw new IllegalArgumentException("Missing server player");
        var server = actor.getServer();
        requireThread(server);
        if (!canEdit(actor)) return new Result("denied", "Only this singleplayer world's owner can change its power settings.", snapshot(actor));
        var result = update(server, expectedRevision, proposed);
        return new Result(result.status(), result.message(), snapshot(actor));
    }

    /** Trusted server-side mutation. Network/command callers must pass through apply/owner authorization. */
    public static Result update(MinecraftServer server, long expectedRevision, PowerPolicy proposed) {
        requireThread(server);
        var data = data(server);
        if (!data.healthy()) return new Result("invalid", "Saved world power policy is quarantined.", snapshot(server, null));
        if (expectedRevision != data.revision()) return new Result("conflict", "Settings or ownership changed. Reload the current world settings before applying.", snapshot(server, null));
        boolean changed = false;
        try {
            var candidate = validate(proposed);
            for (String id : candidate.families().keySet()) {
                if (!PowerCatalog.get().families().containsKey(id) && !data.policy().families().containsKey(id)) {
                    throw new IllegalArgumentException("Unknown family in settings: " + id);
                }
            }
            // Preserve retired settings when an older/newer client cannot display that catalogue entry.
            var families = new LinkedHashMap<>(candidate.families());
            data.policy().families().forEach((id, rule) -> {
                if (!PowerCatalog.get().families().containsKey(id)) families.putIfAbsent(id, rule);
            });
            candidate = new PowerPolicy(families, candidate.playerPools(), candidate.npcPools(), candidate.npcMastery(), candidate.playerStart());
            if (!candidate.equals(data.policy())) {
                data.changePolicy(candidate);
                changed = true;
            }
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            return new Result("invalid", invalid.getMessage(), snapshot(server, null));
        }
        if (changed) {
            try {
                PowerCombat.refreshNpcPolicy(server);
            } catch (RuntimeException failure) {
                // The policy is committed. Never report a rejected edit after saving it.
                // Each surviving effect checks the policy again on its next tick.
                LogUtils.getLogger().error("World power settings applied, but immediate NPC effect cleanup failed", failure);
                return new Result("applied", "Settings applied. Some active NPC effects will recheck their limits on the next tick.", snapshot(server, null));
            }
        }
        return new Result("applied", "World power settings applied.", snapshot(server, null));
    }

    /** Existing state wins over new availability rules; malformed saved identifiers never trigger a draw. */
    public static void observeExisting(MinecraftServer server, PowerHolder holder, String rawFamily) {
        requireThread(server);
        var data = data(server);
        if (!data.healthy()) return;
        try {
            data.observe(holder, rawFamily);
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            if (data.markIncompleteOwnership()) {
                LogUtils.getLogger().warn("Hunters & Gates preserved existing power data but blocked new unique claims because ownership could not be indexed: {}", invalid.getMessage());
            }
        }
    }

    public static Optional<String> acquireInitial(MinecraftServer server, PowerHolder holder) {
        return acquireInitial(server, holder, id -> true);
    }

    /** Actor capability filters new draws before claiming; existing ownership still wins. */
    public static Optional<String> acquireInitial(MinecraftServer server, PowerHolder holder,
                                                  Predicate<String> capability) {
        requireThread(server);
        java.util.Objects.requireNonNull(capability, "Missing acquisition capability filter");
        var data = data(server);
        if (!data.healthy() || data.revision() == Long.MAX_VALUE) return Optional.empty();
        // Recover a committed acquisition even if a separate character save had not caught up.
        if (data.ownership().hasHolder(holder)) return data.ownership().soleFamily(holder);
        var selection = isOwner(server, holder) ? data.policy().playerStart() : RANDOM;
        var family = PowerSelection.choose(data.policy(), PowerCatalog.get(), holder,
                server.overworld().getSeed(), selection, id -> capability.test(id) && allowed(server, data, holder, id));
        if (family.isEmpty()) return Optional.empty();
        try { data.observe(holder, family.get()); return family; }
        catch (IllegalArgumentException | IllegalStateException full) { return Optional.empty(); }
    }

    /** Empty means committed; denial leaves the prior ownership and caller's character state intact. */
    public static Optional<String> tryReplace(MinecraftServer server, PowerHolder holder, String family) {
        requireThread(server);
        var data = data(server);
        if (!data.healthy()) return Optional.of("Saved world power policy is quarantined.");
        if (data.revision() == Long.MAX_VALUE) return Optional.of("World policy revision is exhausted.");
        if (data.ownership().soleFamily(holder).filter(family::equals).isPresent()) return Optional.empty();
        if (!PowerSelection.baseEligible(data.policy(), PowerCatalog.get(), family, holder.npc())) {
            return Optional.of("That family is not available for this character under the world settings.");
        }
        if (!allowed(server, data, holder, family)) {
            return Optional.of("That unique family is already held, reserved, or blocked by unresolved legacy ownership.");
        }
        try { data.replace(holder, family); return Optional.empty(); }
        catch (IllegalArgumentException | IllegalStateException invalid) { return Optional.of(invalid.getMessage()); }
    }

    public static java.util.Set<String> ownedFamilies(MinecraftServer server,PowerHolder holder){
        requireThread(server);return java.util.Set.copyOf(data(server).ownership().families(holder));
    }

    /** Existing availability, reservation and uniqueness remain authoritative for new Authority grants. */
    public static boolean mayEarnNpcAuthority(MinecraftServer server, PowerHolder holder, String family, boolean complete) {
        if (server == null || !server.isSameThread() || holder == null
                || holder.kind() != PowerHolder.Kind.NATIVE_HUNTER || "sans".equals(family)
                || !com.huntersandgates.evolution.EvolutionPolicyServer.npcPartialAuthorityEnabled(server)
                || complete && !com.huntersandgates.evolution.EvolutionPolicyServer.npcCompleteAuthorityEnabled(server)) return false;
        var definition = PowerCatalog.get().families().get(family);
        var saved = data(server);
        return definition != null && definition.authorityEligible() && definition.enabled() && definition.npcUse()
                && saved.healthy() && saved.ownership().families(holder).contains(family)
                && allowed(server, saved, holder, family);
    }

    public static Optional<AuthorityLedger.Fragment> authorityFragment(MinecraftServer server, UUID identity) {
        requireThread(server); var saved = data(server);
        return saved.healthy() ? saved.authorities().fragment(identity) : Optional.empty();
    }

    public static Optional<AuthorityLedger.Grant> authorityGrant(MinecraftServer server, AuthorityLedger.Key owner) {
        requireThread(server); var saved = data(server);
        return saved.healthy() ? saved.authorities().grant(owner) : Optional.empty();
    }

    public static boolean authoritySourceAvailable(MinecraftServer server, UUID instance) {
        requireThread(server); var saved = data(server);
        return saved.authorityWritable() && saved.authorities().sourceAvailable(instance);
    }

    /** Trusted original native boss-room death/drop observer only; no command or packet calls this issuance boundary. */
    public static Optional<AuthorityLedger.Fragment> discoverAuthorityFragment(MinecraftServer server,
            AuthorityLedger.Key owner, AuthorityLedger.Source source, UUID originalDrop) {
        requireThread(server); var saved = data(server);
        if (!saved.authorityWritable() || !mayEarnNpcAuthority(server, owner.holder(), owner.family(), false)) return Optional.empty();
        var next = saved.authorities().discover(owner, source, originalDrop);
        if (next.isPresent()) saved.authorityChanged(); return next;
    }

    /** Caller authenticates and moves the one actual original ground item into the existing native escrow. */
    public static Optional<AuthorityLedger.Fragment> storeAuthorityFragment(MinecraftServer server, AuthorityLedger.Fragment expected) {
        requireThread(server); var saved = data(server);
        if (!saved.authorityWritable() || expected == null
                || !mayEarnNpcAuthority(server, expected.owner().holder(), expected.owner().family(), false)) return Optional.empty();
        var next = saved.authorities().store(expected);
        if (next.isPresent()) saved.authorityChanged(); return next;
    }

    /** Original stored item and real family mastery must be validated by the NPC custody adapter first. */
    public static Optional<AuthorityLedger.Grant> attuneAuthorityFragment(MinecraftServer server,
            AuthorityLedger.Fragment expected, long tick) {
        requireThread(server); var saved = data(server);
        if (!saved.authorityWritable() || expected == null || tick < 0 || tick == Long.MAX_VALUE
                || !mayEarnNpcAuthority(server, expected.owner().holder(), expected.owner().family(), false)) return Optional.empty();
        boolean complete = mayEarnNpcAuthority(server, expected.owner().holder(), expected.owner().family(), true);
        var next = saved.authorities().attune(expected, tick, complete);
        if (next.isPresent()) saved.authorityChanged(); return next;
    }

    /** Certification consumes authored post-attunement trial receipts, never native level or a client claim. */
    public static Optional<AuthorityLedger.Grant> certifyNpcAuthority(MinecraftServer server,
            AuthorityLedger.Grant expected, AuthorityLedger.Stage stage, long tick) {
        requireThread(server); var saved = data(server);
        if (!saved.authorityWritable() || expected == null
                || !mayEarnNpcAuthority(server, expected.owner().holder(), expected.owner().family(), stage == AuthorityLedger.Stage.COMPLETE))
            return Optional.empty();
        var next = saved.authorities().certify(expected, stage, tick);
        if (next.isPresent()) saved.authorityChanged(); return next;
    }

    /** Additional acquisition keeps every existing claim; all ordinary restrictions still apply. */
    public static Optional<String> tryAcquireAdditional(MinecraftServer server,PowerHolder holder,String family){
        requireThread(server);var saved=data(server);
        if(!saved.healthy()||saved.revision()==Long.MAX_VALUE)return Optional.of("World power ownership is unavailable.");
        if(saved.ownership().families(holder).contains(family))return Optional.empty();
        if(!allowed(server,saved,holder,family))return Optional.of("That family is unavailable, reserved, uniquely held, or blocked by unresolved ownership.");
        try{saved.observe(holder,family);return Optional.empty();}catch(IllegalArgumentException|IllegalStateException e){return Optional.of(e.getMessage());}
    }

    public static void transferEntityToNative(MinecraftServer server, UUID entityId, UUID hunterId, String family) {
        requireThread(server);
        var data = data(server);
        if (!data.healthy()) return;
        try { data.transfer(PowerHolder.entityHunter(entityId), PowerHolder.nativeHunter(hunterId), family); }
        catch (IllegalArgumentException | IllegalStateException invalid) { data.markIncompleteOwnership(); }
    }

    private static boolean allowed(MinecraftServer server, PowerPolicySavedData data, PowerHolder holder, String family) {
        if (!PowerSelection.baseEligible(data.policy(), PowerCatalog.get(), family, holder.npc())) return false;
        var rule = data.policy().family(family);
        if (rule.availability() != PowerPolicy.Availability.UNIQUE) return true;
        if (data.legacyUniqueBlocked() && !data.ownership().families(holder).contains(family)) return false;
        if (!data.ownership().uniqueAvailable(holder, family)) return false;
        if (!rule.reservePlayer()) return true;
        if (holder.npc()) return false;
        var owner = server.getSingleplayerProfile();
        return owner == null || owner.getId() == null || owner.getId().equals(holder.id());
    }

    /** Temporary use is still acquisition policy: a unique power is not lent to a second holder. */
    public static boolean mayBorrow(MinecraftServer server,PowerHolder holder,String family){
        requireThread(server);var saved=data(server);
        if(!saved.healthy()||!allowed(server,saved,holder,family))return false;
        return saved.policy().family(family).availability()!=PowerPolicy.Availability.UNIQUE
                ||saved.ownership().families(holder).contains(family);
    }

    private static boolean isOwner(MinecraftServer server, PowerHolder holder) {
        var owner = server.getSingleplayerProfile();
        return holder.kind() == PowerHolder.Kind.PLAYER && owner != null && owner.getId() != null && owner.getId().equals(holder.id());
    }

    private static PowerPolicySavedData data(MinecraftServer server) {
        requireThread(server);
        var existing = ACTIVE.get(server);
        if (existing != null) return existing;
        if (server.overworld() == null) throw new IllegalStateException("Overworld is not ready for power settings");
        return load(server, !((ServerLevelData) server.overworld().getLevelData()).isInitialized());
    }

    private static PowerPolicySavedData load(MinecraftServer server, boolean fresh) {
        var existing = ACTIVE.get(server);
        if (existing != null) return existing;
        var root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        Optional<PowerPolicy> creation = Optional.empty();
        var owner = server.getSingleplayerProfile();
        if (!server.isDedicatedServer() && owner != null && owner.getId() != null) {
            creation = NewWorldPolicyHandoff.consume(root, owner.getId());
        }
        var storage = server.overworld().getDataStorage();
        var factory = new SavedData.Factory<PowerPolicySavedData>(() -> new PowerPolicySavedData(PowerPolicy.defaults(), !fresh),
                PowerPolicySavedData::load, null);
        var data = storage.get(factory, PowerPolicySavedData.NAME);
        if (data == null) {
            if (Files.exists(root.resolve("data").resolve(PowerPolicySavedData.NAME + ".dat"))) {
                // DimensionDataStorage returns null on an unreadable compressed file. Never replace it with defaults.
                data = PowerPolicySavedData.unreadableFile();
                LogUtils.getLogger().error("Hunters & Gates left its unreadable saved policy file untouched and disabled new acquisition.");
            } else {
                var initial = fresh && creation.isPresent() ? validate(creation.get()) : PowerPolicy.defaults();
                data = new PowerPolicySavedData(initial, !fresh);
                storage.set(PowerPolicySavedData.NAME, data);
            }
        }
        ACTIVE.put(server, data);
        return data;
    }

    private static void requireThread(MinecraftServer server) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("World power policy requires the owning server thread");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void levelLoaded(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension().equals(Level.OVERWORLD)) {
            load(level.getServer(), !((ServerLevelData) level.getLevelData()).isInitialized());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void serverStarted(ServerStartedEvent event) {
        data(event.getServer());
        if (ModList.get().isLoaded("hunter_society")) {
            com.huntersandgates.society.NativePowerStorage.observeExistingHoldings(event.getServer());
        }
    }

    @SubscribeEvent public static void serverStopped(ServerStoppedEvent event) { ACTIVE.remove(event.getServer()); }
}
