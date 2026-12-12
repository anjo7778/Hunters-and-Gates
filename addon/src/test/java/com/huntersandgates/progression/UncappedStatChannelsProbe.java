package com.huntersandgates.progression;

import java.math.BigInteger;
import java.util.Random;
import static com.huntersandgates.progression.UncappedStatChannels.*;

/** Standalone regression for numerical channels and cast plans, not a Minecraft runtime test. */
public final class UncappedStatChannelsProbe {
    private static long checks;
    private static void check(boolean ok, String reason) { checks++; if (!ok) throw new AssertionError(reason); }
    public static void main(String[] args) {
        double prior = -1, previousMana = -1; long previousNpc = -1;
        for (int i=0;i<=100_000;i++) {
            double raw = i*10.0, eff = linearChannel(raw);
            check(eff >= prior && eff <= raw, "monotonic projected stat");
            check(manaBasis(raw) >= previousMana, "monotonic reservoir basis");
            check(legacyMagic(12,raw) == (float)Math.min(1024,12+.65*Math.sqrt(raw)),"legacy magic unchanged");
            check(sprintMultiplier(1,raw,100,true) <= SPRINT_STAT_LIMIT,"bounded agility factor");
            if(raw<=KNEE)check(eff==raw,"early progression identity");
            check(regenPerSecond(raw,0)==2*eff,"native tick-rate formula");
            long npc = npcProjection(100_000,i+1L);
            check(npc>=previousNpc,"monotonic NPC projection");
            if(i<=KNEE)check(npc==100_000+2_000L*i,"preserve early independent NPC growth");
            prior=eff;previousMana=manaBasis(raw);previousNpc=npc;
        }
        check(physicalBase(100)==8.5,"native low-strength attack");
        check(healthBase(100)==70&&armorBase(100)==6,"native vitality basis");
        check(manaMaximum(1000,100000)==201000,"flat grant is reservoir only");
        check(regenPerSecond(1000,10)==2200,"extra native regen");
        check(sprintMultiplier(2,1_000_000,100,false)==2,"non-sprint retains dash");
        check(sprintMultiplier(2,1_000_000,100,true)==8,"only stat factor bounded");
        var p=invest(100,1000,50);check(p.ready()&&p.newRawStat()==150&&p.remainingPoints()==950,"uncapped perception investment");
        p=invest(1,3_000_000_000.5,100_000);check(p.ready()&&p.spent()==10_000&&p.remainingPoints()==2_999_990_000.5,"wide bank and bounded request");
        p=invest(100,.6,1);check(!p.ready()&&p.remainingPoints()==.6,"fractional bank retained");
        p=invest(100,.9999999,1);check(p.ready()&&p.remainingPoints()==0,"native drift tolerance");
        p=invest(UncappedProgressionRules.MAX_EXACT_INTEGER_STAT,5,1);check(!p.ready()&&p.spent()==0,"reject unrepresentable stat grant");
        p=invest(0,Double.NaN,1);check(!p.ready(),"invalid bank");
        check(authenticatedNpcProjection(500,Long.MAX_VALUE,"judgment","void")==500,"wrong owner never projects");
        check(authenticatedNpcProjection(500,1_000_000,"judgment","judgment")>500,"independent earned growth");
        check(npcProjection(Long.MAX_VALUE,Long.MAX_VALUE)==Long.MAX_VALUE,"saturating representable NPC boundary");
        check(npcEffectiveLevels(Long.MAX_VALUE).compareTo(BigInteger.valueOf(Long.MAX_VALUE))<0,"extreme curve remains diminishing");
        var s=new RangedJudgmentBudget.Snapshot(1_000_000,1_000_000,100,8,0,2500);
        var a=RangedJudgmentBudget.quoteBlasters(s,1,0,10,1,UncappedProgressionRules.Band.NOMINAL).orElseThrow();
        var b=RangedJudgmentBudget.quoteBlasters(s,1,0,10_000,1,UncappedProgressionRules.Band.NOMINAL).orElseThrow();
        check(a.nativeManaCost()<b.nativeManaCost()&&RangedJudgmentBudget.beamDamage(a,12,false)<RangedJudgmentBudget.beamDamage(b,12,false),"quote and delivered output coupled");
        check(RangedJudgmentBudget.quoteBlasters(s,6,1,10,1,UncappedProgressionRules.Band.NOMINAL).isEmpty(),"shared weighted capacity");
        check(RangedJudgmentBudget.quoteBlasters(s,1,0,1_000_001,1,UncappedProgressionRules.Band.NOMINAL).isEmpty(),"no output beyond owner");
        check(RangedJudgmentBudget.quoteBlasters(new RangedJudgmentBudget.Snapshot(100,120,110,8,0,1_000_000),1,0,10,1,UncappedProgressionRules.Band.NOMINAL).isEmpty(),"future regen cannot fund a cast or eat reserve");
        var titan=RangedJudgmentBudget.quoteBlasters(s,0,1,10,1,UncappedProgressionRules.Band.NOMINAL).orElseThrow();
        check(titan.capacityUsed()==3&&titan.nativeManaCost()==a.nativeManaCost()*3,"Titan structural load");
        check(RangedJudgmentBudget.beamDamage(titan,12,true)>RangedJudgmentBudget.beamDamage(a,12,false),"Titan output");
        check(RangedJudgmentBudget.strategy(s,1000)==RangedJudgmentBudget.Spending.OVERWHELMING,"regen-informed strategy");
        check(RangedJudgmentBudget.strategy(s,10_000)==RangedJudgmentBudget.Spending.CONSERVATIVE,"unsustainable pressure");
        Random rng=new Random(20261209);
        for(int i=0;i<10_000;i++) {
            double bank=rng.nextInt(1_000_000)+.5,raw=rng.nextInt(1_000_000),req=1+rng.nextInt(20000);
            var inv=invest(raw,bank,(int)req);
            check(inv.ready()&&inv.remainingPoints()+inv.spent()==bank&&inv.newRawStat()-raw==inv.spent(),"conserve actual points");
            long level=1+rng.nextInt(1_000_000);check(npcProjection(10_000,level)<=10_000+200*(level-1),"no inflated NPC progression");
        }
        System.out.println("UncappedStatChannelsProbe: "+checks+" checks passed");
    }
}
