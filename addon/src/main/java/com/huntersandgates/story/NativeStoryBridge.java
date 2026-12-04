package com.huntersandgates.story;

import com.huntersandgates.integration.NativeHunterAccess;
import java.lang.reflect.Method;
import java.util.Comparator;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.solocraft.entity.CartenonGateEntity;
import net.solocraft.util.CartenonProgressSavedData;
import net.solocraft.util.CartenonTempleManager;
import net.solocraft.util.StoryModeIntroManager;

/**
 * Observes the pinned native story owners without granting or resetting progress.
 * An absent observation is not evidence that an existing gate was destroyed.
 */
public final class NativeStoryBridge {
    public static final double DISCOVERY_RANGE = 32.0;
    private static final Set<String> ERAS = Set.of(
            "FIRST_AWAKENING", "DEVELOPING", "ESTABLISHED", "VETERAN");

    private NativeStoryBridge() {}

    public record GateSight(UUID id, String dimension, int x, int y, int z,
                            int instance, double distance) {}

    public record ReturnTrial(boolean available, boolean unlocked, boolean inTrial,
                              boolean cleared, int requiredLevel) {
        public static ReturnTrial unavailable() {
            return new ReturnTrial(false, false, false, false, -1);
        }
    }

    /** eraId is the configured starting era, not the current region's recognized era. */
    public record Snapshot(boolean available, boolean awakened, boolean systemPlayer,
                           boolean templeDimensionPresent, boolean nativeTempleResolved,
                           boolean nativeTempleAccepted, int nativeTempleInstance, boolean inTemple,
                           Optional<GateSight> nearbyGate, ReturnTrial returnTrial,
                           boolean nativeStoryIntroActive, boolean nativeAwakeningChoicePending,
                           Optional<String> eraId) {
        public static Snapshot unavailable() {
            return new Snapshot(false, false, false, false, false, false, 0, false,
                    Optional.empty(), ReturnTrial.unavailable(), false, false, Optional.empty());
        }
    }

    /** Call on the owning server thread. No chunks, encounters, rewards or actors are created. */
    public static Snapshot observe(ServerPlayer player) {
        if (player == null || player.getServer() == null || !player.server.isSameThread()
                || !NativeHunterAccess.isAvailable(player)) return Snapshot.unavailable();
        var nativeProgress = CartenonProgressSavedData.get(player.server.overworld());
        UUID owner = player.getUUID();
        int instance = nativeProgress.instanceFor(owner);
        boolean system = NativeHunterAccess.isSystemPlayer(player);
        boolean resolved = nativeProgress.isResolved(owner);
        boolean accepted = nativeProgress.accepted(owner);
        boolean inTemple = instance > 0
                && player.level().dimension().equals(CartenonTempleManager.CARTENON_DIMENSION)
                && CartenonTempleManager.instanceBounds(instance).contains(player.position());
        Optional<GateSight> gate = Optional.empty();
        if (instance > 0 && !system && !resolved && player.isAlive()
                && !player.isRemoved() && !player.isSpectator() && !player.isCreative()) {
            gate = player.serverLevel().getEntitiesOfClass(CartenonGateEntity.class,
                            player.getBoundingBox().inflate(DISCOVERY_RANGE), candidate ->
                                    !candidate.isRemoved() && candidate.isAlive()
                                    && !candidate.getPersistentData().getBoolean("slr_cartenon_finale_gate")
                                    && candidate.isAllowed(owner) && candidate.getInstanceId() == instance
                                    && player.distanceToSqr(candidate) <= DISCOVERY_RANGE * DISCOVERY_RANGE
                                    && player.hasLineOfSight(candidate))
                    .stream().min(Comparator.<CartenonGateEntity>comparingDouble(player::distanceToSqr)
                            .thenComparing(candidate -> candidate.getUUID().toString()))
                    .map(candidate -> new GateSight(candidate.getUUID(),
                            candidate.level().dimension().location().toString(),
                            candidate.blockPosition().getX(), candidate.blockPosition().getY(),
                            candidate.blockPosition().getZ(), candidate.getInstanceId(),
                            Math.sqrt(player.distanceToSqr(candidate))));
        }
        ReturnTrial trial = ReturnTrial.unavailable();
        if (ModList.get().isLoaded("slrdungeons")) {
            try { trial = OptionalTrial.observe(player); }
            catch (LinkageError incompatibleProvider) { /* Optional pinned API unavailable. */ }
        }
        return new Snapshot(true, NativeHunterAccess.isAwakened(player), system,
                player.server.getLevel(CartenonTempleManager.CARTENON_DIMENSION) != null,
                resolved, accepted, instance, inTemple, gate, trial,
                StoryModeIntroManager.isIntroActive(player),
                inTemple && player.getPersistentData().getBoolean("slr_cartenon_awakening_pending"),
                configuredEra(player.server));
    }

    /** No eager class resolution of the optional dungeon-expansion provider. */
    private static final class OptionalTrial {
        private static ReturnTrial observe(ServerPlayer player) {
            // Native unlocked()/cleared() lazily insert PlayerPersisted; reading the
            // exact native flags avoids even that metadata mutation in this observer.
            var persisted = player.getPersistentData().getCompound("PlayerPersisted");
            var trial = fr.saruki.slrdungeons.trial.StatueTrialData.get(player.server.overworld());
            var centre = trial.centre();
            // Native inTrial() also includes queued arena construction. A journal
            // entry needs the admitted native occupant actually inside the hall.
            // These are the pinned provider's inHall() bounds, not an encounter owner.
            boolean insideHall = player.getUUID().equals(trial.occupant()) && centre != null
                    && player.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
                    && new net.minecraft.world.phys.AABB(centre).inflate(38, 30, 38).contains(player.position());
            return new ReturnTrial(true, persisted.getBoolean("slrdungeons_trial_unlocked"),
                    insideHall,
                    persisted.getBoolean("slrdungeons_trial_cleared"),
                    fr.saruki.slrdungeons.trial.StatueTrialHandler.requiredLevel(player.level()));
        }
    }

    private static Optional<String> configuredEra(MinecraftServer server) {
        if (!ModList.get().isLoaded("hunter_society") || HistoryAccess.CONFIGURED == null)
            return Optional.empty();
        try {
            Object value = HistoryAccess.CONFIGURED.invoke(null, server);
            if (!(value instanceof Optional<?> configured) || configured.isEmpty()) return Optional.empty();
            Object era = HistoryAccess.INITIAL_ERA.invoke(configured.get());
            return era instanceof Enum<?> named && ERAS.contains(named.name())
                    ? Optional.of(named.name()) : Optional.empty();
        } catch (ReflectiveOperationException | LinkageError unavailableHistory) {
            return Optional.empty();
        }
    }

    /** This feature branch must also run before the separate history integration is accepted. */
    private static final class HistoryAccess {
        private static final Method CONFIGURED;
        private static final Method INITIAL_ERA;
        static {
            Method configured = null;
            Method initialEra = null;
            try {
                ClassLoader loader = NativeStoryBridge.class.getClassLoader();
                configured = Class.forName("com.huntersandgates.history.NativeChronicleRuntime", false, loader)
                        .getMethod("configured", MinecraftServer.class);
                initialEra = Class.forName("com.huntersandgates.history.WorldChronicle", false, loader)
                        .getMethod("initialEra");
            } catch (ReflectiveOperationException | LinkageError absentHistory) {
                configured = null;
                initialEra = null;
            }
            CONFIGURED = configured;
            INITIAL_ERA = initialEra;
        }
    }
}
