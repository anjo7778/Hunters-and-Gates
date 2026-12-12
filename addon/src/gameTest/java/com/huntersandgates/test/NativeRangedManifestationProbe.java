package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.monarch.input.MonarchInputArbiter;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.RangedJudgmentBudget;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.util.TemporaryStatBonusManager;

/** Post-claim source observation in the actual earned Job runner. No stat,
 * mana, health, AI, learned-list, certificate or cooldown writes. The one new
 * ordinary hostile is an explicit controller fixture, not a later trial. */
public final class NativeRangedManifestationProbe {
    private final ServerPlayer player;
    private final Map<String,Object> report;
    private final List<Map<String,Object>> observations=new ArrayList<>(),hits=new ArrayList<>();
    private FamilyDamageObservations.Subscription damage;
    private RangedManifestationController source;
    private RangedManifestationController.DamageBoost retainedBoost;
    private Zombie target;
    private int ticks,phase,entryTick,entryPrice,dismissedAt;
    private double beforeEntry,dismissMana;
    private int dismissCooldown;
    private boolean finished;
    private NativeRangedManifestationProbe(ServerPlayer player,Map<String,Object> report){
        this.player=Objects.requireNonNull(player);this.report=Objects.requireNonNull(report);
        check(RangedJobTrial.completedNativeJob(player),"Manifestation probe begins only after actual completed native Job and returned custody");
        check(RangedManifestationController.observe(player).isEmpty(),"No inherited or pre-funded Manifestation source");
        report.put("manifestation_paid_source_probe_passed",false);
        report.put("manifestation_probe_player_resource_writes",false);
        report.put("manifestation_probe_health_or_ai_writes",false);
        report.put("manifestation_probe_later_authority_qualification",false);
        report.put("manifestation_observations",observations);report.put("manifestation_original_paid_hits",hits);
    }
    public static NativeRangedManifestationProbe start(ServerPlayer player,Map<String,Object> report){return new NativeRangedManifestationProbe(player,report);}
    private static void check(boolean condition,String reason){if(!condition)throw new AssertionError(reason);}
    private boolean genuinelyUnaffordable(){
        var choices=RangedPreferencesStore.read(player).preferences().orElse(null);
        var runtime=RangedCombatRuntime.current(player).orElse(null);
        if(choices==null||runtime==null)return false;
        double intelligence=TemporaryStatBonusManager.effectiveIntelligence(player);
        double reserve=Math.max(choices.reserveMana(),2.0*HunterMana.cost(player,AbilityCost.LOW))
                +RangedManaForecast.estimate(runtime.manaDemands()).dueSecond();
        return RangedJudgmentBudget.quoteWorkload(new RangedJudgmentBudget.Snapshot(intelligence,HunterMana.current(player),reserve,1,0,0),
                RangedManifestationRules.WORK_WEIGHT,intelligence*RangedManifestationRules.LOW_OUTPUT,1,UncappedProgressionRules.Band.NOMINAL).isEmpty();
    }
    private boolean legitimateResourceStop(String stage){
        check(genuinelyUnaffordable(),"A source refusal must be explained by actual current native resources, not inferred success");
        report.put("manifestation_probe_result","legitimate_native_resource_denial");report.put("manifestation_probe_denial_stage",stage);
        report.put("manifestation_probe_actual_mana_at_denial",HunterMana.current(player));
        finish();return true;
    }
    public boolean tick(){
        if(finished)return true;
        ticks++;check(ticks<700,"Bounded post-Job Manifestation observation exceeded its native deadline");
        check(player.server.isSameThread()&&player.server.getPlayerList().getPlayer(player.getUUID())==player
                &&player.isAlive()&&!player.isRemoved()&&!player.isCreative()&&!player.isSpectator(),"Original live Survival native owner must remain current");
        check(RangedJobTrial.completedNativeJob(player),"Source test cannot replace the completed native Job or its custody");
        var ability=PowerCatalog.get().abilities().get(RangedManifestationRules.ROOT);
        if(phase==0){
            if(!HunterSkills.hasLearned(player,ability.name())){
                check(ticks<200,"Original periodic native learning must expose the completed Job's canonical Low root");return false;
            }
            check(RangedManifestationEligibility.available(player,ability),"Actual completed native Job must authorize Low only");
            var prepared=RangedNativeAdmission.prepare(player,ability);
            if(prepared.prepared().isEmpty()){
                if(ticks>=400)return legitimateResourceStop("entry");
                return false; // only actual native recovery can replenish this actor
            }
            var plan=prepared.prepared().orElseThrow();entryPrice=plan.nativePrice();plan.close();
            beforeEntry=HunterMana.current(player);entryTick=player.server.getTickCount();
            check(HunterAbilityRegistry.cast(player,ability.name()),"Original learned native root must accept its payable Low workload");
            check(beforeEntry-HunterMana.current(player)==entryPrice,"One exact native entry debit, with no immediate refund or extra bank");
            double after=HunterMana.current(player);
            check(!HunterAbilityRegistry.cast(player,ability.name())&&HunterMana.current(player)==after,
                    "A repeated native root cannot stack a second source or charge a rejected request");
            report.put("manifestation_entry_native_tick",entryTick);report.put("manifestation_entry_native_price",entryPrice);
            report.put("manifestation_entry_mana_before",beforeEntry);report.put("manifestation_entry_mana_after",after);
            phase=1;return false;
        }
        if(phase==1){
            var observed=RangedManifestationController.observe(player).orElse(null);
            if(observed==null){if(ticks<10)return false;return legitimateResourceStop("first_source_tick");}
            check(observed.active()&&observed.entryPaid()==entryPrice,"Only the actual paid native source contributes Low output");
            var body=player.serverLevel().getEntity(observed.source());
            check(body instanceof RangedManifestationController&&((RangedManifestationController)body).ownedBy(player),"Original native anchor identity belongs to this exact player body");
            source=(RangedManifestationController)body;
            check(player.serverLevel().getEntitiesOfClass(RangedManifestationController.class,player.getBoundingBox().inflate(4),c->c.ownedBy(player)).size()==1,
                    "The owner has exactly one active original Manifestation anchor");
            retainedBoost=PowerCombat.manifestationBoost(player,100).orElseThrow();
            check(retainedBoost.current()&&Math.abs(retainedBoost.maximumNativeDamage()-115)<1e-9,"One capped Low contribution, not a repeated multiplier");
            target=EntityType.ZOMBIE.create(player.serverLevel());check(target!=null,"Ordinary native hostile body required");
            target.setPos(player.position().add(0,0,6));
            check(!target.isNoAi()&&!target.isNoGravity()&&!target.isInvulnerable()&&!target.noPhysics,
                    "Controller fixture keeps original native AI, gravity, collision and health");
            check(player.serverLevel().addFreshEntity(target),"Original normal hostile must enter the native level");
            report.put("manifestation_probe_normal_hostile",target.getUUID().toString());
            damage=FamilyDamageObservations.open(player,()->RangedJobTrial.completedNativeJob(player),bodyTarget->bodyTarget==target,paid->{
                check(paid.current()&&paid.originalTarget()==target&&paid.entryManaPaid()>0,"Actual original paid native attack required");
                var boost=paid.manifestation().orElseThrow();
                check(boost.current()&&boost.source().equals(source.getUUID()),"The same current paid Manifestation owner must authorize this attack contribution");
                check(Math.abs(paid.submittedNativeDamageMaximum()-paid.originalAllocatedDamage()*1.15)<1e-5
                        &&paid.submittedNativeDamageMaximum()==boost.maximumNativeDamage(),"Native hit cap records exactly one Low multiplier");
                check(paid.actualHealthAndAbsorptionLost()>0,"Native hostile must actually lose health or absorption");
                check(hits.size()<8,"Bounded original paid hit evidence");
                hits.add(Map.of("native_tick",paid.nativeServerTick(),"ability",paid.abilityId(),"attack_source",paid.controller().toString(),
                        "manifestation_source",boost.source().toString(),"manifestation_paid_tick",boost.paidNativeTick(),
                        "original_allocation",paid.originalAllocatedDamage(),"submitted_maximum",paid.submittedNativeDamageMaximum(),
                        "actual_health_and_absorption_lost",paid.actualHealthAndAbsorptionLost()));
            }).orElseThrow();
            phase=2;return false;
        }
        if(phase==2){
            var observed=RangedManifestationController.observe(player).orElse(null);
            if(observed==null)return legitimateResourceStop("continuation");
            check(observed.source().equals(source.getUUID())&&observed.active(),"No second anchor can replace the original paid Low source");
            var receipts=source.continuingDebits();int previous=entryTick;
            for(var receipt:receipts){
                check(receipt.source().equals(source.getUUID())&&receipt.paidMana()>0
                        &&receipt.beforeMana()-receipt.afterMana()==receipt.paidMana(),"Each continuing native receipt proves an exact real debit");
                check(receipt.nativeTick()-previous==20,"Native upkeep occurs once per paid interval with no replay or catch-up");previous=receipt.nativeTick();
            }
            if(observations.size()<16&&ticks%10==0)observations.add(Map.of("native_tick",player.server.getTickCount(),
                    "entry_paid",observed.entryPaid(),"continuing_payments",observed.continuingPayments(),
                    "continuing_mana",observed.continuingMana(),"paid_through_tick",observed.paidThroughNativeTick(),
                    "actual_mana",HunterMana.current(player)));
            if(hits.isEmpty()&&target.isAlive()){
                var direction=target.getEyePosition().subtract(player.getEyePosition());
                float yaw=(float)Math.toDegrees(Math.atan2(direction.z,direction.x))-90;
                float pitch=(float)-Math.toDegrees(Math.atan2(direction.y,Math.hypot(direction.x,direction.z)));
                player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,player.onGround()));
                var bones=PowerCatalog.get().abilities().get("bone_barrage");
                if(AbilityCooldowns.remainingTicks(player,"huntersgates",bones.id())==0)HunterAbilityRegistry.cast(player,bones.name());
            }
            check(!hits.isEmpty()||target.isAlive(),"Unrelated native damage cannot stand in for an observed paid boosted hit");
            if(observed.continuingPayments()<2||hits.isEmpty()){
                if(ticks>=500)return legitimateResourceStop("paid_attack");return false;
            }
            retainedBoost=PowerCombat.manifestationBoost(player,100).orElseThrow();
            dismissMana=HunterMana.current(player);dismissCooldown=AbilityCooldowns.remainingTicks(player,"huntersgates",ability.id());
            RangedPlayerControls.intent(player,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.AUTHORITY,MonarchInputArbiter.Kind.TAP,1));
            check(source.isRemoved()&&RangedManifestationController.observe(player).isEmpty()&&PowerCombat.manifestationBoost(player,100).isEmpty()
                    &&!retainedBoost.current(),"Actual Authority toggle removes only its original source and invalidates retained contribution");
            check(HunterMana.current(player)==dismissMana&&AbilityCooldowns.remainingTicks(player,"huntersgates",ability.id())==dismissCooldown,
                    "Ending Low Manifestation neither refunds native mana nor rewinds recovery");
            report.put("manifestation_exact_continuing_receipts",receipts.stream().map(r->Map.of("source",r.source().toString(),
                    "native_tick",r.nativeTick(),"paid_mana",r.paidMana(),"before_mana",r.beforeMana(),"after_mana",r.afterMana())).toList());
            report.put("manifestation_single_source_nonstacking",true);report.put("manifestation_actual_boosted_paid_hit",true);
            report.put("manifestation_toggle_no_refund_or_cooldown_reset",true);dismissedAt=ticks;phase=3;return false;
        }
        check(source.isRemoved()&&PowerCombat.manifestationBoost(player,100).isEmpty(),"Retired original source cannot resume output on subsequent ticks");
        if(ticks-dismissedAt<25)return false;
        report.put("manifestation_probe_result","paid_source_passed");report.put("manifestation_paid_source_probe_passed",true);
        finish();return true;
    }
    private void finish(){
        if(damage!=null){damage.close();damage=null;}
        if(target!=null&&!target.isRemoved())target.discard();
        if(source!=null&&!source.isRemoved())RangedManifestationController.dismiss(player);
        finished=true;
    }
}
