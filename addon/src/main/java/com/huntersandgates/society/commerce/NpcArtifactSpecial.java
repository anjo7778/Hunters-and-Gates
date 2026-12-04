package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.CatalogArtifactEffects;
import com.huntersandgates.equipment.SoulAnchorWard;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Finite exceptional accessories, not a second life or summon progression system. */
final class NpcArtifactSpecial {
    static boolean supports(CatalogArtifactEffects.Effect e){
        return e.mode()==CatalogArtifactEffects.Mode.SOUL_WARD||e.mode()==CatalogArtifactEffects.Mode.SUMMON_RALLY;
    }
    private static boolean authorized(LivingEntity entity){
        if(!(entity instanceof HunterEntity hunter)||!NpcArtifactUse.eligible(hunter)||hunter.isNoAi()
                ||!(hunter.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        var data=HunterSocietySavedData.get(level.getServer().overworld());
        var profile=HunterPresenceManager.profileFor(data,hunter);
        return profile!=null&&profile.status==HunterLifeStatus.ACTIVE&&!profile.retirementRequested
            &&hunter.getUUID().equals(profile.presenceEntityId);
    }
    private static boolean needsHeal(HunterEntity owner,LivingEntity summon){
        if(summon==null||summon==owner||!summon.isAlive()||summon.isRemoved()
                ||summon.level()!=owner.level()||summon.distanceToSqr(owner)>64
                ||TournamentService.protectedEntity(summon)||TournamentSuppression.limited(summon)
                ||!PowerCombat.hasLoadedLineOfSight(owner,summon))return false;
        float health=summon.getHealth(),maximum=summon.getMaxHealth();
        return Float.isFinite(health)&&Float.isFinite(maximum)&&maximum-health>=4&&health<=maximum*.8F;
    }
    static List<LivingEntity> woundedSummons(HunterEntity owner){
        if(!authorized(owner))return List.of();
        return PowerRuntime.liveOwnedSummons(owner).stream().filter(s->needsHeal(owner,s))
            .sorted(Comparator.comparingDouble((LivingEntity s)->s.distanceToSqr(owner)).thenComparing(LivingEntity::getUUID))
            .limit(4).toList();
    }
    static double urgency(HunterEntity actor,CatalogArtifactEffects.Effect e,LivingEntity foe,List<LivingEntity> selected){
        if(!authorized(actor))return 0;
        if(e.mode()==CatalogArtifactEffects.Mode.SOUL_WARD)
            return actor.getHealth()<=actor.getMaxHealth()*.3F&&!SoulAnchorWard.armedNative(actor)
                &&NpcArtifactCombat.validTarget(actor,foe)&&foe.distanceToSqr(actor)<=25?76:0;
        if(e.mode()!=CatalogArtifactEffects.Mode.SUMMON_RALLY||selected==null||selected.isEmpty()||selected.size()>4)return 0;
        var live=PowerRuntime.liveOwnedSummons(actor);double useful=0;
        for(var summon:selected)
            if(live.contains(summon)&&needsHeal(actor,summon))
                useful+=Math.min(e.amount(),summon.getMaxHealth()-summon.getHealth());
        return useful>0?48+useful/4:0;
    }
    static boolean apply(HunterEntity actor,CatalogArtifactEffects.Effect e,LivingEntity foe,List<LivingEntity> selected){
        if(urgency(actor,e,foe,selected)<=0)return false;
        if(e.mode()==CatalogArtifactEffects.Mode.SOUL_WARD)
            return SoulAnchorWard.armNpc(actor,e.ticks(),NpcArtifactSpecial::authorized);
        boolean changed=false;
        // Do not select replacements after payment. Recheck the exact prepared
        // live leases before each finite heal, without altering lifetime or ownership.
        for(var summon:selected){
            if(!authorized(actor)||!PowerRuntime.liveOwnedSummons(actor).contains(summon)||!needsHeal(actor,summon))continue;
            float before=summon.getHealth();
            summon.heal((float)Math.min(e.amount(),summon.getMaxHealth()-before));
            changed|=summon.getHealth()>before;
        }
        return changed;
    }
    private NpcArtifactSpecial(){}
}
