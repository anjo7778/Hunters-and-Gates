package com.huntersandgates.test;

import com.huntersandgates.society.generation.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Complete, disposable original roster manifest is built from the real pinned definition catalog. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeOriginalFoundingCoordinatorGameTests {
    @GameTest(template="empty",timeoutTicks=80)
    public static void fullNativeFoundingQuotaMustPrepareBeforeAnyRegistration(GameTestHelper helper) {
        long seed=helper.getLevel().getSeed();
        var definitions=List.copyOf(NpcGuildRegistry.definitionsFor(seed));
        int feasible=0;
        for(var preset:SocietyGenerationPlan.Population.values()){
            var plan=SocietyGenerationPlan.original(seed,null,SocietyGenerationPlan.Era.DEVELOPING,preset);
            var settings=new SocietyGenerationSettings(plan,true,true,true,SocietyGenerationSettings.EventIntensity.NORMAL,true);
            var proposal=NativeFoundingPopulationBudget.propose(plan,definitions);
            var owner=new HunterSocietySavedData();
            if(!proposal.feasible()){
                boolean refused=false;
                try{NativeOriginalFoundingCoordinator.prepare(settings,seed);}catch(IllegalArgumentException expected){refused=true;}
                helper.assertTrue(refused&&owner.allHunterProfiles().isEmpty(),"Unsupported preset cannot install a partial founding roster");
                continue;
            }
            feasible++;
            var prepared=NativeOriginalFoundingCoordinator.prepare(settings,seed);
            helper.assertTrue(prepared.equals(NativeOriginalFoundingCoordinator.prepare(settings,seed))
                            &&prepared.install(owner)&&!prepared.install(owner),
                    "The entire saved manifest is deterministic and installs exactly once on an empty owner");
            int expected=prepared.independents().names().size();
            for(NpcGuildDefinition definition:definitions){
                var projected=NativeOriginalGuildDefinitions.projectSaved(owner,definition);
                helper.assertTrue(projected.rosterSize()==proposal.guildSlots().get(definition.id())
                                &&projected.targetRosterSize()==projected.rosterSize(),
                        "Native definition uses the exact persisted founding quota");
                expected+=projected.rosterSize();
            }
            helper.assertTrue(expected==preset.target()&&owner.allHunterProfiles().isEmpty(),
                    "All budgeted people belong to native slots; the planner does not register or award anyone");
        }
        helper.assertTrue(feasible>0,"At least one actual pinned population preset must admit a complete original manifest");
        helper.succeed();
    }
}
