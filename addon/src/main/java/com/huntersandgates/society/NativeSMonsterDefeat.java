package com.huntersandgates.society;

import com.huntersandgates.history.MonsterChronicleSource;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.SMonsterDefeat;
import com.huntersandgates.society.gate.NativeGateClearance;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.solocraft.entity.HunterEntity;
import net.solocraft.util.CombatRankHelper;

/** Only the existing tracked-escape death observer may supply a confirmed incident transition. */
public final class NativeSMonsterDefeat {
    private NativeSMonsterDefeat() {}

    private static UUID actor(ServerLevel level, LivingDeathEvent event) {
        var server=level.getServer();
        var source=event.getSource().getEntity();
        if (source==null || source.level()!=level || !source.isAlive() || source.isRemoved()) return null;
        if (source instanceof ServerPlayer p) {
            if (p.isCreative() || p.isSpectator() || server.getPlayerList().getPlayer(p.getUUID())!=p
                    || !NativeHunterAccess.isAwakened(p)) return null;
            return p.getUUID();
        }
        if (!(source instanceof HunterEntity hunter)) return null;
        var profile=NativeSocietyMonarchAccess.profile(hunter);
        return profile==null || !hunter.getUUID().equals(profile.presenceEntityId)
                || server.overworld().getEntity(hunter.getUUID())!=hunter || profile.status!=HunterLifeStatus.ACTIVE || profile.retirementRequested
                ? null : profile.hunterId;
    }

    public static SMonsterDefeat pending(ServerLevel level, Mob target, LivingDeathEvent event, UUID incident) {
        if (!NativeGateClearance.enabled() || level.dimension()!=Level.OVERWORLD || !level.getServer().isSameThread()
                || event.getEntity()!=target || event.isCanceled() || !(target instanceof Enemy)
                || target instanceof HunterEntity || !SMonsterDefeat.explicitS(target.getPersistentData())
                || CombatRankHelper.rankOf(target)!=6) return null;
        var id=actor(level,event);
        if (id==null || id.equals(target.getUUID()) || id.equals(incident)) return null;
        var saved=MonsterSocietyServer.existingData(level.getServer());
        var current=saved==null?null:saved.state().disasters().incident(incident).orElse(null);
        if (current==null || current.nativeResolved() || current.hasConfirmedLoss(target.getUUID())
                || !MonsterChronicleSource.trackedEscape(current,target.getUUID())) return null;
        var carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(level.getServer());
        if (carrier.hg$getQuarantinedServices()!=null || carrier.hg$getServices()==null) return null;
        var person=carrier.hg$getServices().civic().registration(id);
        if (person==null || person.player()!=(event.getSource().getEntity() instanceof ServerPlayer)
                || person.status()!=CivicState.LicenseStatus.ACTIVE) return null;
        return new SMonsterDefeat(id,incident,target.getUUID(),current.civilEpisode());
    }

    public static void confirmed(ServerLevel level, LivingDeathEvent event, SMonsterDefeat proof,
                                 UUID incident) {
        if (proof==null || !NativeGateClearance.enabled() || !level.getServer().isSameThread()
                || event.isCanceled() || !event.getEntity().isDeadOrDying() || event.getEntity().level()!=level
                || !proof.creature().equals(event.getEntity().getUUID()) || !proof.incident().equals(incident)
                || !proof.hunter().equals(actor(level,event))) return;
        var saved=MonsterSocietyServer.existingData(level.getServer());
        var current=saved==null?null:saved.state().disasters().incident(incident).orElse(null);
        if (current==null) return;
        var carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(level.getServer());
        if (carrier.hg$getQuarantinedServices()!=null || carrier.hg$getServices()==null) return;
        if (carrier.hg$getServices().civic().recordLiveSDefeat(proof,event.getSource().getEntity() instanceof ServerPlayer,saved.state().disasters()))
            SocietyServices.changed(level.getServer());
    }
}
