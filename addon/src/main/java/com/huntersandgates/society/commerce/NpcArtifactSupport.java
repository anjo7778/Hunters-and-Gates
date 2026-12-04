package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.CatalogArtifactEffects;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Select one actual nearby allied native Hunter. Never target civilians, players or unregistered summons. */
final class NpcArtifactSupport {
    static boolean supports(CatalogArtifactEffects.Effect e){
        return e.mode()==CatalogArtifactEffects.Mode.ALLY_HEAL
            ||e.mode()==CatalogArtifactEffects.Mode.ALLY_CLEANSE||e.mode()==CatalogArtifactEffects.Mode.ALLY_STATUS;
    }
    private static boolean valid(HunterEntity actor,HunterEntity ally){
        if(actor==null||actor.isNoAi()||ally==null||ally==actor||!ally.isAlive()||ally.isRemoved()
                ||ally.isSpectator()||ally.level()!=actor.level()||ally.distanceToSqr(actor)>64
                ||!(actor.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread()
                ||TournamentService.protectedEntity(ally)||TournamentSuppression.limited(ally)
                ||!HunterPresenceManager.isSocietyCombatant(ally)
                ||!NativeSocietyPowerBridge.allied(actor,ally)
                ||!PowerCombat.hasLoadedLineOfSight(actor,ally))return false;
        var data=HunterSocietySavedData.get(level.getServer().overworld());
        var profile=HunterPresenceManager.profileFor(data,ally);
        return profile!=null&&profile.status==HunterLifeStatus.ACTIVE
            &&ally.getUUID().equals(profile.presenceEntityId);
    }
    /** A bounded set of candidates in already loaded terrain, shared by all support definitions in one decision. */
    static List<HunterEntity> nearby(HunterEntity actor){
        if(actor.isNoAi()||!(actor.level() instanceof ServerLevel level))return List.of();
        return level.getEntitiesOfClass(HunterEntity.class,actor.getBoundingBox().inflate(8),
                ally->ally!=actor&&ally.isAlive()&&ally.distanceToSqr(actor)<=64)
            .stream().sorted(Comparator.comparingDouble((HunterEntity ally)->ally.distanceToSqr(actor))
                .thenComparing(HunterEntity::getUUID)).limit(16).filter(ally->valid(actor,ally)).toList();
    }
    static double urgency(HunterEntity actor,CatalogArtifactEffects.Effect effect,LivingEntity recipient){
        if(!(recipient instanceof HunterEntity ally)||!valid(actor,ally))return 0;
        double missing=ally.getMaxHealth()-ally.getHealth();
        return switch(effect.mode()){
            case ALLY_HEAL -> Double.isFinite(missing)&&missing>=Math.min(effect.amount(),4)
                &&ally.getHealth()<=ally.getMaxHealth()*.8?62+Math.min(missing,effect.amount()):0;
            case ALLY_CLEANSE -> ally.getActiveEffects().stream().anyMatch(x->!x.getEffect().value().isBeneficial()
                &&(x.getDuration()>=40||x.isInfiniteDuration()))?43+effect.amount():0;
            case ALLY_STATUS -> {
                if(!CatalogArtifactEffects.statusAvailable(ally,effect))yield 0;
                var foe=NpcArtifactCombat.target(ally);
                if(foe==null)yield 0;
                double score=0;
                if(effect.status().equals(MobEffects.ABSORPTION)&&ally.getAbsorptionAmount()<=0
                        &&ally.getHealth()<=ally.getMaxHealth()*.75&&foe.distanceToSqr(ally)<=25)score=58;
                else if(effect.status().equals(MobEffects.MOVEMENT_SPEED)&&ally.onGround()
                        &&foe.distanceToSqr(ally)>=16)score=21;
                yield score>0?score+effect.amplifier()*.2+effect.ticks()/12000D:0;
            }
            default -> 0;
        };
    }
    static HunterEntity choose(HunterEntity actor,CatalogArtifactEffects.Effect effect,List<HunterEntity> nearby){
        HunterEntity best=null;double score=0;
        for(var ally:nearby){
            double offered=urgency(actor,effect,ally);
            // Input order is nearest first with stable UUID tie-breaking.
            if(offered>score){best=ally;score=offered;}
        }
        return best;
    }
    static boolean apply(HunterEntity actor,CatalogArtifactEffects.Effect effect,LivingEntity recipient){
        if(!(recipient instanceof HunterEntity ally)||urgency(actor,effect,ally)<=0)return false;
        return switch(effect.mode()){
            case ALLY_HEAL -> {
                float before=ally.getHealth();
                ally.heal((float)Math.min(effect.amount(),ally.getMaxHealth()-before));
                yield ally.getHealth()>before;
            }
            case ALLY_CLEANSE -> {
                int removed=0;
                for(var status:ally.getActiveEffects().stream().filter(x->!x.getEffect().value().isBeneficial())
                        .sorted(Comparator.comparingInt(MobEffectInstance::getDuration).reversed()).toList()){
                    if(removed>=(int)effect.amount()||!valid(actor,ally))break;
                    if(ally.removeEffect(status.getEffect()))removed++;
                }
                yield removed>0;
            }
            case ALLY_STATUS -> CatalogArtifactEffects.applyStatus(ally,effect);
            default -> false;
        };
    }
    private NpcArtifactSupport(){}
}
