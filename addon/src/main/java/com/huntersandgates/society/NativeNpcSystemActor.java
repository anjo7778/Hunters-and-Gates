package com.huntersandgates.society;

import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.entity.HunterEntity;

/** Short-lived authenticated access by the actual canonical NPC body. No player identity or packet surface. */
public final class NativeNpcSystemActor {
    private final HunterEntity body;
    private final HunterSocietySavedData owner;
    private final SocietyHunterProfile profile;
    private final SocietyServicesState services;
    private final NativeNpcSystemState system;
    private NativeNpcSystemActor(HunterEntity body, HunterSocietySavedData owner, SocietyHunterProfile profile,
                                 SocietyServicesState services, NativeNpcSystemState system) {
        this.body = body; this.owner = owner; this.profile = profile; this.services = services; this.system = system;
    }
    public static Optional<NativeNpcSystemActor> resolve(HunterEntity body) {
        if (body == null || !(body.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !HunterPresenceManager.isSocietyCombatant(body)) return Optional.empty();
        var owner = HunterSocietySavedData.get(level.getServer().overworld());
        var profile = HunterPresenceManager.profileFor(owner, body);
        var carrier = (SocietyServicesCarrier) (Object) owner;
        if (profile == null || carrier.hg$getServices() == null || carrier.hg$getQuarantinedServices() != null) return Optional.empty();
        var system = NativeNpcSystemStorage.state(profile); if (system == null) return Optional.empty();
        var actor = new NativeNpcSystemActor(body, owner, profile, carrier.hg$getServices(), system);
        return actor.current() ? Optional.of(actor) : Optional.empty();
    }
    public boolean current() {
        if (!(body.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
                || !body.isAlive() || body.isRemoved() || body.isSpectator()
                || level.getEntity(body.getUUID()) != body || !HunterPresenceManager.isSocietyCombatant(body)
                || !body.getUUID().equals(profile.presenceEntityId)
                || body.getPersistentData().getBoolean("hs_gate_staging_helper")
                || body.getPersistentData().getBoolean("hs_gate_break_responder")
                || profile.status != HunterLifeStatus.ACTIVE || profile.retirementRequested
                || TournamentService.protectedEntity(body) || TournamentSuppression.limited(body)
                || PowerOperations.suppressed(body) || PowerOperations.phasing(body)) return false;
        return HunterSocietySavedData.get(level.getServer().overworld()) == owner
                && owner.getHunterProfile(profile.hunterId) == profile
                && HunterPresenceManager.profileFor(owner, body) == profile
                && ((SocietyServicesCarrier) (Object) owner).hg$getServices() == services
                && ((SocietyServicesCarrier) (Object) owner).hg$getQuarantinedServices() == null
                && NativeNpcSystemStorage.state(profile) == system
                && profile.hunterId.equals(system.hunter()) && level.getServer().overworld().getSeed() == system.worldSeed();
    }
    public boolean mayDeposit() {
        return current() && EvolutionPolicyServer.npcSystemsEnabled(server())
                && ((NativeGrowthCarrier) (Object) profile).hg$getQuarantinedGrowth() == null
                && body.getTarget() == null && body.getLastDamageSource() == null && !body.isOnFire()
                && body.getHealth() > body.getMaxHealth() * .8F && profile.injuryDaysRemaining <= 0
                && profile.isOperationallyIdle() && !profile.hasIndependentWorldActivity()
                && !profile.hasActivePublicContractReservation(server().overworld().getGameTime());
    }
    public HunterEntity body() { return body; }
    public MinecraftServer server() { return body.getServer(); }
    public HunterSocietySavedData owner() { return owner; }
    public SocietyHunterProfile profile() { return profile; }
    public SocietyServicesState services() { return services; }
    public NativeNpcSystemState system() { return system; }
}
