package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class RangedBoneProgramTest {
    @Test void directedWhiteRodsFinishUncoveredWoundedBodiesWithoutChangingTheRequestedCount(){
        var remaining=new double[]{90,18,7,0};
        assertEquals(List.of(2,2,1,1,1,0,0,0),RangedBonePlanning.directedAssignments(remaining,6,8));
        assertArrayEquals(new double[]{90,18,7,0},remaining,"Read-only forecast must preserve original observed health");
    }
    @Test void directedForecastRetainsFocusAndManualCountAfterCoverage(){
        assertEquals(List.of(0,0,0),RangedBonePlanning.directedAssignments(new double[]{1},6,3));
        assertEquals(List.of(0,1,0),RangedBonePlanning.directedAssignments(new double[]{2,2},6,3));
        assertEquals(List.of(0,0),RangedBonePlanning.directedAssignments(new double[]{0,0},6,2));
    }
    @Test void directedForecastRefusesUnboundedOrNonfiniteInputs(){
        for(double value:new double[]{-1,Double.NaN,Double.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class,()->RangedBonePlanning.directedAssignments(new double[]{value},6,1));
        for(double forecast:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class,()->RangedBonePlanning.directedAssignments(new double[]{1},forecast,1));
        assertThrows(IllegalArgumentException.class,()->RangedBonePlanning.directedAssignments(new double[0],6,1));
        assertThrows(IllegalArgumentException.class,()->RangedBonePlanning.directedAssignments(new double[33],6,1));
        assertThrows(IllegalArgumentException.class,()->RangedBonePlanning.directedAssignments(new double[]{1},6,385));
    }
    @Test void directedForecastRemainsBoundedAcrossTheWholeOriginalPrimitiveEnvelope(){
        var remaining=new double[32];Arrays.fill(remaining,33);
        var assigned=RangedBonePlanning.directedAssignments(remaining,6,384);
        assertEquals(384,assigned.size());assertEquals(32,new HashSet<>(assigned).size());
        assertTrue(assigned.stream().allMatch(i->i>=0&&i<32));
        for(double value:remaining)assertEquals(33,value);
    }
    @Test void eruptionThreatensEachStationaryBodyAfterItsFullChargeAndLeavesAnEscape(){
        for(var kind:RangedBoneProgram.Kind.values()){
            var assigned=new ArrayList<RangedBoneProgram.Target>();var targets=new ArrayList<RangedBoneProgram.Target>();
            for(int i=0;i<3;i++){var feet=new Vec3(i*8,64,16);targets.add(new RangedBoneProgram.Target(new UUID(0,i+1),feet,feet.add(0,1.6,0),new Vec3(0,-.0784,0)));}
            for(int i=0;i<12;i++)assigned.add(targets.get(i%3));
            var p=RangedBoneProgram.layout(new Vec3(0,64,0),new Vec3(0,65.6,0),new Vec3(0,0,1),RangedPreferences.BonePattern.ERUPTION,
                    Collections.nCopies(12,kind),Collections.nCopies(12,RangedBoneProgram.Color.ORANGE),assigned,100,40);
            assertEquals(12,p.bones().size());assertEquals(12*kind.points,p.weightedPoints());
            for(var target:targets){
                var feet=target.feet();var body=new net.minecraft.world.phys.AABB(feet.x-.3,feet.y,feet.z-.3,feet.x+.3,feet.y+1.8,feet.z+.3);
                var first=p.bones().stream().filter(b->b.originalTarget().equals(target.original())).findFirst().orElseThrow();
                assertEquals(feet.x,first.origin().x);assertEquals(feet.z,first.origin().z);assertEquals(feet.y+kind.radius+.02,first.origin().y,1e-9);
                assertTrue(first.fireTick()>=kind.charge);
                assertTrue(RangedBeamGeometry.intersects(first.baseAt(first.fireTick()),first.tipAt(first.fireTick()),kind.radius*2,body));
                assertFalse(p.bones().stream().anyMatch(b->RangedBeamGeometry.intersects(b.baseAt(b.fireTick()),b.tipAt(b.fireTick()),kind.radius*2,body.move(0,0,3))),
                        "A committed center is not tracking or an unavoidable full-area hit; leaving its visible charge area stays possible");
            }
            assertTrue(RangedBoneProgram.condition(RangedBoneProgram.Color.ORANGE,0));assertFalse(RangedBoneProgram.condition(RangedBoneProgram.Color.BLUE,0));
        }
    }
    @Test void movingEruptionUsesOnlyBoundedObservedHorizontalLead(){
        var feet=new Vec3(0,64,16);var target=new RangedBoneProgram.Target(new UUID(0,1),feet,feet.add(0,1.6,0),new Vec3(.2,-.0784,.1));
        for(var kind:RangedBoneProgram.Kind.values()){
            var p=RangedBoneProgram.layout(new Vec3(0,64,0),new Vec3(0,65.6,0),new Vec3(0,0,1),RangedPreferences.BonePattern.ERUPTION,
                    List.of(kind),List.of(RangedBoneProgram.Color.BLUE),List.of(target),100,40);
            var first=p.bones().getFirst();double lead=Math.min(4,kind.charge/4.0);
            assertEquals(.2*lead,first.origin().x,1e-9);assertEquals(16+.1*lead,first.origin().z,1e-9);
            assertEquals(64+kind.radius+.02,first.origin().y,1e-9);assertEquals(kind.charge,first.fireTick());
        }
    }
    @Test void automaticQuantityHasBoundedDescendingProposalsWhileManualStaysExact(){
        for(var pattern:RangedPreferences.BonePattern.values())for(int count=1;count<=384;count++){
            if(pattern==RangedPreferences.BonePattern.PRISON&&count%8!=0)continue;
            var automatic=RangedBonePlanning.countCandidates(count,false,pattern);
            assertEquals(count,automatic.getFirst());assertTrue(automatic.size()<=9);
            assertEquals(pattern==RangedPreferences.BonePattern.PRISON?8:1,automatic.getLast());
            for(int i=1;i<automatic.size();i++)assertTrue(automatic.get(i)<automatic.get(i-1));
            int requested=count;
            assertTrue(automatic.stream().allMatch(n->n>0&&n<=requested&&(pattern!=RangedPreferences.BonePattern.PRISON||n%8==0)));
            assertEquals(List.of(count),RangedBonePlanning.countCandidates(count,true,pattern));
        }
        assertEquals(List.of(4,2,1),RangedBonePlanning.countCandidates(4,false,RangedPreferences.BonePattern.BARRAGE));
        assertEquals(List.of(24,8),RangedBonePlanning.countCandidates(24,false,RangedPreferences.BonePattern.PRISON));
        assertThrows(IllegalArgumentException.class,()->RangedBonePlanning.countCandidates(9,false,RangedPreferences.BonePattern.PRISON));
        assertThrows(IllegalArgumentException.class,()->RangedBonePlanning.countCandidates(385,false,RangedPreferences.BonePattern.BARRAGE));
    }
    private static RangedPreferences.Bones choice(RangedPreferences.BonePattern pattern,RangedPreferences.RandomStyle random){
        return new RangedPreferences.Bones(pattern,random,RangedPreferences.BoneSize.HEAVY,RangedPreferences.BoneColor.BLUE,3,.4);
    }
    private static RangedCombatObservation.Target observed(int id,double x){
        var at=new Vec3(x,1,12);return new RangedCombatObservation.Target(new UUID(0,id),at,at.add(0,1.6,0),
                new net.minecraft.world.phys.AABB(at,at.add(.6,1.8,.6)),Vec3.ZERO,20,0,false);
    }
    @Test void explicitPatternCannotBecomeAnotherShapeEvenWhenLockedOrChaotic(){
        for(var pattern:RangedPreferences.BonePattern.values())if(pattern!=RangedPreferences.BonePattern.ADAPTIVE){
            var selected=choice(pattern,RangedPreferences.RandomStyle.CHAOTIC);
            assertEquals(List.of(pattern),RangedBonePlanning.candidates(selected,RangedDevelopmentLimits.BEGINNER,List.of(observed(1,0)),List.of(pattern),19));
            assertEquals(3,selected.quantity());assertEquals(.4,selected.outputFraction());
        }
    }
    @Test void adaptiveCandidatesAreDistinctBoundedAndNeverBorrowLockedPatterns(){
        for(var stage:RangedDevelopmentLimits.values())for(var random:RangedPreferences.RandomStyle.values()){
            var options=RangedBonePlanning.candidates(choice(RangedPreferences.BonePattern.ADAPTIVE,random),stage,List.of(observed(1,0)),List.of(),71);
            assertFalse(options.isEmpty());assertTrue(options.size()<=5);assertEquals(options.size(),new HashSet<>(options).size());
            assertTrue(options.stream().allMatch(p->p!=RangedPreferences.BonePattern.ADAPTIVE&&RangedBonePlanning.unlocked(p,stage)));
            if(stage==RangedDevelopmentLimits.BEGINNER)assertEquals(List.of(RangedPreferences.BonePattern.BARRAGE),options);
        }
    }
    @Test void tacticalOrderUsesRealClustersAndSuccessfulHistoryWithoutRemovingLegalAlternatives(){
        var selected=choice(RangedPreferences.BonePattern.ADAPTIVE,RangedPreferences.RandomStyle.TACTICAL);
        var cluster=List.of(observed(1,0),observed(2,1),observed(3,2));
        var order=RangedBonePlanning.candidates(selected,RangedDevelopmentLimits.ADVANCED,cluster,List.of(),17);
        assertTrue(Set.of(RangedPreferences.BonePattern.ERUPTION,RangedPreferences.BonePattern.WAVE).contains(order.getFirst()));
        var next=RangedBonePlanning.candidates(selected,RangedDevelopmentLimits.ADVANCED,cluster,List.of(order.getFirst()),17);
        assertNotEquals(order.getFirst(),next.getFirst());assertEquals(new HashSet<>(order),new HashSet<>(next));
    }
    @Test void chaoticOrderKeepsAllLegalFallbacksAndSeedVariety(){
        var selected=choice(RangedPreferences.BonePattern.ADAPTIVE,RangedPreferences.RandomStyle.CHAOTIC);
        var first=new HashSet<RangedPreferences.BonePattern>();
        for(long seed=0;seed<20;seed++){
            var options=RangedBonePlanning.candidates(selected,RangedDevelopmentLimits.ADVANCED,List.of(observed(1,0)),List.of(),seed);
            assertEquals(5,options.size());assertEquals(5,new HashSet<>(options).size());first.add(options.getFirst());
        }
        assertEquals(5,first.size());
    }
    @Test void prisonsRequireCompleteDistinctTargetGroupsAndFullWeightedCapacity(){
        assertTrue(RangedBoneProgram.prisonCount(384,RangedBoneProgram.Kind.STANDARD,2,9).isEmpty());
        assertTrue(RangedBoneProgram.prisonCount(384,RangedBoneProgram.Kind.STANDARD,1,16).isEmpty());
        assertTrue(RangedBoneProgram.prisonCount(23,RangedBoneProgram.Kind.HEAVY,2,8).isEmpty());
        assertEquals(8,RangedBoneProgram.prisonCount(24,RangedBoneProgram.Kind.HEAVY,2,0).orElseThrow());
        assertEquals(16,RangedBoneProgram.prisonCount(128,RangedBoneProgram.Kind.COLOSSAL,2,16).orElseThrow());
        assertEquals(128,RangedBoneProgram.prisonCount(384,RangedBoneProgram.Kind.STANDARD,32,0).orElseThrow());
        assertThrows(IllegalArgumentException.class,()->program(RangedPreferences.BonePattern.PRISON,9,RangedBoneProgram.Kind.STANDARD));
        assertThrows(IllegalArgumentException.class,()->program(RangedPreferences.BonePattern.PRISON,16,RangedBoneProgram.Kind.STANDARD));
    }
    @Test void smallBarrageKeepsActualLanesCenteredInsteadOfUsingPhantomBones(){
        for(int count:new int[]{1,2,3,4,7,8,9,12}){
            var p=program(RangedPreferences.BonePattern.BARRAGE,count,RangedBoneProgram.Kind.STANDARD);
            for(int group=0;group<=(count-1)/8;group++){
                int selected=group;var row=p.bones().stream().filter(b->b.emitter()==selected).toList();
                assertEquals(0,row.stream().mapToDouble(b->b.origin().x).average().orElseThrow(),1e-12);
            }
            assertEquals(count,p.weightedPoints());assertEquals(40,p.nativeEntryPrice());
        }
    }
    @Test void heavyAndColossalWaveRadiiCannotStartInsideTheirOwnSupportingFloor(){
        for(var kind:RangedBoneProgram.Kind.values()){
            var wave=program(RangedPreferences.BonePattern.WAVE,3,kind);
            assertTrue(wave.bones().stream().allMatch(b->b.origin().y-b.kind().radius>1));
            assertEquals(3*kind.points,wave.weightedPoints());assertEquals(3,wave.bones().size());
        }
    }
    private RangedBoneProgram.Program program(RangedPreferences.BonePattern pattern,int count,RangedBoneProgram.Kind kind){
        var target=new RangedBoneProgram.Target(UUID.fromString("cd026b8d-ad8a-4a04-92ec-aedc3b066842"),new Vec3(0,1,12),new Vec3(0,2.6,12),Vec3.ZERO);
        return RangedBoneProgram.layout(new Vec3(0,1,0),new Vec3(0,2.6,0),new Vec3(0,0,1),pattern,
                Collections.nCopies(count,kind),Collections.nCopies(count,RangedBoneProgram.Color.WHITE),Collections.nCopies(count,target),100,40);
    }
    @Test void maximumStandardWorkUsesFiniteGroupedEmittersAndEveryPoint(){
        var p=program(RangedPreferences.BonePattern.BARRAGE,384,RangedBoneProgram.Kind.STANDARD);
        assertEquals(384,p.bones().size());assertEquals(384,p.weightedPoints());assertTrue(p.bones().stream().allMatch(b->b.emitter()<64&&b.lastTick()<=1024));
        assertThrows(IllegalArgumentException.class,()->program(RangedPreferences.BonePattern.BARRAGE,49,RangedBoneProgram.Kind.COLOSSAL));
    }
    @Test void realPrimitiveMotionRemainsAlongItsDamageCapsule(){
        for(var pattern:RangedPreferences.BonePattern.values())if(pattern!=RangedPreferences.BonePattern.ADAPTIVE)
            for(var bone:program(pattern,8,RangedBoneProgram.Kind.STANDARD).bones()){
                assertEquals(bone.origin(),bone.baseAt(bone.fireTick()-1));
                if(bone.velocity().lengthSqr()>0)assertTrue(bone.velocity().cross(bone.aim().subtract(bone.origin())).lengthSqr()<1e-12);
            }
    }
    @Test void coloredBonesUseActualTranslationWithAnExclusiveMovementCondition(){
        for(double distance:new double[]{0,.0004,.000401,1,100}){
            boolean blue=RangedBoneProgram.condition(RangedBoneProgram.Color.BLUE,distance),orange=RangedBoneProgram.condition(RangedBoneProgram.Color.ORANGE,distance);
            assertNotEquals(blue,orange);assertTrue(RangedBoneProgram.condition(RangedBoneProgram.Color.WHITE,distance));
        }
        assertFalse(RangedBoneProgram.condition(RangedBoneProgram.Color.BLUE,Double.NaN));
    }
    @Test void selectedOutputAndSizeApplyOnceAcrossTheFinitePaidWorkload(){
        var standard=program(RangedPreferences.BonePattern.BARRAGE,1,RangedBoneProgram.Kind.STANDARD);
        var colossal=program(RangedPreferences.BonePattern.BARRAGE,1,RangedBoneProgram.Kind.COLOSSAL);
        assertEquals(standard.nativeDamage(standard.bones().getFirst())*5,colossal.nativeDamage(colossal.bones().getFirst()),.0001);
        assertThrows(IllegalArgumentException.class,()->standard.nativeDamage(colossal.bones().getFirst()));
    }
}
