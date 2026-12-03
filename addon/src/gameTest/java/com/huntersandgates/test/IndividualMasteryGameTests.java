package com.huntersandgates.test;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class IndividualMasteryGameTests{
    @GameTest(template="empty")public static void selfOwnedControlCommandsCannotAcquireOrTrainAPower(GameTestHelper h){
        try(var fixture=TestHunters.awakened(h)){
            var actor=fixture.player;com.huntersandgates.power.PowerProfiles.assignForTest(actor,com.huntersandgates.power.PowerFamily.SANS);
            var before=PowerProgression.get(actor).orElseThrow();double level=fixture.state().Level,mana=net.solocraft.api.HunterMana.current(actor);boolean system=fixture.state().Player;
            try{
                int result=actor.server.getCommands().getDispatcher().execute("hunterpowers automation sans offense false",actor.createCommandSourceStack());
                var after=PowerProgression.get(actor).orElseThrow();
                h.assertTrue(result==1&&!after.controlsFor("sans").offense()&&after.families().equals(before.families())
                        &&fixture.state().Level==level&&fixture.state().Player==system&&net.solocraft.api.HunterMana.current(actor)==mana,
                        "An ordinary player's preference edit changes no skills, mastery, native level, System ownership or mana");
                h.assertTrue(actor.server.getCommands().getDispatcher().execute("hunterpowers automation fire offense true",actor.createCommandSourceStack())==0
                        &&!PowerProgression.get(actor).orElseThrow().owns("fire"),"A preference command cannot acquire an unowned family");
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
            var old=com.huntersandgates.society.NativePowerStorage.state(fixture.hunter).orElseThrow();
            h.assertTrue(!old.portfolio().families().isEmpty(),"Managed fixture has initialized per-family progress");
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
