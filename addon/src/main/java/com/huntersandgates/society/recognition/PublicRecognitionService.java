package com.huntersandgates.society.recognition;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.solocraft.entity.HunterEntity;

/** Nearby recognition consumes public civic information; it never awards fame or discovers private powers. */
public final class PublicRecognitionService {
    public static final int SCAN_INTERVAL_TICKS = 20;
    public static final int MAX_CANDIDATES = 16;
    public static final double RECOGNITION_DISTANCE = 8.0;
    private static final Map<MinecraftServer, ScanCursor> CURSORS = new WeakHashMap<>();

    private PublicRecognitionService() {}

    private static final class ScanCursor {
        long lastTick = -1;
        int nextPlayer;
    }

    public record Recognition(UUID observerId, String observerName, UUID subjectId,
                              String subjectName, PublicRecognitionRules.Reason reason) {}

    /** Called by the existing society service pass; at most one player and sixteen local candidates per pass. */
    public static void advance(MinecraftServer server, HunterSocietySavedData data, SocietyServicesState state) {
        CountryServer.requireThread(server);
        if (!state.life().publicRecognitionEnabled()) return;
        long now = server.overworld().getGameTime();
        if (now < 0 || now % SCAN_INTERVAL_TICKS != 0 || !globalCooldownReady(state.life(), now)) return;
        ScanCursor cursor = CURSORS.computeIfAbsent(server, ignored -> new ScanCursor());
        if (now <= cursor.lastTick) return;
        cursor.lastTick = now;
        var players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        if (cursor.nextPlayer >= players.size()) cursor.nextPlayer = 0;
        ServerPlayer subject = players.get(cursor.nextPlayer++);
        if (!available(subject) || state.civic().publicProfile(subject.getUUID())
                .flatMap(PublicRecognitionRules::reason).isEmpty()) return;
        var candidates = new ArrayList<HunterEntity>(MAX_CANDIDATES);
        // The native query caps collected candidates; its underlying spatial-index visits are not a hard work budget.
        subject.serverLevel().getEntities(EntityTypeTest.forClass(HunterEntity.class),
                subject.getBoundingBox().inflate(RECOGNITION_DISTANCE), ignored -> true, candidates, MAX_CANDIDATES);
        for (HunterEntity observer : candidates) {
            if (recognize(subject, observer).isPresent()) return;
        }
    }

    /** Validate current physical presence and disclosure, then commit exactly one private memory and greeting. */
    public static Optional<Recognition> recognize(ServerPlayer subject, HunterEntity observer) {
        if (subject == null || observer == null || subject.getServer() == null) return Optional.empty();
        MinecraftServer server = subject.getServer();
        CountryServer.requireThread(server);
        if (!available(subject) || observer.level() != subject.level() || !observer.isAlive() || observer.isRemoved()
                || observer.isInvisible() || observer.isSleeping() || observer.getTarget() != null || observer.hurtTime > 0
                || subject.distanceToSqr(observer) > RECOGNITION_DISTANCE * RECOGNITION_DISTANCE
                || !HunterPresenceManager.isSocietyCombatant(observer)
                || !observer.hasLineOfSight(subject) || !subject.hasLineOfSight(observer)) return Optional.empty();
        var data = SocietyServices.nativeData(server);
        if (!NpcGuildBootstrap.isComplete(server) || !data.isWorldAgeInitialized()) return Optional.empty();
        var state = SocietyServices.state(server);
        if (state == null || !state.life().publicRecognitionEnabled()) return Optional.empty();
        var nativeObserver = HunterPresenceManager.profileFor(data, observer);
        if (nativeObserver == null || nativeObserver.presenceEntityId == null
                || !nativeObserver.presenceEntityId.equals(observer.getUUID())
                || subject.serverLevel().getEntity(observer.getUUID()) != observer
                || nativeObserver.status != HunterLifeStatus.ACTIVE || nativeObserver.retirementRequested
                || nativeObserver.injuryDaysRemaining > 0
                || nativeObserver.operationalState != null && nativeObserver.operationalState != HunterOperationalState.IDLE)
            return Optional.empty();
        var observerProfile = state.civic().publicProfile(nativeObserver.hunterId);
        var subjectProfile = state.civic().publicProfile(subject.getUUID());
        if (observerProfile.isEmpty() || observerProfile.get().license() != CivicState.LicenseStatus.ACTIVE
                || subjectProfile.isEmpty()) return Optional.empty();
        var reason = PublicRecognitionRules.reason(subjectProfile.get());
        if (reason.isEmpty()) return Optional.empty();
        long now = server.overworld().getGameTime();
        String memory = switch (reason.get()) {
            case RESCUE -> "Recognized a Hunter for publicly recorded rescue work.";
            case COMPETITION -> "Recognized a Hunter for a publicly recorded raid competition result.";
            case EXPLORATION -> "Recognized a Hunter for publicly recorded discoveries.";
            case RAIDS -> "Recognized a Hunter for publicly recorded Gate clears.";
        };
        if (!state.life().recordPublicRecognition(nativeObserver.hunterId, subject.getUUID(), now,
                Math.max(0, data.getSimulationCycle()), memory)) return Optional.empty();
        data.setDirty();
        Recognition result = new Recognition(nativeObserver.hunterId, observerProfile.get().name(), subject.getUUID(),
                subjectProfile.get().name(), reason.get());
        observer.getLookControl().setLookAt(subject, 30.0F, 30.0F);
        subject.sendSystemMessage(Component.translatable("message.huntersgates.recognition."
                + reason.get().name().toLowerCase(Locale.ROOT), result.observerName(), result.subjectName()));
        return Optional.of(result);
    }

    /** Owner checks are repeated here, independently of command and GUI visibility. */
    public static boolean configure(ServerPlayer actor, boolean enabled) {
        if (actor == null || actor.getServer() == null) return false;
        CountryServer.requireThread(actor.getServer());
        if (!actor.isAlive() || actor.isRemoved() || !CountryServer.canEdit(actor)) return false;
        var state = SocietyServices.state(actor.getServer());
        if (state == null) return false;
        if (state.life().publicRecognitionEnabled() == enabled) return true;
        state.advancePolicyRevision();
        state.life().setPublicRecognitionEnabled(enabled);
        SocietyServices.changed(actor.getServer());
        return true;
    }

    private static boolean globalCooldownReady(LifeState life, long now) {
        long previous = life.lastPublicRecognitionTick();
        return previous < 0 || now >= previous && now - previous >= LifeState.GLOBAL_RECOGNITION_COOLDOWN_TICKS;
    }

    private static boolean available(ServerPlayer subject) {
        if (!subject.isAlive() || subject.isRemoved() || subject.isSpectator() || subject.isInvisible()
                || subject.isSleeping() || subject.hurtTime > 0) return false;
        return !(subject.getLastHurtByMob() != null && subject.tickCount - subject.getLastHurtByMobTimestamp() < 100)
                && !(subject.getLastHurtMob() != null && subject.tickCount - subject.getLastHurtMobTimestamp() < 100);
    }
}
