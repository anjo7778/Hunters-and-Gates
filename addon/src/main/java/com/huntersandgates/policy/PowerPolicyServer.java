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
    private static final Map<MinecraftServer, PowerPolicySavedData> ACTIVE = new WeakHashMap<>();
    private static final Map<MinecraftServer, Boolean> AUTHORITY_CHECKPOINT_FAILURE = new WeakHashMap<>();
    private static final long AUTHORITY_CHECKPOINT_READ_BUDGET = 512L * 1024 * 1024;
    private static final PowerPolicy.PlayerStart RANDOM = new PowerPolicy.PlayerStart(
            PowerPolicy.StartMode.RANDOM, PowerPolicy.Rarity.COMMON, "");

    private PowerPolicyServer() {}

    public static boolean canEdit(ServerPlayer player) {
        if (player == null || player.getServer() == null || player.getServer().isDedicatedServer()) return false;
        var owner = player.getServer().getSingleplayerProfile();
        return owner != null && owner.getId() != null && owner.getId().equals(player.getUUID());
    }

    public static PowerPolicy policy(MinecraftServer server) { return data(server).policy(); }
    public static int sharedProgressionVersion(MinecraftServer server) { return data(server).sharedProgressionVersion(); }
    /** Read-only world metadata, never actor migration or casting permission. */
    public static int sansRangedVersion(MinecraftServer server) { return data(server).sansRangedVersion(); }
    public static long revision(MinecraftServer server) { return data(server).revision(); }
    public static boolean healthy(MinecraftServer server) {
        return server != null && server.isSameThread() && server.overworld() != null && data(server).healthy();
    }

    /** A failed durable checkpoint suspends Authority transactions without rewriting existing earned powers. */
    public static boolean authorityHealthy(MinecraftServer server) {
        return healthy(server) && !AUTHORITY_CHECKPOINT_FAILURE.containsKey(server);
    }

    /** The existing world-power owner is the sole fragment, attempt and grant ledger. Reading never allocates a record. */
    public static AuthorityLedger authorityLedger(MinecraftServer server) {
        requireThread(server);
        if (!authorityHealthy(server)) throw new IllegalStateException("Authority records are unavailable or awaiting save recovery.");
        return data(server).authority();
    }

    /** Read-only original world history. A decoded DTO or a player tag is never consulted. */
    public static java.util.Optional<LastJudgmentInheritance> lastJudgmentInheritance(MinecraftServer server, UUID owner) {
        requireThread(server);
        if (owner == null || !authorityHealthy(server)) return java.util.Optional.empty();
        return data(server).authority().lastJudgmentInheritance(PowerHolder.player(owner));
    }
    /** Original bounded post-Partial combat history, never player-supplied stages. */
    public static java.util.Optional<JudgmentCompletion> judgmentCompletion(MinecraftServer server, UUID owner) {
        requireThread(server);
        return owner == null || !authorityHealthy(server) ? java.util.Optional.empty()
                : java.util.Optional.ofNullable(data(server).authority().judgmentCompletions().get(owner));
    }
    public static boolean publishJudgmentCompletion(com.huntersandgates.families.sans.ranged.RangedCompletionAchievements.NativeChange change) {
        if (change == null) return false;
        var server = change.server();
        if (server == null || !server.isSameThread() || !authorityHealthy(server)) return false;
        var saved = data(server); var expected = saved.authority();
        if (!change.authenticates(server, expected)) return false;
        try { return saved.changeJudgmentCompletion(saved.revision(), expected, change) && checkpointAuthority(server); }
        catch (IllegalArgumentException | IllegalStateException denied) { return false; }
    }

    /** Separate descendant history; the original three Authority stages do not change. */
    public static java.util.Optional<JudgmentAscension> judgmentAscension(MinecraftServer server, UUID owner, JudgmentAscension.Kind kind) {
        requireThread(server);
        return owner == null || !authorityHealthy(server) ? java.util.Optional.empty()
                : data(server).authority().judgmentAscension(PowerHolder.player(owner), kind);
    }
    public static java.util.Optional<JudgmentAscension> judgmentAscension(MinecraftServer server, UUID owner) {
        requireThread(server);
        return owner == null || !authorityHealthy(server) ? java.util.Optional.empty()
                : data(server).authority().highestJudgmentAscension(PowerHolder.player(owner));
    }
    public static java.util.Optional<JudgmentAscension> pendingJudgmentAscension(MinecraftServer server, UUID owner) {
        requireThread(server);
        return owner == null || !authorityHealthy(server) ? java.util.Optional.empty()
                : data(server).authority().pendingJudgmentAscension(PowerHolder.player(owner));
    }
    public static boolean judgmentAscensionReturnPending(MinecraftServer server, UUID owner) {
        requireThread(server);
        return owner == null || !authorityHealthy(server)
                || data(server).authority().judgmentAscensionReturnPending(PowerHolder.player(owner));
    }
    public static boolean publishJudgmentAscension(com.huntersandgates.families.sans.ranged.RangedAscensionTrials.NativeChange change) {
        if (change == null) return false;
        var server = change.server();
        if (server == null || !server.isSameThread() || !authorityHealthy(server)) return false;
        var saved = data(server); var expected = saved.authority();
        if (!change.authenticates(server, expected)) return false;
        try { return saved.changeJudgmentAscension(saved.revision(), expected, change) && checkpointAuthority(server); }
        catch (IllegalArgumentException | IllegalStateException denied) { return false; }
    }

    /** Unknown custody blocks admission rather than pretending that the actor has returned. */
    public static boolean lastJudgmentReturnPending(MinecraftServer server, UUID owner) {
        requireThread(server);
        return owner == null || !authorityHealthy(server)
                || data(server).authority().lastJudgmentReturnPending(PowerHolder.player(owner));
    }

    /** Only the real private encounter can create this one-use capability. The
     * existing fragment publisher remains unable to import encounter history. */
    public static boolean publishLastJudgment(com.huntersandgates.families.sans.ranged.RangedLastJudgmentTrial.NativeChange change) {
        if (change == null) return false;
        var server = change.server();
        if (server == null || !server.isSameThread() || !authorityHealthy(server)) return false;
        var saved = data(server); var expected = saved.authority();
        if (!change.authenticates(server, expected)) return false;
        try {
            return saved.changeLastJudgment(saved.revision(), expected, change) && checkpointAuthority(server);
        } catch (IllegalArgumentException | IllegalStateException denied) {
            return false;
        }
    }

    public static boolean publishMonarchJourney(com.huntersandgates.monarch.MonarchAuthorityTrials.NativeChange change) {
        if (change == null) return false; var server = change.server();
        if (server == null || !server.isSameThread() || !authorityHealthy(server)) return false;
        var saved = data(server); var expected = saved.authority();
        if (!change.authenticates(server,expected)) return false;
        try { return saved.changeMonarchJourney(saved.revision(),expected,change) && checkpointAuthority(server); }
        catch (IllegalArgumentException | IllegalStateException denied) { return false; }
    }

    /** Trusted native adapters only. Client and command paths must validate their own actual actor and operation first. */
    public static boolean updateAuthorityLedger(MinecraftServer server, long expectedWorldRevision,
                                                AuthorityLedger expected, AuthorityLedger next) {
        requireThread(server);
        if (!authorityHealthy(server) || expected == null || next == null) return false;
        var saved = data(server);
        if (saved.revision() != expectedWorldRevision || saved.authority() != expected) return false;
        if (next == expected) return true;
        // This public adapter only publishes existing fragment/custody operations.
        // A future private real encounter writer must authenticate paid death and
        // durable return; importing decoded/copyable encounter DTOs is forbidden.
        if (!expected.preservesLastJudgmentHistory(next)) return false;
        try {
            if (!saved.changeAuthority(expectedWorldRevision, expected, next)) return false;
            // PREPARED must reach this exact native save owner before a caller changes any physical item or lot.
            return checkpointAuthority(server);
        } catch (IllegalArgumentException | IllegalStateException denied) {
            return false;
        }
    }

    /**
     * Checkpoint through Minecraft's own save owner and verify the completed file.
     * NeoForge queues SavedData writes, so a cleared dirty flag is not proof of persistence.
     * This verifies this one owner only; inventory/Commerce transitions require their own native checkpoints.
     */
    public static boolean checkpointAuthority(MinecraftServer server) {
        requireThread(server);
        if (!authorityHealthy(server)) return false;
        var saved = data(server);
        try {
            var expected = saved.save(new net.minecraft.nbt.CompoundTag(), server.registryAccess()).copy();
            saved.setDirty();
            server.overworld().getDataStorage().save();
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            var path = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(PowerPolicySavedData.NAME + ".dat");
            try (var completed = java.nio.channels.FileChannel.open(path, java.nio.file.StandardOpenOption.WRITE)) {
                completed.force(true);
            }
            var disk = net.minecraft.nbt.NbtIo.readCompressed(path,
                    net.minecraft.nbt.NbtAccounter.create(AUTHORITY_CHECKPOINT_READ_BUDGET));
            if (!disk.contains("data", net.minecraft.nbt.Tag.TAG_COMPOUND)
                    || !expected.equals(disk.getCompound("data"))
                    || !expected.equals(saved.save(new net.minecraft.nbt.CompoundTag(), server.registryAccess())))
                throw new IllegalStateException("The persisted world-power records differ from their original checkpoint.");
            return true;
        } catch (Exception | LinkageError failure) {
            AUTHORITY_CHECKPOINT_FAILURE.put(server, Boolean.TRUE);
            saved.setDirty();
            LogUtils.getLogger().error("Authority transactions paused after a native world-power checkpoint failure; physical reservations are preserved.", failure);
            return false;
        }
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
            if (!result.monarchs().permitsNewFamily(selected.id())) {
                throw new IllegalArgumentException("That starting family is retired from new acquisition in Monarch mode. Choose a roster power or Random.");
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
            candidate = new PowerPolicy(families, candidate.playerPools(), candidate.npcPools(), candidate.npcMastery(), candidate.playerStart(), candidate.monarchs());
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
        return Optional.empty();
    }

    /** Empty means committed; denial leaves the prior ownership and caller's character state intact. */
    public static Optional<String> tryReplace(MinecraftServer server, PowerHolder holder, String family) {
        requireThread(server);
        return Optional.of("Independent power families are retired; abilities follow the native hunter class.");
    }

    public static boolean roomForPath(ServerPlayer p,String id){
        requireThread(p.server);
        return data(p.server).roomForPath(p.getUUID(),id);
    }
    public static void registerPath(ServerPlayer p,String id){
        requireThread(p.server);
        if(StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass()
                !=com.huntersandgates.monarch.NaturalMonarchChoice.class
                ||com.huntersandgates.classes.HunterAdvancements.definition(p).filter(d->d.id().equals(id)).isEmpty())
            throw new IllegalStateException("Independent registration requires the native claim");
        data(p.server).registerPath(p.getUUID(),id);
    }
    public static com.huntersandgates.monarch.MonarchEncounters encounters(ServerPlayer p,String id){
        requireThread(p.server);
        return data(p.server).encounters(p.getUUID(),id);
    }
    public static void recordEncounter(ServerPlayer p,String id,com.huntersandgates.monarch.MonarchEncounters.Event event,UUID source){
        requireThread(p.server);
        if(StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass()
                !=com.huntersandgates.monarch.NaturalMonarchProgress.class)return;
        data(p.server).recordEncounter(p.getUUID(),id,event,source);
    }

    public static boolean judgmentSelected(ServerPlayer player) {
        return player!=null && healthy(player.server)
                && data(player.server).judgmentSelected(PowerHolder.player(player.getUUID()));
    }
    public static boolean canRegisterJudgment(ServerPlayer player) {
        return player!=null && healthy(player.server)
                && data(player.server).canRegisterJudgment(PowerHolder.player(player.getUUID()));
    }
    public static UUID judgmentReceipt(ServerPlayer player) {
        return player==null || !healthy(player.server) ? null
                : data(player.server).judgmentReceipt(PowerHolder.player(player.getUUID()));
    }
    /** Read-only structural validation. A consistent history alone cannot award anything. */
    public static boolean validJudgmentHistory(UUID owner,UUID receipt,net.minecraft.nbt.CompoundTag history) {
        return PowerPolicySavedData.validJudgmentHistory(owner,receipt,history);
    }
    public static int judgmentHistoryLimit(String kind) {
        return PowerPolicySavedData.judgmentLimit(kind);
    }
    public static net.minecraft.nbt.CompoundTag judgmentHistory(ServerPlayer p) {
        requireThread(p.server);
        return data(p.server).judgmentHistory(PowerHolder.player(p.getUUID()));
    }
    public static void judgmentWitness(ServerPlayer p, com.huntersandgates.families.sans.ranged.JudgmentDevelopment.Witness witness) {
        requireThread(p.server);
        if (!witness.consume(p)) return;
        data(p.server).witnessJudgment(PowerHolder.player(p.getUUID()),judgmentReceipt(p),witness.kind(),witness.source());
    }
    public static void recordJudgment(ServerPlayer player, UUID receipt) {
        if (StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass()
                !=com.huntersandgates.families.sans.ranged.JudgmentAwakening.class
                || !canRegisterJudgment(player)
                || !data(player.server).recordJudgment(PowerHolder.player(player.getUUID()),receipt))
            throw new IllegalStateException("Judgment initial registration refused");
    }

    public static java.util.Set<String> ownedFamilies(MinecraftServer server,PowerHolder holder){
        requireThread(server);return java.util.Set.copyOf(data(server).ownership().families(holder));
    }

    /** Additional acquisition keeps every existing claim; all ordinary restrictions still apply. */
    public static Optional<String> tryAcquireAdditional(MinecraftServer server,PowerHolder holder,String family){
        requireThread(server);
        return Optional.of("Independent power families are retired; abilities follow the native hunter class.");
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
        requireThread(server);
        return false;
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
                data = PowerPolicySavedData.newWorldPolicy(fresh,
                        com.huntersandgates.release.Alpha1Profile.newMonarchsWorld(), creation,
                        !server.isDedicatedServer() && owner != null ? owner.getId() : null,
                        server.isDedicatedServer() ? System.getProperty("huntersgates.judgment.player","") : "");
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

    @SubscribeEvent public static void serverStopped(ServerStoppedEvent event) {
        ACTIVE.remove(event.getServer());
        AUTHORITY_CHECKPOINT_FAILURE.remove(event.getServer());
    }
}
