package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.CatalogArtifactEffects;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.combat.HunterThreatRules;
import com.nexshey.huntersociety.combat.HunterVisibilityManager;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GuildSupportManager;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.SwordItem;
import net.solocraft.entity.HunterEntity;
import net.solocraft.util.MageCombatHelper;

/** Conservative native combat/environment triggers. Ordinary attack effects
 * require an existing target; night vision delegates to the narrow threat observer. */
final class NpcArtifactCombat {
    private static final double RANGE_SQUARED=64;
    static LivingEntity target(HunterEntity hunter){
        var foe=hunter.getTarget();
        return validTarget(hunter,foe)?foe:null;
    }
    static boolean validTarget(HunterEntity hunter,LivingEntity foe){
        return hunter.getTarget()==foe&&detectableTarget(hunter,foe);
    }
    /** Shared native threat, visibility and relationship boundary. */
    static boolean detectableTarget(HunterEntity hunter,LivingEntity foe){
        // Only actual hostile monsters, not players, other Hunters, NPC
        // bystanders or passive animals.
        return !hunter.isNoAi()&&foe!=null&&foe instanceof Enemy&&foe!=hunter
            &&foe.isAlive()&&!foe.isRemoved()&&foe.level()==hunter.level()
            &&foe.distanceToSqr(hunter)<=RANGE_SQUARED
            &&!TournamentService.protectedEntity(foe)&&!TournamentSuppression.limited(foe)
            &&!NativeSocietyPowerBridge.allied(hunter,foe)
            &&!GateEntryManager.areRaidAllies(hunter,foe)
            &&!GuildSupportManager.isSupportFriendlyFire(foe,hunter.damageSources().mobAttack(hunter))
            &&HunterThreatRules.isHostile(hunter,foe)&&HunterVisibilityManager.canDetect(hunter,foe)
            &&MageCombatHelper.isValidTarget(hunter,foe)&&PowerCombat.hasLoadedLineOfSight(hunter,foe);
    }
    private static boolean melee(HunterEntity hunter){
        var item=hunter.getMainHandItem().getItem();
        return item instanceof SwordItem||item instanceof AxeItem;
    }
    static double urgency(HunterEntity hunter,CatalogArtifactEffects.Effect effect,LivingEntity foe){
        var mode=effect.mode();
        var status=effect.status();
        if(mode==CatalogArtifactEffects.Mode.TARGET_FREEZE||mode==CatalogArtifactEffects.Mode.TARGET_IGNITE){
            if(foe==null||!validTarget(hunter,foe)||!CatalogArtifactEffects.elementalAvailable(foe,effect))return 0;
            // Prefer an actual meaningful improvement, not repeatedly extending one tick.
            double benefit=mode==CatalogArtifactEffects.Mode.TARGET_FREEZE
                ?Math.min(effect.amount(),foe.getTicksRequiredToFreeze()-foe.getTicksFrozen())
                :effect.amount()-foe.getRemainingFireTicks();
            return benefit>=20?24+benefit/1000D:0;
        }
        if(mode==CatalogArtifactEffects.Mode.KNOCKBACK){
            if(!validTarget(hunter,foe)||foe.distanceToSqr(hunter)>9||hunter.getHealth()>hunter.getMaxHealth()*.65)return 0;
            // Only emergency spacing; do not routinely push enemies out of melee reach.
            return 54+effect.amount()*.1;
        }
        if(mode==CatalogArtifactEffects.Mode.DISPEL){
            if(!validTarget(hunter,foe))return 0;
            int count=CatalogArtifactEffects.dispellableCount(foe);
            return count>0?38+Math.min(count,effect.amount()):0;
        }
        if(status==null)return 0;
        double score=0;
        if(mode==CatalogArtifactEffects.Mode.SELF_STATUS){
            if(!CatalogArtifactEffects.statusAvailable(hunter,effect))return 0;
            if(NpcArtifactVision.supports(effect))return NpcArtifactVision.valid(hunter,foe)?21+effect.ticks()/12000D:0;
            if(NpcArtifactMobility.jumpEffect(effect))return NpcArtifactMobility.jumpReady(hunter)?20+effect.amplifier()+effect.ticks()/12000D:0;
            if(status.equals(MobEffects.FIRE_RESISTANCE)&&!hunter.fireImmune()&&hunter.getRemainingFireTicks()>=40)score=72;
            else if(status.equals(MobEffects.WATER_BREATHING)&&hunter.isUnderWater()
                    &&hunter.getMaxAirSupply()>0&&hunter.getAirSupply()<=hunter.getMaxAirSupply()/2)score=92;
            else if(status.equals(MobEffects.SLOW_FALLING)&&hunter.fallDistance>=3F&&hunter.getDeltaMovement().y<-.25D)score=88;
            else if(status.equals(MobEffects.REGENERATION)&&hunter.getHealth()<=hunter.getMaxHealth()
                    *(com.huntersandgates.society.NativeSocietyMonarchAccess.recoveringForSolo(hunter)?.9:.6)
                    &&hunter.getMaxHealth()-hunter.getHealth()>=4)score=59;
            else if(foe!=null&&validTarget(hunter,foe)){
                double distance=foe.distanceToSqr(hunter);
                if(status.equals(MobEffects.ABSORPTION)&&hunter.getAbsorptionAmount()<=0F
                        &&hunter.getHealth()<=hunter.getMaxHealth()*.6&&distance<=25)score=61;
                else if(status.equals(MobEffects.INVISIBILITY)&&!hunter.isInvisible()
                        &&hunter.getHealth()<=hunter.getMaxHealth()*.3&&distance<=25)score=55;
                else if(status.equals(MobEffects.DAMAGE_RESISTANCE)&&hunter.getHealth()<=hunter.getMaxHealth()*.7)score=57;
                else if(status.equals(MobEffects.DAMAGE_BOOST)&&distance<=16&&melee(hunter))score=25;
                else if(status.equals(MobEffects.MOVEMENT_SPEED)&&distance>=16&&melee(hunter)&&hunter.onGround())score=22;
            }
        }else if(mode==CatalogArtifactEffects.Mode.TARGET_STATUS&&foe!=null&&validTarget(hunter,foe)
                &&CatalogArtifactEffects.statusAvailable(foe,effect)){
            double distance=foe.distanceToSqr(hunter);
            if(status.equals(MobEffects.WEAKNESS)&&distance<=16)score=36;
            else if(status.equals(MobEffects.MOVEMENT_SLOWDOWN)&&distance>=9)score=28;
            else if(status.equals(MobEffects.GLOWING)&&distance>=9)score=19;
        }
        // A slightly stronger/longer variant wins within the same urgency;
        // these weights are preference only, never damage or cooldown changes.
        return score>0?score+effect.amplifier()*.2+effect.ticks()/12000D:0;
    }
    static boolean apply(HunterEntity hunter,CatalogArtifactEffects.Effect effect,LivingEntity foe){
        if(urgency(hunter,effect,foe)<=0)return false;
        if(NpcArtifactVision.supports(effect))return NpcArtifactVision.apply(hunter,effect,foe);
        if(effect.mode()==CatalogArtifactEffects.Mode.TARGET_FREEZE||effect.mode()==CatalogArtifactEffects.Mode.TARGET_IGNITE)
            return CatalogArtifactEffects.applyElemental(foe,effect);
        if(effect.mode()==CatalogArtifactEffects.Mode.KNOCKBACK)
            return CatalogArtifactEffects.applyKnockback(hunter,foe,effect);
        if(effect.mode()==CatalogArtifactEffects.Mode.DISPEL)
            return CatalogArtifactEffects.applyDispel(foe,effect,()->validTarget(hunter,foe)
                &&hunter.isAlive()&&!TournamentService.protectedEntity(hunter)&&!TournamentSuppression.limited(hunter));
        return CatalogArtifactEffects.applyStatus(effect.mode()==CatalogArtifactEffects.Mode.SELF_STATUS?hunter:foe,effect);
    }
    private NpcArtifactCombat(){}
}
