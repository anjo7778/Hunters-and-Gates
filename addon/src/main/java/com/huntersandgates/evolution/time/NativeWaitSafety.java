package com.huntersandgates.evolution.time;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.endgame.PrivateSystemObjectives;
import com.huntersandgates.families.sans.OsteoforgeEquipmentEscrow;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.NativeChronicleRuntime;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicContractsState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentState;
import com.huntersandgates.transport.service.TransportState;
import com.nexshey.huntersociety.gate.GateEntryManager;
import java.nio.file.Files;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Concrete native-owner admission checks. Refusal never resolves a task or reclaims someone else's custody. */
final class NativeWaitSafety {
    record Check(boolean safe, String message) {}
    record Baseline(Vec3 position, float health, int hurtBy, int hurtOther) {
        static Baseline capture(ServerPlayer owner) {
            return new Baseline(owner.position(), owner.getHealth(), owner.getLastHurtByMobTimestamp(), owner.getLastHurtMobTimestamp());
        }
    }
    private NativeWaitSafety() {}
    static Check inspect(ServerPlayer owner, Baseline baseline) {
        return inspect(owner, baseline, ManualWaitActivity.waiting(), false);
    }
    static Check inspect(ServerPlayer owner, Baseline baseline, ManualWaitActivity activity, boolean observedMorningWake) {
        var server = owner.getServer();
        if (server == null || server.isDedicatedServer() || server.isPublished() || !LivingTimeServer.canEdit(owner)
                || server.getPlayerList().getPlayerCount() != 1 || server.getPlayerList().getPlayer(owner.getUUID()) != owner)
            return deny("Waiting requires the integrated world owner alone, with LAN sharing closed.");
        var clock = LivingTimeServer.status(server);
        if (!clock.healthy() || !clock.enabled() || clock.paused()
                || !server.overworld().getGameRules().getBoolean(GameRules.RULE_DAYLIGHT))
            return deny("Enable a healthy Living Time clock with daylight progression before waiting.");
        var rate = server.tickRateManager();
        if (rate.tickrate() != 20 || rate.isFrozen() || rate.isSteppingForward())
            return deny("Waiting requires the ordinary unfrozen 20-tick native simulation.");
        boolean sleep = activity.kind() == ManualWaitActivity.Kind.SLEEP;
        if (observedMorningWake && !sleep) return deny("The native morning wake belongs to another activity.");
        if (!owner.isAlive() || owner.isRemoved() || owner.isSpectator() || owner.isCreative()
                || owner.level().dimension() != Level.OVERWORLD || owner.isSleeping() && !sleep || owner.isPassenger() || owner.isVehicle()
                || owner.isFallFlying() || !owner.onGround() && !sleep || owner.isInWaterOrBubble() || owner.isInLava()
                || owner.isOnFire() || owner.getAirSupply() < owner.getMaxAirSupply() || owner.isUsingItem()
                || owner.containerMenu != owner.inventoryMenu || owner.getFoodData().getFoodLevel() <= 6)
            return deny("Wait on safe ground in survival/adventure, outside travel, sleep, open containers and immediate needs.");
        if (sleep && (!validBed(owner, activity) || observedMorningWake == owner.isSleeping()
                || !observedMorningWake && owner.getSleepingPos().filter(pos -> pos.asLong() == activity.bedPosition()).isEmpty()))
            return deny("The original native bed or sleeping activity changed.");
        if (activity.kind() == ManualWaitActivity.Kind.REST && (owner.getMaxHealth() != activity.healthTarget()
                || owner.level().getDifficulty() == Difficulty.PEACEFUL
                || !owner.level().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION)
                || owner.getFoodData().getFoodLevel() < 18))
            return deny("Recovery rest requires the same health capacity, native food regeneration and at least 18 food outside Peaceful mode.");
        if (NativeHunterAccess.isInDungeon(owner) || NativeHunterAccess.isCombatMode(owner)
                || owner.getLastHurtByMobTimestamp() > 0 && owner.tickCount - owner.getLastHurtByMobTimestamp() < 200
                || owner.getLastHurtMobTimestamp() > 0 && owner.tickCount - owner.getLastHurtMobTimestamp() < 200)
            return deny("Finish native dungeon activity and leave combat before waiting.");
        if (baseline != null && (owner.position().distanceToSqr(baseline.position()) > 0.0625 && !observedMorningWake
                || owner.getHealth() < baseline.health() || owner.getLastHurtByMobTimestamp() != baseline.hurtBy()
                || owner.getLastHurtMobTimestamp() != baseline.hurtOther()))
            return deny("Movement, damage or combat interrupted the wait.");
        if (!owner.serverLevel().getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(32),
                mob -> mob.isAlive() && (mob instanceof Enemy || mob.getTarget() != null)).isEmpty())
            return deny("A nearby hostile or active combatant prevents waiting.");
        int observed = 0;
        for (var level : server.getAllLevels()) for (var entity : level.getAllEntities()) {
            if (++observed > 16_384) return deny("The loaded-actor safety audit exceeds its bounded capacity.");
            if (entity instanceof Mob mob && mob.isAlive() && mob.getTarget() != null)
                return deny("A native fight is in progress.");
            if (entity instanceof Projectile projectile && projectile.isAlive() && projectile.getDeltaMovement().lengthSqr() > 0.000001)
                return deny("A native projectile is still in flight.");
            if (ModList.get().isLoaded("hunter_society") && (GateEntryManager.isOccupied(entity)
                    || entity.getPersistentData().getBoolean("hs_live_npc_raid")
                    || entity.getPersistentData().getBoolean("hs_gate_entry_pending")))
                return deny("A native Gate raid or entry is still active.");
        }
        if (owner.hasData(OsteoforgeEquipmentEscrow.STATE)) return deny("Native equipment recovery still owns the owner's items.");
        if (owner.hasData(PrivateSystemObjectives.DATA)) {
            var check = SavedPlayerTimeProtection.inspectObjectives(owner.getUUID(), owner.getData(PrivateSystemObjectives.DATA));
            if (!check.safe()) return deny(check.reason());
        }
        if (owner.getPersistentData().contains("slr_dungeon_instance")
                && !owner.getPersistentData().getString("slr_dungeon_instance").isBlank())
            return deny("A native dungeon dependency remains attached to the owner.");
        if (!CountryServer.data(server).healthy()) return deny("Country records are unavailable for protected waiting.");
        var tournament = TournamentService.data(server);
        if (!tournament.healthy()) return deny("Tournament records are unavailable for protected waiting.");
        if (tournament.state().events().stream().anyMatch(event -> event.active()
                && (event.status() == TournamentState.Status.RUNNING || event.entrants().stream().anyMatch(TournamentState.Entrant::player))))
            return deny("An active tournament or saved player entry requires normal play.");
        var monsters = MonsterSocietyServer.existingData(server);
        if (monsters == null && !Files.notExists(server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(MonsterSocietySavedData.NAME + ".dat")))
            return deny("Monster records are unreadable or belong to another world.");
        if (monsters != null && monsters.state().disasters().incidents().stream().anyMatch(incident -> incident.phase() != MonsterDisasters.Phase.RESOLVED))
            return deny("A world emergency requires normal play.");
        if (ModList.get().isLoaded("hunter_society")) {
            var data = SocietyServices.nativeData(server); var carrier = (SocietyServicesCarrier) (Object) data;
            if (carrier.hg$getQuarantinedServices() != null || carrier.hg$getServices() == null || !data.isWorldAgeInitialized())
                return deny("Native Society records must be initialized and healthy before waiting.");
            var services = carrier.hg$getServices();
            if (services.commerce().hasUnsettledNativeCustody()) return deny("A native workshop or resource transfer still owns unsettled custody.");
            if (services.transport().trips().stream().anyMatch(trip -> !trip.terminal()
                    && (trip.materialized() || trip.actor().kind() == TransportState.ActorKind.PLAYER || trip.medicalDispatch()
                        || trip.purpose() == TransportState.Purpose.EMERGENCY || trip.purpose() == TransportState.Purpose.FREIGHT)))
                return deny("A physical, player, emergency or cargo journey is still in progress.");
            if (services.cityLife().hunterJourneys().stream().anyMatch(journey -> !journey.terminal()))
                return deny("A native Hunter journey is still in progress.");
            if (services.cityLife().incidents().stream().anyMatch(incident -> incident.status() != CityLifeState.IncidentStatus.CLOSED)
                    || services.cityLife().repairs().stream().anyMatch(repair -> !repair.complete()))
                return deny("A civilian incident or reconstruction dependency requires normal play.");
            if (services.civic().investigations().stream().anyMatch(investigation -> !Set.of(CivicState.CaseStatus.DISMISSED,
                    CivicState.CaseStatus.RESOLVED, CivicState.CaseStatus.EXPIRED).contains(investigation.status()))
                    || services.civic().contracts().bounties().stream().anyMatch(bounty -> bounty.status() == CivicContractsState.Status.OPEN
                    || bounty.status() == CivicContractsState.Status.REFUNDABLE))
                return deny("An investigation or reserved civic payment requires normal play.");
            for (var profile : data.allHunterProfiles()) {
                if (profile.operationalState == null) return deny("A native Hunter activity cannot be verified.");
                if (Set.of("RAIDING", "TRAVELING", "TRAVELING_TO_GATE", "RETURNING").contains(profile.operationalState.name()))
                    return deny("A native raid or Hunter journey is still in progress.");
            }
            var history = NativeChronicleRuntime.snapshot(server);
            if (history.status() == ChronicleStorage.Status.QUARANTINED) return deny("World history is preserved read-only.");
            if (history.status() == ChronicleStorage.Status.CONFIGURED) {
                var protection = StoryTimeProtection.inspect(history.chronicle());
                if (!protection.safe()) return deny(protection.reason());
            }
        }
        return new Check(true, "All supported native dependencies permit a bounded wait.");
    }
    static boolean validBed(ServerPlayer owner, ManualWaitActivity activity) {
        if (activity.kind() != ManualWaitActivity.Kind.SLEEP) return false;
        var position = BlockPos.of(activity.bedPosition());
        return owner.level().hasChunkAt(position) && owner.level().getBlockState(position).isBed(owner.level(), position, owner);
    }
    private static Check deny(String message) { return new Check(false, message); }
}
