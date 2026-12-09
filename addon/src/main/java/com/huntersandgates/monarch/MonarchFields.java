package com.huntersandgates.monarch;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.NativeCastCommits;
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
    private final UUID intendedSeed;
    private final Map<UUID,Vec3> positions=new HashMap<>();
    private final Map<UUID,Boolean> carriers=new HashMap<>();
    private final Map<UUID,Long> cleansedUntil=new LinkedHashMap<>();
    private boolean seeded;
    private PlagueCarrierObservation currentCarrierObservation;
    private final MonarchPlagueRecovery recovery=new MonarchPlagueRecovery();
    private int repairReserve;
    private final boolean maintenanceLearned;
    private final boolean dragLearned;
    private final MonarchVoidDragRules drag=new MonarchVoidDragRules();
    private final boolean partialAuthority, completeAuthority;
    private final Vec3 authorityAnchor;
    private final Map<UUID,Long> healDeniedAt=new HashMap<>();
    private float symbioticReserve=12, healingDenialReserve=12;
    private long recallHurtAt=-1;
    private boolean recalled, recalling, closed;

    private MonarchFields(LivingEntity actor,PowerEngine.StepLease lease){
        this.actor=actor;this.lease=lease;level=(ServerLevel)actor.level();
        intendedSeed=actor instanceof HunterEntity hunter&&hunter.getTarget()!=null?hunter.getTarget().getUUID():null;
        partialAuthority=MonarchAuthorityTrials.partialQualified(actor);
        completeAuthority=MonarchAuthorityTrials.completeQualified(actor);
        authorityAnchor=actor.position();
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
    private boolean live(){return !closed&&actor.level()==level&&lease.valid(actor)&&available();}
    private boolean authority(boolean complete){
        return live()&&PowerRuntime.ownsPaidMonarchField(actor,lease,this)
                &&!com.huntersandgates.tournament.TournamentSuppression.limited(actor)
                &&(complete?completeAuthority&&MonarchAuthorityTrials.completeQualified(actor)
                    :partialAuthority&&MonarchAuthorityTrials.partialQualified(actor));
    }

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
        if(MonarchTechniques.VOID_DOMAIN.equals(lease.abilityId())&&actor instanceof HunterEntity
                &&actor.getHealth()<actor.getMaxHealth()*.3)recall();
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
    /** Existing colony contact geometry, also used before an NPC pays for its first Complete seed. */
    public static boolean withinPlagueSpreadReach(LivingEntity origin,LivingEntity candidate){
        return origin!=null&&candidate!=null&&origin!=candidate&&origin.isAlive()&&candidate.isAlive()
                &&origin.level()==candidate.level()&&origin.distanceToSqr(candidate)<=9
                &&PowerCombat.hasLoadedLineOfSight(origin,candidate);
    }
    private boolean transmittingCarrier(LivingEntity origin,LivingEntity candidate){
        return origin!=null&&origin!=candidate&&carriers.containsKey(origin.getUUID())
                &&target(origin.getUUID())==origin&&!origin.isOnFire()
                &&PowerRuntime.ownsStatus(actor,origin,MobEffects.POISON,lease)
                &&withinPlagueSpreadReach(origin,candidate);
    }

    /**
     * One actual carrier admission from this original paid field. The private
     * constructor and synchronous delivery scope prevent callers from turning
     * an observed lease, a poison tag or a retained carrier into another event.
     */
    public static final class PlagueCarrierObservation {
        private final MonarchFields field;
        private final LivingEntity carrier,origin;
        private final long tick;
        private final double actualDamage;
        private boolean claimed;

        private PlagueCarrierObservation(MonarchFields field,LivingEntity carrier,
                LivingEntity origin,double actualDamage){
            this.field=field;this.carrier=carrier;this.origin=origin;this.actualDamage=actualDamage;
            tick=field.level.getGameTime();
        }
        public LivingEntity actor(){return field.actor;}
        public LivingEntity target(){return carrier;}
        public PowerEngine.StepLease lease(){return field.lease;}
        public boolean transmitted(){return origin!=null;}
        public boolean claim(){
            if(claimed||field.currentCarrierObservation!=this)return false;
            claimed=true;
            var actor=field.actor;var level=field.level;var lease=field.lease;
            if(!level.getServer().isSameThread()||level.getGameTime()!=tick||!field.live()
                    ||!Double.isFinite(actualDamage)||actualDamage<=0
                    ||!MonarchTechniques.PLAGUE_DOMAIN.equals(lease.abilityId())
                    ||lease.step().type()!=com.huntersandgates.platform.PowerCatalog.Operator.DOMAIN
                    ||!actor.isAlive()||actor.isRemoved()||level.getEntity(actor.getUUID())!=actor
                    ||carrier.level()!=level||field.target(carrier.getUUID())!=carrier
                    ||!level.isPositionEntityTicking(actor.blockPosition())
                    ||!level.isPositionEntityTicking(carrier.blockPosition())
                    ||!field.carriers.containsKey(carrier.getUUID())||carrier.isOnFire()
                    ||!PowerRuntime.ownsPaidMonarchField(actor,lease,field)
                    ||!PowerRuntime.ownsStatus(actor,carrier,MobEffects.POISON,lease)
                    ||origin!=null&&!field.transmittingCarrier(origin,carrier))return false;
            var receipt=NativeCastCommits.paidReceipt(actor,lease).orElse(null);
            return receipt!=null&&receipt.paidAmount()>0&&!receipt.borrowed()
                    &&receipt.actorId().equals(actor.getUUID())&&receipt.level()==level
                    &&receipt.abilityId().equals(lease.abilityId());
        }
    }
    private void observeCarrier(LivingEntity carrier,LivingEntity origin,double actualDamage){
        if(!MonarchAuthorityTrials.observing(actor))return;
        var observation=new PlagueCarrierObservation(this,carrier,origin,actualDamage);
        var previous=currentCarrierObservation;currentCarrierObservation=observation;
        try{PowerMasteryEvents.plagueCarrierEstablished(observation);}
        finally{currentCarrierObservation=previous;}
    }
    private void plague(){
        double radius=lease.step().number("radius",7);
        java.util.function.Predicate<LivingEntity> eligible=t->!carriers.containsKey(t.getUUID())
                &&!cleansedUntil.containsKey(t.getUUID())&&infectable(t)
                &&(seeded||MonarchAuthorityTrials.permitsInitialPlagueCarrier(actor,t));
        var nearby=new ArrayList<>(PowerTargets.hostiles(actor,radius,8,eligible));
        // Respect the native Hunter's selected enemy when seeding. A nearer
        // incidental enemy must not consume the sole initial carrier slot.
        // Admission remains loaded, visible, hostile, in-range and infectable.
        if(actor instanceof HunterEntity hunter){
            var focus=!seeded&&intendedSeed!=null?target(intendedSeed):hunter.getTarget();
            if(focus==null)focus=hunter.getTarget();
            if(focus!=null&&target(focus.getUUID())==focus&&eligible.test(focus)){
                nearby.remove(focus);nearby.addFirst(focus);
                if(nearby.size()>8)nearby.removeLast();
            }
        }
        var spreadFrom=new ArrayList<LivingEntity>();float actual=0;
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
            LivingEntity origin=null;
            if(seeded&&!recovering){
                origin=spreadFrom.stream().filter(source->transmittingCarrier(source,candidate)).findFirst().orElse(null);
                if(origin==null)continue;
            }
            float before=candidate.getHealth()+candidate.getAbsorptionAmount();
            PowerTargets.hit(actor,candidate,PowerEngine.damage(actor,lease.step().number("damage",1.5)),lease.step(),lease);
            float confirmed=Math.max(0,before-candidate.getHealth()-candidate.getAbsorptionAmount());
            if(confirmed>0&&target(candidate.getUUID())==candidate&&!candidate.isOnFire()
                    &&PowerRuntime.ownsStatus(actor,candidate,MobEffects.POISON,lease)){
                carriers.put(candidate.getUUID(),true);admitted++;actual+=confirmed;
                if(recovering)recovery.consume();
                recovery.recordCarrier(candidate.getUUID());
                observeCarrier(candidate,origin,confirmed);
                var from=origin==null?actor:origin;
                com.huntersandgates.entity.PowerEffectEntity.spawn(actor,lease.abilityId(),com.huntersandgates.entity.PowerEffectEntity.TETHER,
                        from.getEyePosition(),candidate.getEyePosition(),.06f,12);
                if(!seeded||recovering){seeded=true;break;} // Later generations spread on later paid-field pulses.
            }else cooldown(candidate.getUUID(),level.getGameTime()+40);
        }
        if(live()&&actual>0&&MonarchResearch.has(actor,MonarchResearch.PLAGUE_SYMBIOSIS)){
            // Partial Authority redirects this pulse's original healing budget through a surviving carrier.
            // It never adds a second heal; all allied redirection also shares twelve points for this paid field.
            LivingEntity patient=actor;
            if(authority(false)&&symbioticReserve>0){
                patient=PowerTargets.allies(actor,lease.step().number("radius",7)).stream()
                        .filter(ally->ally!=actor&&!ally.getPersistentData().getBoolean("huntersgates_temporary_summon")
                                &&ally.getHealth()<ally.getMaxHealth()&&carriers.keySet().stream().map(this::target)
                                    .anyMatch(carrier->carrier!=null&&carrier.distanceToSqr(ally)<=16
                                            &&PowerCombat.hasLoadedLineOfSight(carrier,ally)))
                        .min(java.util.Comparator.comparingDouble(ally->ally.getHealth()/Math.max(1,ally.getMaxHealth()))).orElse(actor);
            }
            float before=patient.getHealth(),amount=Math.min(2,actual*.1f);
            if(patient!=actor)amount=Math.min(amount,symbioticReserve);
            patient.heal(amount);float restored=Math.max(0,patient.getHealth()-before);
            if(patient!=actor)symbioticReserve=Math.max(0,symbioticReserve-restored);
            PowerMasteryEvents.healed(actor,patient,lease,restored);
        }
    }

    /** Complete Plague Authority denies only healing attempted on this exact field's surviving infected carriers. */
    public float denyHealing(LivingEntity patient,float proposed){
        if(!MonarchTechniques.PLAGUE_DOMAIN.equals(lease.abilityId())||!Float.isFinite(proposed)||proposed<=0
                ||healingDenialReserve<=0||!authority(true)||patient==null||!carriers.containsKey(patient.getUUID())
                ||target(patient.getUUID())!=patient||patient.isOnFire()
                ||!PowerRuntime.ownsStatus(actor,patient,MobEffects.POISON,lease)
                ||com.huntersandgates.platform.extensions.NewControlAdmission.immune(patient))return 0;
        long now=level.getGameTime();
        if(now-healDeniedAt.getOrDefault(patient.getUUID(),Long.MIN_VALUE/2)<40)return 0;
        float useful=Math.min(proposed,Math.max(0,patient.getMaxHealth()-patient.getHealth()));
        float denied=Math.min(healingDenialReserve,Math.min(2,useful*.5f));
        if(denied<=0)return 0;
        healingDenialReserve-=denied;healDeniedAt.put(patient.getUUID(),now);
        com.huntersandgates.entity.PowerEffectEntity.spawn(actor,lease.abilityId(),com.huntersandgates.entity.PowerEffectEntity.SIGIL,
                patient.position().add(0,.5,0),patient.getEyePosition(),.7f,15);
        return denied;
    }

    /** Record a real hostile wound after native damage, not a command's claim that recall was earned. */
    public void wounded(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event){
        if(!MonarchTechniques.VOID_DOMAIN.equals(lease.abilityId())||event==null||event.getEntity()!=actor||recalled
                ||!Float.isFinite(event.getNewDamage())||event.getNewDamage()<1||!authority(false)
                ||!(event.getSource().getEntity() instanceof LivingEntity attacker)
                ||!NativeHunterAccess.isValidTarget(actor,attacker)||!PowerCombat.hasLoadedLineOfSight(actor,attacker))return;
        recallHurtAt=level.getGameTime();
    }

    /** A single defensive return to this field's original physical anchor. No saved route or dimension permission is issued. */
    public boolean recall(){
        if(recalling||!recallReady())return false;
        Vec3 original=actor.position();
        recalling=true;
        try{
            var proposed=net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                    new net.neoforged.neoforge.event.entity.EntityTeleportEvent(actor,authorityAnchor.x,authorityAnchor.y,authorityAnchor.z));
            if(proposed.isCanceled()||proposed.getTarget().distanceToSqr(authorityAnchor)>.00001
                    ||actor.level()!=level||actor.position().distanceToSqr(original)>.00001||!recallReady())return false;
            recalled=true; // Reserve before the original native move can trigger another callback.
            return PowerTargets.safeTeleport(actor,authorityAnchor,lease)&&actor.position().distanceToSqr(authorityAnchor)<.001;
        }finally{recalling=false;}
    }

    /** Native event listeners can change control, location or collision; recheck the same admission after the event. */
    private boolean recallReady(){
        if(!MonarchTechniques.VOID_DOMAIN.equals(lease.abilityId())||recalled||!authority(false)
                ||recallHurtAt<0||level.getGameTime()-recallHurtAt>60||actor.position().distanceToSqr(authorityAnchor)<4
                ||actor.position().distanceToSqr(authorityAnchor)>64||actor.isPassenger()||actor.isVehicle()
                ||com.huntersandgates.platform.PowerOperations.externalMotionBlocked(actor)
                ||com.huntersandgates.platform.PowerOperations.suppressed(actor)||!PowerTargets.standable(actor,authorityAnchor))return false;
        String dimension=level.dimension().location().getPath();
        if(dimension.contains("dungeon")||dimension.contains("castle")
                ||level.dimension().equals(com.huntersandgates.families.sans.JudgmentHall.DIMENSION)
                ||com.huntersandgates.endgame.PrivateSanctuary.isSanctuary(level))return false;
        if(actor instanceof ServerPlayer player&&(player.isSleeping()||player.isUsingItem()
                ||com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player)
                ||com.huntersandgates.integration.ParCoolTraversalBridge.isActionLocked(player)
                ||com.huntersandgates.mixin.SansShadowExchangeAccess.restricted(player)))return false;
        return !com.huntersandgates.families.sans.SansSpatialFields.blocksTeleport(actor,actor,authorityAnchor,lease);
    }

    /** Complete Void Authority arrests hostile ability travel crossing the visible live boundary; walking and native admin moves remain free. */
    public boolean blocksTeleport(LivingEntity instigator,LivingEntity traveller,Vec3 destination){
        if(!MonarchTechniques.VOID_DOMAIN.equals(lease.abilityId())||!authority(true)||instigator==null||traveller==null
                ||destination==null||!Double.isFinite(destination.lengthSqr())
                ||instigator.level()!=level||traveller.level()!=level||!traveller.isAlive()||traveller.isRemoved()
                ||!NativeHunterAccess.isValidTarget(actor,instigator)||PowerTargets.ally(actor,traveller)
                ||com.huntersandgates.platform.extensions.NewControlAdmission.immune(traveller))return false;
        var resistance=traveller.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        if(resistance!=null&&(!Double.isFinite(resistance.getValue())||resistance.getValue()>=1))return false;
        double radius=lease.step().number("radius",8),squared=radius*radius;
        boolean from=actor.distanceToSqr(traveller)<=squared,to=actor.position().distanceToSqr(destination)<=squared;
        if(from==to)return false;
        Vec3 inside=from?traveller.getEyePosition():destination.add(0,traveller.getEyeHeight(),0);
        return PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),inside).distanceToSqr(inside)<.001;
    }

    public boolean interdictedArrival(Vec3 at){
        if(!MonarchTechniques.VOID_DOMAIN.equals(lease.abilityId())||!authority(true)
                ||actor.position().distanceToSqr(at)>Math.pow(lease.step().number("radius",8),2))return false;
        var point=at.add(0,1,0);
        return PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),point).distanceToSqr(point)<.001;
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
        return workshopPatients(actor,range,MonarchAuthorityTrials.partialQualified(actor)).stream().anyMatch(ally->{
            for(var stack:ally.getAllSlots())if(stack.isDamageableItem()&&stack.getDamageValue()>0)return true;
            return false;
        });
    }
    private static List<LivingEntity> workshopPatients(LivingEntity actor,double range,boolean relay){
        var patients=new java.util.LinkedHashSet<>(PowerTargets.allies(actor,range));
        if(relay&&!com.huntersandgates.tournament.TournamentSuppression.limited(actor)){
            var bodies=PowerRuntime.livePaidCreationGuardians(actor).stream().filter(body->actor.distanceToSqr(body)<=256
                    &&PowerCombat.hasLoadedLineOfSight(actor,body)).limit(1).toList();
            for(var body:bodies){
                var nearby=new ArrayList<LivingEntity>();
                ((ServerLevel)actor.level()).getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(LivingEntity.class),
                        body.getBoundingBox().inflate(range),patient->patient.isAlive()&&!patient.isRemoved()
                                &&PowerTargets.ally(actor,patient)&&body.distanceToSqr(patient)<=range*range
                                &&PowerCombat.hasLoadedLineOfSight(body,patient)&&PowerCombat.hasLoadedLineOfSight(actor,patient),nearby,8);
                for(var patient:nearby)if(patients.size()<8)patients.add(patient);
            }
        }
        return List.copyOf(patients);
    }
    private RepairObservation currentRepair;
    /** One callback-local measurement of actual self equipment repair by the original paid field. */
    public static final class RepairObservation {
        private final MonarchFields field;private final int restored;private final long tick;private boolean used;
        private RepairObservation(MonarchFields field,int restored){this.field=field;this.restored=restored;tick=field.level.getGameTime();}
        public LivingEntity actor(){return field.actor;}
        public PowerEngine.StepLease lease(){return field.lease;}
        public int restored(){return restored;}
        public boolean claim(){
            if(used||field.currentRepair!=this)return false;used=true;
            return restored>0&&restored<=4&&field.level.getServer().isSameThread()&&field.level.getGameTime()==tick
                    &&field.live()&&MonarchTechniques.CREATION_WORKSHOP.equals(field.lease.abilityId())
                    &&MonarchSoloTrials.active(field.actor)&&PowerRuntime.ownsPaidMonarchField(field.actor,field.lease,field);
        }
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
        for(var ally:workshopPatients(actor,range,authority(false))){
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
                if(ally==actor&&MonarchSoloTrials.active(actor)){
                    var observation=new RepairObservation(this,changed);currentRepair=observation;
                    try{PowerMasteryEvents.soloWorkshopRepair(observation);}finally{currentRepair=null;}
                }
            }
        }
        repairReserve=Math.max(0,repairReserve-repaired);
    }
    public void close(){closed=true;positions.clear();carriers.clear();cleansedUntil.clear();healDeniedAt.clear();}
}
