package com.huntersandgates.families.sans;

import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.FamilyProgress;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SansV2Test {
    @Test void everyOrdinaryBlasterMatrixCombinationHasFiniteGeometryAndItsOwnEntitlement(){
        int combinations=0;
        for(var formation:SansV2BlasterMatrix.Formation.values())for(var firing:SansV2BlasterMatrix.Firing.values())for(var targeting:SansV2BlasterMatrix.Targeting.values()){
            var settings=new SansV2BlasterMatrix.Settings(formation,firing,targeting,true,true);
            assertNotNull(PowerCatalog.get().abilities().get(formation.ability));assertNotNull(PowerCatalog.get().abilities().get(firing.ability));
            assertTrue(SansV2BlasterMatrix.supports(PowerCatalog.get().abilities().get(formation.ability)),formation.name());
            assertFalse(settings.eligible(null));assertTrue(settings.charge(24)>=1&&settings.charge(24)<=400);
            assertTrue(Double.isFinite(settings.price())&&settings.price()>=1);
            for(int i=0;i<24;i++){
                var offset=com.huntersandgates.formation.FormationLayout.offset(formation.shape,i,24,6,1.25,new com.huntersandgates.formation.FormationLayout.Point(0,0,1),100);
                assertTrue(Double.isFinite(offset.lengthSquared())&&offset.lengthSquared()<=256.000001);
            }
            combinations++;
        }
        assertEquals(384,combinations);assertTrue(SansV2BlasterMatrix.NONE.eligible(null));
        assertFalse(SansV2BlasterMatrix.supports(PowerCatalog.get().abilities().get("sans_gaster_armageddon")));
        assertFalse(SansV2BlasterMatrix.supports(PowerCatalog.get().abilities().get("sans_blaster_shield")));
    }
    @Test void tenPowersPartitionEveryRetainedNativeTechniqueWithoutGrantingSiblings(){
        assertEquals(10,SansV2Powers.values().length);var seen=new HashSet<String>();
        for(var power:SansV2Powers.values())for(String id:power.techniques()){
            assertTrue(seen.add(id),id);assertNotNull(PowerCatalog.get().abilities().get(id),id);
            assertEquals(power, SansV2Powers.parent(id).orElseThrow());assertFalse(SansV2Powers.retired(id));
        }
        var nativeIds=PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals("sans")&&!SansV2Powers.retired(a.id())).map(PowerCatalog.Ability::id).collect(java.util.stream.Collectors.toSet());
        assertEquals(nativeIds,seen);assertEquals(67,seen.size());
        for(String id:List.of("sans_gaster_colossus","sans_soul_drain","sans_causality_lock")){
            assertNotNull(PowerCatalog.get().abilities().get(id),"Readable legacy identity "+id);
            assertFalse(PowerEvolution.canUse(null,PowerCatalog.get().abilities().get(id)),"Retired before every actor-specific entitlement path");
            assertTrue(SansV2Powers.parent(id).isEmpty());
        }
    }
    @Test void levelsBeyondIntegerAndLongRangeRemainFiniteAndNeverReachFreeCosts(){
        double previous=-1;
        for(double level:new double[]{100,1000,10000,1000000,Integer.MAX_VALUE,Long.MAX_VALUE,1e100,Double.MAX_VALUE}){
            double r=SansV2Scaling.refinement(level,0,0);assertTrue(Double.isFinite(r)&&r>=previous);previous=r;
            assertTrue(SansV2Scaling.efficiency(r)>0&&SansV2Scaling.efficiency(r)<=1);
            assertTrue(SansV2Scaling.ticks(60,r)>=1);assertTrue(Double.isFinite(SansV2Scaling.durability(Float.MAX_VALUE/32.0,r)));
            assertTrue(Double.isFinite(SansV2Scaling.precision(r)));assertTrue(SansV2Scaling.recovery(r)<=.20);
        }
        assertEquals(0, SansV2Scaling.refinement(Double.NaN,5,0));
        assertEquals(0, SansV2Scaling.refinement(Double.POSITIVE_INFINITY,5,0));
        assertThrows(IllegalArgumentException.class,()->SansV2Scaling.efficiency(Double.NaN));
        assertThrows(IllegalArgumentException.class,()->SansV2Scaling.ticks(0,1));
        assertTrue(SansV2Scaling.refinement(100,5,1e100)>SansV2Scaling.refinement(100,5,1e20));
    }
    @Test void finisherNeedsItsOwnKarmaVulnerabilityAndWoundsWithoutExceedingPaidPackage(){
        assertEquals(.55, SansV2FinisherRules.effectiveness(0,0,100,100),1e-9);
        assertTrue(SansV2FinisherRules.effectiveness(8,3,10,100)>.9);
        assertTrue(SansV2FinisherRules.effectiveness(Integer.MAX_VALUE,Integer.MAX_VALUE,1,100)<=1);
        assertEquals(0, SansV2FinisherRules.effectiveness(8,3,0,100));
        assertEquals(0, SansV2FinisherRules.effectiveness(8,3,10,Double.POSITIVE_INFINITY));
    }
    @Test void refinementImprovesControlRangeSpatialAndKarmaWithinUnchangedSimulationBounds(){
        double lastRange=32,lastBudget=12,lastKarma=.7,lastAdapt=.5;int lastCapacity=3,lastStrength=15;
        for(double level:new double[]{100,1000,10000,1000000,1e100,Double.MAX_VALUE}){
            double r=SansV2Scaling.refinement(level,0,0),range=SansV2Scaling.reach(32,r,1024),budget=SansV2Scaling.parallelDisplacement(r);
            int capacity=SansV2Scaling.controlCapacity(3,r,16),strength=SansV2Scaling.soulStrength(15,r);
            double karma=SansV2Scaling.karmicEffectiveness(.7,4,r),adapt=SansV2Scaling.observedVelocityWeight(r);
            assertTrue(range>=lastRange&&range<=1024);assertTrue(budget>=lastBudget&&budget<=24);
            assertTrue(capacity>=lastCapacity&&capacity<=16);assertTrue(strength>=lastStrength&&strength<=19);
            assertTrue(karma>=lastKarma&&karma<=1);assertEquals(.7, SansV2Scaling.karmicEffectiveness(.7,0,r));
            assertTrue(adapt>=lastAdapt&&adapt<=.85);assertTrue(SansV2Scaling.spatialStop(r)>=2.25&&SansV2Scaling.spatialStop(r)<=3);
            lastRange=range;lastBudget=budget;lastCapacity=capacity;lastStrength=strength;lastKarma=karma;lastAdapt=adapt;
        }
        assertTrue(lastRange>32&&lastBudget>12&&lastCapacity>3&&lastStrength>15&&lastKarma>.7&&lastAdapt>.5);
        assertEquals(1024, SansV2Scaling.reach(1024,lastRange,1024));
        assertThrows(IllegalArgumentException.class,()->SansV2Scaling.reach(20,1,10));
        assertThrows(IllegalArgumentException.class,()->SansV2Scaling.controlCapacity(1,1,129));
        assertThrows(IllegalArgumentException.class,()->SansV2Scaling.karmicEffectiveness(1.1,8,1));
    }
    @Test void completedLegacyCertificateIsPreservedButPartialSummonEvidenceIsNotNewPersonalCombat(){
        var done=new HashSet<String>();for(var c:SansBranchMastery.certificates())if(c.branch()==SansBranchMastery.Branch.BLASTER)done.add(c.challenge().id());
        done.remove("sans_cert_blaster_personal");done.add("sans_cert_blaster_colossus");
        var completed=new FamilyProgress(PowerMastery.MASTER,done,Map.of(),Set.of("sans_gaster_colossus"));
        assertEquals(SansBranchMastery.Branch.BLASTER.bit(),SansBranchMastery.mask(completed));
        done.remove("sans_cert_blaster_colossus");
        assertEquals(0, SansBranchMastery.mask(new FamilyProgress(PowerMastery.MASTER,done,Map.of(),Set.of("sans_gaster_colossus"))));
        assertTrue(SansBranchMastery.certificates().stream().flatMap(c->c.challenge().abilities().stream()).noneMatch(SansV2Powers::retired));
    }
    @Test void personalTrialRejectsObsoleteSummonWitnessesAndNeedsTimeOutcomesAndTargets(){
        UUID owner=UUID.randomUUID(),attempt=UUID.randomUUID();
        var proof=JudgmentTrialRules.Attempt.resume(owner,attempt,JudgmentTrialProgress.Trial.TRANSCENDENCE,1);
        var room=JudgmentTrialRules.Chamber.BLASTERS;long tick=100;
        assertFalse(proof.accept(new JudgmentTrialRules.Witness(owner,attempt,room,JudgmentTrialRules.Kind.COLOSSUS_OUTCOME,UUID.randomUUID(),tick,"old")));
        assertFalse(proof.accept(new JudgmentTrialRules.Witness(owner,attempt,room,JudgmentTrialRules.Kind.PERSONAL_SECOND,UUID.randomUUID(),tick,"forged")));
        for(int i=0;i<3;i++)assertTrue(proof.accept(new JudgmentTrialRules.Witness(owner,attempt,room,JudgmentTrialRules.Kind.FORMATION_OUTCOME,UUID.randomUUID(),tick+=21,"gaster_blaster",UUID.randomUUID())));
        for(int i=0;i<6;i++)assertTrue(proof.accept(new JudgmentTrialRules.Witness(owner,attempt,room,JudgmentTrialRules.Kind.PERSONAL_OUTCOME,UUID.randomUUID(),tick+=21,"bone",UUID.randomUUID())));
        assertFalse(proof.objectivesBeforeDefeat());
        for(int i=0;i<20;i++)assertTrue(proof.accept(new JudgmentTrialRules.Witness(owner,attempt,room,JudgmentTrialRules.Kind.PERSONAL_SECOND,owner,tick+=20,"recent_personal_outcome")));
        assertTrue(proof.objectivesBeforeDefeat());
        assertTrue(proof.accept(new JudgmentTrialRules.Witness(owner,attempt,room,JudgmentTrialRules.Kind.ROOM_CLEAR,UUID.randomUUID(),tick+1,"")));
        assertEquals(JudgmentTrialRules.Chamber.SOUL,proof.chamber());
    }
}
