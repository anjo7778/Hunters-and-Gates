package com.huntersandgates.test;

import com.huntersandgates.equipment.NativeOreTrial;
import com.huntersandgates.equipment.GateDepositPlan;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.data.DungeonDataManager;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeOreTrialGameTests {
    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=40)
    public static void nativeDataLoaderAcceptsDOnlyAuthoredGallery(GameTestHelper helper){
        helper.assertTrue(NativeOreTrial.definitionMatches(),"Actual pinned native definition and rank");
        var definition=DungeonDataManager.snapshot().dungeon(NativeOreTrial.DUNGEON).orElseThrow();
        helper.assertTrue(definition.formatVersion()==3&&definition.encounters().size()==1&&definition.markers().size()==5,
            "Native loader retains authored schema-v3 sequence and markers");
        var sequence=definition.encounters().getFirst();
        helper.assertTrue(sequence.triggerRegion().filter("gallery"::equals).isPresent()
            &&sequence.waves().size()==2&&!sequence.waves().getFirst().boss()
            &&sequence.waves().getLast().boss()&&sequence.waves().getLast().delayTicks()==20,
            "First wave must complete before delayed terminal boss");
        for(var rank:ProceduralDungeonRank.values()){
            boolean offered=DatapackDungeonGateHandler.optionsForRank(rank).stream()
                .anyMatch(option->NativeOreTrial.DUNGEON.equals(option.id()));
            helper.assertTrue(offered==(rank==ProceduralDungeonRank.D),"Native gate selection respects sole D rank: "+rank);
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=40)
    public static void actualDatapackGateBindsOnlyDTrialRank(GameTestHelper helper){
        var gate=net.solocraft.init.SololevelingModEntities.DATAPACK_GATE.get().create(helper.getLevel());
        helper.assertTrue(gate!=null,"Actual native datapack gate entity");
        try{
            helper.assertTrue(!DatapackDungeonGateHandler.bind(gate,NativeOreTrial.DUNGEON,ProceduralDungeonRank.E)
                &&!DatapackDungeonGateHandler.bind(gate,NativeOreTrial.DUNGEON,ProceduralDungeonRank.C)
                &&DatapackDungeonGateHandler.binding(gate).isEmpty(),"Unsupported native ranks cannot bind");
            helper.assertTrue(DatapackDungeonGateHandler.bind(gate,NativeOreTrial.DUNGEON,ProceduralDungeonRank.D)
                &&DatapackDungeonGateHandler.binding(gate).filter(NativeOreTrial.DUNGEON::equals).isPresent()
                &&DatapackDungeonGateHandler.rank(gate).filter(r->r==ProceduralDungeonRank.D).isPresent()
                &&!DatapackDungeonGateHandler.isGenerated(gate),"Real native D gate binding before generation");
            helper.assertTrue(!DatapackDungeonGateHandler.bind(gate,NativeOreTrial.DUNGEON,ProceduralDungeonRank.D),
                "An already bound native gate cannot be rebound");
        }finally{gate.discard();}
        helper.succeed();
    }
    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=40)
    public static void rankedGalleryDefinitionsPoolsAndNativeGateOptionsAgree(GameTestHelper helper){
        var trials=NativeOreTrial.trials();
        helper.assertTrue(trials.size()==5,"Only five reviewed native ranks are enabled");
        for(var trial:trials){
            helper.assertTrue(NativeOreTrial.definitionMatches(trial),"Exact native loaded definition and pools: "+trial.dungeon());
            helper.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(trial.normalEntity())
                &&BuiltInRegistries.ENTITY_TYPE.containsKey(trial.bossEntity()),"Both real registered native mob types exist");
            helper.assertTrue(GateDepositPlan.count(trial.threat())<=32,"Quota fits original authored faces");
            for(var rank:ProceduralDungeonRank.values()){
                boolean offered=DatapackDungeonGateHandler.optionsForRank(rank).stream()
                    .anyMatch(option->trial.dungeon().equals(option.id()));
                helper.assertTrue(offered==(rank==trial.rank()),"Exact singleton native gate option: "+trial.dungeon()+"/"+rank);
            }
        }
        helper.assertTrue(NativeOreTrial.find(net.minecraft.resources.ResourceLocation.parse("huntersgates:unapproved")).isEmpty(),
            "An unknown authored ID cannot obtain an automatic ore allocation");
        helper.succeed();
    }
}
