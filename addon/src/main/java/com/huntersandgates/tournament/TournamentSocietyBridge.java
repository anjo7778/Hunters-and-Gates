package com.huntersandgates.tournament;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Optional native Society operations. Native identities, progression and wallets keep their owners. */
final class TournamentSocietyBridge {
    private TournamentSocietyBridge() {}
    static long cycle(MinecraftServer server) { return Math.max(0, HunterSocietySavedData.get(server.overworld()).getSimulationCycle()); }
    static Rank rank(String value) {
        if (value == null) throw new IllegalArgumentException("The Hunter's rank has not been evaluated.");
        String rank = value.strip().toUpperCase(Locale.ROOT).replace("-RANK", "").replace(" RANK", "");
        try { return Rank.valueOf(rank); }
        catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("An official rank assessment is required before entry."); }
    }
    static UUID identity(Entity entity) {
        if (entity instanceof ServerPlayer) return entity.getUUID();
        if (entity instanceof HunterEntity hunter && HunterPresenceManager.isSocietyCombatant(hunter)) {
            var profile = HunterPresenceManager.profileFor(HunterSocietySavedData.get(hunter.getServer().overworld()), hunter);
            return profile == null ? null : profile.hunterId;
        }
        return null;
    }
    static TournamentState.Entrant player(ServerPlayer player) {
        if (!player.isAlive() || player.isCreative() || player.isSpectator() || !NativeHunterAccess.isAwakened(player))
            throw new IllegalArgumentException("Enter as an awakened Hunter in survival mode.");
        if (TournamentSuppression.limited(player)) throw new IllegalArgumentException("Finish your current limited bout before registering again.");
        var services = SocietyServices.state(player.server);
        if (services == null) throw new IllegalArgumentException("Association records are unavailable.");
        var registration = services.civic().registration(player.getUUID());
        if (registration == null || registration.status() != CivicState.LicenseStatus.ACTIVE)
            throw new IllegalArgumentException("Complete an Association assessment and hold an active license before entry.");
        var profile = HunterSocietySavedData.get(player.server.overworld()).getPlayerProfile(player.getUUID());
        Rank actual = rank(NativeHunterAccess.rank(player));
        boolean newcomer = NativeHunterAccess.level(player) <= 10 && (profile == null
                || profile.soloGateClears + profile.partyGateClears + profile.rankerRaids <= 3);
        return new TournamentState.Entrant(player.getUUID(), true, player.getGameProfile().getName(),
                registration.country(), profile == null ? null : profile.guildId, actual,
                rank(registration.rank()), newcomer, true);
    }
    static TournamentState.Entrant npc(MinecraftServer server, SocietyHunterProfile profile) {
        if (profile == null || profile.canonical || profile.status != HunterLifeStatus.ACTIVE
                || profile.retirementRequested || profile.injuryDaysRemaining > 0 || !profile.isAvailable()
                || !profile.isOperationallyIdle() || profile.ambition < 50 || profile.discipline < 40)
            throw new IllegalArgumentException("Choose a willing, uninjured Hunter who is free of other assignments.");
        var services = SocietyServices.state(server);
        if (services == null) throw new IllegalArgumentException("Association records are unavailable.");
        var registration = services.civic().registration(profile.hunterId);
        if (registration == null || registration.status() != CivicState.LicenseStatus.ACTIVE)
            throw new IllegalArgumentException("This Hunter needs an active Association license.");
        var carrier = (NativeGrowthCarrier) (Object) profile;
        if (carrier.hg$getGrowth() == null || carrier.hg$getQuarantinedGrowth() != null)
            throw new IllegalArgumentException("This Hunter's growth record is unavailable.");
        return new TournamentState.Entrant(profile.hunterId, false, profile.name, registration.country(), profile.slrGuildId,
                rank(carrier.hg$getGrowth().growth().currentRank().name()), rank(registration.rank()),
                profile.raids <= 3 && profile.level <= 10, true);
    }
    static LivingEntity loaded(MinecraftServer server, TournamentState.Entrant entrant) {
        if (entrant.player()) return server.getPlayerList().getPlayer(entrant.id());
        var profile = HunterSocietySavedData.get(server.overworld()).getHunterProfile(entrant.id());
        if (profile == null || profile.status != HunterLifeStatus.ACTIVE || profile.injuryDaysRemaining > 0
                || profile.presenceEntityId == null) return null;
        for (ServerLevel level : server.getAllLevels()) {
            Entity found = level.getEntity(profile.presenceEntityId);
            if (found instanceof HunterEntity hunter && entrant.id().equals(identity(hunter))) return hunter;
        }
        return null;
    }
    static List<SocietyHunterProfile> candidates(ServerLevel level, TournamentState.Arena arena) {
        var data = HunterSocietySavedData.get(level.getServer().overworld());
        return level.getEntitiesOfClass(HunterEntity.class, TournamentArena.bounds(arena).inflate(48),
                        HunterPresenceManager::isSocietyCombatant).stream()
                .map(entity -> HunterPresenceManager.profileFor(data, entity)).filter(java.util.Objects::nonNull)
                .sorted(java.util.Comparator.comparing(p -> p.hunterId)).limit(64).toList();
    }
    static boolean academy(MinecraftServer server, UUID id, boolean player) {
        var services = SocietyServices.state(server); if (services == null) return false;
        if (player) return true; // public Association academies also admit independent licensed players
        var person = services.life().person(id);
        return person != null && person.active() && person.career() == LifeState.Career.HUNTER
                && (person.mentor() != null || person.lessons() > 0);
    }
    static boolean activeLicense(LivingEntity actor) {
        UUID id = identity(actor); if (id == null) return false;
        var services = SocietyServices.state(actor.getServer());
        var registration = services == null ? null : services.civic().registration(id);
        return registration != null && registration.status() == CivicState.LicenseStatus.ACTIVE;
    }
    static boolean recognized(MinecraftServer server, TournamentState.Event event, TournamentState.Entrant entrant) {
        var services = SocietyServices.state(server); var countries = CountryServer.data(server);
        return services != null && countries.healthy() && (entrant.country() == event.rules().country()
                || services.civic().licenseRecognized(entrant.country(), event.rules().country(), countries.state()));
    }
    static String assess(ServerPlayer player) {
        if (TournamentSuppression.limited(player)) return "Leave the active bout before an unsuppressed rank assessment.";
        String result = CivicService.registerPlayer(player);
        var services = SocietyServices.state(player.server);
        var registration = services == null ? null : services.civic().registration(player.getUUID());
        return registration == null ? result : result + " Official rank: " + registration.rank() + ". Concealment does not alter eligibility.";
    }
    static boolean concealed(ServerPlayer player) {
        var services = SocietyServices.state(player.server);
        var registration = services == null ? null : services.civic().registration(player.getUUID());
        return registration != null && registration.concealed();
    }
    /** Public tournament projections follow the current civic disclosure policy, including historical results. */
    static boolean publicVisible(MinecraftServer server, UUID identity) {
        if (identity == null) return false;
        var services = SocietyServices.state(server);
        var registration = services == null ? null : services.civic().registration(identity);
        return registration != null && !registration.concealed();
    }
    static String publicName(MinecraftServer server, UUID identity, String fallback) {
        return publicVisible(server, identity) ? fallback : "Anonymous Hunter";
    }
    static String conceal(ServerPlayer player, boolean conceal) {
        var services = SocietyServices.state(player.server);
        if (services == null || services.civic().registration(player.getUUID()) == null)
            return "Register with the Association before changing public disclosure.";
        services.civic().conceal(player.getUUID(), conceal); SocietyServices.changed(player.server);
        return conceal ? "Public identity and achievements concealed. Official eligibility still uses your real rank."
                : "Public identity and achievements disclosed. Combat power is unchanged.";
    }
    static boolean spend(ServerPlayer player, long amount) { return PlayerGuildFunds.spend(player, amount); }
    static boolean credit(ServerPlayer player, long amount) { return PlayerGuildFunds.add(player, amount); }
    static long balance(ServerPlayer player) { return PlayerGuildFunds.balance(player); }
    static boolean creditNpc(MinecraftServer server, UUID id, long amount) {
        var data = HunterSocietySavedData.get(server.overworld()); var profile = data.getHunterProfile(id);
        if (profile == null || amount <= 0 || profile.marketGold < 0 || profile.marketGold > 1_000_000_000_000_000L - amount) return false;
        profile.marketGold += amount; data.setDirty(); return true;
    }
    static void outcome(MinecraftServer server, TournamentState.Event event, TournamentState.Match match) {
        var services = SocietyServices.state(server); if (services == null || !match.contested()) return;
        long cycle = cycle(server);
        services.life().relationshipEvent(match.first(), match.second(), LifeState.Activity.COMPETITION,
                cycle, "tournament:" + match.id(), cycle);
        UUID subject = match.winner() == null ? match.first() : match.winner();
        services.civic().publish(match.id(), CivicState.Topic.COMPETITION, subject, event.rules().country(), cycle,
                "Recorded arena result in " + event.name() + ": " + match.outcome().name().toLowerCase(Locale.ROOT).replace('_', ' ') + ".", true);
        SocietyServices.changed(server);
    }
}
