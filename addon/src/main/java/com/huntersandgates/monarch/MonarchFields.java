package com.huntersandgates.monarch;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.PowerMasteryEvents;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;

/** Finite per-cast mechanics hosted and retired by the existing PowerRuntime Active owner. */
public final class MonarchFields {
    private final LivingEntity actor;
    private final PowerEngine.StepLease lease;
    private final ServerLevel level;
    private final Map<UUID,Vec3> positions=new HashMap<>();
    private final Map<UUID,Boolean> carriers=new HashMap<>();
    private final Map<UUID,Long> cleansedUntil=new LinkedHashMap<>();
    private boolean seeded;
    private final MonarchPlagueRecovery recovery=new MonarchPlagueRecovery();
    private int repairReserve;
    private final boolean maintenanceLearned;
    private final boolean dragLearned;
    private final MonarchVoidDragRules drag=new MonarchVoidDragRules();

    private MonarchFields(LivingEntity actor,PowerEngine.StepLease lease){
        this.actor=actor;this.lease=lease;level=(ServerLevel)actor.level();
        dragLearned=MonarchTechniques.VOID_DOMAIN.equals(lease.abilityId())
                &&MonarchResearch.has(actor,MonarchResearch.VOID_DRAG);
        maintenanceLearned=MonarchTechniques.CREATION_WORKSHOP.equals(lease.abilityId())
                &&MonarchResearch.has(actor,MonarchResearch.CREATION_ARTIFICER);
        repairReserve=MonarchTechniques.CREATION_WORKSHOP.equals(lease.abilityId())
                ?Math.min(48,lease.step().integer("amount",24)+(MonarchResearch.has(actor,MonarchResearch.CREATION_WORKSHOP)?12:0)):-1;
    }
    public static MonarchFields create(LivingEntity actor,PowerEngine.StepLease lease){
        if(actor==null||lease==null||!lease.valid(actor)||!(actor.level() instanceof ServerLevel))return null;
        return switch(lease.abilityId()){
            case MonarchTechniques.PLAGUE_DOMAIN,MonarchTechniques.VOID_DOMAIN,MonarchTechniques.CREATION_WORKSHOP -> new MonarchFields(actor,lease);
            default -> null;
        };
    }
    public boolean available(){return repairReserve!=0;}
    public static boolean infectable(LivingEntity target){
        return target!=null&&target.isAlive()&&!target.isOnFire()&&!target.hasEffect(MobEffects.POISON)
                &&target.canBeAffected(new MobEffectInstance(MobEffects.POISON,40));
    }
    private boolean live(){return actor.level()==level&&lease.valid(actor)&&available();}

