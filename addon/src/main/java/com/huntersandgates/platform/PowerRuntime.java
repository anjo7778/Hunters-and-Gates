package com.huntersandgates.platform;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.families.sans.SansAdvancedTechniqueRules;
import com.huntersandgates.power.NativeCastCommits;
import net.solocraft.api.HunterMana;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monster.intelligence.OwnedSummonIntelligence;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.SocietyPowerAccess;
import com.huntersandgates.monarch.MonarchCombatRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.monarch.MonarchFields;
import com.huntersandgates.monarch.MonarchLineages;
import com.huntersandgates.monarch.MonarchMaterials;
import com.huntersandgates.monarch.MonarchResearch;
import com.huntersandgates.monarch.MonarchRetainers;
import com.huntersandgates.monarch.MonarchFrostState;
import com.huntersandgates.monarch.IronDefense;
import com.huntersandgates.progression.PowerMasteryEvents;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.solocraft.util.MageCombatHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Shared world operations with bounded lifetimes, native damage/target rules and explicit cleanup. */
public final class PowerRuntime {
    private static final Map<LivingEntity,List<Active>> ACTIVE=new WeakHashMap<>();
    // Original owned states awaiting native settlement; never active sources.
    // Moving an existing state here creates no new effects or private resources.
    private static final Map<LivingEntity,List<Active>> RETIRING=new IdentityHashMap<>();
    private static final Map<LivingEntity,Long> RETIRE_RETRY=new IdentityHashMap<>();
    private static final System.Logger RETIRE_LOG=System.getLogger(PowerRuntime.class.getName()+".retirement");

