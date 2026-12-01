package com.huntersandgates.test;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class IndividualMasteryGameTests{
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
