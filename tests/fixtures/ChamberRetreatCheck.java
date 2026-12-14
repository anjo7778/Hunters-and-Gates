package com.huntersandgates.test;

import java.util.List;
import com.huntersandgates.test.ChamberRetreat.Point;

public final class ChamberRetreatCheck {
    static void require(boolean condition) {
        if (!condition) throw new AssertionError("retreat invariant");
    }
    public static void main(String[] args) {
        require(ChamberRetreat.sprintFromContact(7,15,true,false));
        require(ChamberRetreat.sprintFromContact(20,20,true,true));
        require(!ChamberRetreat.sprintFromContact(20,16,true,false));
        require(!ChamberRetreat.sprintFromContact(20,25,true,true));
        require(!ChamberRetreat.sprintFromContact(20,1,false,true));
        require(!ChamberRetreat.sprintFromContact(20,Double.NaN,true,true));
        for(int hunger=0;hunger<=6;hunger++)require(!ChamberRetreat.sprintFromContact(hunger,1,true,true));
        // Observed incoming Citadel archer and fatal melee distances at 1ce955ad0.
        double bow=11.595453, melee=2.426212;
        require(ChamberRetreat.citadelInput(32*32,false,id->true)==null);
        require(ChamberRetreat.citadelInput(Double.NaN,false,id->true)==null);
        require("super_strength_2".equals(ChamberRetreat.citadelInput(17*17,false,id->true)));
        require("monarch_iron_manifestation".equals(ChamberRetreat.citadelInput(bow*bow,false,id->true)));
        require("monarch_iron_rebuke".equals(ChamberRetreat.citadelInput(melee*melee,true,id->true)));
        require("super_strength_1".equals(ChamberRetreat.citadelInput(melee*melee,true,id->!id.endsWith("rebuke"))));
        require(ChamberRetreat.citadelInput(25,true,id->id.equals("super_strength_1"))==null);
        require(ChamberRetreat.citadelInput(1,true,id->id.endsWith("manifestation"))==null);
        require(ChamberRetreat.citadelInput(1,false,id->false)==null);
        double gap=3.7072916*3.7072916;
        require("reinforcement_2".equals(ChamberRetreat.citadelCover(gap,true,false,60,id->true)));
        require("reinforcement_1".equals(ChamberRetreat.citadelCover(gap,false,false,24,id->id.equals("reinforcement_1"))));
        require(ChamberRetreat.citadelCover(gap,true,true,60,id->true)==null);
        require(ChamberRetreat.citadelCover(gap,false,false,60,id->true)==null);
        require(ChamberRetreat.citadelCover(gap,true,false,23,id->true)==null);
        require(ChamberRetreat.citadelCover(gap,true,false,60,id->false)==null);
        for(double outside:new double[]{-1,Double.NaN,Double.POSITIVE_INFINITY,65})
            require(ChamberRetreat.citadelCover(outside,true,false,60,id->true)==null);

        // The prior 12 ticks and available mana are from the failed Fire input.
        // Distances are synthetic eligibility boundaries, not inferred contacts.
        for(int phase=0;phase<20;phase++){
            require(ChamberRetreat.waitForAreaPulse(200+phase,19,52,66,9,0)==(phase<16));
            require(!ChamberRetreat.waitForAreaPulse(200+phase,20,52,66,9,0));
        }
        require(ChamberRetreat.waitForAreaPulse(219,0,52,66,9,12));
        require(!ChamberRetreat.waitForAreaPulse(219,0,52,66,9,11));
        for(double hp:new double[]{0,33,67,Double.NaN})
            require(!ChamberRetreat.waitForAreaPulse(200,1,hp,66,9,0));
        for(double range:new double[]{0,4,25,Double.NaN})
            require(!ChamberRetreat.waitForAreaPulse(200,1,52,66,range,0));
        require(ChamberRetreat.preferMixedIce(12,true,12,440,7160));
        require(ChamberRetreat.preferMixedIce(24.99,true,20,440,440));
        require(ChamberRetreat.preferMixedIce(0,true,0,440,440));
        require(!ChamberRetreat.preferMixedIce(25,true,12,440,7160));
        require(!ChamberRetreat.preferMixedIce(Double.NaN,true,12,440,7160));
        require(!ChamberRetreat.preferMixedIce(12,true,21,440,7160));
        require(!ChamberRetreat.preferMixedIce(12,true,-1,440,7160));
        require(!ChamberRetreat.preferMixedIce(12,false,12,440,7160));
        require(!ChamberRetreat.preferMixedIce(12,true,12,440,439));
        require(!ChamberRetreat.preferMixedIce(12,true,12,0,440));
        require(!ChamberRetreat.preferMixedIce(12,true,12,440,Double.NaN));
        // Real first cast range, synthetic single-archer and pressure controls.
        double firstCastSquared=6.292413576488704;
        require(ChamberRetreat.waitForOpeningGroup(0,66.5,66.5,true,firstCastSquared,false));
        require(ChamberRetreat.waitForOpeningGroup(19,66.5,66.5,true,firstCastSquared,false));
        require(!ChamberRetreat.waitForOpeningGroup(20,66.5,66.5,true,firstCastSquared,false));
        require(!ChamberRetreat.waitForOpeningGroup(0,66.5,66.5,false,firstCastSquared,false));
        require(!ChamberRetreat.waitForOpeningGroup(0,66.5,66.5,true,firstCastSquared,true));
        require(!ChamberRetreat.waitForOpeningGroup(0,66.5,66.5,true,4,false));
        require(!ChamberRetreat.waitForOpeningGroup(0,9.266924,66.5,true,firstCastSquared,false));
        require(!ChamberRetreat.waitForOpeningGroup(0,66.5,66.5,true,Double.NaN,false));
        // Positions from the penultimate Divine samples of 16681613704
        // and 16681478319. Clearance does not establish native movement.
        Point frost = new Point(16.350558089248274,11.927795408119781);
        var frozen = List.of(new Point(16.31176387117616,11.718681266765088),
                new Point(16.19440341536963,11.516901708075116), new Point(16.844498413244708,12.698090954583122),
                new Point(16.168268056804784,10.901947340009485),new Point(13.387533243279032,9.604653583921777),
                new Point(29.772328542209024,29.10579804688102));
        Point creation = new Point(20.904751194792098,24.390230540479326);
        var constructs = List.of(new Point(20.545470073291295,23.60726698705753),
                new Point(19.871165118797894,25.62308908801471),new Point(19.601231676936834,25.694269371502514),
                new Point(18.261470595536306,25.140770358426227),new Point(20.568207390744295,27.456634185924695),
                new Point(17.329034034787643,23.523557747689743));
        for (Point start : List.of(frost,creation)) {
            var crowd = start==frost ? frozen : constructs;
            var step = ChamberRetreat.steer(start,crowd);
            require(step!=null && start.along(step,.24).clearance()>=0);
            require(start.along(step,.24).nearestSquared(crowd)>start.nearestSquared(crowd));
        }
        require(ChamberRetreat.spaceDuringSwing(8,creation.nearestSquared(constructs)));
        require(ChamberRetreat.spaceDuringSwing(19,1));
        require(!ChamberRetreat.spaceDuringSwing(20,1));
        require(!ChamberRetreat.spaceDuringSwing(-1,1));
        require(!ChamberRetreat.spaceDuringSwing(7,4.5*4.5));
        require(!ChamberRetreat.spaceDuringSwing(7,Double.NaN));
        var stacked = List.of(frost,frozen.get(1),frozen.get(2),frozen.get(3));
        var apart = ChamberRetreat.steer(frost,stacked);
        require(apart!=null && frost.along(apart,.24).nearestSquared(stacked)>0);
        // Replay the last Frost ray with a synthetic corner predicate.
        // These coordinates do not certify the native floor or visibility.
        require(ChamberRetreat.urgentBasic(1.3121232,66.5,true,true,18*18));
        require(!ChamberRetreat.urgentBasic(14,66.5,true,true,1));
        require(!ChamberRetreat.urgentBasic(1,66.5,true,false,1));
        require(!ChamberRetreat.urgentBasic(1,66.5,false,true,1));
        require(!ChamberRetreat.urgentBasic(1,66.5,true,true,325));
        require(!ChamberRetreat.urgentBasic(1,66.5,true,true,Double.NaN));
        require(!ChamberRetreat.urgentBasic(0,66.5,true,true,1));
        require(ChamberRetreat.cornered(1.3430407,66.5,true,4.997537204,250,440));
        require(ChamberRetreat.cornered(5,66.5,true,9,439,440));
        require(!ChamberRetreat.cornered(7,66.5,true,4,250,440));
        require(!ChamberRetreat.cornered(1,66.5,false,4,250,440));
        require(!ChamberRetreat.cornered(1,66.5,true,9.01,250,440));
        require(!ChamberRetreat.cornered(1,66.5,true,4,440,440));
        require(!ChamberRetreat.cornered(1,66.5,true,4,-1,440));
        require(!ChamberRetreat.cornered(1,66.5,true,4,Double.NaN,440));
        require(!ChamberRetreat.cornered(1,66.5,true,Double.NaN,250,440));
        require(!ChamberRetreat.cornered(0,66.5,true,4,250,440));
        // Original 16697479840. The second cluster was three different
        // living attackers. Never infer the same target just from timing.
        for(int repeatTicks:new int[]{12,24}){
            require(ChamberRetreat.preferBasicOnRepeat(true,repeatTicks,6.17,6.17,true,32-repeatTicks,0));
            require(!ChamberRetreat.preferBasicOnRepeat(false,repeatTicks,6.17,6.17,true,32-repeatTicks,0));
        }
        require(!ChamberRetreat.preferBasicOnRepeat(true,12,6.17,5,true,20,0));
        require(!ChamberRetreat.preferBasicOnRepeat(true,40,6,6,true,20,0));
        require(!ChamberRetreat.preferBasicOnRepeat(true,12,6,6,true,41,0));
        require(!ChamberRetreat.preferBasicOnRepeat(true,12,6,6,true,0,0));
        require(!ChamberRetreat.preferBasicOnRepeat(true,12,6,6,false,20,0));
        require(!ChamberRetreat.preferBasicOnRepeat(true,12,6,6,true,20,1));
        var respite=new ChamberRetreat.BasicRespite();
        // e4b3ef062, final available balance and first real input times
        for(int now:new int[]{2792,2808,2820,2832,2844,2856,2868,2880})
            require(respite.hold(now,true,190,11000,440,54.7));
        require(!respite.hold(2892,true,190,11000,440,54.7));
        require(!respite.hold(2906,true,190,11000,440,54.7));
        require(respite.hold(2918,true,190,11000,440,54.7));
        require(respite.hold(2973,true,500,11000,440,54.7));
        require(!respite.hold(2985,true,880,11000,440,54.7));
        require(!respite.hold(2997,true,440,11000,440,54.7));
        require(!respite.hold(3009,true,190,11000,440,5));
        require(!respite.hold(3021,true,190,300,440,54.7));
        require(!respite.hold(3033,false,190,11000,440,54.7));
        // Iron Discovery archive 16678606927. Replay the measured separation.
        // The collision refusal below is a controlled input, not a reconstructed world.
        var ironStart=new Point(37025.67908797277,36020.336379620334);
        var ironCerberus=new Point(37031.5,36009.5);
        var ironPlan=new ChamberRetreat.Approach();
        var ironBody=new Object();
        var proposals=new java.util.ArrayList<Point>();
        require(ironPlan.step(18031,ironBody,ironStart,ironCerberus,false,d->{
            proposals.add(d);return proposals.size()==2;
        }));
        require(proposals.size()==2&&!proposals.getFirst().equals(proposals.getLast()));
        require(ironStart.along(proposals.getLast(),.24).nearestSquared(java.util.List.of(ironCerberus))<151.3101401047329);
        require(!ironPlan.step(18031,ironBody,ironStart,ironCerberus,false,proposals::add));
        require(proposals.size()==2);
        // A submitted input with no displacement must lead to a detour.
        require(ironPlan.step(18032,ironBody,ironStart,ironCerberus,false,proposals::add));
        require(proposals.size()==3&&!proposals.getFirst().equals(proposals.getLast()));
        var approach=new ChamberRetreat.Approach();
        var caster=new Point(36795.67736315868,36002.67451799001);
        var boss=new Point(36788.779851509964,36008.906449266586);
        var original=new Object();
        var submitted=new java.util.ArrayList<Point>();
        var attempts=new java.util.ArrayList<Point>();
        require(approach.step(1,original,caster,boss,false,submitted::add));
        require(!approach.step(1,original,caster,boss,false,submitted::add));
        require(submitted.size()==1);
        require(approach.step(2,original,caster,boss,false,submitted::add));
        require(!submitted.get(0).equals(submitted.get(1)));
        require(!approach.step(3,original,caster,boss,true,d->{attempts.add(d);return false;}));
        require(attempts.size()==6&&!attempts.contains(submitted.getFirst()));
        for(var d:attempts)require(Math.abs(Math.hypot(d.x(),d.z())-1)<1e-9);
        require(approach.step(4,original,caster,boss,true,d->d.equals(attempts.get(3))&&submitted.add(d)));
        require(approach.step(5,original,caster,boss,true,submitted::add));
        require(submitted.size()==4&&submitted.get(2).equals(submitted.get(3)));
        require(!approach.step(6,original,caster,caster,true,submitted::add));
        require(!approach.step(7,original,caster,new Point(Double.NaN,1),false,submitted::add));
        // Void 16643029307, age 6039. The last swing was eight ticks ago.
        var voidActor=new Point(13.220737835943218,26.767232671121178);
        var mobPack=List.of(new Point(13.494639269442027,25.448492483098413),
                new Point(12.32662654421166,25.26330505825484),
                new Point(15.251993942548536,26.55669243308411),
                new Point(20.58233539105552,22.42907904859477),
                new Point(24.65802273527439,22.385702204790025),
                new Point(26.58789918027124,18.325332428807194));
        require(ChamberRetreat.breakContact(8,voidActor.nearestSquared(mobPack)));
        var sidestep=ChamberRetreat.steer(voidActor,mobPack);
        require(sidestep!=null&&voidActor.along(sidestep,.24).nearestSquared(mobPack)>voidActor.nearestSquared(mobPack));
        var opening = new ChamberRetreat.BreathOpening();
        Object first = new Object(), second = new Object();
        // Horizontal displacements from original Destruction run 6dc65362.
        var nearRay = new Point(-1.725190311,1.472873107);
        var far = new Point(-4.916606018,7.782318923);
        // Consecutive synthetic inputs to the planner only. The native
        // archive itself has samples at 673, 693 and 713, twenty ticks apart.
        for(int i=0;i<4;i++)require(!opening.ready(i,first,second,nearRay,far));
        require(opening.ready(4,first,second,nearRay,far));
        require(!opening.ready(6,first,second,nearRay,far));
        for(int i=7;i<=10;i++)opening.ready(i,first,second,nearRay,far);
        require(!opening.ready(11,first,new Object(),nearRay,far));
        for(int i=12;i<=20;i++)require(!opening.ready(i,first,second,new Point(2.2,.05*i),far));
        for(int i=21;i<=27;i++)require(!opening.ready(i,first,second,new Point(2.2,0),far));
        for(int i=28;i<=35;i++)require(!opening.ready(i,first,second,new Point(-.5,1),far));
        require(opening.ready(36,first,second,new Point(4,0),new Point(6,0)));
        require(!opening.ready(37,first,first,new Point(4,0),new Point(6,0)));
        require(!opening.ready(38,first,second,new Point(Double.NaN,0),far));
        // Recorded actor-relative directions at age 700, artifact 16686026116.
        var corner = new ChamberRetreat.BreathOpening();
        var one = new Point(36282.3329659664-36283.6469568227,36001.349999994-36001.3157123628);
        var two = new Point(36282.650000006-36283.6469568227,36002.2101645142-36001.3157123628);
        for(int t=680;t<704;t++)require(!corner.ready(t,first,second,one,two));
        require(corner.ready(704,first,second,one,two));
        require(!corner.ready(705,first,new Object(),one,two));
        for(int t=706;t<=735;t++)require(!corner.ready(t,first,second,one,new Point(1,0)));
        for(int t=736;t<=765;t++)require(!corner.ready(t,first,second,one,new Point(-.8,0)));
        for(int t=766;t<=795;t++)require(!corner.ready(t,first,second,one,new Point(-1,.04*(t-766))));
        // Failure 301e6c63, age 5489. All six original mobs were alive.
        var surrounded = new Point(23.490299184307, 20.9663430390143);
        var pack = List.of(new Point(24.9773541188543,20.0966127608956),
                new Point(25.4188541925331,19.411955266243), new Point(25.7294141107658,22.416754581556),
                new Point(26.6171719252409,20.1405069020936), new Point(27.278610666381,22.2108586367875),
                new Point(27.2998796475263,29.0655128571643));
        require(ChamberRetreat.breakContact(5, surrounded.nearestSquared(pack)));
        Point escape = ChamberRetreat.steer(surrounded, pack);
        require(escape != null && surrounded.along(escape,.24).nearestSquared(pack) > surrounded.nearestSquared(pack));
        require(ChamberRetreat.breakContact(14, 16));
        require(!ChamberRetreat.breakContact(15, 16));
        require(!ChamberRetreat.breakContact(20, 9));
        require(!ChamberRetreat.breakContact(0, 20.25));
        require(!ChamberRetreat.breakContact(-1, 1));
        require(!ChamberRetreat.breakContact(1, Double.NaN));
        // Iron Body f99387e1, age 6272. The old diagonal step drove the
        // pilot into the corner. A turn along the wall was still possible.
        for (int reflection = 0; reflection < 4; reflection++) {
            final int mask = reflection;
            java.util.function.UnaryOperator<Point> mirror = p -> new Point(
                    (mask & 1) == 0 ? p.x() : 32 - p.x(), (mask & 2) == 0 ? p.z() : 32 - p.z());
            Point start = mirror.apply(new Point(6.44111607984421, 8.62798652796708));
            var live = List.of(new Point(8.02825574285008,12.4738018173122),
                    new Point(23.2484647837717,7.61752355236494), new Point(25.4051767047767,5.5893107367745),
                    new Point(26.491165570705,14.4430304441456), new Point(27.6742603601742,2.76027615964213))
                    .stream().map(mirror).toList();
            Point heading = ChamberRetreat.steer(start, live);
            require(heading != null && start.along(heading, .24).nearestSquared(live) > start.nearestSquared(live));
            require(start.along(heading, 9).clearance() >= 0);
        }
        // 193a8ff7. Two long unobstructed lanes were available, but
        // continuing the diagonal into two converging walls was fatal.
        for (int reflection = 0; reflection < 4; reflection++) {
            final int mask = reflection;
            java.util.function.UnaryOperator<Point> mirror = p -> new Point(
                    (mask & 1) == 0 ? p.x() : 32 - p.x(), (mask & 2) == 0 ? p.z() : 32 - p.z());
            { // Tick 5095
                Point start = mirror.apply(new Point(24.629,6.78));
                var live = List.of(new Point(20.999,8.973),
                        new Point(19.457,7.42),
                        new Point(22.0206,11.32),
                        new Point(18.35,8.34),
                        new Point(18.33,10.449),
                        new Point(24.5,25.5)).stream().map(mirror).toList();
                Point heading = ChamberRetreat.steer(start,live);
                require(heading!=null && start.along(heading,.24).nearestSquared(live)>start.nearestSquared(live));
                Point towards = mirror.apply(start.along(heading,.24));
                require(towards.z()>6.78 || towards.x()<24.629);
            }
            { // Tick 5115
                Point start = mirror.apply(new Point(28.023,3.726));
                var live = List.of(new Point(24.847,5.448),
                        new Point(23.067,5.101),
                        new Point(25.79,8.754),
                        new Point(22.36,5.356),
                        new Point(21.47,6.534),
                        new Point(24.98,23.28)).stream().map(mirror).toList();
                Point heading = ChamberRetreat.steer(start,live);
                require(heading!=null && start.along(heading,.24).nearestSquared(live)>start.nearestSquared(live));
                Point towards = mirror.apply(start.along(heading,.24));
                require(towards.z()>3.726 || towards.x()<28.023);
            }
        }
        // Final Destruction Discovery coordinates in 16647298697.
        // The positions are observed. Rejection and blindness below are
        // separate controls, not a claim about the original terrain.
        for(boolean blind : new boolean[]{false,true}){
            Point start=new Point(36257.67849676211,36019.35686510235);
            Point knight=new Point(36272.72509946465,36019.23252030625);
            var route=new ChamberRetreat.Approach();
            var moves=new java.util.ArrayList<Point>();
            require(route.step(18164,knight,start,knight,blind,moves::add));
            require(!route.step(18164,knight,start,knight,blind,moves::add));
            require(route.step(18165,knight,start,knight,blind,moves::add));
            require(moves.size()==2);
            var turn=moves.getLast();
            require(Math.abs(turn.z())>.1);
            require(start.along(turn,ChamberRetreat.STEP).nearestSquared(List.of(knight))
                    < start.nearestSquared(List.of(knight)));
        }
        // Plague replay 16644395819. A sidestep is available at the
        // final recorded positions. The real native checks decide passage.
        {
            Point here=new Point(20.818,12.781);
            var bodies=List.of(new Point(20.732,12.149),new Point(20.028,11.903),
                    new Point(19.195,12.320),new Point(19.786,10.799),new Point(4.570,4.646));
            require(ChamberRetreat.steer(here,bodies.subList(0,2))==null);
            var away=ChamberRetreat.steer(here,bodies);
            require(away!=null && here.along(away,.24).nearestSquared(bodies)>here.nearestSquared(bodies));
            Point start=new Point(37284.699,36259.183), cerberus=new Point(37289.846,36264.852);
            var planner=new ChamberRetreat.Approach();
            var steps=new java.util.ArrayList<Point>();
            require(planner.step(18103,cerberus,start,cerberus,true,step->steps.add(step)));
            require(steps.size()==1);
            Point move=steps.getFirst();
            require(Math.abs(move.x()*(cerberus.z()-start.z())-move.z()*(cerberus.x()-start.x()))>1);
            require(start.along(move,.24).nearestSquared(List.of(cerberus))<start.nearestSquared(List.of(cerberus)));
        }
        // Iron Body, original 34ed03dc5 combat observation at age 4873.
        Point actor = new Point(29.939072534645387, 1.4239470510710504);
        var enemies = List.of(new Point(25.805551171295356, 2.6300490129623073),
                new Point(27.732436239489445, 5.320185860758797),
                new Point(24.55496890395243, 2.7107724143127987),
                new Point(26.678016740156753, 6.269838415880986),
                new Point(23.665082261305354, 3.403528695586505),
                new Point(20.489194750814633, 25.169746312847202));
        Point direction = ChamberRetreat.steer(actor, enemies);
        require(direction != null);
        require(Math.abs(Math.hypot(direction.x(), direction.z()) - 1) < 1e-9);
        require(actor.along(direction, .24).nearestSquared(enemies) > actor.nearestSquared(enemies));
        require(actor.along(direction, .24).clearance() >= 0);
        // Start turning before being pinned to the wall.
        Point early = new Point(25.583411553566222, 3.1674834220941372);
        var near = List.of(new Point(24.477050456138077, 7.919907030322722),
                new Point(20.850847381084243, 4.364090936828526));
        Point turn = ChamberRetreat.steer(early, near);
        require(turn != null && early.along(turn,4).clearance() > 0);
        require(ChamberRetreat.steer(new Point(16,16), near) == null);
        require(ChamberRetreat.steer(actor, List.of()) == null);
        require(ChamberRetreat.steer(actor, java.util.Collections.nCopies(9, early)) == null);
        require(ChamberRetreat.steer(new Point(Double.NaN,3), near) == null);
        require(ChamberRetreat.steer(new Point(1.31,1.31), List.of(new Point(2,2))) == null);
    }
}