    public enum StatusRelease { NONE,RELEASED,PENDING }
    private static final int MAX_STATUSES=512,MAX_STATUSES_PER_ACTOR=32,STATUS_RETRY_TICKS=10,MAX_STATUS_RESTORE_ADDS=8;
    private static final class OwnedStatus {
        final PowerEngine.StepLease lease;final DebuffLease effect;final MobEffectInstance admitted;final long until;
        boolean granting=true,retired,removed;long retryAt;
        OwnedStatus(PowerEngine.StepLease lease,DebuffLease effect,long until){
            this.lease=lease;this.effect=effect;this.admitted=copyEffect(effect.owned);this.until=until;effect.tracked=true;effect.granting=true;
        }
    }
    // Retain bounded pending settlement even after the source leaves the level.
    private static final Map<LivingEntity,List<OwnedStatus>> STATUSES=new IdentityHashMap<>();
    private static final ThreadLocal<Boolean> REFLECTING=ThreadLocal.withInitial(()->false);
    private static int protectiveSources;
    private static final String SUMMON_SESSION=UUID.randomUUID().toString();
    private static final class Active {
        final String id;final PowerCatalog.Step spec;final long until;final ServerLevel level;
        final List<LivingEntity> summons;final PowerEffectEntity effect;final PowerEngine.StepLease lease;
        final NativeCastCommits.Receipt paidBroodAdmission;
        final OwnedSummonIntelligence summonIntelligence;
        final List<DebuffLease> debuffs;
        final MonarchFields monarchField;
        final MonarchFrostState frostState;
        final IronDefense ironDefense;
        String damageType="";int repeatedHits;
        final Map<UUID,Integer> frostExposure=new HashMap<>();
        double ironReserve;
        boolean nativePaid;
        boolean protectiveIndexed;
        Active(LivingEntity actor,String id,PowerCatalog.Step spec,long until,ServerLevel level,List<LivingEntity> summons,
               PowerEffectEntity effect,PowerEngine.StepLease lease,List<DebuffLease> debuffs,NativeCastCommits.Receipt summonReceipt){
            this.id=id;this.spec=spec;this.until=until;this.level=level;this.summons=summons;this.effect=effect;
            this.lease=lease;this.debuffs=new ArrayList<>(debuffs);
            // This private fact is created only by the original paid summon
            // admission. Tags, a live lease, or a later observation cannot mint it.
            paidBroodAdmission=spec.type()==PowerCatalog.Operator.SUMMON
                    &&MonarchTechniques.PLAGUE_BROOD.equals(lease.abilityId())
                    &&paid(actor,lease,summonReceipt)?summonReceipt:null;
            monarchField=MonarchFields.create(actor,lease);
            frostState=MonarchFrostState.create(actor,lease);
            ironDefense=IronDefense.create(actor,lease);
            ironReserve=MonarchTechniques.IRON_REBUKE.equals(lease.abilityId())?spec.number("capacity",0):-1;
            this.summonIntelligence=new OwnedSummonIntelligence(actor,summons);
        }
    }
    private static final class DebuffLease {
        final LivingEntity target;
        final MobEffectInstance owned;
        MobEffectInstance carrier;
        MobEffectInstance external;
        Entity externalSource;
        int externalAt,externalRevision,restoreCursor=-1;
        boolean restoring,tracked,granting,cleaning,awaitingRestore;
        boolean grantObserved,contributed=true;
        MobEffectInstance restoration;
        DebuffLease(LivingEntity target,MobEffectInstance owned){this.target=target;this.owned=owned;this.carrier=owned;}
    }
    private PowerRuntime() {}
    /** Mark only a new, unadmitted temporary body with this runtime's cleanup session. */
    public static boolean markTemporarySummon(LivingEntity owner,LivingEntity body){
        if(owner==null||body==null||owner==body||body.isAddedToLevel()||body.isRemoved()
                ||body.level()!=owner.level()||!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        body.getPersistentData().putBoolean("huntersgates_temporary_summon",true);
        body.getPersistentData().putString("huntersgates_summon_session",SUMMON_SESSION);
        body.getPersistentData().putString("huntersgates_summoner",owner.getUUID().toString());
        return true;
    }
    public static int activeCount(){return ACTIVE.values().stream().mapToInt(List::size).sum();}
    public static int activeCount(LivingEntity actor){return ACTIVE.getOrDefault(actor,List.of()).size();}
    /** Read-only proof that this exact live Monarch source completed its original native payment. */
    public static boolean ownsPaidMonarchLease(LivingEntity actor,PowerEngine.StepLease lease){
        if(actor==null||lease==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        return ACTIVE.getOrDefault(actor,List.of()).stream().anyMatch(state->state.lease==lease
                &&state.nativePaid&&valid(actor,state,level.getGameTime()));
    }
    /** Original paid transformation attribution for an actual native melee hit.
     * This readout supplies no new payment, source or movement permission. */
    public static PowerEngine.StepLease paidMonarchManifestationLease(LivingEntity actor,String abilityId){
        // A lease can drive native operators. Expose it only to the original
        // melee capture owner, never as a public diagnostic capability.
        if(StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass()
                !=com.huntersandgates.monarch.MonarchAuthorityDamage.class)return null;
        if(actor==null||abilityId==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||MonarchTechniques.requiredIdentity(abilityId).isEmpty())return null;
        return ACTIVE.getOrDefault(actor,List.of()).stream().filter(state->state.nativePaid
                &&state.spec.type()==PowerCatalog.Operator.TRANSFORMATION&&abilityId.equals(state.lease.abilityId())
                &&valid(actor,state,level.getGameTime())).map(state->state.lease).findFirst().orElse(null);
    }
    /** Attribution for a completed outcome, including the hit which just exhausted a paid reserve.
     * This does not authorize another effect: live effects must use ownsPaidMonarchLease. */
    public static boolean hasPaidMonarchOutcomeSource(LivingEntity actor,String abilityId){
        if(actor==null||abilityId==null||!(actor.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread()||!actor.isAlive()||actor.isRemoved())return false;
        return ACTIVE.getOrDefault(actor,List.of()).stream().anyMatch(state->state.nativePaid
                &&abilityId.equals(state.lease.abilityId())&&state.level==level
                &&level.getGameTime()<state.until&&state.lease.valid(actor));
    }
    /** A second helper around an observed lease cannot duplicate its paid constructs. */
    public static boolean ownsFrostState(LivingEntity actor,PowerEngine.StepLease lease,MonarchFrostState source){
        return source!=null&&ownsPaidMonarchLease(actor,lease)
                &&ACTIVE.getOrDefault(actor,List.of()).stream().anyMatch(state->state.lease==lease&&state.frostState==source);
    }
    /** Counter receipts belong to the original Rebuke state, never to a reconstructed helper. */
    public static boolean ownsIronDefense(LivingEntity actor,PowerEngine.StepLease lease,IronDefense source){
        return source!=null&&ownsPaidMonarchLease(actor,lease)
                &&ACTIVE.getOrDefault(actor,List.of()).stream().anyMatch(state->state.lease==lease&&state.ironDefense==source);
    }
    /** Read-only view of real live owned summon leases; untrusted tags alone never establish ownership. */
    public static List<LivingEntity> liveOwnedSummons(LivingEntity actor){
        if(actor==null||!actor.isAlive()||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return List.of();
        return ACTIVE.getOrDefault(actor,List.of()).stream().filter(state->valid(actor,state,level.getGameTime()))
            .flatMap(state->java.util.stream.Stream.concat(state.summons.stream(),
                    state.frostState==null?java.util.stream.Stream.empty():state.frostState.bodies().stream()))
            .filter(s->s.isAlive()&&!s.isRemoved()&&s.level()==level&&level.getEntity(s.getUUID())==s
                &&s.getPersistentData().getBoolean("huntersgates_temporary_summon")
                &&SUMMON_SESSION.equals(s.getPersistentData().getString("huntersgates_summon_session"))
                &&actor.getUUID().toString().equals(s.getPersistentData().getString("huntersgates_summoner")))
            .distinct().toList();
    }
    /** A donor purity sweep may retain only this exact current paid Brood body.
     * No tag, name, saved copy, or other temporary summon establishes custody. */
    public static boolean ownsPaidBroodBody(LivingEntity body){
        if(body==null||body.getType()!=EntityType.CAVE_SPIDER||!body.isAlive()||body.isRemoved()
                ||!(body.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||level.getEntity(body.getUUID())!=body)return false;
        for(var entry:ACTIVE.entrySet()){
            var actor=entry.getKey();
            if(actor==null||!actor.isAlive()||actor.isRemoved()||actor.level()!=level
                    ||level.getEntity(actor.getUUID())!=actor)continue;
            for(var state:entry.getValue()){
                var receipt=state.paidBroodAdmission;
                if(receipt!=null&&state.level==level&&state.spec==state.lease.step()
                        &&state.spec.type()==PowerCatalog.Operator.SUMMON
                        &&MonarchTechniques.PLAGUE_BROOD.equals(state.lease.abilityId())
                        &&state.summons.stream().anyMatch(original->original==body)
                        &&receipt.actorId().equals(actor.getUUID())&&receipt.level()==level
                        &&receipt.abilityId().equals(state.lease.abilityId())
                        &&receipt.eventId().equals(state.lease.nativeCastIdentity())
                        &&receipt.paidAmount()>0&&!receipt.borrowed()
                        &&PowerCombat.isCurrentSession(actor,receipt.castSession())
                        &&valid(actor,state,level.getGameTime()))return true;
            }
        }
        return false;
    }
    /** Read-only diagnostics remain attached to the currently valid paid summon lease. */
    public static Optional<OwnedSummonIntelligence.Snapshot> summonIntelligence(LivingEntity actor,UUID petId){
        for(var state:ACTIVE.getOrDefault(actor,List.of()))if(valid(actor,state,actor.level().getGameTime())){
            var snapshot=state.summonIntelligence.snapshot(petId);if(snapshot.isPresent())return snapshot;
        }
        return Optional.empty();
    }
    /** NPC-applied statuses keep ownership so lowering a stage cannot leave an orphaned high-stage effect. */
    public static boolean applyStatus(LivingEntity actor,LivingEntity target,MobEffectInstance effect,PowerEngine.StepLease lease){
        if(actor==null||effect==null||lease==null||!lease.valid(actor)||target==null||target.level()!=actor.level())return false;
        if(!com.huntersandgates.tournament.TournamentSuppression.allowsEffect(actor,effect))return false;
        var spec=lease.step();
        boolean extension=spec.type()==PowerCatalog.Operator.EXTENSION;
        if(extension&&!com.huntersandgates.platform.extensions.FamilyModules.permitsStatus(actor,target,effect,lease))return false;
        // Ordinary class skills need the same exact source ownership as NPC
        // and advanced-class statuses. A player projectile must not bypass the
        // reserved lease merely because it has no Monarch or tournament owner.
        String effectId=BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value()).toString();
        boolean explicit=effectId.equals(spec.text("effect",""))&&effect.getAmplifier()<=spec.integer("amplifier",0);
        boolean marker=spec.type()==PowerCatalog.Operator.CONTROL&&Set.of("sense","mark").contains(spec.text("mode",""))
                &&effect.getEffect().equals(net.minecraft.world.effect.MobEffects.GLOWING)&&effect.getAmplifier()==0;
        boolean buff=(spec.type()==PowerCatalog.Operator.BUFF||spec.type()==PowerCatalog.Operator.TRANSFORMATION)&&actor==target
                &&(spec.integer("slow_falling",0)>0&&effect.getEffect().equals(net.minecraft.world.effect.MobEffects.SLOW_FALLING)&&effect.getAmplifier()==0
                ||spec.integer("resistance",0)>0&&effect.getEffect().equals(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)&&effect.getAmplifier()<spec.integer("resistance",0));
        if((!extension&&!explicit&&!marker&&!buff)||effect.getDuration()<1||effect.getDuration()>spec.integer("duration_ticks",160))return false;
        if(target.hasEffect(effect.getEffect())||STATUSES.values().stream().mapToInt(List::size).sum()>=MAX_STATUSES
                ||STATUSES.getOrDefault(actor,List.of()).size()>=MAX_STATUSES_PER_ACTOR
                ||STATUSES.values().stream().flatMap(List::stream).anyMatch(s->!s.removed&&s.effect.target==target&&s.effect.owned.getEffect().equals(effect.getEffect())))return false;
        var status=new OwnedStatus(lease,new DebuffLease(target,effect),actor.level().getGameTime()+Math.min(1200,effect.getDuration()));
        // Native add callbacks can cancel this source or add a foreign effect.
        // Reserve ownership first; the outer add must never resurrect retirement.
        STATUSES.computeIfAbsent(actor,key->new ArrayList<>()).add(status);
        boolean completed=false;
        try{target.addEffect(effect,actor);completed=true;}
        finally{
            var current=target.getEffect(effect.getEffect());
            var foreign=ageEffect(status.effect.external,Math.max(0,target.tickCount-status.effect.externalAt));
            // Native update can install a hidden contribution yet return false.
            // Its Added event identifies the actual carrier selected after Applicable.
            status.effect.contributed=status.effect.grantObserved&&current==status.effect.carrier
                    &&(foreign==null||!current.save().equals(foreign.save()));
            status.granting=false;status.effect.granting=false;
            if(!completed||status.retired||!statusLive(actor,status))settleStatus(actor,status);
        }
        // A retired grant can still physically exist when native removal vetoes
        // settlement. Report that real effect so its native cast is not made free.
        return !status.removed&&status.effect.contributed&&target.getEffect(effect.getEffect())==status.effect.carrier;
    }
    /** Cleanup remains legal after lease revocation; object identity selects only this source. */
    public static StatusRelease releaseStatuses(LivingEntity actor,PowerEngine.StepLease lease){
        if(actor==null||lease==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return StatusRelease.NONE;
        return retireStatuses(actor,lease);
    }
    /** Current contribution of this exact source; an unrelated same-type effect is never infection evidence. */
    public static boolean ownsStatus(LivingEntity actor,LivingEntity target,
            net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect,PowerEngine.StepLease lease){
        return actor!=null&&target!=null&&effect!=null&&lease!=null&&actor.getServer()!=null&&actor.getServer().isSameThread()
                &&STATUSES.getOrDefault(actor,List.of()).stream().anyMatch(status->status.lease==lease&&status.effect.target==target
                    &&status.effect.owned.getEffect().equals(effect)&&statusLive(actor,status));
    }
    private static StatusRelease retireStatuses(LivingEntity actor,PowerEngine.StepLease exact){
        boolean found=false,pending=false;
        for(var status:List.copyOf(STATUSES.getOrDefault(actor,List.of())))if(exact==null||status.lease==exact){
            found=true;if(!settleStatus(actor,status))pending=true;
        }
        return !found?StatusRelease.NONE:pending?StatusRelease.PENDING:StatusRelease.RELEASED;
    }
    private static boolean statusLive(LivingEntity actor,OwnedStatus status){
        var target=status.effect.target;
        if(status.retired||actor.isRemoved()||!actor.isAlive()||target.isRemoved()||!target.isAlive()||target.level()!=actor.level()
                ||actor.level().getGameTime()>=status.until||!status.lease.valid(actor)||PowerOperations.suppressed(actor)
                ||!status.effect.contributed||target.getEffect(status.effect.owned.getEffect())!=status.effect.carrier)return false;
        if(status.lease.step().type()==PowerCatalog.Operator.EXTENSION)
            return com.huntersandgates.platform.extensions.FamilyModules.permitsStatus(actor,target,status.admitted,status.lease);
        return status.lease.step().type()!=PowerCatalog.Operator.DOMAIN||target.distanceToSqr(actor)<=Math.pow(status.lease.step().number("radius",5),2);
    }
    private static boolean settleStatus(LivingEntity actor,OwnedStatus status){
        if(status.removed)return true;
        boolean firstRetirement=!status.retired;
        status.retired=true;
        if(status.granting||status.effect.cleaning)return false;
        long now=actor.level().getGameTime();
        if(!firstRetirement&&now<status.retryAt)return false;
        status.retryAt=now+STATUS_RETRY_TICKS;
        if(!cleanupDebuff(status.effect))return false;
        status.removed=true;
        var statuses=STATUSES.get(actor);
        if(statuses!=null){statuses.remove(status);if(statuses.isEmpty())STATUSES.remove(actor);}
        return true;
    }
    public static List<String> activeTechniques(LivingEntity actor,PowerCatalog.Operator... types){
        var accepted=Set.of(types);long now=actor.level().getGameTime();
        return ACTIVE.getOrDefault(actor,List.of()).stream().filter(s->accepted.contains(s.spec.type())&&valid(actor,s,now)).map(s->s.lease.abilityId()).filter(java.util.Objects::nonNull).distinct().limit(8).toList();
    }
    public static boolean activate(LivingEntity actor,String id,PowerCatalog.Step spec){
        if(!admitted(actor,id,spec))return false;
        if(MonarchTechniques.PLAGUE_DOMAIN.equals(PowerEngine.authorizationId(actor,id,spec))
                &&PowerTargets.hostiles(actor,spec.number("radius",7),8).stream().noneMatch(MonarchFields::infectable))return false;
        if(MonarchTechniques.CREATION_WORKSHOP.equals(PowerEngine.authorizationId(actor,id,spec))){
            var lease=PowerEngine.lease(actor,id,spec);var material=MonarchMaterials.quote(actor,MonarchMaterials.WORKSHOP_IRON);
            if(lease==null||material.isEmpty()||!material.get().ready()||!canStartTimed(actor,id)
                    ||!MonarchFields.hasRepairTarget(actor,spec.number("radius",6)))return false;
            return NativeCastCommits.afterCommit(actor,lease,receipt->{
                if(paid(actor,lease,receipt)&&canStartTimed(actor,id)&&material.get().spend())
                    timedWithLease(actor,id,spec,new ArrayList<>(),List.of(),lease);
            });
        }
        if(SansAdvancedTechniqueRules.DOMINION.equals(id)){
            if(!(actor instanceof ServerPlayer)||spec.type()!=PowerCatalog.Operator.DOMAIN||HunterMana.isFree(actor))return false;
            var lease=PowerEngine.lease(actor,id,spec);
            if(lease==null||!lease.valid(actor)||!canStartTimed(actor,id))return false;
            return NativeCastCommits.afterCommit(actor,lease,receipt->{
                if(receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&receipt.paidAmount()>0
                        &&!receipt.borrowed()&&SansAdvancedTechniqueRules.DOMINION.equals(receipt.abilityId())&&lease.valid(actor))
                    timedWithLease(actor,id,spec,new ArrayList<>(),List.of(),lease);
            });
        }
        return switch(spec.type()){
            case TRANSFORMATION -> buff(actor,id,spec);
            case DEBUFF -> debuff(actor,id,spec);
            case AREA_ATTACK -> area(actor,id,spec,actor.position());
            case SUMMON -> summon(actor,id,spec);
            case BARRIER,DOMAIN,AURA -> timed(actor,id,spec,new ArrayList<>());
            case AUTOMATIC_DEFENSE -> spec.text("mode","").isBlank()?timed(actor,id,spec,new ArrayList<>()):PowerOperations.reactive(actor,id,spec);
            default -> false;
        };
    }
    private static boolean admitted(LivingEntity actor,String id,PowerCatalog.Step spec){
        return actor!=null&&spec!=null&&actor.level() instanceof ServerLevel level
                &&level.getServer().isSameThread()&&PowerCombat.canUseStep(actor,id,spec);
    }
    private static boolean timed(LivingEntity actor,String id,PowerCatalog.Step spec,List<LivingEntity> summons){
        return timed(actor,id,spec,summons,List.of());
    }
    private static boolean timed(LivingEntity actor,String id,PowerCatalog.Step spec,List<LivingEntity> summons,List<DebuffLease> debuffs){
        if(!admitted(actor,id,spec))return false;
        PowerEngine.StepLease lease=PowerEngine.lease(actor,id,spec);if(lease==null)return false;
        return timedWithLease(actor,id,spec,summons,debuffs,lease);
    }
    /** Only the exact active domain lease created after a native paid commit may control targets. */
    static boolean ownsPaidDominion(LivingEntity actor,PowerEngine.StepLease lease){
        if(actor==null||lease==null||!SansAdvancedTechniqueRules.DOMINION.equals(lease.abilityId())
                ||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||PowerOperations.suppressed(actor))return false;
        return ACTIVE.getOrDefault(actor,List.of()).stream().anyMatch(state->
                SansAdvancedTechniqueRules.DOMINION.equals(state.id)&&state.lease==lease
                        &&state.spec==lease.step()&&valid(actor,state,level.getGameTime()));
    }
    private static boolean canStartTimed(LivingEntity actor,String id){
        var states=ACTIVE.getOrDefault(actor,List.of());
        return states.size()+PowerOperations.activeCount(actor)<4&&activeCount()<512
                &&states.stream().noneMatch(state->state.id.equals(id));
    }
    private static boolean timedWithLease(LivingEntity actor,String id,PowerCatalog.Step spec,List<LivingEntity> summons,
            List<DebuffLease> debuffs,PowerEngine.StepLease lease){
        return timedWithLease(actor,id,spec,summons,debuffs,lease,null);
    }
    private static boolean timedWithLease(LivingEntity actor,String id,PowerCatalog.Step spec,List<LivingEntity> summons,
            List<DebuffLease> debuffs,PowerEngine.StepLease lease,NativeCastCommits.Receipt summonReceipt){
        if(!lease.valid(actor)||!canStartTimed(actor,id))return false;
        List<Active> states=ACTIVE.computeIfAbsent(actor,key->new ArrayList<>());
        int style=switch(spec.type()){case BARRIER->PowerEffectEntity.DOME;case TRANSFORMATION->PowerEffectEntity.FORM;case DOMAIN->spec.text("mode","").equals("shrine")?PowerEffectEntity.SHRINE:PowerEffectEntity.VORTEX;default->PowerEffectEntity.SIGIL;};
        int duration=Math.max(1,Math.min(1200,spec.integer("duration_ticks",100)));
        var effect=spec.type()==PowerCatalog.Operator.DEBUFF?null:PowerEffectEntity.spawn(actor,lease.abilityId(),style,actor.position(),actor.position().add(0,2,0),(float)spec.number("radius",2),duration);
        if(effect!=null)effect.follow().mode(spec.text("mode",""));
        var state=new Active(actor,id,spec,actor.level().getGameTime()+duration,(ServerLevel)actor.level(),summons,effect,lease,debuffs,summonReceipt);
        states.add(state);
        boolean originalPaidOwner=Set.of(MonarchTechniques.FROST_DOMAIN,MonarchTechniques.FROST_MANIFESTATION,
                MonarchTechniques.IRON_REBUKE,MonarchTechniques.IRON_MANIFESTATION).contains(lease.abilityId());
        boolean sharedPlayerManifestation=actor instanceof ServerPlayer&&spec.type()==PowerCatalog.Operator.TRANSFORMATION
                &&Set.of(MonarchTechniques.DESTRUCTION_MANIFESTATION,MonarchTechniques.FROST_MANIFESTATION,
                    MonarchTechniques.EVOLUTION_MANIFESTATION,MonarchTechniques.PLAGUE_MANIFESTATION,
                    MonarchTechniques.IRON_MANIFESTATION,MonarchTechniques.CREATION_MANIFESTATION,
                    MonarchTechniques.VOID_MANIFESTATION).contains(lease.abilityId());
        if(originalPaidOwner||sharedPlayerManifestation){
            NativeCastCommits.afterCommit(actor,lease,receipt->{
                // Preserve the existing Frost/Iron native owners. The added
                // shared Player melee sources require this original positive
                // mana receipt, never merely an active transformation flag.
                if(paid(actor,lease,receipt)&&(originalPaidOwner||receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA)
                        &&ACTIVE.get(actor)==states&&states.contains(state)
                        &&valid(actor,state,actor.level().getGameTime())){
                    state.nativePaid=true;
                    if(!state.protectiveIndexed&&(state.ironDefense!=null
                            ||state.frostState!=null&&MonarchTechniques.FROST_DOMAIN.equals(lease.abilityId()))){
                        state.protectiveIndexed=true;protectiveSources++;
                    }
                    if(state.frostState!=null)state.frostState.paidCommit(receipt);
                }
            });
        }
        return true;
    }
    public static boolean buff(LivingEntity actor,String id,PowerCatalog.Step spec){
        if(spec==null||(spec.type()!=PowerCatalog.Operator.BUFF&&spec.type()!=PowerCatalog.Operator.TRANSFORMATION))return false;
        if(!timed(actor,id,spec,new ArrayList<>()))return false;
        var lease=ACTIVE.get(actor).stream().filter(state->state.id.equals(id)).findFirst().orElseThrow().lease;
        var traits=MonarchLineages.traits(actor,lease.abilityId());
        ResourceLocation key=ResourceLocation.fromNamespaceAndPath("huntersgates",id);
        for(var entry:Map.of(Attributes.MOVEMENT_SPEED,spec.number("movement_speed",0)+traits.movement(),Attributes.ATTACK_DAMAGE,spec.number("attack_damage",0)+traits.attack(),Attributes.SCALE,spec.type()==PowerCatalog.Operator.TRANSFORMATION?spec.number("scale",spec.number("radius",1))-1:0,Attributes.ARMOR,spec.number("armor",0)+traits.armor(),Attributes.ATTACK_SPEED,spec.number("attack_speed",0),Attributes.KNOCKBACK_RESISTANCE,Math.min(1,spec.number("knockback_resistance",0)+traits.knockback())).entrySet()){
            var attribute=actor.getAttribute(entry.getKey());if(attribute!=null){attribute.removeModifier(key);if(entry.getValue()!=0)attribute.addTransientModifier(new AttributeModifier(key,entry.getValue(),entry.getKey()==Attributes.ARMOR||entry.getKey()==Attributes.KNOCKBACK_RESISTANCE?AttributeModifier.Operation.ADD_VALUE:AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));}
        }
        if(spec.integer("slow_falling",0)>0)applyStatus(actor,actor,new MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING,spec.integer("duration_ticks",160)),lease);
        if(spec.integer("resistance",0)>0)applyStatus(actor,actor,new MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,spec.integer("duration_ticks",160),Math.min(3,spec.integer("resistance",1)-1)),lease);
        com.huntersandgates.tournament.TournamentSuppression.maintain(actor);
        return true;
    }
    private static boolean debuff(LivingEntity actor,String id,PowerCatalog.Step spec){
        var targets=targets(actor,spec.number("range",12));if(targets.isEmpty())return false;
        var key=ResourceLocation.tryParse(spec.text("effect","minecraft:slowness"));if(key==null)return false;
        var effect=BuiltInRegistries.MOB_EFFECT.getHolder(key);if(effect.isEmpty())return false;
        var target=targets.getFirst();
        // Existing potions belong to their original source. Do not overwrite them just to create a lease.
        if(target.hasEffect(effect.get()))return false;
        var applied=new MobEffectInstance(effect.get(),Math.min(1200,spec.integer("duration_ticks",100)),Math.min(4,spec.integer("amplifier",0)));
        if(!target.addEffect(applied,actor)||target.getEffect(effect.get())!=applied)return false;
        var lease=new DebuffLease(target,applied);
        if(timed(actor,id,spec,new ArrayList<>(),List.of(lease)))return true;
        cleanupDebuff(lease);return false;
    }
    public static boolean area(LivingEntity actor,PowerCatalog.Step spec,Vec3 origin){
        return area(actor,PowerCombat.abilityForStep(actor,spec),spec,origin);
    }
    public static boolean area(LivingEntity actor,String id,PowerCatalog.Step spec,Vec3 origin){
        var lease=PowerEngine.lease(actor,id,spec);
        return area(actor,spec,origin,lease);
    }
    public static boolean deferredArea(LivingEntity actor,PowerCatalog.Step spec,Vec3 origin,PowerEngine.StepLease lease){
        return spec.type()==PowerCatalog.Operator.AREA_ATTACK&&area(actor,spec,origin,lease);
    }
    private static boolean area(LivingEntity actor,PowerCatalog.Step spec,Vec3 origin,PowerEngine.StepLease lease){
        if(lease==null||!lease.permits(actor,spec)||(spec.type()!=PowerCatalog.Operator.AREA_ATTACK&&spec.type()!=PowerCatalog.Operator.DOMAIN))return false;
        if((SansAdvancedTechniqueRules.DOMINION.equals(lease.abilityId())||spec.text("mode","").equals("soul_dominion"))
                &&!ownsPaidDominion(actor,lease))return false;
        int hits=0;double radius=spec.number("radius",5);
        for(var target:targets(actor,radius).stream().limit(spec.integer("target_limit",8)).toList()){
            if(target.position().distanceToSqr(origin)>radius*radius)continue;
            if(spec.text("mode","").equals("cone")&&target.position().subtract(actor.position()).normalize().dot(PowerTargets.aim(actor))<.2)continue;
            if(spec.number("damage",3)>0&&PowerTargets.hit(actor,target,PowerEngine.damage(actor,spec.number("damage",3)),spec,lease))hits++;
            String mode=spec.text("mode","");
            if(Set.of("root","stasis","pull","suppress","confuse").contains(mode))PowerOperations.applyControl(actor,target,mode,Math.min(spec.integer("duration_ticks",100),Math.max(25,spec.integer("pulse_ticks",20)+5)),lease);
            if(spec.number("damage",3)<=0&&!spec.text("effect","").isBlank()||mode.equals("poison")||mode.equals("weakness"))PowerTargets.effects(actor,target,spec,lease);
            if(mode.equals("judgment"))PowerOperations.applyControl(actor,target,"blue_soul",Math.min(spec.integer("duration_ticks",100),spec.integer("pulse_ticks",20)+5),lease);
            if(mode.equals("soul_dominion")&&lease.abilityId().equals(SansAdvancedTechniqueRules.DOMINION))
                PowerOperations.applyControl(actor,target,mode,Math.min(spec.integer("duration_ticks",100),spec.integer("pulse_ticks",10)+5),lease);
        }
        PowerEffectEntity.spawn(actor,lease.abilityId(),PowerEffectEntity.BURST,origin.add(0,.7,0),origin.add(PowerCombat.aim(actor)),(float)radius,18);
        return hits>0;
    }
    /** A winter field keeps only its own confirmed, currently exposed targets; heat and leaving break the sequence. */
    private static void pruneWinterExposure(LivingEntity actor,Active state){
        if(!MonarchTechniques.FROST_DOMAIN.equals(state.lease.abilityId()))return;
        double radius=state.spec.number("radius",7);
        // At most eight already-tracked UUIDs; this is not an extra area scan or scheduler.
        state.frostExposure.keySet().removeIf(id->{
            var entity=state.level.getEntity(id);
            return !(entity instanceof LivingEntity target)||!target.isAlive()||target.isRemoved()||target.isOnFire()
                    ||target.distanceToSqr(actor)>radius*radius||!NativeHunterAccess.isValidTarget(actor,target)
                    ||!PowerCombat.hasLoadedLineOfSight(actor,target);
        });
    }
    private static void winterPulse(LivingEntity actor,Active state){
        if(!MonarchTechniques.FROST_DOMAIN.equals(state.lease.abilityId())||!valid(actor,state,actor.level().getGameTime()))return;
        double radius=state.spec.number("radius",7);
        var exposed=targets(actor,radius).stream().filter(target->target.distanceToSqr(actor)<=radius*radius)
                .limit(Math.min(MonarchCombatRules.FROST_TARGET_LIMIT,state.spec.integer("target_limit",8))).toList();
        var present=exposed.stream().map(Entity::getUUID).collect(java.util.stream.Collectors.toSet());
        state.frostExposure.keySet().retainAll(present);
        for(var target:exposed){
            if(!valid(actor,state,actor.level().getGameTime()))break;
            int previous=state.frostExposure.getOrDefault(target.getUUID(),0);
            boolean burning=target.isOnFire(),shatter=MonarchCombatRules.shatters(previous,burning);
            float before=target.getHealth()+target.getAbsorptionAmount();
            double damage=state.spec.number("damage",2)+(shatter?state.spec.number("amount",8):0);
            PowerTargets.hit(actor,target,PowerEngine.damage(actor,damage),state.spec,state.lease);
            boolean confirmed=target.getHealth()+target.getAbsorptionAmount()<before;
            state.frostExposure.put(target.getUUID(),MonarchCombatRules.afterFrostHit(previous,burning,confirmed));
            if(shatter&&confirmed)PowerEffectEntity.spawn(actor,state.lease.abilityId(),PowerEffectEntity.BURST,
                    target.position().add(0,.7,0),target.getEyePosition(),1.1f,12);
        }
    }
    public static boolean chain(LivingEntity actor,PowerCatalog.Step spec){
        return chain(actor,PowerCombat.abilityForStep(actor,spec),spec);
    }
    public static boolean chain(LivingEntity actor,String id,PowerCatalog.Step spec){
        if(!admitted(actor,id,spec)||spec.type()!=PowerCatalog.Operator.CHAIN)return false;
        var lease=PowerEngine.lease(actor,id,spec);if(lease==null)return false;
        List<LivingEntity> possible=targets(actor,spec.number("range",18));if(possible.isEmpty())return false;
        LivingEntity current=possible.getFirst();Vec3 previous=actor.getEyePosition();Set<UUID> hit=new HashSet<>();
        if(actor instanceof net.solocraft.entity.HunterEntity hunter&&SocietyPowerAccess.isManaged(hunter)){
            current=hunter.getTarget();
            if(current==null||!possible.contains(current))return false;
        }
        for(int i=0;i<spec.integer("jumps",3)&&current!=null;i++){
            if(!lease.valid(actor))break;
            hit.add(current.getUUID());PowerEffectEntity.spawn(actor,lease.abilityId(),PowerEffectEntity.ARC,previous,current.getEyePosition(),.08f,8);
            PowerTargets.hit(actor,current,(float)(PowerEngine.damage(actor,spec.number("damage",5))*Math.max(0,1-i*spec.number("falloff",.2))),spec,lease);
            LivingEntity origin=current;previous=current.getEyePosition();
            current=possible.stream().filter(t->!hit.contains(t.getUUID())&&t.distanceTo(origin)<=spec.number("jump_range",4)&&PowerCombat.hasLoadedLineOfSight(origin,t)).findFirst().orElse(null);
        }
        return true;
    }
    private static List<LivingEntity> targets(LivingEntity actor,double range){
        return actor.level().getEntitiesOfClass(LivingEntity.class,actor.getBoundingBox().inflate(range),
                t->NativeHunterAccess.isValidTarget(actor,t)&&PowerCombat.hasLoadedLineOfSight(actor,t))
                .stream().sorted(Comparator.comparingDouble(actor::distanceToSqr)).toList();
    }
    public static boolean teleport(LivingEntity actor,double range){
        if(actor instanceof net.solocraft.entity.HunterEntity){
            for(var ability:PowerCatalog.get().abilities().values())for(var step:ability.steps()){
                if(step.type()==PowerCatalog.Operator.TELEPORT&&step.number("range",6)==range
                        &&PowerCombat.canUseStep(actor,ability.id(),step))return teleport(actor,ability.id(),step);
            }
            return false;
        }
        return teleportUnchecked(actor,range,PowerEngine.currentAbility(actor),null);
    }
    public static boolean teleport(LivingEntity actor,String id,PowerCatalog.Step spec){
        if(!admitted(actor,id,spec)||spec.type()!=PowerCatalog.Operator.TELEPORT)return false;
        return teleport(actor,PowerEngine.lease(actor,id,spec));
    }
    public static boolean teleport(LivingEntity actor,PowerEngine.StepLease lease){
        if(lease==null||!lease.valid(actor)||(lease.step().type()!=PowerCatalog.Operator.TELEPORT&&lease.step().type()!=PowerCatalog.Operator.PORTAL))return false;
        if(actor instanceof net.solocraft.entity.HunterEntity hunter&&SocietyPowerAccess.isManaged(hunter)&&!SocietyPowerAccess.mayAdvance(hunter))return false;
        var start=actor.position();boolean moved=teleportUnchecked(actor,lease.step().number("range",6),lease.abilityId(),lease);
        if(moved)com.huntersandgates.progression.PowerMasteryEvents.teleported(actor,start,actor.position(),lease);return moved;
    }
    private static boolean teleportUnchecked(LivingEntity actor,double range,String abilityId,PowerEngine.StepLease lease){
        if(!(actor.level() instanceof ServerLevel)||!Double.isFinite(range)||range<=0||range>64)return false;
        if(actor instanceof ServerPlayer p&&range==6)return PowerCombat.shortcut(p,lease);
        ServerLevel level=(ServerLevel)actor.level();
        Vec3 direction=actor instanceof net.solocraft.entity.HunterEntity hunter&&SocietyPowerAccess.isManaged(hunter)
                ?PowerCombat.aim(actor):actor.getLookAngle();
        Vec3 aim=direction.multiply(1,0,1).normalize();if(aim.lengthSqr()<.01)return false;
        Vec3 allowed=PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),actor.getEyePosition().add(aim.scale(range)));
        for(double distance=Math.min(range,actor.getEyePosition().distanceTo(allowed)-.4);distance>=1;distance-=.5){
            Vec3 dest=actor.position().add(aim.scale(distance));BlockPos feet=BlockPos.containing(dest);AABB body=actor.getBoundingBox().move(dest.subtract(actor.position()));
            if(!PowerCombat.isLoadedAndUnobstructed(level,actor,body)||!level.hasChunkAt(feet.below()))continue;
            if(!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP)||level.containsAnyLiquid(body))continue;
            if(com.huntersandgates.families.sans.SansSpatialFields.blocksTeleport(actor,actor,dest,lease))return false;
            Vec3 start=actor.position();
            if(actor instanceof ServerPlayer p)p.connection.teleport(dest.x,dest.y,dest.z,p.getYRot(),p.getXRot());else actor.teleportTo(dest.x,dest.y,dest.z);
            PowerEffectEntity.spawn(actor,abilityId,PowerEffectEntity.PORTAL,start,start.add(0,2,0),1,25);
            PowerEffectEntity.spawn(actor,abilityId,PowerEffectEntity.PORTAL,dest,dest.add(0,2,0),1,25);
            actor.setDeltaMovement(Vec3.ZERO);actor.fallDistance=0;return true;
        }
        return false;
    }
    private static boolean summon(LivingEntity actor,String id,PowerCatalog.Step spec){
        var lease=PowerEngine.lease(actor,id,spec);if(lease==null||!lease.valid(actor))return false;
        if(!com.huntersandgates.tournament.TournamentSuppression.allowSummons(actor,Math.min(4,spec.integer("count",1))))return false;
        if(!canStartTimed(actor,id))return false;
        boolean roster=MonarchRetainers.source(lease.abilityId());
        var deployments=roster?MonarchRetainers.plan(actor,lease,spec.integer("count",1)):List.<MonarchRetainers.Deployment>of();
        if(roster&&deployments.isEmpty())return false;
        var material=MonarchTechniques.CREATION_CONSTRUCT.equals(lease.abilityId())?MonarchMaterials.quote(actor,MonarchMaterials.CONSTRUCT_IRON):Optional.<MonarchMaterials.Payment>empty();
        if(MonarchTechniques.CREATION_CONSTRUCT.equals(lease.abilityId())&&(material.isEmpty()||!material.get().ready()))return false;
        ServerLevel level=(ServerLevel)actor.level();List<PreparedSummon> prepared=new ArrayList<>();
        for(int i=0;i<Math.min(4,roster?deployments.size():spec.integer("count",1));i++){
            var deployment=roster?deployments.get(i):null;
            String type=deployment==null?spec.text("entity","minecraft:wolf"):deployment.entityType();
            boolean safe=Set.of("minecraft:wolf","minecraft:iron_golem","minecraft:skeleton","minecraft:phantom","minecraft:allay","minecraft:armor_stand","huntersgates:power_summon").contains(type)
                    ||deployment!=null&&Set.of("minecraft:polar_bear","huntersgates:young_dragon").contains(type)
                    ||MonarchTechniques.PLAGUE_BROOD.equals(lease.abilityId())&&type.equals("minecraft:cave_spider");
            if(!safe)continue;
            Vec3 pos=actor.position().add(actor.getLookAngle().multiply(1,0,1).normalize().scale(2)).add(i,0,0);
            EntityType<?> entityType=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(type));Entity entity=entityType.create(level);
            if(!(entity instanceof LivingEntity living))continue;
            if(living instanceof com.huntersandgates.entity.PowerSummonEntity creature&&!creature.bind(actor,id,spec)){creature.discard();continue;}
            if(living instanceof com.huntersandgates.entity.PowerSummonEntity creature)creature.variant(i);
            living.setPos(pos);living.setYRot(actor.getYRot());living.setYHeadRot(actor.getYHeadRot());if(living instanceof TamableAnimal pet){pet.setOwnerUUID(actor.getUUID());pet.setTame(true,false);}
            if(living instanceof Mob mob){mob.setNoAi(true);mob.setPersistenceRequired();}
            if(type.equals("minecraft:phantom")||type.equals("minecraft:allay"))living.setNoGravity(true);
            if(living instanceof net.minecraft.world.entity.decoration.ArmorStand puppet)puppet.setShowArms(true);
            if(MonarchTechniques.requiredIdentity(lease.abilityId()).isPresent()&&living.getAttribute(Attributes.MAX_HEALTH)!=null){
                double refinement=MonarchTechniques.CREATION_CONSTRUCT.equals(lease.abilityId())
                        &&MonarchResearch.has(actor,MonarchResearch.CREATION_BLUEPRINT)?16:0;
                living.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.clamp(spec.number("health",32)+refinement,1,64));living.setHealth(living.getMaxHealth());
            }
            if(!PowerCombat.isLoadedAndUnobstructed(level,living,living.getBoundingBox())){living.discard();continue;}
            if(!markTemporarySummon(actor,living)){living.discard();continue;}
            living.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE,1200),actor);
            prepared.add(new PreparedSummon(living,deployment));
        }
        if(prepared.isEmpty())return false;
        if(MonarchTechniques.requiredIdentity(lease.abilityId()).isPresent()){
            boolean staged=NativeCastCommits.afterCommit(actor,lease,receipt->{
                if(!paid(actor,lease,receipt)||!canStartTimed(actor,id)||material.isPresent()&&!material.get().spend()){
                    prepared.forEach(p->p.body().discard());return;
                }
                admitSummons(actor,id,spec,lease,prepared,receipt);
            });
            if(!staged)prepared.forEach(p->p.body().discard());
            return staged;
        }
        return admitSummons(actor,id,spec,lease,prepared,null);
    }
    private record PreparedSummon(LivingEntity body,MonarchRetainers.Deployment deployment) {}
    private static boolean paid(LivingEntity actor,PowerEngine.StepLease lease,NativeCastCommits.Receipt receipt){
        return actor!=null&&lease!=null&&receipt!=null&&receipt.actorId().equals(actor.getUUID())
                &&receipt.level()==actor.level()&&receipt.abilityId().equals(lease.abilityId())
                &&receipt.eventId().equals(lease.nativeCastIdentity())&&receipt.paidAmount()>0&&!receipt.borrowed()
                &&receipt.tick()==actor.level().getGameTime()&&lease.valid(actor);
    }
    private static boolean admitSummons(LivingEntity actor,String id,PowerCatalog.Step spec,PowerEngine.StepLease lease,
            List<PreparedSummon> prepared,NativeCastCommits.Receipt receipt){
        ServerLevel level=(ServerLevel)actor.level();List<LivingEntity> created=new ArrayList<>();
        for(var candidate:prepared){
            var living=candidate.body();
            if(!lease.valid(actor)||!canStartTimed(actor,id)||living.isRemoved()||living.level()!=level
                    ||!PowerCombat.isLoadedAndUnobstructed(level,living,living.getBoundingBox())
                    ||candidate.deployment()!=null&&!MonarchRetainers.bind(actor,lease,living,candidate.deployment())){
                living.discard();continue;
            }
            if(level.addFreshEntity(living)&&!living.isRemoved()){
                com.huntersandgates.tournament.TournamentSuppression.inheritSummonLimit(actor,living);
                created.add(living);
            }else living.discard();
        }
        if(!created.isEmpty()&&timedWithLease(actor,id,spec,created,List.of(),lease,receipt))return true;
        prepared.forEach(p->p.body().discard());MonarchRetainers.release(actor,lease);return false;
    }
    @SubscribeEvent public static void join(EntityJoinLevelEvent event){
        // Vanilla mobs may be saved before server shutdown. They must never become permanent pets.
        if(!event.getLevel().isClientSide&&event.getEntity().getPersistentData().getBoolean("huntersgates_temporary_summon")
                &&(event.loadedFromDisk()||!SUMMON_SESSION.equals(event.getEntity().getPersistentData().getString("huntersgates_summon_session")))){
            event.setCanceled(true);event.getEntity().discard();
        }
    }
    @SubscribeEvent public static void damage(LivingIncomingDamageEvent event){
        if(REFLECTING.get()||event.isCanceled()||!Float.isFinite(event.getAmount())||event.getAmount()<=0)return;
        if(!IronDefense.countering())protectWithMonarchSource(event);
        if(event.getAmount()<=0)return;
        var actor=event.getEntity();var states=ACTIVE.get(actor);if(states==null)return;
        for(Active state:List.copyOf(states))if(valid(actor,state,actor.level().getGameTime())
                &&(state.spec.type()==PowerCatalog.Operator.BARRIER||state.spec.type()==PowerCatalog.Operator.AUTOMATIC_DEFENSE)){
            boolean iron=MonarchTechniques.IRON_REBUKE.equals(state.lease.abilityId());
            float blocked=iron?MonarchCombatRules.block(event.getAmount(),state.ironReserve)
                    :(float)Math.min(event.getAmount(),state.spec.number("capacity",8));
            if(iron&&blocked<=0)continue;
            if(state.spec.text("mode","").equals("adaptation")){
                String type=event.getSource().getMsgId();state.repeatedHits=type.equals(state.damageType)?Math.min(5,state.repeatedHits+1):0;state.damageType=type;
                blocked=(float)Math.min(event.getAmount(),blocked+event.getAmount()*Math.min(.6,state.repeatedHits*.1));
            }
            float absorbed=iron&&state.nativePaid&&state.ironDefense!=null
                    ?state.ironDefense.guard(event.getSource(),event.getAmount(),blocked):blocked;
            // Read ownership while the final charge is live, then spend it
            // before invoking the damage event, counters or reflection.
            if(iron)state.ironReserve=Math.max(0,state.ironReserve-blocked);
            event.setAmount(Math.max(0,event.getAmount()-absorbed));
            if(event.getSource().getEntity() instanceof LivingEntity attacker){
                com.huntersandgates.progression.PowerMasteryEvents.defended(actor,attacker,state.lease,com.huntersandgates.progression.MasteryEvidence.Kind.GUARD,blocked);
                if(state.ironDefense!=null)state.ironDefense.defended(attacker,blocked,false);
            }
            if(state.spec.text("mode","").equals("mana_absorption")&&event.getSource().getEntity() instanceof LivingEntity enemy&&NativeHunterAccess.isValidTarget(actor,enemy))PowerOperations.restoreMana(actor,blocked*.25);
            if(state.spec.text("mode","").equals("kinetic_guard")&&blocked>0
                    &&event.getSource().getEntity() instanceof LivingEntity attacker&&NativeHunterAccess.isValidTarget(actor,attacker))PowerCombat.recordGuard(actor,blocked);
            if(event.getSource().getEntity() instanceof LivingEntity attacker&&state.spec.number("reflection",0)>0&&NativeHunterAccess.isValidTarget(actor,attacker)
                    &&(!iron||actor.distanceToSqr(attacker)<=Math.pow(state.spec.number("range",5),2)&&PowerCombat.hasLoadedLineOfSight(actor,attacker))){
                try{REFLECTING.set(true);NativeHunterAccess.hurt(actor,attacker,(float)(blocked*Math.min(1,state.spec.number("reflection",0))));}finally{REFLECTING.set(false);}
                PowerTargets.effects(actor,attacker,state.spec,state.lease);
            }
            break;
        }
    }
    /** At most eight nearby active owners and one external intercession per incoming hit. */
    private static void protectWithMonarchSource(LivingIncomingDamageEvent event){
        if(protectiveSources==0)return;
        var patient=event.getEntity();
        if(!(patient.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!(event.getSource().getEntity() instanceof LivingEntity attacker))return;
        var owners=new ArrayList<LivingEntity>();
        if(hasProtectionSource(patient))owners.add(patient);
        // Include a retained bastion's anchored seven-block area while its caster remains within the pillar leash.
        level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(LivingEntity.class),
                patient.getBoundingBox().inflate(24),owner->owner!=patient&&owner.isAlive()
                        &&patient.distanceToSqr(owner)<=576&&hasProtectionSource(owner),owners,8);
        owners.sort(Comparator.comparingDouble(patient::distanceToSqr));
        for(var owner:owners)for(var state:List.copyOf(ACTIVE.getOrDefault(owner,List.of()))){
            if(!state.nativePaid||!valid(owner,state,level.getGameTime()))continue;
            float blocked=state.frostState==null?0:state.frostState.intercept(patient,event.getSource(),event.getAmount());
            if(Float.isFinite(blocked)&&blocked>0){
                event.setAmount(Math.max(0,event.getAmount()-Math.min(blocked,event.getAmount())));
                return;
            }
            if(owner==patient||state.ironDefense==null)continue;
            blocked=state.ironDefense.protection(patient,event.getSource(),event.getAmount(),state.ironReserve);
            if(!Float.isFinite(blocked)||blocked<=0)continue;
            blocked=(float)Math.min(Math.min(blocked,event.getAmount()),state.ironReserve);
            if(blocked<=0)continue;
            state.ironReserve=Math.max(0,state.ironReserve-blocked);
            event.setAmount(Math.max(0,event.getAmount()-blocked));
            if(!patient.getPersistentData().getBoolean("huntersgates_temporary_summon"))
                PowerMasteryEvents.defended(owner,attacker,state.lease,
                        com.huntersandgates.progression.MasteryEvidence.Kind.ALLY_PROTECTION,blocked);
            state.ironDefense.defended(attacker,blocked,true);
            return;
        }
    }
    private static boolean hasProtectionSource(LivingEntity actor){
        return ACTIVE.getOrDefault(actor,List.of()).stream().anyMatch(state->state.protectiveIndexed);
    }
    @SubscribeEvent public static void nativeMeleeCounter(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event){
        if(REFLECTING.get()||IronDefense.countering()||event.getNewDamage()<=0
                ||!(event.getSource().getEntity() instanceof LivingEntity actor)
                ||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        for(var state:List.copyOf(ACTIVE.getOrDefault(actor,List.of())))
            if(state.ironDefense!=null&&state.nativePaid&&valid(actor,state,level.getGameTime()))state.ironDefense.melee(event);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        refreshStatuses(null);
        retryRetiring(event.getServer());
        for(var entry:List.copyOf(ACTIVE.entrySet())){
            LivingEntity actor=entry.getKey();var states=entry.getValue();long now=actor.level().getGameTime();
            for(var state:List.copyOf(states)){
                if(ACTIVE.get(actor)!=states)break;
                if(!valid(actor,state,now)){states.remove(state);cleanup(actor,state);continue;}
                pruneWinterExposure(actor,state);
                if(state.monarchField!=null)state.monarchField.tick();
                if(state.frostState!=null)state.frostState.tick();
                if(state.ironDefense!=null)state.ironDefense.tick();
                int pulse=Math.max(10,state.spec.integer("pulse_ticks",20));
                tickSummons(actor,state);
                if(now%pulse==0&&valid(actor,state,now)){
                    if(state.spec.type()==PowerCatalog.Operator.DOMAIN){
                        if(MonarchTechniques.FROST_DOMAIN.equals(state.lease.abilityId()))winterPulse(actor,state);
                        else if(state.monarchField!=null)state.monarchField.pulse();
                        else area(actor,state.spec,actor.position(),state.lease);
                    }
                    if(state.spec.type()==PowerCatalog.Operator.AURA){
                        if(state.monarchField!=null){state.monarchField.pulse();continue;}
                        double heal=state.spec.number("heal",0);
                        for(var ally:PowerTargets.allies(actor,state.spec.number("radius",5))){
                            if(!state.lease.valid(actor))break;
                            if(heal>0){float before=ally.getHealth();ally.heal((float)Math.min(8,heal));com.huntersandgates.progression.PowerMasteryEvents.healed(actor,ally,state.lease,ally.getHealth()-before);}if(state.spec.integer("cleanse",0)>0)PowerTargets.cleanse(ally);
                        }
                    }
                    if(state.spec.type()==PowerCatalog.Operator.TRANSFORMATION&&state.spec.number("heal",0)>0){float before=actor.getHealth();actor.heal((float)Math.min(8,state.spec.number("heal",0)));com.huntersandgates.progression.PowerMasteryEvents.healed(actor,actor,state.lease,actor.getHealth()-before);}
                }
            }
            if(states.isEmpty())ACTIVE.remove(actor,states);
        }
    }
    private static void tickSummons(LivingEntity actor,Active state){
        if(state.summons.isEmpty())return;
        String mode=state.spec.text("mode","");
        for(var pet:state.summons){
            if(!pet.isAlive()||pet.isRemoved()){state.summonIntelligence.retire(pet.getUUID());continue;}
            com.huntersandgates.tournament.TournamentSuppression.maintain(pet);
            pet.clearFire();
            LivingEntity target;
            boolean healer=mode.equals("healer");
            if(state.summonIntelligence.supports(pet)){
                String summonMode=healer?"healer":mode.equals("ranged")||MonarchRetainers.ranged(pet)?"ranged":mode;
                var plan=state.summonIntelligence.plan(actor,pet,PowerTargets.hostiles(actor,12,8),summonMode);
                target=plan.target();
                Vec3 delta=plan.destination().subtract(pet.position());
                if(delta.lengthSqr()>plan.stopDistanceSquared()){
                    Vec3 move=delta.normalize().scale(com.huntersandgates.tournament.TournamentSuppression.summonMovement(actor,.18));
                    if(!pet.isNoGravity())move=move.multiply(1,0,1);
                    if(OwnedSummonIntelligence.safeStep(pet,move))pet.move(MoverType.SELF,move);
                }
                // NoAI summons have no ticking LookControl. The paid owner turns reviewed bodies gradually.
                Vec3 look=plan.lookAt().subtract(pet.getEyePosition());
                if(look.lengthSqr()>.001){
                    float yaw=(float)Math.toDegrees(Math.atan2(-look.x,look.z));
                    float pitch=(float)-Math.toDegrees(Math.atan2(look.y,Math.hypot(look.x,look.z)));
                    pet.setYRot(net.minecraft.util.Mth.approachDegrees(pet.getYRot(),yaw,20));
                    pet.setYHeadRot(pet.getYRot());
                    pet.setXRot(net.minecraft.util.Mth.approachDegrees(pet.getXRot(),pitch,15));
                }
                if(pet instanceof Mob mob)mob.setAggressive(target!=null);
            }else{
                // Newer Monarch/model-specific bodies retain their existing paid controller until reviewed.
                target=PowerTargets.hostiles(actor,12,8).stream().filter(t->t.distanceToSqr(pet)<100&&PowerCombat.hasLoadedLineOfSight(pet,t)).findFirst().orElse(null);
                Vec3 goal=target!=null&&!healer?target.position():actor.position().add(1,0,1);
                Vec3 delta=goal.subtract(pet.position());
                if(pet instanceof com.huntersandgates.entity.PowerSummonEntity creature){
                    creature.commanded(delta.lengthSqr()>3,false);
                    Vec3 facing=goal.subtract(pet.position());float yaw=(float)Math.toDegrees(Math.atan2(-facing.x,facing.z));pet.setYRot(yaw);creature.yBodyRot=yaw;creature.yHeadRot=yaw;
                }
                if(delta.lengthSqr()>3){Vec3 move=delta.normalize().scale(com.huntersandgates.tournament.TournamentSuppression.summonMovement(actor,.18));if(!pet.isNoGravity())move=move.multiply(1,0,1);if(PowerCombat.isLoadedAndUnobstructed(state.level,pet,pet.getBoundingBox().move(move)))pet.move(MoverType.SELF,move);}
                if(pet instanceof Mob mob){mob.setAggressive(target!=null);mob.getLookControl().setLookAt(target!=null?target:actor,30,30);}
            }
            if(actor.level().getGameTime()%20!=0)continue;
            if(healer){
                var patient=PowerTargets.allies(actor,6).stream().filter(a->a.getHealth()<a.getMaxHealth()).min(Comparator.comparingDouble(a->a.getHealth()/Math.max(1,a.getMaxHealth()))).orElse(null);
                if(patient!=null){float before=patient.getHealth();patient.heal((float)Math.min(2,state.spec.number("heal",1)));com.huntersandgates.progression.PowerMasteryEvents.healed(actor,patient,state.lease,patient.getHealth()-before);PowerEffectEntity.spawn(actor,state.lease.abilityId(),PowerEffectEntity.TETHER,pet.getEyePosition(),patient.getEyePosition(),.08f,15);if(pet instanceof com.huntersandgates.entity.PowerSummonEntity creature)creature.commanded(false,true);}
            }
            else if(target!=null){
                boolean ranged=state.spec.text("mode","").equals("ranged")||MonarchRetainers.ranged(pet);
                if(ranged||pet.distanceToSqr(target)<6){
                    pet.swing(net.minecraft.world.InteractionHand.MAIN_HAND);float before=target.getHealth()+target.getAbsorptionAmount();
                    double refinement=MonarchTechniques.CREATION_CONSTRUCT.equals(state.lease.abilityId())
                            &&MonarchResearch.has(actor,MonarchResearch.CREATION_BLUEPRINT)?2:0;
                    PowerTargets.hit(actor,target,PowerEngine.damage(actor,state.spec.number("damage",3)+refinement),state.spec,state.lease);
                    float actual=Math.max(0,before-target.getHealth()-target.getAbsorptionAmount());
                    if(actual>0&&state.lease.valid(actor)&&MonarchTechniques.PLAGUE_BROOD.equals(state.lease.abilityId())
                            &&MonarchResearch.has(actor,MonarchResearch.PLAGUE_ORGANISMS)){
                        float health=actor.getHealth();actor.heal(Math.min(1,actual*.1f));
                        com.huntersandgates.progression.PowerMasteryEvents.healed(actor,actor,state.lease,actor.getHealth()-health);
                    }
                    if(pet instanceof com.huntersandgates.entity.PowerSummonEntity creature)creature.commanded(false,true);
                    PowerEffectEntity.spawn(actor,state.lease.abilityId(),ranged?PowerEffectEntity.ARC:PowerEffectEntity.SLASH,pet.getEyePosition(),target.getEyePosition(),.1f,12);
                }
            }
            if(mode.equals("puppet"))PowerEffectEntity.spawn(actor,state.lease.abilityId(),PowerEffectEntity.TETHER,actor.getEyePosition(),pet.getEyePosition(),.04f,25);
        }
    }
    @SubscribeEvent public static void drops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event){if(event.getEntity().getPersistentData().getBoolean("huntersgates_temporary_summon"))event.setCanceled(true);}
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void defeatedSummon(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event){
        if(!event.getEntity().level().isClientSide&&event.getEntity().getPersistentData().getBoolean("huntersgates_temporary_summon")){
            // Defeated constructs disappear before native/addon death rewards.
            // Cancelling only vanilla XP drops would leave custom progression payouts.
            for(var states:ACTIVE.values())for(var state:states)state.summonIntelligence.retire(event.getEntity().getUUID());
            event.setCanceled(true);event.getEntity().discard();
        }
    }
    @SubscribeEvent public static void experience(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent event){if(event.getEntity().getPersistentData().getBoolean("huntersgates_temporary_summon"))event.setDroppedExperience(0);}
    /** Retire this owner's family through the original native cleanup. A
     * removal veto stays PENDING; neither a tick nor a callback may convert it
     * into migration readiness. Other owners/families and incoming effects
     * keep their original source ownership. */
    public static StatusRelease retireFamily(LivingEntity actor,PowerFamily family){
        if(actor==null||family==null||!(actor.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread()||PowerCombat.familyAdmissionOpen(actor,family))
            throw new IllegalStateException("Runtime cleanup requires held family retirement");
        boolean found=false;
        var states=ACTIVE.get(actor);
        if(states!=null)for(var state:List.copyOf(states))if(state.lease.family().equals(family)){
            found=true;
            var pending=RETIRING.computeIfAbsent(actor,key->new ArrayList<>());
            if(!pending.contains(state))pending.add(state);
            states.remove(state);
        }
        if(states!=null&&states.isEmpty())ACTIVE.remove(actor,states);
        boolean pending=false;
        RuntimeException failure=null;
        for(var status:List.copyOf(STATUSES.getOrDefault(actor,List.of())))if(status.lease.family().equals(family)){
            found=true;
            try{if(!settleStatus(actor,status))pending=true;}
            catch(RuntimeException ex){pending=true;if(failure==null)failure=new IllegalStateException("Original native status settlement remains pending");failure.addSuppressed(ex);}
        }
        try{if(!settleRetiring(actor,family))pending=true;}
        catch(RuntimeException ex){pending=true;if(failure==null)failure=ex;else failure.addSuppressed(ex);}
        if(failure!=null)throw failure;
        return pending?StatusRelease.PENDING:found?StatusRelease.RELEASED:StatusRelease.NONE;
    }
    private static boolean settleRetiring(LivingEntity actor,PowerFamily family){
        var states=RETIRING.get(actor);if(states==null)return true;
        RuntimeException failure=null;boolean settled=true;
        for(var state:List.copyOf(states))if(family==null||state.lease.family().equals(family))try{
            if(cleanup(actor,state))states.remove(state);else settled=false;
        }catch(RuntimeException ex){settled=false;if(failure==null)failure=new IllegalStateException("Original native runtime settlement remains pending");failure.addSuppressed(ex);}
        if(states.isEmpty()){RETIRING.remove(actor,states);RETIRE_RETRY.remove(actor);}
        if(failure!=null)throw failure;return settled;
    }
    private static void retryRetiring(MinecraftServer server){
        long now=server.getTickCount();
        for(var actor:List.copyOf(RETIRING.keySet()))if(actor.getServer()==server&&now>=RETIRE_RETRY.getOrDefault(actor,Long.MIN_VALUE)){
            RETIRE_RETRY.put(actor,now+10);
            try{settleRetiring(actor,null);}
            catch(RuntimeException failure){
                // Keep the actual source pending and visible instead of force
                // removing a vetoed effect or pretending cleanup completed.
                if(now%200<10)RETIRE_LOG.log(System.Logger.Level.WARNING,"Native family cleanup still pending for "+actor.getUUID(),failure);
            }
        }
    }
    public static void clear(LivingEntity actor){var states=ACTIVE.remove(actor);if(states!=null)states.forEach(state->cleanup(actor,state));retireStatuses(actor,null);PowerOperations.clear(actor);}
    public static void refreshClassSkills(ServerPlayer actor){
        if(actor==null||!actor.server.isSameThread())return;
        var states=ACTIVE.get(actor);
        if(states!=null){
            for(var state:List.copyOf(states))if(!valid(actor,state,actor.level().getGameTime())){states.remove(state);cleanup(actor,state);}
            if(states.isEmpty())ACTIVE.remove(actor,states);
        }
        for(var status:List.copyOf(STATUSES.getOrDefault(actor,List.of())))
            if(!status.granting&&(status.retired||!statusLive(actor,status)))settleStatus(actor,status);
        PowerOperations.refreshClassSkills(actor);
    }
    public static void refreshNpcPolicy(MinecraftServer server){
        for(var entry:List.copyOf(ACTIVE.entrySet())){
            var actor=entry.getKey();var states=entry.getValue();
            if(!(actor instanceof net.solocraft.entity.HunterEntity)||actor.getServer()!=server)continue;
            for(var state:List.copyOf(states))if(!valid(actor,state,actor.level().getGameTime())){states.remove(state);cleanup(actor,state);}
            if(states.isEmpty())ACTIVE.remove(actor,states);
        }
        PowerOperations.refreshNpcPolicy(server);
        refreshStatuses(server);
    }
    private static boolean valid(LivingEntity actor,Active state,long now){
        return actor.level()==state.level&&now<state.until&&state.lease.valid(actor)
                &&(!MonarchTechniques.IRON_REBUKE.equals(state.lease.abilityId())||state.ironReserve>0)
                &&(state.monarchField==null||state.monarchField.available());
    }
    private static boolean cleanup(LivingEntity actor,Active state){
        if(state.protectiveIndexed){state.protectiveIndexed=false;protectiveSources=Math.max(0,protectiveSources-1);}
        if(state.frostState!=null)state.frostState.close();
        if(state.ironDefense!=null)state.ironDefense.close();
        PowerOperations.releaseControls(actor,state.lease);
        boolean settled=retireStatuses(actor,state.lease)!=StatusRelease.PENDING;
        ResourceLocation id=ResourceLocation.fromNamespaceAndPath("huntersgates",state.id);
        for(var attribute:List.of(Attributes.MOVEMENT_SPEED,Attributes.ATTACK_DAMAGE,Attributes.SCALE,Attributes.ARMOR,Attributes.ATTACK_SPEED,Attributes.KNOCKBACK_RESISTANCE))if(actor.getAttribute(attribute)!=null)actor.getAttribute(attribute).removeModifier(id);
        if(state.effect!=null)state.effect.discard();
        state.summonIntelligence.clear();
        state.summons.forEach(Entity::discard);
        MonarchRetainers.release(actor,state.lease);
        for(var debuff:state.debuffs)if(!cleanupDebuff(debuff))settled=false;
        return settled;
    }

    /** Vanilla merges into the existing object. Preserve other sources without retaining our hidden contribution. */
    @SubscribeEvent public static void effectAdded(MobEffectEvent.Added event){
        if(event.getEntity().level().isClientSide)return;
        for(var states:ACTIVE.values())for(var state:states)for(var lease:state.debuffs){
            observeEffectAdded(lease,event);
        }
        for(var statuses:List.copyOf(STATUSES.values()))for(var status:List.copyOf(statuses))observeEffectAdded(status.effect,event);
    }
    private static void observeEffectAdded(DebuffLease lease,MobEffectEvent.Added event){
            var incomingEffect=event.getEffectInstance();
            if(lease.target!=event.getEntity()||incomingEffect==lease.restoration
                    ||!incomingEffect.getEffect().equals(lease.owned.getEffect()))return;
            if(incomingEffect==lease.owned){
                if(lease.tracked&&lease.granting){
                    var old=event.getOldEffectInstance();
                    lease.carrier=old==null?lease.owned:old;lease.grantObserved=true;
                    // Applicable precedes native carrier selection. Its foreign
                    // insertion is still entirely foreign at this boundary.
                    if(old!=null){lease.external=copyEffect(old);lease.externalAt=lease.target.tickCount;lease.externalRevision++;lease.restoreCursor=-1;}
                }
                return;
            }
            if(lease.tracked){
                if(!lease.granting&&!lease.cleaning&&!lease.awaitingRestore&&lease.carrier!=event.getOldEffectInstance())return;
            }else if(lease.restoring||lease.owned!=event.getOldEffectInstance())return;
            int elapsed=Math.max(0,lease.target.tickCount-lease.externalAt);
            lease.external=ageEffect(lease.external,elapsed);
            MobEffectInstance incoming=copyEffect(event.getEffectInstance());
            if(lease.external==null)lease.external=incoming;else lease.external.update(incoming);
            lease.externalAt=lease.target.tickCount;
            lease.externalSource=event.getEffectSource();
            lease.externalRevision++;lease.restoreCursor=-1;
    }
    private static void refreshStatuses(MinecraftServer server){
        for(var actor:List.copyOf(STATUSES.keySet())){
            var statuses=STATUSES.get(actor);if(statuses==null)continue;
            if(server!=null&&actor.getServer()!=server)continue;
            for(var status:List.copyOf(statuses))if(!status.granting&&(status.retired||!statusLive(actor,status)))settleStatus(actor,status);
        }
    }

    private static MobEffectInstance copyEffect(MobEffectInstance effect){
        return effect==null?null:MobEffectInstance.load((CompoundTag)effect.save());
    }
    private static MobEffectInstance ageEffect(MobEffectInstance effect,int elapsed){
        if(effect==null)return null;
        CompoundTag aged=ageDetails((CompoundTag)effect.save(),elapsed,0);
        return aged==null?null:MobEffectInstance.load(aged);
    }
    private static CompoundTag ageDetails(CompoundTag saved,int elapsed,int depth){
        if(depth>256)throw new IllegalArgumentException("Effect stack exceeds native amplifier bounds");
        var aged=saved.copy();
        CompoundTag hidden=aged.contains("hidden_effect",Tag.TAG_COMPOUND)
                ?ageDetails(aged.getCompound("hidden_effect"),elapsed,depth+1):null;
        int duration=aged.getInt("duration");
        if(duration>=0)duration=Math.max(0,duration-elapsed);
        if(duration==0){
            if(hidden!=null&&aged.contains("id"))hidden.put("id",aged.get("id").copy());
            return hidden;
        }
        aged.putInt("duration",duration);
        if(hidden==null)aged.remove("hidden_effect");else aged.put("hidden_effect",hidden);
        return aged;
    }
    private static boolean cleanupDebuff(DebuffLease lease){
        if(lease.cleaning)return false;
        var current=lease.target.getEffect(lease.owned.getEffect());
        if(!lease.awaitingRestore&&(!lease.contributed||current!=lease.carrier))return true;
        lease.cleaning=true;lease.restoring=true;
        try{
            if(!lease.awaitingRestore&&current==lease.carrier){
                if(!lease.target.removeEffect(lease.owned.getEffect()))return lease.target.getEffect(lease.owned.getEffect())!=lease.carrier;
                lease.contributed=false;lease.awaitingRestore=true;lease.restoreCursor=-1;
            }
            // An unrelated replacement never authorizes removing it. While our
            // foreign-only restoration is pending, merge through native add and
            // keep the receipt if a veto still blocks an older contribution.
            current=lease.target.getEffect(lease.owned.getEffect());
            var external=ageEffect(lease.external,Math.max(0,lease.target.tickCount-lease.externalAt));
            if(external==null){lease.awaitingRestore=false;return true;}
            if(containsContribution(current,external)){lease.awaitingRestore=false;return true;}
            if(current==null){
                restoreEffect(lease,external); // An empty native slot accepts the full saved hidden chain.
            }else{
                // Native update ignores incoming hidden chains. Replay the saved
                // foreign-only layers weak-to-strong with a bounded native budget.
                var layers=effectLayers(external);
                int cursor=lease.restoreCursor<0||lease.restoreCursor>=layers.size()?layers.size()-1:lease.restoreCursor;
                int revision=lease.externalRevision;
                for(int adds=0;cursor>=0&&adds<MAX_STATUS_RESTORE_ADDS;adds++,cursor--){
                    restoreEffect(lease,layers.get(cursor));
                    if(revision!=lease.externalRevision){lease.restoreCursor=-1;break;}
                    lease.restoreCursor=cursor-1;
                }
            }
            var latest=ageEffect(lease.external,Math.max(0,lease.target.tickCount-lease.externalAt));
            boolean settled=latest==null||containsContribution(lease.target.getEffect(lease.owned.getEffect()),latest);
            if(settled)lease.awaitingRestore=false;
            return settled;
        }finally{lease.restoring=false;lease.cleaning=false;}
    }
    private static void restoreEffect(DebuffLease lease,MobEffectInstance effect){
        lease.restoration=effect;
        try{lease.target.addEffect(effect,lease.externalSource);}
        finally{lease.restoration=null;}
    }
    private static List<MobEffectInstance> effectLayers(MobEffectInstance effect){
        List<MobEffectInstance> layers=new ArrayList<>();
        CompoundTag saved=(CompoundTag)effect.save();var id=saved.get("id");
        while(true){
            if(layers.size()>=256)throw new IllegalArgumentException("Effect stack exceeds native amplifier bounds");
            var node=saved.copy();node.remove("hidden_effect");if(id!=null)node.put("id",id.copy());
            var layer=MobEffectInstance.load(node);if(layer==null)throw new IllegalArgumentException("Invalid native effect layer");layers.add(layer);
            if(!saved.contains("hidden_effect",Tag.TAG_COMPOUND))return layers;
            saved=saved.getCompound("hidden_effect");
        }
    }
    private static boolean containsContribution(MobEffectInstance current,MobEffectInstance expected){
        if(current==null)return false;
        var merged=copyEffect(current);var layers=effectLayers(expected);
        for(int index=layers.size()-1;index>=0;index--)merged.update(layers.get(index));
        return merged.save().equals(current.save());
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        for(var entry:List.copyOf(ACTIVE.entrySet()))for(var state:List.copyOf(entry.getValue()))cleanup(entry.getKey(),state);
        ACTIVE.clear();
        for(var actor:List.copyOf(RETIRING.keySet()))try{
            if(!settleRetiring(actor,null))RETIRE_LOG.log(System.Logger.Level.WARNING,"Unsettled family cleanup at shutdown for "+actor.getUUID()+"; migration must remain pending");
        }catch(RuntimeException failure){RETIRE_LOG.log(System.Logger.Level.WARNING,"Failed family cleanup at shutdown for "+actor.getUUID()+"; migration must remain pending",failure);}
        // These transient sources cannot certify durable settlement at shutdown.
        RETIRING.clear();RETIRE_RETRY.clear();
        protectiveSources=0;
        for(var actor:List.copyOf(STATUSES.keySet()))retireStatuses(actor,null);
        // A native veto cannot be force-removed or made durable by this transient owner.
        STATUSES.clear();
    }
}
