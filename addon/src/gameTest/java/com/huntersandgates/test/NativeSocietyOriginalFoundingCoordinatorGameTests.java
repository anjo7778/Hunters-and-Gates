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
public final class NativeSocietyOriginalFoundingCoordinatorGameTests {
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

    @GameTest(template="empty",timeoutTicks=80)
    public static void originalFoundingAndChronicleCommitTogether(GameTestHelper helper) throws Exception {
        long worldSeed=helper.getLevel().getSeed();
        var definitions=List.copyOf(NpcGuildRegistry.definitionsFor(worldSeed));
        var feasible=java.util.Arrays.stream(SocietyGenerationPlan.Population.values())
                .filter(p -> NativeFoundingPopulationBudget.propose(
                        SocietyGenerationPlan.original(worldSeed,17L,SocietyGenerationPlan.Era.DEVELOPING,p),definitions).feasible())
                .findFirst().orElseThrow();
        var regions=List.of(com.huntersandgates.history.CivicChronicleSource.countryRegion(worldSeed,0),
                com.huntersandgates.history.CivicChronicleSource.countryRegion(worldSeed,1));
        for (var era : SocietyGenerationPlan.Era.values()) {
            var plan=SocietyGenerationPlan.original(worldSeed,17L,era,feasible);
            var settings=new SocietyGenerationSettings(plan,true,true,true,SocietyGenerationSettings.EventIntensity.NORMAL,true);
            var prepared=NativeOriginalFoundingCoordinator.prepare(settings,worldSeed);
            var owner=new HunterSocietySavedData();
            var historyEra=com.huntersandgates.history.WorldChronicle.Era.valueOf(era.name());
            var history=com.huntersandgates.history.WorldChronicle.newWorld(worldSeed,plan.seed(),0,historyEra,regions);
            var wrongEra=historyEra==com.huntersandgates.history.WorldChronicle.Era.FIRST_AWAKENING
                    ? com.huntersandgates.history.WorldChronicle.Era.VETERAN
                    : com.huntersandgates.history.WorldChronicle.Era.FIRST_AWAKENING;
            var wrong=com.huntersandgates.history.WorldChronicle.newWorld(worldSeed,plan.seed(),0,wrongEra,regions);
            var generation=(SocietyGenerationCarrier)(Object)owner;
            var chronicle=(com.huntersandgates.history.ChronicleCarrier)(Object)owner;
            helper.assertTrue(!prepared.installWithHistory(owner,wrong) &&
                    generation.hg$getGenerationSnapshot().status()==SocietyGenerationStorage.Status.ABSENT &&
                    chronicle.hg$getChronicleSnapshot().status()==com.huntersandgates.history.ChronicleStorage.Status.ABSENT,
                    "Wrong starting era cannot leave a partial native founding transaction");
            helper.assertTrue(prepared.installWithHistory(owner,history) && !prepared.installWithHistory(owner,history),
                    "Matching founding metadata and history install exactly once");
            helper.assertTrue(owner.allHunterProfiles().isEmpty() && owner.allProfiles().isEmpty() &&
                    generation.hg$getGenerationSnapshot().settings().equals(settings) &&
                    chronicle.hg$getChronicleSnapshot().chronicle().snapshot().equals(history.snapshot()),
                    "The shared transaction reserves context but does not mint native people or rewards");
            var saved=owner.save(new net.minecraft.nbt.CompoundTag(),helper.getLevel().registryAccess());
            var loaded=load(saved,helper.getLevel().registryAccess());
            helper.assertTrue(((SocietyGenerationCarrier)(Object)loaded).hg$getGenerationSnapshot().settings().equals(settings) &&
                    ((com.huntersandgates.history.ChronicleCarrier)(Object)loaded).hg$getChronicleSnapshot().chronicle().snapshot().equals(history.snapshot()) &&
                    !prepared.installWithHistory(loaded,history),
                    "Both original inputs survive the same native save and cannot reroll after load");

            var quarantined=new HunterSocietySavedData();
            var blocked=(com.huntersandgates.history.ChronicleCarrier)(Object)quarantined;
            blocked.hg$setChronicleSnapshot(new com.huntersandgates.history.ChronicleStorage.Snapshot(
                    null,net.minecraft.nbt.StringTag.valueOf("future history data")));
            helper.assertTrue(!prepared.installWithHistory(quarantined,history) &&
                    ((SocietyGenerationCarrier)(Object)quarantined).hg$getGenerationSnapshot().status()==SocietyGenerationStorage.Status.ABSENT &&
                    blocked.hg$getChronicleSnapshot().status()==com.huntersandgates.history.ChronicleStorage.Status.QUARANTINED,
                    "Quarantined history prevents generation installation without discarding data");
        }
        helper.succeed();
    }

    private static HunterSocietySavedData load(net.minecraft.nbt.CompoundTag tag,
            net.minecraft.core.HolderLookup.Provider registries) throws Exception {
        var method=HunterSocietySavedData.class.getDeclaredMethod("load",net.minecraft.nbt.CompoundTag.class,
                net.minecraft.core.HolderLookup.Provider.class);
        method.setAccessible(true);
        return (HunterSocietySavedData)method.invoke(null,tag,registries);
    }

}