    /** At most8recorded targets per field; no additional area scan between the existing pulses. */
    public void tick(){
        if(!live())return;
        positions.keySet().removeIf(id->target(id)==null);
        long now=level.getGameTime();cleansedUntil.values().removeIf(until->until<=now);
        for(var id:List.copyOf(carriers.keySet())){
            var target=target(id);
            if(target==null||target.isOnFire()||!PowerRuntime.ownsStatus(actor,target,MobEffects.POISON,lease)){
                carriers.remove(id);cooldown(id,now+60);
            }
        }
        if(MonarchTechniques.PLAGUE_DOMAIN.equals(lease.abilityId()))recovery.observe(now,seeded,carriers.isEmpty());
    }
    private LivingEntity target(UUID id){
        var found=level.getEntity(id);
        if(!(found instanceof LivingEntity target)||!target.isAlive()||target.isRemoved()
                ||actor.distanceToSqr(target)>Math.pow(lease.step().number("radius",7),2)
                ||!NativeHunterAccess.isValidTarget(actor,target)||!PowerCombat.hasLoadedLineOfSight(actor,target))return null;
        return target;
    }
    private void cooldown(UUID id,long until){
        if(!cleansedUntil.containsKey(id)&&cleansedUntil.size()>=8)cleansedUntil.remove(cleansedUntil.keySet().iterator().next());
        cleansedUntil.put(id,until);
    }
    public void pulse(){
        if(!live())return;
        tick();
        switch(lease.abilityId()){
            case MonarchTechniques.PLAGUE_DOMAIN -> plague();
            case MonarchTechniques.VOID_DOMAIN -> horizon();
            case MonarchTechniques.CREATION_WORKSHOP -> workshop();
            default -> {}
        }
    }
    private List<LivingEntity> hostiles(){
        double radius=lease.step().number("radius",7);
        return PowerTargets.hostiles(actor,radius,8).stream().filter(t->actor.distanceToSqr(t)<=radius*radius).toList();
    }
    private void plague(){
        var nearby=hostiles();var spreadFrom=new ArrayList<LivingEntity>();float actual=0;
        for(var id:List.copyOf(carriers.keySet())){
            if(!live())return;
            var target=target(id);if(target==null)continue;
            float before=target.getHealth()+target.getAbsorptionAmount();
            PowerTargets.hit(actor,target,PowerEngine.damage(actor,lease.step().number("damage",1.5)),lease.step(),lease);
            actual+=Math.max(0,before-target.getHealth()-target.getAbsorptionAmount());
            // A pulse may itself kill, displace or cleanse its carrier. Only surviving
            // source-owned carriers can transmit after that damage resolves.
            if(target(id)==target&&!target.isOnFire()&&PowerRuntime.ownsStatus(actor,target,MobEffects.POISON,lease))
                spreadFrom.add(target);
            else {carriers.remove(id);cooldown(id,level.getGameTime()+60);}
        }
        recovery.observe(level.getGameTime(),seeded,carriers.isEmpty());
        int admitted=0;
        // Recovery is a single paid-cast privilege, never a new free field or a same-pulse cascade.
        boolean mayRecover=seeded&&carriers.isEmpty()&&MonarchResearch.has(actor,MonarchResearch.PLAGUE_RECOVERY)
                &&PowerRuntime.ownsPaidMonarchField(actor,lease,this);
        for(var candidate:nearby){
            if(!live()||carriers.size()>=8||admitted>=2)break;
            if(carriers.containsKey(candidate.getUUID())||cleansedUntil.containsKey(candidate.getUUID())||!infectable(candidate))continue;
            boolean recovering=mayRecover&&recovery.canReseed(level.getGameTime(),candidate.getUUID());
            if(seeded&&!recovering&&spreadFrom.stream().noneMatch(origin->target(origin.getUUID())==origin
                    &&!origin.isOnFire()&&PowerRuntime.ownsStatus(actor,origin,MobEffects.POISON,lease)
                    &&origin.distanceToSqr(candidate)<=9&&PowerCombat.hasLoadedLineOfSight(origin,candidate)))continue;
            float before=candidate.getHealth()+candidate.getAbsorptionAmount();
            PowerTargets.hit(actor,candidate,PowerEngine.damage(actor,lease.step().number("damage",1.5)),lease.step(),lease);
            float confirmed=Math.max(0,before-candidate.getHealth()-candidate.getAbsorptionAmount());
            if(confirmed>0&&target(candidate.getUUID())==candidate&&!candidate.isOnFire()
                    &&PowerRuntime.ownsStatus(actor,candidate,MobEffects.POISON,lease)){
                carriers.put(candidate.getUUID(),true);admitted++;actual+=confirmed;
                if(recovering)recovery.consume();
                recovery.recordCarrier(candidate.getUUID());
                var from=spreadFrom.isEmpty()?actor:spreadFrom.getFirst();
                com.huntersandgates.entity.PowerEffectEntity.spawn(actor,lease.abilityId(),com.huntersandgates.entity.PowerEffectEntity.TETHER,
                        from.getEyePosition(),candidate.getEyePosition(),.06f,12);
                if(!seeded||recovering){seeded=true;break;} // Later generations spread on later paid-field pulses.
            }else cooldown(candidate.getUUID(),level.getGameTime()+40);
        }
        if(live()&&actual>0&&MonarchResearch.has(actor,MonarchResearch.PLAGUE_SYMBIOSIS)){
            float before=actor.getHealth();actor.heal(Math.min(2,actual*.1f));
            PowerMasteryEvents.healed(actor,actor,lease,actor.getHealth()-before);
        }
    }
    private void horizon(){
        var visible=hostiles();var present=new java.util.HashSet<UUID>();
        for(var target:visible){
            if(!live())return;
            present.add(target.getUUID());var previous=positions.put(target.getUUID(),target.position());
            double moved=previous==null?0:previous.distanceTo(target.position());
            double cap=lease.step().number("amount",6)+(MonarchResearch.has(actor,MonarchResearch.VOID_BOUNDARY)?2:0);
            double damage=lease.step().number("damage",2)+Math.min(cap,moved*2);
            double speedBefore=target.getDeltaMovement().horizontalDistanceSqr();
            float healthBefore=target.getHealth()+target.getAbsorptionAmount();
            PowerTargets.hit(actor,target,PowerEngine.damage(actor,damage),lease.step(),lease);
            if(previous!=null&&healthBefore>target.getHealth()+target.getAbsorptionAmount())
                applySpatialDrag(target,moved,speedBefore);
            if(previous!=null&&moved>.1)com.huntersandgates.entity.PowerEffectEntity.spawn(actor,lease.abilityId(),
                    com.huntersandgates.entity.PowerEffectEntity.ARC,previous.add(0,1,0),target.getEyePosition(),.05f,12);
        }
        positions.keySet().retainAll(present);
    }
    private void applySpatialDrag(LivingEntity target,double moved,double speedBefore){
        if(!dragLearned||drag.remaining()<=0||!live()
                ||!MonarchResearch.has(actor,MonarchResearch.VOID_DRAG)
                ||!PowerRuntime.ownsPaidMonarchField(actor,lease,this)
                ||target(target.getUUID())!=target
                ||target.isPassenger()||target.isVehicle()
                ||com.huntersandgates.platform.PowerOperations.externalMotionBlocked(target)
                ||com.huntersandgates.tournament.TournamentSuppression.limited(actor)
                ||com.huntersandgates.tournament.TournamentSuppression.limited(target)
                ||!PowerCombat.isLoadedAndUnobstructed(level,target,target.getBoundingBox()))return;
        if(target instanceof ServerPlayer player&&(player.isSleeping()
                ||com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player)
                ||com.huntersandgates.integration.ParCoolTraversalBridge.isActionLocked(player)))return;
        var attribute=target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        double resistance=attribute==null?0:attribute.getValue();
        Vec3 motion=target.getDeltaMovement();
        double speedSquared=Math.min(speedBefore,motion.horizontalDistanceSqr());
        if(!Double.isFinite(motion.x)||!Double.isFinite(motion.y)||!Double.isFinite(motion.z))return;
        double fraction=drag.quote(target.getUUID(),moved,speedSquared,resistance);
        if(fraction<=0||!drag.commit(target.getUUID(),moved,speedSquared,resistance))return;
        // One horizontal impulse only: do not move the body, reset falling, or install a competing control.
        target.setDeltaMovement(motion.x*(1-fraction),motion.y,motion.z*(1-fraction));
        target.hurtMarked=true;
        com.huntersandgates.entity.PowerEffectEntity.spawn(actor,lease.abilityId(),
                com.huntersandgates.entity.PowerEffectEntity.TETHER,
                actor.getEyePosition(),target.getEyePosition(),.1f,12);
    }
    private static List<LivingEntity> repairableGuardians(LivingEntity actor,double range){
        return PowerRuntime.livePaidCreationGuardians(actor).stream()
                .filter(body->body.distanceToSqr(actor)<=range*range&&PowerCombat.hasLoadedLineOfSight(actor,body)
                        &&MonarchCreationRepairRules.healthForBudget(4,body.getHealth(),body.getMaxHealth())>0).toList();
    }
    public static boolean hasRepairTarget(LivingEntity actor,double range){
        if(MonarchResearch.has(actor,MonarchResearch.CREATION_ARTIFICER)
                &&!repairableGuardians(actor,range).isEmpty())return true;
        return PowerTargets.allies(actor,range).stream().anyMatch(ally->{
            for(var stack:ally.getAllSlots())if(stack.isDamageableItem()&&stack.getDamageValue()>0)return true;
            return false;
        });
    }
    private void workshop(){
        int budget=Math.min(4,repairReserve),repaired=0;
        double range=lease.step().number("radius",6);
        // Artificer maintenance spends the same finite pool as equipment, never a second healing reserve.
        if(maintenanceLearned&&MonarchResearch.has(actor,MonarchResearch.CREATION_ARTIFICER)
                &&PowerRuntime.ownsPaidMonarchField(actor,lease,this)){
            for(var body:repairableGuardians(actor,range)){
                if(!live()||budget<2||!PowerRuntime.livePaidCreationGuardians(actor).contains(body)
                        ||body.distanceToSqr(actor)>range*range||!PowerCombat.hasLoadedLineOfSight(actor,body))break;
                int restored=MonarchCreationRepairRules.healthForBudget(budget,body.getHealth(),body.getMaxHealth());
                if(restored<=0)continue;
                // Mechanical maintenance of a verified construct, not a heal spell or mastery source.
                int spent=MonarchCreationRepairRules.unitsForHealth(restored);
                budget-=spent;repairReserve-=spent;
                body.setHealth(body.getHealth()+restored);
                com.huntersandgates.entity.PowerEffectEntity.spawn(actor,lease.abilityId(),com.huntersandgates.entity.PowerEffectEntity.TETHER,
                        actor.getEyePosition(),body.getEyePosition(),.05f,12);
            }
        }
        for(var ally:PowerTargets.allies(actor,range)){
            if(!live()||budget<=0)break;
            int changed=0;
            for(var stack:ally.getAllSlots()){
                if(budget<=0)break;
                if(!stack.isDamageableItem()||stack.getDamageValue()<=0)continue;
                int restored=Math.min(budget,stack.getDamageValue());
                stack.setDamageValue(stack.getDamageValue()-restored);budget-=restored;changed+=restored;
            }
            if(changed>0){
                repaired+=changed;
                com.huntersandgates.entity.PowerEffectEntity.spawn(actor,lease.abilityId(),com.huntersandgates.entity.PowerEffectEntity.TETHER,
                        actor.getEyePosition(),ally.getEyePosition(),.05f,12);
                if(ally instanceof ServerPlayer player)player.getInventory().setChanged();
                if(ally instanceof HunterEntity hunter&&ModList.get().isLoaded("hunter_society"))
                    com.huntersandgates.society.commerce.CreationMaterialAccess.captureRepairs(hunter);
                PowerMasteryEvents.repaired(actor,ally,lease,changed);
            }
        }
        repairReserve=Math.max(0,repairReserve-repaired);
    }
}
