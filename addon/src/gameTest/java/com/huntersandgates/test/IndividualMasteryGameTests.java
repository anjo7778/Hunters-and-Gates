package com.huntersandgates.test;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class IndividualMasteryGameTests{
    @GameTest(template="empty")public static void retiredFamilyControlCommandsCannotAcquireOrResumeArchivedProgress(GameTestHelper h){
        try(var fixture=TestHunters.awakened(h)){
            var actor=fixture.player;
            var archived=PowerPortfolioNbt.write(PowerPortfolio.EMPTY.acquire("sans").configure("sans",
                    AutomationControls.DEFAULT.toggle("offense",false).limits(12,4,50)));
            actor.setData(com.huntersandgates.power.PowerProfiles.FAMILY,"1:sans");
            actor.setData(com.huntersandgates.power.PowerProfiles.PROGRESSION,archived.copy());
            com.huntersandgates.power.PowerProfiles.ensureAwakening(actor);
            double level=fixture.state().Level,mana=net.solocraft.api.HunterMana.current(actor);boolean system=fixture.state().Player;
            String skills=fixture.state().abilities;
            try{
                for(String family:List.of("sans","fire"))for(String control:List.of("offense true","dismiss")){
                    boolean rejected=false;
                    try{actor.server.getCommands().getDispatcher().execute("hunterpowers automation "+family+" "+control,actor.createCommandSourceStack());}
                    catch(com.mojang.brigadier.exceptions.CommandSyntaxException expected){rejected=true;}
                    h.assertTrue(rejected,"The retired family control command cannot mutate a class hunter or acquire a family");
                }
                h.assertTrue(actor.server.getCommands().getDispatcher().execute("hunterclasses status",actor.createCommandSourceStack())==1,
                        "Ordinary players still have read-only native class diagnostics");
                h.assertTrue(PowerProgression.get(actor).isEmpty()
                                &&archived.equals(actor.getData(com.huntersandgates.power.PowerProfiles.PROGRESSION))
                                &&actor.getData(com.huntersandgates.power.PowerProfiles.FAMILY).equals("1:sans")
                                &&fixture.state().Level==level&&fixture.state().Player==system
                                &&net.solocraft.api.HunterMana.current(actor)==mana&&fixture.state().abilities.equals(skills),
                        "Retired commands and class diagnostics preserve the archive, native learned list, level, System and mana");
            }catch(com.mojang.brigadier.exceptions.CommandSyntaxException failure){throw new IllegalStateException(failure);}
        }
        h.succeed();
    }
    @GameTest(template="empty")public static void familyControlsSurviveNativeTagsAndLegacyProgressionRemainsReadable(GameTestHelper h){
        var before=PowerPortfolio.EMPTY.acquire("sans").acquire("fire");var controls=AutomationControls.DEFAULT.toggle("offense",false).limits(12,4,50);
        var configured=before.configure("sans",controls).select("fire");
        h.assertTrue(PowerPortfolioNbt.read(PowerPortfolioNbt.write(configured)).equals(configured),"Native tags retain per-family controls alongside independent progression");
        var old=PowerPortfolioNbt.write(before);old.putInt("schema",1);old.remove("controls");
        h.assertTrue(PowerPortfolioNbt.read(old).equals(before),"Schema-one progression acquires defaults without losing any earned data");
        var corrupt=PowerPortfolioNbt.write(configured);corrupt.getCompound("controls").getCompound("sans").putInt("flags",256);
        boolean rejected=false;try{PowerPortfolioNbt.read(corrupt);}catch(IllegalArgumentException expected){rejected=true;}
        h.assertTrue(rejected,"Unknown future control flags are quarantinable, not silently converted into enabled behavior");h.succeed();
    }
    @GameTest(template="empty")public static void nativeResourceWriterCannotEraseAnInitializedPortfolio(GameTestHelper h){
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society")){h.succeed();return;}
        try(var fixture=new ManagedFamilyFixture(h,com.huntersandgates.power.PowerFamily.LIGHTNING)){
            var fresh=com.huntersandgates.society.NativePowerStorage.state(fixture.hunter).orElseThrow();
            h.assertTrue(fresh.portfolio().families().isEmpty()&&PowerProgression.get(fixture.hunter).isEmpty(),
                    "An ordinary native class begins without independent family research");
            // Explicit old-save fixture only: load an initialized historical
            // record through its native profile storage boundary. This grants
            // neither a class/job nor a live family entitlement.
            var archived=PowerPortfolio.EMPTY.acquire(fresh.familyId());
            archived=archived.progress(fresh.familyId(),FamilyProgress.BEGINNER.preserveLegacy(fresh.earnedMastery(),Set.of()));
            com.huntersandgates.society.NativePowerStorage.setState(fixture.hunter,fresh.withPortfolio(archived));
            var old=com.huntersandgates.society.NativePowerStorage.state(fixture.hunter).orElseThrow();
            h.assertTrue(!old.portfolio().families().isEmpty()&&PowerProgression.get(fixture.hunter).isEmpty(),
                    "The initialized old record stays saved while the ordinary native class has no live family progression owner");
            boolean rejected=false;
            try{com.huntersandgates.society.NativePowerStorage.setState(fixture.hunter,
                    new com.huntersandgates.society.NativePowerState(old.hunterId(),old.familyId(),0,Map.of(),old.earnedMastery()));}
            catch(IllegalStateException expected){rejected=true;}
            h.assertTrue(rejected&&com.huntersandgates.society.NativePowerStorage.state(fixture.hunter).orElseThrow().equals(old),
                    "A legacy/stale resource writer cannot erase acquired powers or reopen migration");
        }
        h.succeed();
    }
    @GameTest(template="empty")public static void nativeTagRoundTripRetainsIndependentPowersAndRetiredIds(GameTestHelper h){
        var challenge=new MasteryChallenge("controlled_hits",PowerMastery.INTERMEDIATE,Set.of(MasteryEvidence.Kind.HIT),Set.of(),3,3,2,100,1,false);
        var progress=FamilyProgress.BEGINNER.observe(List.of(challenge),new MasteryEvidence(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),"bone_barrage",MasteryEvidence.Kind.HIT,100,4,true,false,false));
        var portfolio=PowerPortfolio.EMPTY.acquire("sans").acquire("fire").acquire("retired_unknown_family").progress("sans",progress);
        var saved=PowerPortfolioNbt.write(portfolio);var restored=PowerPortfolioNbt.read(saved);
        h.assertTrue(restored.equals(portfolio)&&restored.families().get("fire").equals(FamilyProgress.BEGINNER),"Native save/load retains witnesses and independent acquired-family progress, including unknown future IDs");
        var duplicate=saved.copy();var list=(ListTag)duplicate.getCompound("families").getCompound("sans").getCompound("evidence").getCompound("controlled_hits").get("events");list.add(list.getFirst().copy());
        boolean denied=false;try{PowerPortfolioNbt.read(duplicate);}catch(IllegalArgumentException expected){denied=true;}
        h.assertTrue(denied,"Malformed duplicate proof data is rejected rather than silently granting progress");h.succeed();
    }
}
